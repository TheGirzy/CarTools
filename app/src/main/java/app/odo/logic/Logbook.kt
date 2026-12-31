package app.odo.logic

import app.odo.data.Car
import app.odo.data.Trip
import app.odo.data.TripType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

fun Long.toDay(zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

val newestFirst: Comparator<Trip> = compareByDescending<Trip> { it.endOdo }.thenByDescending { it.endTime }

fun latestTrip(trips: List<Trip>): Trip? = trips.minWithOrNull(newestFirst)

fun currentOdo(car: Car, trips: List<Trip>): Int =
    maxOf(car.initialOdo, trips.maxOfOrNull { it.endOdo } ?: car.initialOdo)

data class Totals(val trips: Int, val km: Int, val businessKm: Int, val privateKm: Int, val businessTrips: Int, val privateTrips: Int)

fun totalsOf(trips: List<Trip>) = Totals(
    trips = trips.size,
    km = trips.sumOf { it.km },
    businessKm = trips.sumOf { it.businessKm },
    privateKm = trips.sumOf { it.privateKm },
    businessTrips = trips.count { it.type == TripType.BUSINESS },
    privateTrips = trips.count { it.type == TripType.PRIVATE },
)

fun tripsBetween(trips: List<Trip>, from: LocalDate, to: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<Trip> =
    trips.filter { it.startTime.toDay(zone) in from..to }

data class OdoGap(val fromOdo: Int, val toOdo: Int) {
    val km: Int get() = toOdo - fromOdo
}

fun findGaps(trips: List<Trip>): List<OdoGap> =
    trips.sortedWith(compareBy({ it.startOdo }, { it.endOdo }))
        .zipWithNext()
        .filter { (a, b) -> b.startOdo > a.endOdo }
        .map { (a, b) -> OdoGap(a.endOdo, b.startOdo) }

sealed interface OdoCheck {
    data object Fine : OdoCheck
    data class TooLow(val minimum: Int) : OdoCheck
    data class Suspicious(val km: Int, val gpsKm: Int?) : OdoCheck
}

private const val UNUSUAL_TRIP_KM = 1000

fun checkEndOdo(startOdo: Int, endOdo: Int, gpsMeters: Double): OdoCheck {
    if (endOdo < startOdo) return OdoCheck.TooLow(startOdo)
    val km = endOdo - startOdo
    val gpsKm = (gpsMeters / 1000).toInt().takeIf { gpsMeters >= 1000 }
    val far = gpsKm != null && kotlin.math.abs(km - gpsKm) > maxOf(5, gpsKm / 4)
    return if (far || km > UNUSUAL_TRIP_KM) OdoCheck.Suspicious(km, gpsKm) else OdoCheck.Fine
}
