package app.odo.ui.parts

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private val fullDayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

fun number(value: Int): String = NumberFormat.getIntegerInstance().format(value)

fun km(value: Int): String = "${number(value)} km"

fun euros(cents: Int): String = "€ " + NumberFormat.getNumberInstance().apply {
    minimumFractionDigits = 2
    maximumFractionDigits = 2
}.format(cents / 100.0)

fun decimal(value: Double, digits: Int = 1): String = NumberFormat.getNumberInstance().apply {
    minimumFractionDigits = digits
    maximumFractionDigits = digits
}.format(value)

fun time(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(timeFormat)

fun day(date: LocalDate, today: LocalDate = LocalDate.now()): String = when {
    date == today -> "Today"
    date == today.minusDays(1) -> "Yesterday"
    date.year == today.year -> date.format(dayFormat)
    else -> date.format(fullDayFormat)
}

fun fullDay(date: LocalDate): String = date.format(fullDayFormat)

fun duration(millis: Long): String {
    val minutes = (millis / 60_000).coerceAtLeast(0)
    return when {
        minutes < 60 -> "$minutes min"
        minutes < 24 * 60 -> "${minutes / 60} h ${minutes % 60} min"
        else -> "${minutes / (24 * 60)} d ${minutes / 60 % 24} h"
    }
}

fun meters(value: Double): String =
    if (value < 1000) "${(value / 10).roundToInt() * 10} m" else "${decimal(value / 1000)} km"

fun parseDecimal(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }

fun prettyPlate(text: String): String {
    val plain = text.uppercase().filter { it.isLetterOrDigit() && it.code < 128 }
    if (plain.length != 6) return text.trim().uppercase()
    val groups = mutableListOf(StringBuilder().append(plain.first()))
    plain.zipWithNext().forEach { (a, b) ->
        if (a.isDigit() == b.isDigit()) groups.last().append(b) else groups += StringBuilder().append(b)
    }
    val parts = groups.map { it.toString() }
    return when {
        parts.size == 2 && parts.any { it.length == 4 } -> parts.flatMap { if (it.length == 4) it.chunked(2) else listOf(it) }
        else -> parts
    }.joinToString("-")
}
