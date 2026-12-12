package com.slowhate.workcalendar

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.slowhate.workcalendar.data.ScheduleEntity
import com.slowhate.workcalendar.data.WorkDatabase
import com.slowhate.workcalendar.domain.DayInfo
import com.slowhate.workcalendar.domain.DayKind
import com.slowhate.workcalendar.domain.daysUntilNext
import com.slowhate.workcalendar.domain.resolveDay
import com.slowhate.workcalendar.ui.ThemeMode
import com.slowhate.workcalendar.ui.WorkViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FloatingActionButton
import androidx.compose.runtime.derivedStateOf
import java.time.format.TextStyle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import com.slowhate.workcalendar.data.EventEntity
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import com.slowhate.workcalendar.data.ShiftTemplateEntity
import com.slowhate.workcalendar.domain.fixedHolidayDates
import myapps.core.SupportAuthorSection
import java.time.DayOfWeek
import kotlin.math.roundToInt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.slowhate.workcalendar.data.BreakItem
import com.slowhate.workcalendar.data.DayOverrideEntity
import com.slowhate.workcalendar.domain.netWorkedMinutes
import myapps.sync.SyncPanel
import com.slowhate.workcalendar.ui.theme.WorkCalendarTheme
import com.slowhate.workcalendar.widget.WorkWidgetUpdater
import kotlinx.coroutines.runBlocking
import myapps.icons.AppIcon
import myapps.icons.IconSwitcher

class MainActivity : ComponentActivity() {
    @RequiresApi(Build.VERSION_CODES.S)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WorkWidgetUpdater.ensureScheduled(this)

        setContent {
            val context = LocalContext.current.applicationContext
            val database = remember { WorkDatabase.build(context) }

            // Синхронное чтение темы до первой отрисовки — чтобы не было «мигания»
            val initialTheme = remember {
                runBlocking {
                    when (database.settingsDao().getSettingSync("theme_mode")) {
                        "LIGHT" -> ThemeMode.LIGHT
                        "DARK" -> ThemeMode.DARK
                        else -> ThemeMode.SYSTEM
                    }
                }
            }

            val viewModel: WorkViewModel = viewModel {
                WorkViewModel(
                    database.scheduleDao(),
                    database.dayOverrideDao(),
                    database.noteDao(),
                    database.holidayDao(),
                    database.eventDao(),
                    database.settingsDao(),
                    database.shiftTemplateDao(),
                    initialTheme = initialTheme
                )
            }

            val exportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                uri?.let {
                    context.contentResolver.openOutputStream(it)?.use { out ->
                        out.write(viewModel.exportJson().toByteArray(Charsets.UTF_8))
                    }
                }
            }
            val importLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                uri?.let {
                    context.contentResolver.openInputStream(it)
                        ?.bufferedReader()?.use { it.readText() }
                        ?.let(viewModel::importJson)
                }
            }

            val themeMode by viewModel.themeMode.collectAsState()
            val view = LocalView.current
            val useDarkTheme = themeMode == ThemeMode.DARK ||
                    (themeMode == ThemeMode.SYSTEM && isSystemInDarkTheme())

            LaunchedEffect(useDarkTheme) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars =
                    !useDarkTheme
            }

            WorkCalendarTheme(themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainApp(
                        viewModel = viewModel,
                        onExport = { exportLauncher.launch("workcalendar-backup.json") },
                        onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
                    )
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
@Composable
fun MainApp(
    viewModel: WorkViewModel,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    val schedules by viewModel.schedules.collectAsState()
    val overrides by viewModel.overrides.collectAsState()
    val notes by viewModel.notes.collectAsState()
    val customHolidays by viewModel.holidays.collectAsState()
    val holidaysAreDaysOff by viewModel.holidaysAreDaysOff.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val events by viewModel.events.collectAsState()
    val templates by viewModel.templates.collectAsState()
    val appSettings by viewModel.appSettings.collectAsState()

    val weekStart = appSettings["week_start"]?.toIntOrNull() ?: 1
    val is24h = (appSettings["time_format"] ?: "24H") == "24H"
    val holidayColor = appSettings["holiday_color"] ?: "blue"


    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showSettings by remember { mutableStateOf(false) }
    var showDaySheet by remember { mutableStateOf(false) }
    var isEditMode by remember { mutableStateOf(false) }
    var editTemplateId by remember { mutableStateOf<Long?>(null) }   // null = метка не выбрана, -1 = «Стереть»
    var scrollToTodayTick by remember { mutableStateOf(0) }
    var settingsSection by remember { mutableStateOf<String?>(null) }
    var lastSection by remember { mutableStateOf<String?>(null) }
    val today = remember { LocalDate.now() }
    var clientIp by remember { mutableStateOf("") }

    val effectiveHolidays = remember(customHolidays, appSettings, today) {
        val disabled = appSettings["holidays_disabled"]
            ?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
        (fixedHolidayDates(today.year) + fixedHolidayDates(today.year + 1))
            .filter { it.value !in disabled } + customHolidays
    }

    val resolve = remember(schedules, overrides, effectiveHolidays, holidaysAreDaysOff) {
        { date: LocalDate ->
            resolveDay(date, schedules, overrides, effectiveHolidays, holidaysAreDaysOff)
        }
    }

    val dayInfo = remember(selectedDate, resolve) { resolve(selectedDate) }
    val untilNextRest = remember(selectedDate, resolve) {
        daysUntilNext(selectedDate, setOf(DayKind.REST, DayKind.HOLIDAY, DayKind.VACATION), resolve)
    }
    val untilNextWork = remember(selectedDate, resolve) {
        daysUntilNext(selectedDate, setOf(DayKind.WORK, DayKind.EXTRA_WORK), resolve)
    }

    // Лента месяцев живёт здесь, чтобы шапка показывала видимый месяц
    val months = remember(schedules) {
        val earliest = (schedules.minOfOrNull { it.startDate } ?: today).let {
            if (it.isAfter(today)) today else it
        }
        val startMonth = minOf(YearMonth.from(earliest), YearMonth.of(2023, 1))
        val endMonth = YearMonth.now().plusMonths(12)
        val count = ChronoUnit.MONTHS.between(startMonth, endMonth) + 1
        (0 until count.coerceAtLeast(1)).map { startMonth.plusMonths(it.toLong()) }
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = months.indexOf(YearMonth.now()).coerceAtLeast(0)
    )
    val visibleMonth by remember(months) {
        derivedStateOf {
            val info = listState.layoutInfo.visibleItemsInfo
            val vpStart = listState.layoutInfo.viewportStartOffset
            val vpEnd = listState.layoutInfo.viewportEndOffset
            val best = info.maxByOrNull { item ->
                minOf(vpEnd, item.offset + item.size) - maxOf(vpStart, item.offset)
            }
            best?.let { months.getOrNull(it.index) } ?: YearMonth.now()
        }
    }

    val syncPin = appSettings["sync_pin"] ?: ""
    val syncServerActive by viewModel.syncServerActive.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    val importStatus by viewModel.importStatus.collectAsState()

    val widgetContext = LocalContext.current
    LaunchedEffect(schedules, overrides, notes, customHolidays, events, templates, appSettings) {
        WorkWidgetUpdater.updateNow(widgetContext)
    }

    BackHandler(enabled = isEditMode) { isEditMode = false }
    BackHandler(enabled = showSettings && settingsSection != null) { settingsSection = null }
    BackHandler(enabled = showSettings && settingsSection == null) { showSettings = false }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            CalendarTopBar(
                month = visibleMonth,
                onMenuClick = { showSettings = true }
            )
            CalendarFeed(
                months = months,
                listState = listState,
                resolve = resolve,
                notes = notes,
                scrollToTodayTick = scrollToTodayTick,
                onDayClick = { date ->
                    if (isEditMode) {
                        when (editTemplateId) {
                            -1L -> viewModel.clearOverride(date)
                            null -> { /* метка не выбрана — ничего не делаем */ }
                            else -> templates.firstOrNull { it.id == editTemplateId }
                                ?.let { viewModel.toggleOverride(date, it) }
                        }
                    } else {
                        selectedDate = date
                        showDaySheet = true
                    }
                },
                modifier = Modifier.weight(1f),
                events = events,
                firstDayOfWeek = weekStart,
                holidayColor = holidayColor,
            )
        }

        // Нижний блок: панель меток в режиме редактирования + кнопки
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedDate != today) {
                    Button(
                        onClick = {
                            selectedDate = LocalDate.now()
                            scrollToTodayTick++
                        },
                        shape = RoundedCornerShape(24.dp)
                    ) { Text("Сегодня") }
                    Spacer(Modifier.width(12.dp))
                }
                FloatingActionButton(
                    onClick = {
                        isEditMode = !isEditMode
                        if (isEditMode && editTemplateId == null)
                            editTemplateId = templates.firstOrNull()?.id
                    },
                    containerColor = if (isEditMode)
                        MaterialTheme.colorScheme.primaryContainer else FloatingActionButtonDefaults.containerColor
                ) {
                    Icon(
                        imageVector = if (isEditMode) Icons.Filled.Close else Icons.Filled.Edit,
                        contentDescription = if (isEditMode) "Выйти из редактирования" else "Режим редактирования"
                    )
                }
            }

            if (isEditMode) {
                EditModePanel(
                    templates = templates,
                    selectedId = editTemplateId,
                    onSelect = { editTemplateId = it }
                )
            }
        }
    }

    if (showDaySheet) {
        DayDetailsSheet(
            date = selectedDate,
            info = dayInfo,
            untilNextRest = untilNextRest,
            untilNextWork = untilNextWork,
            overrideStatus = overrides[selectedDate],
            templates = templates,
            noteText = notes[selectedDate] ?: "",
            onSaveNote = { viewModel.saveNote(selectedDate, it) },
            onDismiss = { showDaySheet = false },
            onClearOverride = { viewModel.clearOverride(selectedDate) },
            events = events[selectedDate].orEmpty(),
            onAddEvent = { title, time -> viewModel.addEvent(selectedDate, title, time) },
            onDeleteEvent = { viewModel.deleteEvent(it) },
            is24h = is24h
            )
    }
        // Настройки выезжают справа
    AnimatedVisibility(
        visible = showSettings,
        enter = slideInHorizontally(initialOffsetX = { it }),
        exit = slideOutHorizontally(targetOffsetX = { it })
    ) {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            // Хаб — нижний слой
            SettingsHub(
                onOpen = { settingsSection = it },
                onBack = { showSettings = false }
            )

            // Активный раздел — верхний слой, наезжает поверх хаба
            AnimatedVisibility(
                visible = settingsSection != null,
                enter = slideInHorizontally(initialOffsetX = { it }),
                exit = slideOutHorizontally(targetOffsetX = { it })
            ) {
                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                    when (settingsSection ?: lastSection) {
                        "schedules" -> SchedulesScreen(
                            schedules = schedules,
                            templates = templates,
                            appSettings = appSettings,
                            onSetSetting = viewModel::setSettingRaw,
                            onSaveSchedule = viewModel::saveSchedule,
                            onDeleteSchedule = viewModel::deleteSchedule,
                            onBack = { settingsSection = null }
                        )
                        "holidays" -> HolidaysScreen(
                            customHolidays = customHolidays,
                            holidaysAreDaysOff = holidaysAreDaysOff,
                            appSettings = appSettings,
                            onSetSetting = viewModel::setSettingRaw,
                            onHolidaysToggle = viewModel::setHolidaysAreDaysOff,
                            onAddHoliday = viewModel::addHoliday,
                            onDeleteHoliday = viewModel::deleteHoliday,
                            onBack = { settingsSection = null }
                        )
                        "appearance" -> AppearanceScreen(
                            themeMode = themeMode,
                            holidayColor = holidayColor,
                            onThemeChange = viewModel::setThemeMode,
                            onSetHolidayColor = { viewModel.setSettingRaw("holiday_color", it) },
                            onBack = { settingsSection = null }
                        )
                        "reports" -> ReportsScreen(
                            resolve = resolve,
                            templates = templates,
                            appSettings = appSettings,
                            onSetSetting = viewModel::setSettingRaw,
                            onBack = { settingsSection = null }
                        )
                        "templates" -> TemplatesScreen(
                            templates = templates,
                            onSave = viewModel::saveTemplate,
                            onDelete = viewModel::deleteTemplate,
                            onBack = { settingsSection = null }
                        )
                        "sync" -> SyncPanel(
                            onBack = { settingsSection = null },
                            onExport = onExport,
                            onImport = onImport,
                            importStatus = importStatus,
                            syncPin = syncPin,
                            onSyncPinChange = viewModel::setSyncPin,
                            syncStatus = syncStatus,
                            syncServerActive = syncServerActive,
                            onStartServer = { viewModel.startSyncServer(syncPin) },
                            onStopServer = viewModel::stopSyncServer,
                            clientIp = clientIp,
                            onClientIpChange = { clientIp = it },
                            onReceiveSync = { viewModel.receiveSync(clientIp, syncPin) }
                        )
                    }
                }
            }
        }
    }
}

