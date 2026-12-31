package app.odo.logic

import app.odo.data.Car
import app.odo.data.FuelEntry
import app.odo.data.Trip
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

data class LeaseStatus(
    val allowedTotal: Int,
    val allowedToday: Int,
    val driven: Int,
    val forecast: Int?,
    val daysLeft: Int,
    val excessCostCents: Int?,
) {
    val kmLeft: Int get() = allowedTotal - driven
    val aheadBy: Int get() = driven - allowedToday
    val kmPerMonthLeft: Int get() = if (daysLeft <= 0) 0 else (kmLeft / (daysLeft / 30.44)).roundToInt().coerceAtLeast(0)
}

private const val DAYS_BEFORE_FORECAST = 14

fun leaseStatus(car: Car, odo: Int, today: LocalDate): LeaseStatus? {
    val start = car.leaseStart?.let(LocalDate::ofEpochDay) ?: return null
    val end = car.leaseEnd?.let(LocalDate::ofEpochDay) ?: return null
    val perYear = car.leaseKmPerYear ?: return null
    val startOdo = car.leaseStartOdo ?: return null
    val totalDays = ChronoUnit.DAYS.between(start, end)
    if (totalDays <= 0) return null
    val elapsed = ChronoUnit.DAYS.between(start, today).coerceIn(0, totalDays)
    val allowedTotal = (perYear * totalDays / 365.25).roundToInt()
    val driven = (odo - startOdo).coerceAtLeast(0)
    val forecast = if (elapsed >= DAYS_BEFORE_FORECAST) (driven.toDouble() / elapsed * totalDays).roundToInt() else null
    val excess = forecast?.let { (it - allowedTotal).coerceAtLeast(0) }
    return LeaseStatus(
        allowedTotal = allowedTotal,
        allowedToday = (allowedTotal.toDouble() * elapsed / totalDays).roundToInt(),
        driven = driven,
        forecast = forecast,
        daysLeft = ChronoUnit.DAYS.between(today, end).coerceAtLeast(0).toInt(),
        excessCostCents = car.excessCentsPerKm?.let { price -> excess?.times(price) },
    )
}

fun privateKmInYear(trips: List<Trip>, year: Int, zone: ZoneId = ZoneId.systemDefault()): Int =
    trips.filter { it.startTime.toDay(zone).year == year }.sumOf { it.privateKm }

data class FuelSummary(val per100Km: Double?, val centsPerKm: Double?, val totalCents: Int)

fun fuelSummary(entries: List<FuelEntry>): FuelSummary {
    val sorted = entries.sortedBy { it.odo }
    val first = sorted.indexOfFirst { it.full }
    val last = sorted.indexOfLast { it.full }
    val span = if (first in 0 until last) sorted.subList(first + 1, last + 1) else emptyList()
    val km = if (span.isEmpty()) 0 else sorted[last].odo - sorted[first].odo
    return FuelSummary(
        per100Km = if (km > 0) span.sumOf { it.amount } / km * 100 else null,
        centsPerKm = if (km > 0) span.sumOf { it.costCents }.toDouble() / km else null,
        totalCents = entries.sumOf { it.costCents },
    )
}
