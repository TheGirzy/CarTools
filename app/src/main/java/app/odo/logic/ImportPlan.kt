package app.odo.logic

import app.odo.data.Trip
import app.odo.data.TripSource
import app.odo.data.newId

data class ImportPlan(val fresh: List<Trip>, val duplicates: Int, val conflicts: Int, val invalid: Int)

fun planImport(carId: String, existing: List<Trip>, takenIds: Set<String>, incoming: List<Trip>): ImportPlan {
    val accepted = mutableListOf<Trip>()
    val knownIds = existing.mapTo(mutableSetOf()) { it.id }
    val usedIds = takenIds.toMutableSet()
    var duplicates = 0
    var conflicts = 0
    var invalid = 0
    incoming.sortedWith(compareBy({ it.startOdo }, { it.startTime })).forEach { trip ->
        val known = existing + accepted
        when {
            trip.startOdo < 0 || trip.endOdo < trip.startOdo || trip.endTime < trip.startTime -> invalid++
            trip.id in knownIds || known.any { it.isSameDrive(trip) } -> duplicates++
            known.any { it.overlaps(trip) } -> conflicts++
            else -> {
                val id = if (trip.id.isBlank() || trip.id in usedIds) newId() else trip.id
                usedIds += id
                accepted += trip.copy(id = id, carId = carId, source = TripSource.IMPORTED)
            }
        }
    }
    return ImportPlan(accepted, duplicates, conflicts, invalid)
}

private fun Trip.isSameDrive(other: Trip) =
    startOdo == other.startOdo && endOdo == other.endOdo && startTime / 60_000 == other.startTime / 60_000

private fun Trip.overlaps(other: Trip) = maxOf(startOdo, other.startOdo) < minOf(endOdo, other.endOdo)
