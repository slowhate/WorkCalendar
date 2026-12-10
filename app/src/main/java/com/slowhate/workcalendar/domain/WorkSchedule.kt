package com.slowhate.workcalendar.domain

import com.slowhate.workcalendar.data.ScheduleEntity
import java.time.LocalDate
import java.time.MonthDay
import java.time.temporal.ChronoUnit
import com.slowhate.workcalendar.data.BreakItem
import java.time.LocalTime
import kotlin.math.max
import kotlin.math.min

enum class DayKind { WORK, REST, HOLIDAY, VACATION, EXTRA_WORK, SICK, TRAINING }

data class DayInfo(
    val kind: DayKind,
    val schedule: ScheduleEntity?,
    val isHoliday: Boolean,
    val holidayName: String?
)

// Фиксированные праздники РФ. Переносы и рабочие субботы пользователь добавляет руками
private val fixedHolidays = listOf(
    MonthDay.of(1, 1) to "Новый год",
    MonthDay.of(1, 2) to "Новогодние каникулы",
    MonthDay.of(1, 3) to "Новогодние каникулы",
    MonthDay.of(1, 4) to "Новогодние каникулы",
    MonthDay.of(1, 5) to "Новогодние каникулы",
    MonthDay.of(1, 6) to "Новогодние каникулы",
    MonthDay.of(1, 7) to "Рождество Христово",
    MonthDay.of(1, 8) to "Новогодние каникулы",
    MonthDay.of(2, 23) to "День защитника Отечества",
    MonthDay.of(3, 8) to "Международный женский день",
    MonthDay.of(5, 1) to "Праздник Весны и Труда",
    MonthDay.of(5, 9) to "День Победы",
    MonthDay.of(6, 12) to "День России",
    MonthDay.of(11, 4) to "День народного единства"
)

fun fixedHolidayDates(year: Int): Map<LocalDate, String> =
    fixedHolidays.associate { it.first.atYear(year) to it.second }

// График, действующий в этот день: последний по дате старта.
// Недельный график логично продолжить «в прошлое» — паттерн по дню недели не зависит от даты
private fun currentSchedule(date: LocalDate, schedules: List<ScheduleEntity>): ScheduleEntity? {
    return schedules.lastOrNull { !it.startDate.isAfter(date) }
        ?: schedules.firstOrNull { it.isWeekly }
}

fun resolveDay(
    date: LocalDate,
    schedules: List<ScheduleEntity>,
    overrides: Map<LocalDate, String>,
    customHolidays: Map<LocalDate, String>,
    holidaysAreDaysOff: Boolean
): DayInfo {
    val schedule = currentSchedule(date, schedules)
    val name = customHolidays[date]

    // 1. Ручные отметки сильнее всего
    when (overrides[date]) {
        "VACATION" -> return DayInfo(DayKind.VACATION, schedule, name != null, name)
        "EXTRA_WORK" -> return DayInfo(DayKind.EXTRA_WORK, schedule, name != null, name)
        "WORK" -> return DayInfo(DayKind.WORK, schedule, name != null, name)
        "SICK" -> return DayInfo(DayKind.SICK, schedule, name != null, name)
        "TRAINING" -> return DayInfo(DayKind.TRAINING, schedule, name != null, name)
    }

    // 2. Праздники: если настройка включена — всегда выходные
    val isHoliday = name != null
    if (holidaysAreDaysOff && isHoliday) {
        return DayInfo(DayKind.HOLIDAY, schedule, true, name)
    }

    // 3. График. Нет графика — день считается выходным
    if (schedule == null) {
        return DayInfo(if (isHoliday) DayKind.HOLIDAY else DayKind.REST, null, isHoliday, name)
    }

    val isWork = if (schedule.isWeekly) {
        // Пн = 0; 5/2 значит пн–пт рабочие, сб–вс выходные
        (date.dayOfWeek.value - 1) < schedule.workDays
    } else {
        val diff = ChronoUnit.DAYS.between(schedule.startDate, date).toInt()
        Math.floorMod(diff, schedule.workDays + schedule.restDays) < schedule.workDays
    }

    return if (isWork) {
        // Рабочий праздник: обычная работа, но праздник не теряется
        DayInfo(DayKind.WORK, schedule, isHoliday, name)
    } else {
        // Праздник в нерабочий день остаётся праздником
        DayInfo(if (isHoliday) DayKind.HOLIDAY else DayKind.REST, schedule, isHoliday, name)
    }
}

// Сколько дней до следующего дня нужного типа (считая со следующего дня после date)
fun daysUntilNext(
    date: LocalDate,
    targets: Set<DayKind>,
    resolve: (LocalDate) -> DayInfo,
    maxDays: Int = 400
): Int? {
    var d = date.plusDays(1)
    repeat(maxDays) {
        if (resolve(d).kind in targets) return ChronoUnit.DAYS.between(date, d).toInt()
        d = d.plusDays(1)
    }
    return null
}

// Разбивает интервал на минутной окружности (0..1439) на куски без перехода через полночь
private fun splitInterval(start: Int, length: Int): List<Pair<Int, Int>> {
    if (length <= 0) return emptyList()
    val s = ((start % 1440) + 1440) % 1440
    return if (s + length <= 1440) listOf(s to length)
    else listOf(s to (1440 - s), 0 to (length - (1440 - s)))
}

private fun overlap(a: List<Pair<Int, Int>>, b: List<Pair<Int, Int>>): Int =
    a.sumOf { (as0, al) -> b.sumOf { (bs, bl) ->
        (min(as0 + al, bs + bl) - max(as0, bs)).coerceAtLeast(0)
    } }

/**
 * Чистые рабочие минуты смены: [start, end) минус непла́ченные перерывы.
 * Ночные смены поддерживаются: длительность < 0 трактуется как переход через полночь.
 */
fun netWorkedMinutes(startTime: String, endTime: String, breaks: List<BreakItem>): Int {
    val s = LocalTime.parse(startTime)
    val e = LocalTime.parse(endTime)
    val total = ChronoUnit.MINUTES.between(s, e).let { if (it <= 0) it + 1440 else it }.toInt()
    val shift = splitInterval(s.hour * 60 + s.minute, total)
    val unpaid = breaks.filter { !it.paid }.sumOf { b ->
        val bs = LocalTime.parse(b.start)
        overlap(shift, splitInterval(bs.hour * 60 + bs.minute, b.minutes))
    }
    return (total - unpaid).coerceAtLeast(0)
}