// ---------- Шапка с видимым месяцем ----------

@Composable
private fun CalendarTopBar(
    month: YearMonth,
    onMenuClick: () -> Unit
) {
    val ruLocale = remember { Locale.forLanguageTag("ru") }
    val title = remember(month, ruLocale) {
        month.month.getDisplayName(TextStyle.FULL_STANDALONE, ruLocale)
            .replaceFirstChar { it.uppercase(ruLocale) } + " ${month.year}"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onMenuClick) {
            Text("☰", fontSize = 24.sp)
        }
    }
}

// ---------- Шторка назначения: режим редактирования ----------

@Composable
private fun EditModePanel(
    templates: List<ShiftTemplateEntity>,
    selectedId: Long?,
    onSelect: (Long) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Выберите метку и нажимайте на дни",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            val statusColors = mapOf(
                "EXTRA_WORK" to Color(0xFFD9C6F0),
                "VACATION" to Color(0xFFF2C88A),
                "SICK" to Color(0xFFAFC9F2),
                "TRAINING" to Color(0xFFA8D9B5),
                "WORK" to Color(0xFFD9C6F0)
            )

            data class Option(val id: Long, val emoji: String, val label: String, val bg: Color)

            val options = templates.map { tpl ->
                Option(
                    id = tpl.id,
                    emoji = tpl.emoji,
                    label = tpl.name,
                    bg = statusColors[tpl.status] ?: Color(0xFFD9C6F0)
                )
            } + Option(-1L, "🧽", "Стереть", Color(0xFFB0B0B0))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val spacing = 6.dp
                // 6 ячеек + 5 промежутков между ними = вся ширина панели
                val cellWidth = (maxWidth - spacing * 5) / 6 - 1.dp

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    options.forEach { option ->
                        Column(
                            modifier = Modifier
                                .width(cellWidth)
                                .clickable { onSelect(option.id) },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val isSelected = selectedId == option.id
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(
                                        if (isSelected) option.bg.copy(alpha = 1f)
                                        else option.bg.copy(alpha = 0.6f),
                                        CircleShape
                                    )
                                    .then(
                                        if (isSelected) Modifier.border(
                                            2.dp, MaterialTheme.colorScheme.primary, CircleShape
                                        ) else Modifier
                                    )
                            ) {
                                Text(text = option.emoji, fontSize = 19.sp)
                            }
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = "Повторное нажатие на отмеченный день снимает метку",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ---------- Вертикальная лента месяцев ----------

@Composable
private fun CalendarFeed(
    months: List<YearMonth>,
    listState: LazyListState,
    resolve: (LocalDate) -> DayInfo,
    notes: Map<LocalDate, String>,
    scrollToTodayTick: Int,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    events: Map<LocalDate, List<EventEntity>>,
    firstDayOfWeek: Int,
    holidayColor: String
) {
    val today = remember { LocalDate.now() }

    LaunchedEffect(scrollToTodayTick) {
        if (scrollToTodayTick > 0) {
            val idx = months.indexOf(YearMonth.now())
            if (idx >= 0) listState.animateScrollToItem(idx)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        items(
            count = months.size,
            key = { index -> months[index].toString() },
            contentType = { "month" }
        ) { index ->
            MonthBlock(
                month = months[index],
                resolve = resolve,
                notes = notes,
                today = today,
                onDayClick = onDayClick,
                events = events,
                firstDayOfWeek = firstDayOfWeek,
                holidayColor = holidayColor
            )
            if (index != months.lastIndex) {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun MonthBlock(
    month: YearMonth,
    resolve: (LocalDate) -> DayInfo,
    notes: Map<LocalDate, String>,
    today: LocalDate,
    onDayClick: (LocalDate) -> Unit,
    events: Map<LocalDate, List<EventEntity>>,
    firstDayOfWeek: Int,
    holidayColor: String
) {
    val ruLocale = remember { Locale.forLanguageTag("ru") }
    val title = remember(month, ruLocale) {
        month.month.getDisplayName(TextStyle.FULL_STANDALONE, ruLocale)
            .replaceFirstChar { it.uppercase(ruLocale) } + " ${month.year}"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(vertical = 8.dp)
            )

            val daysOfWeek = remember(firstDayOfWeek, ruLocale) {
                (0 until 7).map { i ->
                    val dow = DayOfWeek.of(((firstDayOfWeek - 1 + i) % 7) + 1)
                    dow.getDisplayName(TextStyle.SHORT, ruLocale)
                        .replaceFirstChar { it.uppercase(ruLocale) }.take(2)
                }
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                daysOfWeek.forEach { day ->
                    Text(
                        text = day,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val weeks = remember(month, firstDayOfWeek) {
                val leading = ((month.atDay(1).dayOfWeek.value - firstDayOfWeek) + 7) % 7
                val cells: List<Int?> = List(leading) { null } + (1..month.lengthOfMonth()).toList()
                cells.chunked(7)
            }

            weeks.forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(8.dp)
                        ) {
                            if (day != null) {
                                val date = month.atDay(day)
                                val info = resolve(date)
                                DayCell(
                                    dayNumber = day,
                                    kind = info.kind,
                                    isHoliday = info.holidayName != null,
                                    eventLabel = events[date]?.firstOrNull()?.title,
                                    isNoted = !notes[date].isNullOrBlank(),
                                    isToday = date == today,
                                    holidayColor = holidayColor,
                                    onClick = { onDayClick(date) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    repeat(7 - week.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

// ---------- Ячейка дня ----------
@Composable
private fun DayCell(
    dayNumber: Int,
    kind: DayKind,
    isHoliday: Boolean,
    eventLabel: String?,
    isNoted: Boolean,
    isToday: Boolean,
    holidayColor: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.background.luminance() < 0.5f

    // Цвета чисел праздника
    val holidayNumberColor = when (holidayColor) {
        "orange" -> if (isDark) Color(0xFFF2C88A) else Color(0xFF7A4A00)
        "green" -> if (isDark) Color(0xFF9ADBA8) else Color(0xFF14532D)
        "purple" -> if (isDark) Color(0xFFD0B3F5) else Color(0xFF4A1A7A)
        else -> if (isDark) Color(0xFF8FC7F5) else Color(0xFF0B3A5F)
    }
    // Подсветка текущего дня: светлый фон в тёмной теме, сероватый в светлой
    val todayBg = if (isDark) Color(0xFF3A4148) else Color(0xFFE6E6E6)

    // Плашка появляется только там, где есть подпись. У праздника и выходного её нет
    data class Chip(val label: String, val bg: Color, val text: Color)

    val chip: Chip? = when (kind) {
        DayKind.WORK -> Chip("Работа", colors.secondaryContainer, colors.onSecondaryContainer)
        DayKind.EXTRA_WORK -> Chip("Отраб.", colors.secondaryContainer, colors.onSecondaryContainer)
        DayKind.VACATION -> Chip("Отпуск", colors.tertiaryContainer, colors.onTertiaryContainer)
        DayKind.SICK -> Chip("Больн.", colors.tertiaryContainer, colors.onTertiaryContainer)
        DayKind.TRAINING -> Chip("Обуч.", colors.primaryContainer, colors.onPrimaryContainer)
        DayKind.HOLIDAY, DayKind.REST -> null
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isToday) todayBg else Color.Transparent,
                RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)   // вся клетка — зона нажатия
            .padding(vertical = 2.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Число дня: у праздника свой цвет, жирное при статусе или «сегодня»
        Text(
            text = dayNumber.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = if (isHoliday) holidayNumberColor else colors.onSurface,
            fontWeight = if (chip != null || isToday) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(bottom = 4.dp)
        )

        // Плашка статуса или пустое место той же высоты — чтобы ряды клеток были ровными
        if (chip != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(chip.bg, RoundedCornerShape(6.dp))
            ) {
                Text(
                    text = chip.label,
                    color = chip.text,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Spacer(modifier = Modifier.height(22.dp))
        }

        // Событие под плашкой + точка заметки
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isNoted) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .background(colors.onSurfaceVariant, CircleShape)
                    )
                    if (eventLabel != null) Spacer(Modifier.width(3.dp))
                }
                if (eventLabel != null) {
                    Text(
                        text = "• $eventLabel",
                        color = colors.onSurface,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
        }
    }
}

// ---------- Нижняя шторка дня ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayDetailsSheet(
    date: LocalDate,
    info: DayInfo,
    untilNextRest: Int?,
    untilNextWork: Int?,
    overrideStatus: String?,
    templates: List<ShiftTemplateEntity>,
    noteText: String,
    onSaveNote: (String) -> Unit,
    onDismiss: () -> Unit,
    onClearOverride: () -> Unit,
    events: List<EventEntity>,
    onAddEvent: (String, String?) -> Unit,
    onDeleteEvent: (EventEntity) -> Unit,
    is24h: Boolean
) {
    val ruLocale = remember { Locale.forLanguageTag("ru") }
    var note by remember(date) { mutableStateOf(noteText) }
    var showAddEvent by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = {
            onSaveNote(note)
            onDismiss()
        },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", ruLocale)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            // Статус дня: тип, название праздника, время работы и счётчик
            val isWorkingDay = info.kind == DayKind.WORK || info.kind == DayKind.EXTRA_WORK
            val kindLabel = when (info.kind) {
                DayKind.WORK -> "Работа"
                DayKind.REST -> "Выходной"
                DayKind.HOLIDAY -> "Праздник"
                DayKind.VACATION -> "Отпуск"
                DayKind.EXTRA_WORK -> "Отработка"
                DayKind.SICK -> "Больничный"
                DayKind.TRAINING -> "Обучение"
            }
            val details = buildList {
                info.holidayName?.let { add(it) }
                val dayTemplate = info.schedule?.templateId
                    ?.let { id -> templates.firstOrNull { it.id == id } }
                    ?: if (info.kind == DayKind.WORK || info.kind == DayKind.EXTRA_WORK)
                        templates.firstOrNull {
                            it.status == info.kind.name && !it.allDay &&
                                    it.startTime != null && it.endTime != null
                        } else null
                if (dayTemplate?.startTime != null && dayTemplate?.endTime != null) {
                    add("${formatTime(dayTemplate.startTime, is24h)}–${formatTime(dayTemplate.endTime, is24h)}")
                    val breaks = dayTemplate.breaks
                    if (breaks.isNotEmpty()) {
                        val total = breaks.sumOf { it.minutes }
                        val paid = breaks.filter { it.paid }.sumOf { it.minutes }
                        add(
                            if (paid == 0) "перерывы: ${formatMinutes(total)} (не в счёт)"
                            else if (paid == total) "перерывы: ${formatMinutes(total)} (в счёт оплаты)"
                            else "перерывы: ${formatMinutes(total)} (${formatMinutes(paid)} в счёт оплаты)"
                        )
                    }
                }
                val count = if (isWorkingDay) untilNextRest else untilNextWork
                if (count != null) {
                    add(if (isWorkingDay) "до выходных: $count дн." else "до рабочего дня: $count дн.")
                }
            }
            Text(
                text = kindLabel,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            if (details.isNotEmpty()) {
                Text(
                    text = details.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (overrideStatus != null) {
                OutlinedButton(
                    onClick = onClearOverride,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Убрать отметку") }
            }
            // События дня
            Text(
                text = "События",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (events.isEmpty()) {
                Text(
                    text = "Нет событий",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                events.forEach { ev ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ev.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = ev.time ?: "Весь день",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteEvent(ev) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Удалить событие",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = { showAddEvent = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text("+ Добавить событие") }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Заметка") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )

            Button(
                onClick = {
                    onSaveNote(note)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Сохранить")
            }
        }
    }
    if (showAddEvent) {
        AddEventDialog(
            onAdd = { title, time ->
                onAddEvent(title, time)
                showAddEvent = false
            },
            onDismiss = { showAddEvent = false },
            is24h = is24h
        )
    }
}

// ---------- Диалог добавления события ----------

@Composable
private fun AddEventDialog(
    is24h: Boolean,
    onAdd: (String, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<LocalTime?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    val ruLocale = remember { Locale.forLanguageTag("ru") }
    val fmt = remember(is24h) {
        DateTimeFormatter.ofPattern(if (is24h) "HH:mm" else "h:mm a", ruLocale)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новое событие") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                // Время: поле только для чтения, поверх — прозрачный слой кликов с пикером
                Box {
                    OutlinedTextField(
                        value = picked?.format(fmt) ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Время (необязательно)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { showPicker = true }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onAdd(title, picked?.format(DateTimeFormatter.ofPattern("HH:mm")))
                    onDismiss()
                },
                enabled = title.isNotBlank()
            ) { Text("Добавить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )

    if (showPicker) {
        val state = rememberTimePickerState(
            initialHour = picked?.hour ?: 12,
            initialMinute = picked?.minute ?: 0,
            is24Hour = is24h
        )
        AlertDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    picked = LocalTime.of(state.hour, state.minute)
                    showPicker = false
                }) { Text("ОК") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Отмена") } },
            text = { TimePicker(state = state) }
        )
    }
}

// ---------- Общие константы и хелперы ----------

private val KIND_LABELS = mapOf(
    "WORK" to "Работа", "EXTRA_WORK" to "Отработка", "VACATION" to "Отпуск",
    "SICK" to "Больничный", "TRAINING" to "Обучение"
)

private val KIND_EMOJI = mapOf(
    "WORK" to "☀️", "EXTRA_WORK" to "🕐", "VACATION" to "🌴",
    "SICK" to "🚑", "TRAINING" to "📖"
)

private fun parseShiftSet(raw: String?, default: String): Set<String> =
    raw?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: setOf(default)

private fun durationHours(start: String, end: String): Double {
    val s = LocalTime.parse(start); val e = LocalTime.parse(end)
    var mins = ChronoUnit.MINUTES.between(s, e)
    if (mins <= 0) mins += 24 * 60
    return mins / 60.0
}

private fun formatMinutes(min: Int): String =
    if (min % 60 == 0) "${min / 60} ч"
    else if (min < 60) "$min мин"
    else "${min / 60} ч ${(min % 60).toString().padStart(2, '0')} м"


private fun hoursForDay(
    kind: DayKind,
    schedule: ScheduleEntity?,
    templates: List<ShiftTemplateEntity>,
    override: DayOverrideEntity? = null
): Double? {
    // 1. Шаблон ручной отметки (по привязке, иначе первый шаблон со временем под этот статус)
    val byOverride = override?.templateId?.let { id -> templates.firstOrNull { it.id == id } }
        ?: templates.firstOrNull {
            it.status == kind.name && !it.allDay && it.startTime != null && it.endTime != null
        }
    if (byOverride != null) {
        return if (byOverride.allDay || byOverride.startTime == null || byOverride.endTime == null) 8.0
        else netWorkedMinutes(byOverride.startTime, byOverride.endTime, byOverride.breaks) / 60.0
    }
    // 2. Шаблон графика
    val bySchedule = schedule?.templateId?.let { id -> templates.firstOrNull { it.id == id } }
    if (bySchedule != null && bySchedule.startTime != null && bySchedule.endTime != null) {
        return netWorkedMinutes(bySchedule.startTime, bySchedule.endTime, bySchedule.breaks) / 60.0
    }
    // 3. Дефолты: старые графики без шаблона считаются полными днями
    return when (kind) {
        DayKind.WORK, DayKind.VACATION, DayKind.SICK, DayKind.TRAINING -> 8.0
        DayKind.EXTRA_WORK -> 4.0
        DayKind.REST, DayKind.HOLIDAY -> null
    }
}

private fun formatHours(h: Double, format: String): String {
    val totalMin = (h * 60).roundToInt()
    val hh = totalMin / 60
    val mm = totalMin % 60
    return if (format == "dot") String.format(Locale.US, "%.1f", h)
    else if (mm == 0) "$hh ч" else "$hh ч ${mm.toString().padStart(2, '0')} м"
}

// ---------- Хаб настроек ----------

@Composable
private fun SettingsHub(onOpen: (String) -> Unit, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            }
            Text(
                text = "Настройки",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        SettingsRow("Настроить график") { onOpen("schedules") }
        SettingsRow("Праздники") { onOpen("holidays") }
        SettingsRow("Оформление") { onOpen("appearance") }
        SettingsRow("Отчеты") { onOpen("reports") }
        SettingsRow("Шаблоны") { onOpen("templates") }
        SettingsRow("Синхронизация") { onOpen("sync") }
        SupportAuthorSection(
            donateUrl = AppLinks.DONATE,
            privacyUrl = AppLinks.PRIVACY
        )
    }
}

@Composable
private fun SettingsRow(title: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(title, fontSize = 18.sp, modifier = Modifier.weight(1f))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null
        )
    }
}

// ---------- Настроить график ----------

@Composable
private fun SchedulesScreen(
    schedules: List<ScheduleEntity>,
    templates: List<ShiftTemplateEntity>,
    appSettings: Map<String, String>,
    onSetSetting: (String, String) -> Unit,
    onSaveSchedule: (ScheduleEntity) -> Unit,
    onDeleteSchedule: (ScheduleEntity) -> Unit,
    onBack: () -> Unit
) {
    val weekStart = appSettings["week_start"]?.toIntOrNull() ?: 1
    val timeFormat = appSettings["time_format"] ?: "24H"
    var editing by remember { mutableStateOf<ScheduleEntity?>(null) }
    var showPanel by remember { mutableStateOf(false) }

    BackHandler(enabled = showPanel) {
        showPanel = false
        editing = null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                }
                Text(
                    text = "Настроить график",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Календарь: начало недели и формат времени (без изменений)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Календарь", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Начало недели", style = MaterialTheme.typography.bodyLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        DayOfWeek.MONDAY to "Пн", DayOfWeek.TUESDAY to "Вт",
                        DayOfWeek.WEDNESDAY to "Ср", DayOfWeek.THURSDAY to "Чт",
                        DayOfWeek.FRIDAY to "Пт", DayOfWeek.SATURDAY to "Сб",
                        DayOfWeek.SUNDAY to "Вс"
                    ).forEach { (dow, label) ->
                        FilterChip(
                            selected = weekStart == dow.value,
                            onClick = { onSetSetting("week_start", dow.value.toString()) },
                            label = { Text(label) }
                        )
                    }
                }
                Text("Формат времени", style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = timeFormat == "24H",
                        onClick = { onSetSetting("time_format", "24H") },
                        label = { Text("24 часа") }
                    )
                    FilterChip(
                        selected = timeFormat == "12H",
                        onClick = { onSetSetting("time_format", "12H") },
                        label = { Text("12 часов") }
                    )
                }
            }

            // Графики — обёрнуты в блок, как шаблоны
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Графики", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Активен график с самой поздней датой начала, не превышающей выбранный день. Дни до неё остаются под предыдущим графиком.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        schedules.forEach { s ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        editing = s
                                        showPanel = true
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(s.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${s.workDays}/${s.restDays}" +
                                                (if (s.isWeekly) ", недельный" else ", сменный") +
                                                ", с ${s.startDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val tpl = templates.firstOrNull { it.id == s.templateId }
                                    if (tpl != null) {
                                        Text(
                                            text = "${tpl.emoji} ${tpl.name} · ${tpl.startTime}–${tpl.endTime}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        Text(
                                            text = "Шаблон не выбран",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                IconButton(onClick = { onDeleteSchedule(s) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Удалить график",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        TextButton(
                            onClick = {
                                editing = null
                                showPanel = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Добавить график", fontSize = 18.sp, modifier = Modifier.weight(1f))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showPanel,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it })
        ) {
            ScheduleEditPanel(
                schedule = editing,
                templates = templates,
                onSave = {
                    onSaveSchedule(it)
                    showPanel = false
                },
                onDismiss = { showPanel = false }
            )
        }
    }
}

// ---------- Праздники ----------

@Composable
private fun HolidaysScreen(
    customHolidays: Map<LocalDate, String>,
    holidaysAreDaysOff: Boolean,
    appSettings: Map<String, String>,
    onSetSetting: (String, String) -> Unit,
    onHolidaysToggle: (Boolean) -> Unit,
    onAddHoliday: (LocalDate, String) -> Unit,
    onDeleteHoliday: (LocalDate) -> Unit,
    onBack: () -> Unit
) {
    val ruLocale = remember { Locale.forLanguageTag("ru") }
    val today = remember { LocalDate.now() }
    val disabledNames = appSettings["holidays_disabled"]
        ?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
    var showAddHoliday by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            }
            Text(
                text = "Праздники",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Праздники — выходные", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = holidaysAreDaysOff, onCheckedChange = onHolidaysToggle)
        }
        Text(
            text = "Когда включено — праздники всегда выходные, даже по сменному графику. Переносы и рабочие праздники добавляйте в списке ниже.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Встроенные праздники: чекбокс включает/отключает
        Text("Встроенные праздники", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        val builtIn = remember(today) {
            (fixedHolidayDates(today.year).toList() + fixedHolidayDates(today.year + 1).toList())
                .distinctBy { it.second }
        }
        builtIn.forEach { (date, name) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "(Напр. ${date.format(DateTimeFormatter.ofPattern("d MMM. yyyy", ruLocale))})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Checkbox(
                    checked = name !in disabledNames,
                    onCheckedChange = { on ->
                        val newSet = if (on) disabledNames - name else disabledNames + name
                        onSetSetting("holidays_disabled", newSet.joinToString(","))
                    }
                )
            }
        }

        // Свои праздники
        Text("Свои праздники", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        val sortedHolidays = remember(customHolidays) { customHolidays.keys.sorted() }
        sortedHolidays.forEach { date ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))} — ${customHolidays[date]}",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onDeleteHoliday(date) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Удалить праздник",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        OutlinedButton(onClick = { showAddHoliday = true }, modifier = Modifier.fillMaxWidth()) {
            Text("+ Добавить праздник")
        }
    }

    if (showAddHoliday) {
        HolidayAddDialog(onAdd = onAddHoliday, onDismiss = { showAddHoliday = false })
    }
}

// ---------- Оформление ----------

@Composable
private fun AppearanceScreen(
    themeMode: ThemeMode,
    holidayColor: String,
    onThemeChange: (ThemeMode) -> Unit,
    onSetHolidayColor: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            }
            Text(
                text = "Оформление",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Тема", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            ThemeOptionRow("Светлая", themeMode == ThemeMode.LIGHT) { onThemeChange(ThemeMode.LIGHT) }
            ThemeOptionRow("Тёмная", themeMode == ThemeMode.DARK) { onThemeChange(ThemeMode.DARK) }
            ThemeOptionRow("Как в системе", themeMode == ThemeMode.SYSTEM) { onThemeChange(ThemeMode.SYSTEM) }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Цвет праздников", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            listOf(
                "blue" to "Голубой", "orange" to "Оранжевый",
                "green" to "Зелёный", "purple" to "Фиолетовый"
            ).forEach { (key, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSetHolidayColor(key) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = holidayColor == key, onClick = { onSetHolidayColor(key) })
                    Text(label, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }

        Text("Иконка приложения", style = MaterialTheme.typography.titleMedium)

        val appIcons = remember {
            val aliasBase = context.packageName
            listOf(
                AppIcon("A", "Тёмная", "$aliasBase.LauncherStyleA", R.drawable.icon_preview_a),
                AppIcon("B", "Светлая", "$aliasBase.LauncherStyleB", R.drawable.icon_preview_b)
            )
        }
        var selectedIconKey by remember { mutableStateOf(IconSwitcher.getCurrent(context, appIcons).key) }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(appIcons.size) { i ->
                val icon = appIcons[i]
                IconStylePreview(
                    selected = icon.key == selectedIconKey,
                    label = icon.title,
                    iconRes = icon.iconRes,
                    onClick = {
                        selectedIconKey = icon.key
                        IconSwitcher.apply(context, appIcons, icon.key)
                    }
                )
            }
        }
    }
}

@Composable
private fun IconStylePreview(
    selected: Boolean,
    label: String,
    iconRes: Int,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(16.dp)
                )
                .clickable(onClick = onClick)
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = label,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ---------- Отчеты ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportsScreen(
    resolve: (LocalDate) -> DayInfo,
    templates: List<ShiftTemplateEntity>,
    appSettings: Map<String, String>,
    onSetSetting: (String, String) -> Unit,
    onBack: () -> Unit
) {
    var from by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var to by remember { mutableStateOf(LocalDate.now()) }
    var showIncomeSettings by remember { mutableStateOf(false) }
    var showHoursSettings by remember { mutableStateOf(false) }

    BackHandler(enabled = showIncomeSettings || showHoursSettings) {
        showIncomeSettings = false
        showHoursSettings = false
    }

    val incomeShifts = parseShiftSet(appSettings["income_shifts"], "WORK")
    val hoursShifts = parseShiftSet(appSettings["hours_shifts"], "WORK")
    val payType = appSettings["income_type"] ?: "hourly"
    val rate = if (payType == "hourly")
        appSettings["rate_hourly"]?.toDoubleOrNull() ?: 0.0
    else
        appSettings["rate_monthly"]?.toDoubleOrNull() ?: 0.0
    val currency = appSettings["currency"] ?: "₽"
    val hoursFormat = appSettings["hours_format"] ?: "hm"
    val holidayRate = appSettings["holiday_rate"]?.toDoubleOrNull() ?: 0.0

    val (perKind, holidayHours) = remember(from, to, resolve, templates, incomeShifts) {
        val map = linkedMapOf<String, Double>()
        var holH = 0.0
        var d = from
        while (!d.isAfter(to)) {
            val info = resolve(d)
            val h = hoursForDay(info.kind, info.schedule, templates)
            if (h != null) {
                map[info.kind.name] = (map[info.kind.name] ?: 0.0) + h
                if (info.holidayName != null && info.kind.name in incomeShifts) holH += h
            }
            d = d.plusDays(1)
        }
        map to holH
    }
    val hoursTotal = perKind.filterKeys { it in hoursShifts }.values.sum()
    val incomeHours = perKind.filterKeys { it in incomeShifts }.values.sum()
    val income = if (payType == "hourly") {
        if (holidayRate > 0)
            (incomeHours - holidayHours) * rate + holidayHours * holidayRate
        else incomeHours * rate
    } else {
        // При ежемесячной оплате праздничные часы идут доплатой сверху
        rate + if (holidayRate > 0) holidayHours * holidayRate else 0.0
    }
    val incomeText = String.format(Locale("ru"), "%,.2f", income)

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                }
                Text(
                    text = "Отчеты",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateField("С", from, modifier = Modifier.weight(1f)) { from = it }
                DateField("По", to, modifier = Modifier.weight(1f)) { to = it }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Доходы",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                    if (payType == "hourly") {
                        Text("Почасовая оплата · ${formatHours(incomeHours, hoursFormat)}")
                        if (holidayRate > 0 && holidayHours > 0) {
                            Text(
                                "в т.ч. праздники: ${formatHours(holidayHours, hoursFormat)} × $holidayRate",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("$incomeText $currency", fontWeight = FontWeight.Bold)
                    } else {
                        Text("Ежемесячная оплата")
                        Text("$incomeText $currency", fontWeight = FontWeight.Bold)
                    }
                    TextButton(
                        onClick = { showIncomeSettings = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Настройки доходов", fontSize = 18.sp, modifier = Modifier.weight(1f))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Кол-во часов в смене", style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                    )
                    val counted = perKind.filterKeys { it in hoursShifts }
                    if (counted.isEmpty()) {
                        Text(
                            "Нет смен за период", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    counted.forEach { (k, h) ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(KIND_LABELS[k] ?: k, modifier = Modifier.weight(1f))
                            Text(formatHours(h, hoursFormat))
                        }
                    }
                    if (counted.isNotEmpty()) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Всего",
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                formatHours(hoursTotal, hoursFormat),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    TextButton(
                        onClick = { showHoursSettings = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Настройки часов", fontSize = 18.sp, modifier = Modifier.weight(1f))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

        }
        // Панель настроек доходов — выезжает справа поверх отчетов
        AnimatedVisibility(
            visible = showIncomeSettings,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it })
        ) {
            IncomeSettingsPanel(
                appSettings = appSettings,
                onSetSetting = onSetSetting,
                onDismiss = { showIncomeSettings = false }
            )
        }

        // Панель настроек часов
        AnimatedVisibility(
            visible = showHoursSettings,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it })
        ) {
            HoursSettingsPanel(
                appSettings = appSettings,
                onSetSetting = onSetSetting,
                onDismiss = { showHoursSettings = false }
            )
        }
    }
}

@Composable
private fun IncomeSettingsPanel(
    appSettings: Map<String, String>,
    onSetSetting: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val incomeShifts = parseShiftSet(appSettings["income_shifts"], "WORK")
    var payType by remember { mutableStateOf(appSettings["income_type"] ?: "hourly") }
    var hourlyRate by remember {
        mutableStateOf(appSettings["rate_hourly"] ?: appSettings["income_rate"] ?: "")
    }
    var monthlyRate by remember { mutableStateOf(appSettings["rate_monthly"] ?: "") }
    var holidayRate by remember { mutableStateOf(appSettings["holiday_rate"] ?: "") }

    var rate by remember { mutableStateOf(appSettings["income_rate"] ?: "") }
    var hoursFormat by remember { mutableStateOf(appSettings["hours_format"] ?: "hm") }
    var currency by remember { mutableStateOf(appSettings["currency"] ?: "₽") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Закрыть")
                }
                Text(
                    text = "Настройки доходов",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Text("Считать в доходах", style = MaterialTheme.typography.bodyLarge)
            KIND_LABELS.forEach { (k, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = k in incomeShifts,
                        onCheckedChange = { on ->
                            val s = if (on) incomeShifts + k else incomeShifts - k
                            onSetSetting("income_shifts", s.joinToString(","))
                        }
                    )
                    Text(label)
                }
            }

            Text("Формат выплат", style = MaterialTheme.typography.bodyLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = payType == "hourly", onClick = { payType = "hourly" })
                Text("Почасовая", modifier = Modifier.padding(start = 4.dp).padding(end = 16.dp))
                RadioButton(selected = payType == "monthly", onClick = { payType = "monthly" })
                Text("Ежемесячно", modifier = Modifier.padding(start = 4.dp))
            }

            OutlinedTextField(
                value = if (payType == "hourly") hourlyRate else monthlyRate,
                onValueChange = { v ->
                    val clean = v.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' }
                    if (payType == "hourly") hourlyRate = clean else monthlyRate = clean
                },
                label = { Text(if (payType == "hourly") "Оплата за час" else "Оплата за месяц") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (payType == "hourly") {
                OutlinedTextField(
                    value = holidayRate,
                    onValueChange = { holidayRate = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' } },
                    label = { Text("Оплата в праздники") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text("Формат часов", style = MaterialTheme.typography.bodyLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = hoursFormat == "hm", onClick = { hoursFormat = "hm" })
                Text("Часы и минуты", modifier = Modifier.padding(start = 4.dp).padding(end = 16.dp))
                RadioButton(selected = hoursFormat == "dot", onClick = { hoursFormat = "dot" })
                Text("Через точку", modifier = Modifier.padding(start = 4.dp))
            }

            OutlinedTextField(
                value = currency,
                onValueChange = { currency = it.take(3) },
                label = { Text("Символ валюты") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSetSetting("income_type", payType)
                    onSetSetting("rate_hourly", hourlyRate.replace(',', '.'))
                    onSetSetting("rate_monthly", monthlyRate.replace(',', '.'))
                    onSetSetting("holiday_rate", holidayRate.replace(',', '.'))
                    onSetSetting("hours_format", hoursFormat)
                    onSetSetting("currency", currency)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) { Text("Сохранить") }
        }
    }
}

@Composable
private fun HoursSettingsPanel(
    appSettings: Map<String, String>,
    onSetSetting: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val hoursShifts = parseShiftSet(appSettings["hours_shifts"], "WORK")
    var hoursFormat by remember { mutableStateOf(appSettings["hours_format"] ?: "hm") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Закрыть")
                }
                Text(
                    text = "Кол-во часов в смене",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Text("Считать часы", style = MaterialTheme.typography.bodyLarge)
            KIND_LABELS.forEach { (k, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = k in hoursShifts,
                        onCheckedChange = { on ->
                            val s = if (on) hoursShifts + k else hoursShifts - k
                            onSetSetting("hours_shifts", s.joinToString(","))
                        }
                    )
                    Text(label)
                }
            }

            Text("Формат часов", style = MaterialTheme.typography.bodyLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = hoursFormat == "hm", onClick = { hoursFormat = "hm" })
                Text("Часы и минуты", modifier = Modifier.padding(start = 4.dp).padding(end = 16.dp))
                RadioButton(selected = hoursFormat == "dot", onClick = { hoursFormat = "dot" })
                Text("Через точку", modifier = Modifier.padding(start = 4.dp))
            }

            Button(
                onClick = {
                    onSetSetting("hours_format", hoursFormat)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) { Text("Сохранить") }
        }
    }
}


// ---------- Шаблоны ----------

@Composable
private fun TemplatesScreen(
    templates: List<ShiftTemplateEntity>,
    onSave: (ShiftTemplateEntity) -> Unit,
    onDelete: (ShiftTemplateEntity) -> Unit,
    onBack: () -> Unit
) {
    var editing by remember { mutableStateOf<ShiftTemplateEntity?>(null) }
    var showPanel by remember { mutableStateOf(false) }

    BackHandler(enabled = showPanel) {
        showPanel = false
        editing = null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                }
                Text(
                    text = "Шаблоны",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    templates.forEach { t ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    editing = t
                                    showPanel = true
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(t.emoji, fontSize = 24.sp, modifier = Modifier.padding(end = 12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(t.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = buildString {
                                        append(if (t.allDay) "Весь день"
                                        else "${t.startTime ?: "—"}–${t.endTime ?: "—"} · ${KIND_LABELS[t.status] ?: t.status}")
                                        if (t.breaks.isNotEmpty()) {
                                            append(" · перерывы: ${t.breaks.size}")
                                            // Опционально: показать первый перерыв для наглядности
                                            val first = t.breaks.first()
                                            append(" (${first.start}, ${first.minutes} мин)")
                                            if (t.breaks.all { it.paid }) append(" в счёт")
                                            else if (t.breaks.any { it.paid }) append(" частично")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDelete(t) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Удалить шаблон",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    TextButton(
                        onClick = {
                            editing = null
                            showPanel = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Добавить шаблон",
                            fontSize = 18.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // Редактор выезжает справа поверх списка шаблонов
    AnimatedVisibility(
        visible = showPanel,
        enter = slideInHorizontally(initialOffsetX = { it }),
        exit = slideOutHorizontally(targetOffsetX = { it })
    ) {
        TemplatesEditPanel(
            isEditing = editing != null,
            templateToEdit = editing,
            onSave = {
                onSave(it)
                showPanel = false
            },
            onDismiss = { showPanel = false }
        )
    }
}

// ---------- Создание графика ----------

@Composable
private fun ScheduleEditPanel(
    schedule: ScheduleEntity?,   // null — создание, не null — редактирование
    templates: List<ShiftTemplateEntity>,
    onSave: (ScheduleEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val initialPreset = when {
        schedule == null -> 0
        schedule.isWeekly && schedule.workDays == 5 && schedule.restDays == 2 -> 0
        schedule.isWeekly && schedule.workDays == 6 && schedule.restDays == 1 -> 1
        else -> 2
    }
    var preset by remember(schedule) { mutableIntStateOf(initialPreset) }
    var name by remember(schedule) { mutableStateOf(schedule?.name ?: "") }
    var workDays by remember(schedule) { mutableIntStateOf(schedule?.workDays ?: 2) }
    val workTemplates = templates.filter { !it.allDay && it.startTime != null && it.endTime != null }
    var selectedTemplateId by remember(schedule) {
        mutableStateOf(schedule?.templateId?.takeIf { id -> workTemplates.any { it.id == id } })
    }
    var restDays by remember(schedule) { mutableIntStateOf(schedule?.restDays ?: 2) }
    var startDate by remember(schedule) { mutableStateOf(schedule?.startDate ?: LocalDate.now()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Закрыть")
                }
                Text(
                    text = if (schedule == null) "Новый график" else "Редактирование",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Название (необязательно)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Text("Тип графика", style = MaterialTheme.typography.bodyLarge)
            ThemeOptionRow("5/2 — с понедельника по пятницу", preset == 0) { preset = 0 }
            ThemeOptionRow("6/1 — с понедельника по субботу", preset == 1) { preset = 1 }
            ThemeOptionRow("Сменный: N рабочих, M выходных подряд", preset == 2) { preset = 2 }

            if (preset == 2) {
                NumberStepperRow("Рабочих подряд", workDays, 1..30) { workDays = it }
                NumberStepperRow("Выходных подряд", restDays, 1..30) { restDays = it }
            }

            DateField("Действует с", startDate) { startDate = it }

            Text("Шаблон рабочей смены", style = MaterialTheme.typography.bodyLarge)
            if (workTemplates.isEmpty()) {
                Text(
                    "Нет шаблонов со временем — создайте в разделе «Шаблоны»",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                workTemplates.forEach { t ->
                    FilterChip(
                        selected = selectedTemplateId == t.id,
                        onClick = { selectedTemplateId = t.id },
                        label = { Text("${t.emoji} ${t.name} · ${t.startTime}–${t.endTime}") }
                    )
                }
            }

            Button(
                onClick = {
                    val (wd, rd, weekly) = when (preset) {
                        0 -> Triple(5, 2, true)
                        1 -> Triple(6, 1, true)
                        else -> Triple(workDays, restDays, false)
                    }
                    val tplId = selectedTemplateId
                    val saved = if (schedule != null) {
                        schedule.copy(
                            name = name.ifBlank { "График ${wd}/${rd}" },
                            workDays = wd,
                            restDays = rd,
                            isWeekly = weekly,
                            startDate = startDate,
                            templateId = tplId
                        )
                    } else {
                        ScheduleEntity(
                            name = name.ifBlank { "График ${wd}/${rd}" },
                            workDays = wd,
                            restDays = rd,
                            isWeekly = weekly,
                            startDate = startDate,
                            templateId = tplId
                        )
                    }
                    onSave(saved)
                    onDismiss()
                },
                enabled = selectedTemplateId != null,   // без шаблона сохранить нельзя
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) { Text("Сохранить") }
        }
    }
}

// ---------- Диалог добавления праздника ----------

@Composable
private fun HolidayAddDialog(
    onAdd: (LocalDate, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var showPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый праздник") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                // Дата: обычное текстовое поле, только для чтения,
                // поверх — прозрачный слой кликов, открывающий пикер
                Box {
                    OutlinedTextField(
                        value = date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Дата") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { showPicker = true }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onAdd(date, name)
                    onDismiss()
                },
                enabled = name.isNotBlank()
            ) { Text("Добавить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )

    if (showPicker) {
        val state = rememberDatePickerState(initialSelectedDate = date)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        date = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showPicker = false
                }) { Text("ОК") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Отмена") } }
        ) {
            DatePicker(state = state)
        }
    }
}

// ---------- Служебные компоненты ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(label: String, date: LocalDate, modifier: Modifier = Modifier, onPick: (LocalDate) -> Unit) {
    var show by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = { show = true },
        modifier = modifier.fillMaxWidth()
    ) {
        Text("$label: ${date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))}")
    }
    if (show) {
        val state = rememberDatePickerState(
            initialSelectedDate = date
        )
        DatePickerDialog(
            onDismissRequest = { show = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        onPick(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    show = false
                }) { Text("ОК") }
            },
            dismissButton = {
                TextButton(onClick = { show = false }) { Text("Отмена") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun TimeStepperRow(label: String, time: LocalTime, onChange: (LocalTime) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = { onChange(time.minusMinutes(30)) }) { Text("−", fontSize = 20.sp) }
        Text(
            text = time.toString().take(5),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        IconButton(onClick = { onChange(time.plusMinutes(30)) }) { Text("+", fontSize = 20.sp) }
    }
}

@Composable
private fun NumberStepperRow(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = { onChange(value - 1) }, enabled = value > range.first) {
            Text("−", fontSize = 20.sp)
        }
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        TextButton(onClick = { onChange(value + 1) }, enabled = value < range.last) {
            Text("+", fontSize = 20.sp)
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ThemeOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text = label, modifier = Modifier.padding(start = 8.dp))
    }
}

private fun formatTime(raw: String, is24h: Boolean): String {
    val parts = raw.split(":")
    val h = parts[0].toInt(); val m = parts.getOrNull(1)?.toInt() ?: 0
    return if (is24h) String.format(Locale.US, "%02d:%02d", h, m)
    else {
        val ampm = if (h < 12) "AM" else "PM"
        val h12 = if (h % 12 == 0) 12 else h % 12
        String.format(Locale.US, "%d:%02d %s", h12, m, ampm)
    }
}

@Composable
private fun TemplatesEditPanel(
    isEditing: Boolean,
    templateToEdit: ShiftTemplateEntity?,
    onSave: (ShiftTemplateEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var status by remember(templateToEdit) { mutableStateOf(templateToEdit?.status ?: "WORK") }
    var name by remember(templateToEdit) { mutableStateOf(templateToEdit?.name ?: "") }
    var emoji by remember(templateToEdit) { mutableStateOf(templateToEdit?.emoji ?: "") }
    var allDay by remember(templateToEdit) { mutableStateOf(templateToEdit?.allDay ?: false) }
    var start by remember(templateToEdit) {
        mutableStateOf(templateToEdit?.startTime?.let { LocalTime.parse(it) } ?: LocalTime.of(9, 0))
    }
    var end by remember(templateToEdit) {
        mutableStateOf(templateToEdit?.endTime?.let { LocalTime.parse(it) } ?: LocalTime.of(18, 0))
    }
    var error by remember { mutableStateOf("") }
    var hasBreaks by remember(templateToEdit) {
        mutableStateOf(templateToEdit?.breaks?.isNotEmpty() == true)
    }
    var breaks by remember(templateToEdit) { mutableStateOf(templateToEdit?.breaks ?: emptyList()) }
    var showBreakDialog by remember { mutableStateOf(false) }
    var editIndex by remember { mutableStateOf(-1) }

    // Временные состояния для редактирования внутри диалога
    var dialogStart by remember { mutableStateOf(LocalTime.of(12, 0)) }
    var dialogMinutes by remember { mutableStateOf(30) }
    var dialogPaid by remember { mutableStateOf(false) }

    LaunchedEffect(showBreakDialog) {
        if (showBreakDialog && editIndex != -1 && editIndex < breaks.size) {
            val b = breaks[editIndex]
            dialogStart = LocalTime.parse(b.start)
            dialogMinutes = b.minutes
            dialogPaid = b.paid
        }
    }

    if (showBreakDialog) {
        AlertDialog(
            onDismissRequest = { showBreakDialog = false },
            title = { Text(if (editIndex >= 0) "Перерыв ${editIndex + 1}" else "Новый перерыв") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TimeStepperRow("Начало", dialogStart) { dialogStart = it }
                    BreakMinutesRow(dialogMinutes) { dialogMinutes = it }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = dialogPaid, onCheckedChange = { dialogPaid = it })
                        Text("Засчитывать в рабочее время")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val updated = BreakItem(
                        start = dialogStart.toString().take(5),
                        minutes = dialogMinutes,
                        paid = dialogPaid
                    )
                    breaks = if (editIndex >= 0) {
                        breaks.toMutableList().also { it[editIndex] = updated }
                    } else {
                        breaks + updated
                    }
                    showBreakDialog = false
                }) { Text("Сохранить") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showBreakDialog = false }) { Text("Отмена") }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Закрыть")
                }
                Text(
                    text = if (isEditing) "Редактировать шаблон" else "Новый шаблон",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; error = "" },
                label = { Text("Название") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = emoji,
                onValueChange = { emoji = it.take(2) },
                label = { Text("Значок (эмодзи)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            Text("Тип дня", style = MaterialTheme.typography.bodyLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                KIND_LABELS.forEach { (key, label) ->
                    FilterChip(
                        selected = status == key,
                        onClick = { status = key },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            SwitchRow("Весь день", allDay) { allDay = it }
            if (!allDay) {
                TimeStepperRow("Начало", start) { start = it }
                TimeStepperRow("Конец", end) { end = it }

                SwitchRow("Перерывы", hasBreaks) { hasBreaks = it }
                if (hasBreaks) {
                    Spacer(Modifier.height(8.dp))

                    // Список карточек перерывов
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        breaks.forEachIndexed { i, b ->
                            BreakListItem(
                                index = i,
                                item = b,
                                onEdit = {
                                    editIndex = i
                                    dialogStart = LocalTime.parse(b.start)
                                    dialogMinutes = b.minutes
                                    dialogPaid = b.paid
                                    showBreakDialog = true
                                },
                                onDelete = { idx ->
                                    breaks = breaks.toMutableList().also { it.removeAt(idx) }
                                }
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            editIndex = -1
                            dialogStart = LocalTime.of(12, 0)
                            dialogMinutes = 30
                            dialogPaid = false
                            showBreakDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("+ Добавить перерыв") }
                }
            }

            if (error.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.weight(1f))   // теперь внутри Column — работает

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = onDismiss) { Text("Отмена") }
                Spacer(Modifier.width(12.dp))
                Button(
                    onClick = {
                        if (name.isBlank()) {
                            error = "Введите название шаблона"
                            return@Button
                        }
                        val saved = if (templateToEdit != null) {
                            templateToEdit.copy(
                                status = status,
                                name = name.ifBlank { "Смена" },
                                emoji = emoji.ifBlank { "🕒" },
                                allDay = allDay,
                                startTime = if (allDay) null else start.toString().take(5),
                                endTime = if (allDay) null else end.toString().take(5),
                                breaks = if (allDay || !hasBreaks) emptyList() else breaks
                            )
                        } else {
                            ShiftTemplateEntity(
                                status = status,
                                name = name.ifBlank { "Смена" },
                                emoji = emoji.ifBlank { "🕒" },
                                allDay = allDay,
                                startTime = if (allDay) null else start.toString().take(5),
                                endTime = if (allDay) null else end.toString().take(5),
                                breaks = if (allDay || !hasBreaks) emptyList() else breaks
                            )
                        }
                        onSave(saved)
                        onDismiss()
                    }
                ) {
                    Text(if (isEditing) "Сохранить" else "Создать")
                }
            }
        }
    }
}

@Composable
private fun BreakMinutesRow(minutes: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Длительность",
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = { onChange((minutes - 5).coerceAtLeast(0)) },
            enabled = minutes > 0
        ) { Text("−", fontSize = 20.sp) }
        Text(
            text = if (minutes >= 60) "${minutes / 60} ч ${(minutes % 60).takeIf { it > 0 }?.let { "$it мин" } ?: ""}".trim()
            else "$minutes мин",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        IconButton(
            onClick = { onChange((minutes + 5).coerceAtMost(480)) },
            enabled = minutes < 480
        ) { Text("+", fontSize = 20.sp) }
    }
}

@Composable
private fun BreakListItem(
    index: Int,
    item: BreakItem,
    onEdit: () -> Unit,
    onDelete: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Перерыв ${index + 1}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text(
                text = "${item.start} • ${item.minutes} мин",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (item.paid) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "В счёт",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "Редактировать", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { onDelete(index) }) {
                Icon(Icons.Default.Delete, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

