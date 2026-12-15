package kz.alfasoft.mycompany.ui.components

import kz.alfasoft.mycompany.domain.model.EnrollmentStatus
import kz.alfasoft.mycompany.domain.model.LeaveType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ru = Locale.forLanguageTag("ru")
private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", ru)
private val dayMonthYear = DateTimeFormatter.ofPattern("d MMMM yyyy", ru)
private val weekdayDate = DateTimeFormatter.ofPattern("EEEE, d MMMM", ru)

fun pluralRu(n: Int, one: String, few: String, many: String): String {
    val mod100 = kotlin.math.abs(n) % 100
    val mod10 = kotlin.math.abs(n) % 10
    return when {
        mod100 in 11..14 -> many
        mod10 == 1 -> one
        mod10 in 2..4 -> few
        else -> many
    }
}

fun daysLabel(n: Int) = "$n ${pluralRu(n, "день", "дня", "дней")}"
fun employeesLabel(n: Int) = "$n ${pluralRu(n, "сотрудник", "сотрудника", "сотрудников")}"
fun hoursLabel(n: Int) = "$n ${pluralRu(n, "час", "часа", "часов")}"
fun requestsLabel(n: Int) = "$n ${pluralRu(n, "заявка", "заявки", "заявок")}"

/** «16–20 ноября 2026» или «26 октября – 6 ноября 2026». */
fun formatPeriod(start: LocalDate, end: LocalDate): String = when {
    start == end -> dayMonthYear.format(start)
    start.year == end.year && start.month == end.month -> "${start.dayOfMonth}–${dayMonthYear.format(end)}"
    start.year == end.year -> "${dayMonth.format(start)} – ${dayMonthYear.format(end)}"
    else -> "${dayMonthYear.format(start)} – ${dayMonthYear.format(end)}"
}

fun formatDate(date: LocalDate): String = "%02d.%02d.%d".format(date.dayOfMonth, date.monthValue, date.year)

fun formatDayMonth(date: LocalDate): String = dayMonth.format(date)

fun formatLongDate(date: LocalDate): String = dayMonthYear.format(date)

fun formatWeekdayDate(date: LocalDate): String = weekdayDate.format(date).replaceFirstChar { it.uppercase(ru) }

fun formatDateTime(at: Instant): String {
    val local = at.atZone(ZoneId.systemDefault())
    return "${formatDate(local.toLocalDate())} %02d:%02d".format(local.hour, local.minute)
}

/** «только что», «5 мин назад», «вчера в 14:30», «12.12.2026». */
fun formatRelative(at: Instant, now: Instant = Instant.now()): String {
    val minutes = java.time.Duration.between(at, now).toMinutes()
    val local = at.atZone(ZoneId.systemDefault())
    val today = LocalDate.now(ZoneId.systemDefault())
    val time = "%02d:%02d".format(local.hour, local.minute)
    return when {
        minutes < 1 -> "только что"
        minutes < 60 -> "$minutes мин назад"
        local.toLocalDate() == today -> "сегодня в $time"
        local.toLocalDate() == today.minusDays(1) -> "вчера в $time"
        else -> formatDate(local.toLocalDate())
    }
}

/** «2 года 7 месяцев», «5 месяцев», «меньше месяца». */
fun formatTenure(from: LocalDate, to: LocalDate): String {
    val period = java.time.Period.between(from, to)
    val parts = buildList {
        if (period.years > 0) add("${period.years} ${pluralRu(period.years, "год", "года", "лет")}")
        if (period.months > 0) add("${period.months} ${pluralRu(period.months, "месяц", "месяца", "месяцев")}")
    }
    return if (parts.isEmpty()) "меньше месяца" else parts.joinToString(" ")
}

fun leaveTypeLabel(type: LeaveType) = when (type) {
    LeaveType.VACATION -> "Ежегодный отпуск"
    LeaveType.SICK -> "Больничный"
    LeaveType.UNPAID -> "За свой счёт"
}

fun enrollmentStatusLabel(status: EnrollmentStatus) = when (status) {
    EnrollmentStatus.ENROLLED -> "В процессе"
    EnrollmentStatus.COMPLETED -> "Пройден"
    EnrollmentStatus.DROPPED -> "Отменён"
}

fun greeting(hour: Int) = when (hour) {
    in 5..11 -> "Доброе утро"
    in 12..17 -> "Добрый день"
    in 18..22 -> "Добрый вечер"
    else -> "Доброй ночи"
}
