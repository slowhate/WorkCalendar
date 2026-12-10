package com.slowhate.workcalendar.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.slowhate.workcalendar.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import org.json.JSONObject
import org.json.JSONArray
import myapps.sync.WifiSync
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

enum class ThemeMode { LIGHT, DARK, SYSTEM }

class WorkViewModel(
    private val scheduleDao: ScheduleDao,
    private val overrideDao: DayOverrideDao,
    private val noteDao: NoteDao,
    private val holidayDao: HolidayDao,
    private val eventDao: EventDao,
    private val settingsDao: SettingsDao,
    private val templateDao: ShiftTemplateDao,
    initialTheme: ThemeMode = ThemeMode.SYSTEM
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

    val themeMode: StateFlow<ThemeMode> = settingsDao.getSetting("theme_mode")
        .map {
            when (it) {
                "LIGHT" -> ThemeMode.LIGHT
                "DARK" -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialTheme)

    val schedules: StateFlow<List<ScheduleEntity>> = scheduleDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val overrides: StateFlow<Map<LocalDate, String>> = overrideDao.observeAll()
        .map { list -> list.associate { it.date to it.status } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val overrideEntities: StateFlow<Map<LocalDate, DayOverrideEntity>> = overrideDao.observeAll()
        .map { list -> list.associate { it.date to it } }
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

    fun saveTemplate(template: ShiftTemplateEntity) = viewModelScope.launch {
        if (template.id == 0L) templateDao.insert(template)
        else templateDao.update(template)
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

    fun toggleOverride(date: LocalDate, template: ShiftTemplateEntity) {
        viewModelScope.launch {
            if (overrides.value[date] == template.status) overrideDao.deleteByDate(date)
            else overrideDao.insert(DayOverrideEntity(date, template.status, template.id))
        }
    }

    fun clearOverride(date: LocalDate) = viewModelScope.launch {
        overrideDao.deleteByDate(date)
    }

    fun saveNote(date: LocalDate, text: String) = viewModelScope.launch {
        if (text.isBlank()) noteDao.deleteByDate(date) else noteDao.insert(NoteEntity(date, text))
    }

    fun saveSchedule(schedule: ScheduleEntity) = viewModelScope.launch {
        if (schedule.id == 0L) scheduleDao.insert(schedule)
        else scheduleDao.update(schedule)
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

    // ----- Синхронизация: состояние -----
    private val _syncServerActive = MutableStateFlow(false)
    val syncServerActive = _syncServerActive.asStateFlow()

    private val _syncStatus = MutableStateFlow<String?>(null)
    val syncStatus = _syncStatus.asStateFlow()

    private val _importStatus = MutableStateFlow<String?>(null)
    val importStatus = _importStatus.asStateFlow()

    fun setSyncPin(pin: String) = setSettingRaw("sync_pin", pin)

    fun startSyncServer(pin: String) {
        if (pin.isBlank()) { _syncStatus.value = "Сначала задайте PIN"; return }
        val ip = WifiSync.localIp()
        if (ip == null) { _syncStatus.value = "Нет Wi-Fi подключения"; return }
        _syncServerActive.value = true
        _syncStatus.value = "Ждём подключение. Ваш IP: $ip"
        viewModelScope.launch {
            try {
                WifiSync.serve(pin) { buildExportJson() }
            } catch (e: Exception) {
                _syncStatus.value = "Сервер остановлен: ${e.message}"
            }
            _syncServerActive.value = false
        }
    }

    fun stopSyncServer() {
        WifiSync.stopServer()
        _syncServerActive.value = false
        _syncStatus.value = null
    }

    fun receiveSync(ip: String, pin: String) {
        val cleanIp = ip.trim().substringBefore(":")
        if (cleanIp.isBlank()) { _syncStatus.value = "Введите IP источника"; return }
        viewModelScope.launch {
            _syncStatus.value = "Подключаемся к $cleanIp..."
            WifiSync.fetch(cleanIp, pin).fold(
                onSuccess = { json -> _syncStatus.value = runImport(json) },
                onFailure = { _syncStatus.value = "Ошибка: ${it.message}" }
            )
        }
    }

    fun exportJson(): String = buildExportJson()

    // Файловый импорт: результат попадает в importStatus
    fun importJson(json: String) {
        viewModelScope.launch {
            _importStatus.value = runImport(json)
        }
    }

    private suspend fun runImport(json: String): String = try {
        applyImportJson(json)
        "Импорт выполнен"
    } catch (e: Exception) {
        "Ошибка импорта: ${e.message}"
    }

    private fun buildExportJson(): String {
        val root = JSONObject()
        root.put("version", 1)

        root.put("schedules", JSONArray().apply {
            schedules.value.forEach { s -> put(JSONObject().apply {
                put("name", s.name); put("workDays", s.workDays)
                put("restDays", s.restDays); put("isWeekly", s.isWeekly)
                put("startDate", s.startDate.toString())
                put("templateId", s.templateId ?: -1)   // -1 = нет привязки
            }) }
        })
        root.put("overrides", JSONArray().apply {
            overrideEntities.value.forEach { (d, o) ->
                put(JSONObject().apply {
                    put("date", d.toString())
                    put("value", o.status)
                    put("templateId", o.templateId ?: -1)   // -1 = нет привязки
                })
            }
        })
        root.put("notes", JSONArray().apply {
            notes.value.forEach { (d, v) ->
                put(JSONObject().put("date", d.toString()).put("text", v))
            }
        })
        root.put("holidays", JSONArray().apply {
            holidays.value.forEach { (d, v) ->
                put(JSONObject().put("date", d.toString()).put("name", v))
            }
        })
        root.put("events", JSONArray().apply {
            events.value.forEach { (d, list) ->
                list.forEach { e ->
                    put(JSONObject().apply {
                        put("date", d.toString()); put("title", e.title)
                        put("time", e.time ?: "")
                    })
                }
            }
        })
        root.put("templates", JSONArray().apply {
            templates.value.forEach { t -> put(JSONObject().apply {
                put("id", t.id)
                put("status", t.status); put("name", t.name); put("emoji", t.emoji)
                put("allDay", t.allDay); put("startTime", t.startTime ?: "")
                put("endTime", t.endTime ?: "")
                put("breaks", JSONArray().apply {
                    t.breaks.forEach { b ->
                        put(JSONObject().put("start", b.start).put("minutes", b.minutes).put("paid", b.paid))
                    }
                })
            }) }
        })
        root.put("settings", JSONObject().apply {
            appSettings.value.forEach { (k, v) -> put(k, v) }
        })
        return root.toString()
    }

    private suspend fun applyImportJson(json: String) = withContext(Dispatchers.IO) {
        val root = JSONObject(json)

        // Полная замена: сначала очищаем, потом вставляем пришедшее.
        // Порядок важен: шаблоны первыми — их новые id нужны графикам и отметкам

        templateDao.deleteAll()
        val templateIdMap = mutableMapOf<Long, Long>()
        root.getJSONArray("templates").let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val newId = templateDao.insert(ShiftTemplateEntity(
                    status = o.getString("status"),
                    name = o.getString("name"),
                    emoji = o.getString("emoji"),
                    allDay = o.getBoolean("allDay"),
                    startTime = o.getString("startTime").ifBlank { null },
                    endTime = o.getString("endTime").ifBlank { null },
                    breaks = run {
                        val arr = o.optJSONArray("breaks") ?: JSONArray()
                        (0 until arr.length()).map { i ->
                            val b = arr.getJSONObject(i)
                            BreakItem(b.getString("start"), b.optInt("minutes", 0), b.optBoolean("paid", false))
                        }
                    }
                ))
                val oldId = o.optLong("id", -1L)
                if (oldId >= 0) templateIdMap[oldId] = newId
            }
        }

        scheduleDao.deleteAll()
        root.getJSONArray("schedules").let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val tid = o.optLong("templateId", -1L)
                scheduleDao.insert(ScheduleEntity(
                    name = o.getString("name"),
                    workDays = o.getInt("workDays"),
                    restDays = o.getInt("restDays"),
                    isWeekly = o.getBoolean("isWeekly"),
                    startDate = LocalDate.parse(o.getString("startDate")),
                    templateId = if (tid >= 0) templateIdMap[tid] else null
                ))
            }
        }

        overrideDao.deleteAll()
        root.getJSONArray("overrides").let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val tid = o.optLong("templateId", -1L)
                overrideDao.insert(DayOverrideEntity(
                    date = LocalDate.parse(o.getString("date")),
                    status = o.getString("value"),
                    // известный id — переназначаем, неизвестный — null, сработает подстраховка по статусу
                    templateId = if (tid >= 0) templateIdMap[tid] else null
                ))
            }
        }

        noteDao.deleteAll()
        root.getJSONArray("notes").let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                noteDao.insert(NoteEntity(
                    date = LocalDate.parse(o.getString("date")),
                    text = o.getString("text")
                ))
            }
        }

        holidayDao.deleteAll()
        root.getJSONArray("holidays").let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                holidayDao.insert(HolidayEntity(
                    date = LocalDate.parse(o.getString("date")),
                    name = o.getString("name")
                ))
            }
        }

        eventDao.deleteAll()
        root.getJSONArray("events").let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val time = o.getString("time")
                eventDao.insert(EventEntity(
                    date = LocalDate.parse(o.getString("date")),
                    title = o.getString("title"),
                    time = time.ifBlank { null }
                ))
            }
        }

        // Настройки не очищаем — накладываем поверх (ключи без значений сохранят дефолты)
        root.getJSONObject("settings").let { obj ->
            obj.keys().forEach { key -> setSettingRaw(key, obj.getString(key)) }
        }
    }
}
