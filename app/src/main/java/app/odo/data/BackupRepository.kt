package app.odo.data

import androidx.room.withTransaction
import app.odo.logic.planImport
import app.odo.transfer.OdoFile
import app.odo.transfer.OdoFileKind

data class RestoreResult(val cars: List<Car>, val trips: Int, val skippedTrips: Int)

class BackupRepository(private val db: OdoDatabase) {
    suspend fun create(): String = db.withTransaction {
        OdoFile.write(
            OdoFile(
                kind = OdoFileKind.BACKUP,
                cars = db.cars().all(),
                trips = db.trips().all(),
                parking = db.parking().all().map { it.copy(photo = null, timerEnd = null) },
                fuel = db.care().allFuel(),
                care = db.care().allItems(),
                places = db.places().all(),
            ),
        )
    }

    suspend fun restore(text: String): RestoreResult {
        val file = OdoFile.read(text)
        require(file.kind == OdoFileKind.BACKUP) { "This file has only trips. Import it on the Trips page." }
        return db.withTransaction {
            require(db.drive().current() == null) { "Finish the current drive first." }
            val known = db.cars().all().mapTo(mutableSetOf()) { it.id }
            val newCars = file.cars.filter { it.id !in known }
            newCars.forEach { db.cars().save(it) }
            known += newCars.map { it.id }
            var added = 0
            var skipped = 0
            file.trips.filter { it.carId in known }.groupBy { it.carId }.forEach { (carId, incoming) ->
                val plan = planImport(carId, db.trips().forCar(carId), db.trips().allIds().toSet(), incoming)
                val sources = incoming.associate { it.id to it.source }
                db.trips().insert(plan.fresh.map { it.copy(source = sources[it.id] ?: it.source) })
                added += plan.fresh.size
                skipped += plan.duplicates + plan.conflicts + plan.invalid
            }
            db.parking().addMissing(file.parking.filter { it.carId in known }.map { it.copy(photo = null, timerEnd = null) })
            db.care().addMissingFuel(file.fuel.filter { it.carId in known })
            db.care().addMissingItems(file.care.filter { it.carId in known })
            db.places().addMissing(file.places)
            RestoreResult(newCars, added, skipped)
        }
    }
}
