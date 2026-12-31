package app.odo.data

import androidx.room.withTransaction
import app.odo.logic.ImportPlan
import app.odo.logic.currentOdo
import app.odo.logic.latestTrip
import app.odo.logic.planImport
import kotlinx.coroutines.flow.Flow

class TripRepository(private val db: OdoDatabase) {
    fun watch(carId: String): Flow<List<Trip>> = db.trips().watch(carId)

    suspend fun odometer(car: Car): Int = currentOdo(car, db.trips().forCar(car.id))

    suspend fun add(trip: Trip) = db.withTransaction {
        requireNoDrive(trip.carId)
        val car = requireNotNull(db.cars().find(trip.carId))
        require(trip.startOdo >= odometer(car)) { "The mileage is already higher than that." }
        require(trip.endOdo >= trip.startOdo) { "The end mileage is lower than the start mileage." }
        require(trip.endTime >= trip.startTime) { "The drive ends before it starts." }
        db.trips().insert(listOf(trip))
    }

    suspend fun update(trip: Trip) = db.withTransaction {
        val trips = db.trips().forCar(trip.carId)
        val stored = requireNotNull(trips.find { it.id == trip.id })
        require(trip.endOdo >= trip.startOdo) { "The end mileage is lower than the start mileage." }
        require(trip.startOdo == stored.startOdo) { "The start mileage is fixed." }
        if (trip.endOdo != stored.endOdo) {
            requireNoDrive(trip.carId)
            require(latestTrip(trips)?.id == trip.id) { "Only the latest drive can get another mileage." }
        }
        db.trips().update(trip)
    }

    suspend fun deleteLatest(trip: Trip) = db.withTransaction {
        requireNoDrive(trip.carId)
        require(latestTrip(db.trips().forCar(trip.carId))?.id == trip.id) { "Only the latest drive can be deleted." }
        db.trips().delete(trip.id)
    }

    suspend fun restore(trip: Trip) = db.withTransaction {
        requireNoDrive(trip.carId)
        require(plan(trip.carId, listOf(trip)).fresh.isNotEmpty()) { "This drive overlaps with a newer drive." }
        db.trips().insert(listOf(trip))
    }

    suspend fun plan(carId: String, incoming: List<Trip>): ImportPlan =
        planImport(carId, db.trips().forCar(carId), db.trips().allIds().toSet(), incoming)

    suspend fun import(carId: String, incoming: List<Trip>): ImportPlan = db.withTransaction {
        requireNoDrive(carId)
        val plan = plan(carId, incoming)
        db.trips().insert(plan.fresh)
        plan
    }

    private suspend fun requireNoDrive(carId: String) =
        require(db.drive().current()?.carId != carId) { "Finish the current drive first." }
}
