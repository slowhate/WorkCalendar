package com.slowhate.workcalendar.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.slowhate.workcalendar.data.*
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

enum class ThemeMode { LIGHT, DARK, SYSTEM }

class WorkViewModel(
    private val scheduleDao: ScheduleDao,
    private val overrideDao: DayOverrideDao,
    private val noteDao: NoteDao,
    private val holidayDao: HolidayDao,
    private val eventDao: EventDao,
    private val settingsDao: SettingsDao,
    private val templateDao: ShiftTemplateDao
) : ViewModel() {

    init {
        viewModelScope.launch {
            if (settingsDao.getSettingSync("templates_seeded") == null) {
                listOf(
                    ShiftTemplateEntity(status = "WORK", name = "Работа", emoji = "☀️", allDay = false, startTime = "09:00", endTime = "18:00"),
                    ShiftTemplateEntity(status = "VACATION", name = "Отпуск", emoji = "🌴", allDay = true, startTime = null, endTime = null),
                    ShiftTemplateEntity(status = "SICK", name = "Больничный", emoji = "🚑", allDay = true, startTime = null, endTime = null),
                    ShiftTemplateEntity(status = "TRAINING", name = "Обучение", emoji = "📖", allDay = false, startTime = "09:00", endTime = "17:00"),
                    ShiftTemplateEntity(status = "EXTRA_WORK", name = "Отработка", emoji = "🕐", allDay = false, startTime = "17:00", endTime = "21:00")
                ).forEach { templateDao.insert(it) }


                settingsDao.setSetting(SettingEntity("templates_seeded", "true"))
            }
        }
    }

    val schedules: StateFlow<List<ScheduleEntity>> = scheduleDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val overrides: StateFlow<Map<LocalDate, String>> = overrideDao.observeAll()
        .map { list -> list.associate { it.date to it.status } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val notes: StateFlow<Map<LocalDate, String>> = noteDao.observeAll()
        .map { list -> list.associate { it.date to it.text } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val holidays: StateFlow<Map<LocalDate, String>> = holidayDao.observeAll()
        .map { list -> list.associate { it.date to it.name } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val holidaysAreDaysOff: StateFlow<Boolean> = settingsDao.getSetting("holidays_are_days_off")
        .map { it?.toBoolean() ?: true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val themeMode: StateFlow<ThemeMode> = settingsDao.getSetting("theme_mode")
        .map {
            when (it) {
                "LIGHT" -> ThemeMode.LIGHT
                "DARK" -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.SYSTEM)

    val events: StateFlow<Map<LocalDate, List<EventEntity>>> = eventDao.observeAll()
        .map { list -> list.groupBy { it.date } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val templates: StateFlow<List<ShiftTemplateEntity>> = templateDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val appSettings: StateFlow<Map<String, String>> = settingsDao.observeAll()
        .map { list -> list.associate { it.key to it.value } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun setSettingRaw(key: String, value: String) = viewModelScope.launch {
        settingsDao.setSetting(SettingEntity(key, value))
    }

    fun addTemplate(
        status: String, name: String, emoji: String,
        allDay: Boolean, start: LocalTime?, end: LocalTime?
    ) = viewModelScope.launch {
        templateDao.insert(
            ShiftTemplateEntity(
                status = status,
                name = name.ifBlank { "Смена" },
                emoji = emoji.ifBlank { "🕒" },
                allDay = allDay,
                startTime = if (allDay) null else start?.toString()?.take(5),
                endTime = if (allDay) null else end?.toString()?.take(5)
            )
        )
    }

    fun deleteTemplate(template: ShiftTemplateEntity) = viewModelScope.launch {
        templateDao.delete(template)
    }

    fun addEvent(date: LocalDate, title: String, time: String?) = viewModelScope.launch {
        if (title.isNotBlank()) {
            eventDao.insert(EventEntity(date = date, title = title.trim(), time = time?.trim()?.ifBlank { null }))
        }
    }

    fun deleteEvent(event: EventEntity) = viewModelScope.launch {
        eventDao.delete(event)
    }
    fun toggleOverride(date: LocalDate, status: String) {
        viewModelScope.launch {
            if (overrides.value[date] == status) overrideDao.deleteByDate(date)
            else overrideDao.insert(DayOverrideEntity(date, status))
        }
    }

    fun clearOverride(date: LocalDate) = viewModelScope.launch {
        overrideDao.deleteByDate(date)
    }

    fun saveNote(date: LocalDate, text: String) = viewModelScope.launch {
        if (text.isBlank()) noteDao.deleteByDate(date) else noteDao.insert(NoteEntity(date, text))
    }

    fun addSchedule(
        name: String, workDays: Int, restDays: Int, isWeekly: Boolean,
        startDate: LocalDate, useTime: Boolean, workStart: LocalTime, workEnd: LocalTime
    ) = viewModelScope.launch {
        scheduleDao.insert(
            ScheduleEntity(
                name = name.ifBlank { defaultName(workDays, restDays, isWeekly) },
                workDays = workDays,
                restDays = restDays,
                isWeekly = isWeekly,
                startDate = startDate,
                useTime = useTime,
                workStart = workStart.toString().take(5),
                workEnd = workEnd.toString().take(5)
            )
        )
    }

    fun deleteSchedule(schedule: ScheduleEntity) = viewModelScope.launch {
        scheduleDao.delete(schedule)
    }

    fun setHolidaysAreDaysOff(value: Boolean) = viewModelScope.launch {
        settingsDao.setSetting(SettingEntity("holidays_are_days_off", value.toString()))
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        settingsDao.setSetting(SettingEntity("theme_mode", mode.name))
    }

    fun addHoliday(date: LocalDate, name: String) = viewModelScope.launch {
        holidayDao.insert(HolidayEntity(date, name.ifBlank { "Праздник" }))
    }

    fun deleteHoliday(date: LocalDate) = viewModelScope.launch {
        holidayDao.deleteByDate(date)
    }

    private fun defaultName(workDays: Int, restDays: Int, isWeekly: Boolean) =
        if (isWeekly) "Недельный $workDays/$restDays" else "Сменный $workDays/$restDays"
}
