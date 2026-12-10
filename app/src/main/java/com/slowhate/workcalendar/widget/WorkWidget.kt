package com.slowhate.workcalendar.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.slowhate.workcalendar.MainActivity
import com.slowhate.workcalendar.R
import com.slowhate.workcalendar.data.WorkDatabase
import com.slowhate.workcalendar.domain.DayKind
import com.slowhate.workcalendar.domain.fixedHolidayDates
import com.slowhate.workcalendar.domain.resolveDay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import java.util.concurrent.TimeUnit

// «День» для виджета: с 20:00 до 20:00
fun widgetDisplayDate(now: LocalDateTime = LocalDateTime.now()): LocalDate =
    if (now.hour >= 20) now.toLocalDate().plusDays(1) else now.toLocalDate()

object WorkWidgetUpdater {

    private const val WORK_NAME = "work_widget_hourly"

    fun ensureScheduled(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<WorkWidgetWorker>(1, TimeUnit.HOURS).build()
        )
    }

    // Мгновенное обновление из приложения (при изменении данных)
    fun updateNow(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(
            ComponentName(context, WorkWidgetProvider::class.java)
        )
        if (ids.isEmpty()) return
        CoroutineScope(Dispatchers.IO).launch { refresh(context, manager, ids) }
    }

    // Обновление из воркера: сам находит виджеты и перерисовывает
    suspend fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(
            ComponentName(context, WorkWidgetProvider::class.java)
        )
        if (ids.isNotEmpty()) refresh(context, manager, ids)
    }

    private suspend fun refresh(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray
    ) {
        val db = WorkDatabase.build(context)
        val schedules = db.scheduleDao().observeAll().first()
        val overrides = db.dayOverrideDao().observeAll().first()
            .associate { it.date to it.status }
        val customHolidays = db.holidayDao().observeAll().first()
            .associate { it.date to it.name }
        val settings = db.settingsDao().observeAll().first()
            .associate { it.key to it.value }
        val eventsByDate = db.eventDao().observeAll().first().groupBy { it.date }
        val templates = db.shiftTemplateDao().observeAll().first()
        val holidaysAreDaysOff = (settings["holidays_are_days_off"] ?: "true").toBoolean()

        val today = LocalDate.now()
        val disabled = settings["holidays_disabled"]
            ?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
        val effectiveHolidays =
            (fixedHolidayDates(today.year) + fixedHolidayDates(today.year + 1))
                .filter { it.value !in disabled } + customHolidays

        val date = widgetDisplayDate()
        val info = resolveDay(date, schedules, overrides, effectiveHolidays, holidaysAreDaysOff)
        val event = eventsByDate[date]?.firstOrNull()

        // Время смены: из шаблона графика, для ручной отметки — из её шаблона
        val workingKind = info.kind == DayKind.WORK || info.kind == DayKind.EXTRA_WORK
        val time: String? = if (workingKind) {
            val tpl = info.schedule?.templateId
                ?.let { id -> templates.firstOrNull { it.id == id } }
                ?: templates.firstOrNull {
                    it.status == info.kind.name && !it.allDay &&
                            it.startTime != null && it.endTime != null
                }
            tpl?.let { "${it.startTime} – ${it.endTime}" }
        } else null

        val status: String
        val icon: String
        if (event != null) {
            status = event.title
            icon = "📌"
        } else {
            when (info.kind) {
                DayKind.WORK -> {
                    status = if (info.isHoliday) "Работа · ${info.holidayName}" else "Работа"
                    icon = "☀️"
                }
                DayKind.EXTRA_WORK -> { status = "Отработка"; icon = "🕐" }
                DayKind.VACATION -> { status = "Отпуск"; icon = "🌴" }
                DayKind.SICK -> { status = "Больничный"; icon = "🚑" }
                DayKind.TRAINING -> { status = "Обучение"; icon = "📖" }
                DayKind.HOLIDAY -> { status = info.holidayName ?: "Праздник"; icon = "🎉" }
                DayKind.REST -> { status = "Выходной"; icon = "😴" }
            }
        }

        val ru = Locale.forLanguageTag("ru")
        val dayName = date.dayOfWeek.getDisplayName(TextStyle.SHORT, ru)
            .replaceFirstChar { it.uppercase(ru) }
        val dateText = date.format(DateTimeFormatter.ofPattern("d MMM", ru))
            .replaceFirstChar { it.uppercase(ru) }.replace(".", "")

        val views = RemoteViews(context.packageName, R.layout.widget_work_day).apply {
            setTextViewText(R.id.widget_day, dayName)
            setTextViewText(R.id.widget_date, dateText)
            setTextViewText(R.id.widget_status, status)
            setTextViewText(R.id.widget_icon, icon)
            setTextViewText(R.id.widget_time, time ?: "")

            // Тап по виджету открывает приложение
            setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    context, 0,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        }

        ids.forEach { manager.updateAppWidget(it, views) }
    }
}

class WorkWidgetWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        WorkWidgetUpdater.refreshAll(applicationContext)
        return Result.success()
    }
}

class WorkWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // Рисуем контент сразу — не ждём воркера
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WorkWidgetUpdater.refreshAll(context)
            } finally {
                pendingResult.finish()
            }
        }
        // И гарантируем, что ежечасное обновление запланировано
        WorkWidgetUpdater.ensureScheduled(context)
    }

    override fun onEnabled(context: Context) {
        WorkWidgetUpdater.ensureScheduled(context)
    }
}
