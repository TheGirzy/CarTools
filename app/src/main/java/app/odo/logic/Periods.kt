package app.odo.logic

import app.odo.data.Trip
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class PeriodKind { DAY, WEEK, MONTH, YEAR }

data class Period(val kind: PeriodKind, val from: LocalDate, val to: LocalDate) {
    fun shift(steps: Long): Period = of(
        kind,
        when (kind) {
            PeriodKind.DAY -> from.plusDays(steps)
            PeriodKind.WEEK -> from.plusWeeks(steps)
            PeriodKind.MONTH -> from.plusMonths(steps)
            PeriodKind.YEAR -> from.plusYears(steps)
        },
    )

    fun label(today: LocalDate = LocalDate.now()): String {
        val current = today in from..to
        val short = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
        return when (kind) {
            PeriodKind.DAY -> when (from) {
                today -> "Today"
                today.minusDays(1) -> "Yesterday"
                else -> from.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH))
            }
            PeriodKind.WEEK -> if (current) "This week" else "${from.format(short)} – ${to.format(short)} ${to.year}"
            PeriodKind.MONTH -> from.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
            PeriodKind.YEAR -> from.year.toString()
        }
    }

    companion object {
        fun of(kind: PeriodKind, day: LocalDate): Period = when (kind) {
            PeriodKind.DAY -> Period(kind, day, day)
            PeriodKind.WEEK -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .let { Period(kind, it, it.plusDays(6)) }
            PeriodKind.MONTH -> Period(kind, day.withDayOfMonth(1), day.with(TemporalAdjusters.lastDayOfMonth()))
            PeriodKind.YEAR -> Period(kind, day.withDayOfYear(1), day.with(TemporalAdjusters.lastDayOfYear()))
        }
    }
}

data class Bar(val label: String, val title: String, val businessKm: Int, val privateKm: Int) {
    val km: Int get() = businessKm + privateKm
}

fun barsFor(period: Period, trips: List<Trip>, zone: ZoneId = ZoneId.systemDefault()): List<Bar> {
    val byDay = trips.groupBy { it.startTime.toDay(zone) }
    fun bar(label: String, title: String, inside: List<Trip>) =
        Bar(label, title, inside.sumOf { it.businessKm }, inside.sumOf { it.privateKm })

    return when (period.kind) {
        PeriodKind.DAY -> emptyList()
        PeriodKind.WEEK, PeriodKind.MONTH -> generateSequence(period.from) { it.plusDays(1) }
            .takeWhile { it <= period.to }
            .map { day ->
                val label = if (period.kind == PeriodKind.WEEK) {
                    day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                } else {
                    day.dayOfMonth.toString()
                }
                bar(label, day.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)), byDay[day].orEmpty())
            }.toList()
        PeriodKind.YEAR -> (1..12).map { month ->
            val name = java.time.Month.of(month)
            bar(
                name.getDisplayName(TextStyle.NARROW, Locale.ENGLISH),
                name.getDisplayName(TextStyle.FULL, Locale.ENGLISH),
                byDay.filterKeys { it.year == period.from.year && it.monthValue == month }.values.flatten(),
            )
        }
    }
}
