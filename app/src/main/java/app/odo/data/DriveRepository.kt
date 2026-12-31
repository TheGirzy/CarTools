package app.odo.data

import androidx.room.withTransaction
import app.odo.logic.GpsFilter
import app.odo.logic.GpsFix
import app.odo.logic.LatLon
import app.odo.logic.Polyline
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

data class DriveResult(
    val type: TripType,
    val endOdo: Int,
    val purpose: String,
    val privateDetourKm: Int,
    val startAddress: String,
    val endAddress: String,
)

class DriveRepository(
    private val db: OdoDatabase,
    private val trips: TripRepository,
    private val settings: Settings,
) {
    val active: Flow<ActiveDrive?> = db.drive().watch()
    val route: Flow<List<LatLon>> = db.drive().watchPoints().map { points -> points.map { LatLon(it.lat, it.lon) } }

    suspend fun current(): ActiveDrive? = db.drive().current()

    suspend fun start(carId: String, type: TripType, startOdo: Int, missingKmType: TripType) = db.withTransaction {
        check(db.drive().current() == null) { "A drive is already running." }
        val car = requireNotNull(db.cars().find(carId))
        val known = trips.odometer(car)
        require(startOdo >= known) { "The mileage is already at $known km." }
        val now = System.currentTimeMillis()
        if (startOdo > known) {
            db.trips().insert(
                listOf(
                    Trip(
                        carId = carId, type = missingKmType, startTime = now, endTime = now,
                        startOdo = known, endOdo = startOdo, purpose = "Kilometers not recorded", source = TripSource.GAP,
                    ),
                ),
            )
        }
        db.drive().clearPoints()
        db.drive().save(ActiveDrive(carId = carId, type = type, startTime = now, startOdo = startOdo))
    }

    suspend fun setType(type: TripType) = change { it.copy(type = type) }

    suspend fun setStartPlace(at: LatLon, address: String?) = change { drive ->
        if (drive.startLat != null && drive.startAddress != null) {
            drive
        } else {
            drive.copy(
                startLat = drive.startLat ?: at.lat,
                startLon = drive.startLon ?: at.lon,
                startAddress = drive.startAddress ?: address,
            )
        }
    }

    suspend fun setEndPlace(at: LatLon, address: String?) = change { drive ->
        if (drive.stoppedAt == null) drive else drive.copy(endLat = at.lat, endLon = at.lon, endAddress = address)
    }

    suspend fun addFix(fix: GpsFix) = db.withTransaction {
        val drive = db.drive().current() ?: return@withTransaction
        if (drive.stoppedAt != null) return@withTransaction
        val last = db.drive().points().lastOrNull()?.let { GpsFix(LatLon(it.lat, it.lon), 0f, it.time) }
        val step = GpsFilter.stepMeters(last, fix) ?: return@withTransaction
        db.drive().addPoint(RoutePoint(lat = fix.at.lat, lon = fix.at.lon, time = fix.time))
        val startsHere = drive.startLat == null && fix.time - drive.startTime < LATE_START_MILLIS
        db.drive().save(
            drive.copy(
                gpsMeters = drive.gpsMeters + step,
                startLat = if (startsHere) fix.at.lat else drive.startLat,
                startLon = if (startsHere) fix.at.lon else drive.startLon,
            ),
        )
    }

    suspend fun lastRecentPoint(withinMillis: Long): LatLon? =
        db.drive().points().lastOrNull()
            ?.takeIf { System.currentTimeMillis() - it.time <= withinMillis }
            ?.let { LatLon(it.lat, it.lon) }

    suspend fun stop() = change { it.copy(stoppedAt = it.stoppedAt ?: System.currentTimeMillis()) }

    suspend fun resume() = change { it.copy(stoppedAt = null, endLat = null, endLon = null, endAddress = null) }

    suspend fun discard() = db.withTransaction {
        db.drive().clear()
        db.drive().clearPoints()
    }

    suspend fun finish(result: DriveResult): Trip = db.withTransaction {
        val drive = checkNotNull(db.drive().current()) { "There is no drive to save." }
        require(result.endOdo >= drive.startOdo) { "The mileage is lower than at the start." }
        val points = db.drive().points().map { LatLon(it.lat, it.lon) }
        val km = result.endOdo - drive.startOdo
        val trip = Trip(
            carId = drive.carId,
            type = result.type,
            startTime = drive.startTime,
            endTime = drive.stoppedAt ?: System.currentTimeMillis(),
            startOdo = drive.startOdo,
            endOdo = result.endOdo,
            startAddress = result.startAddress.trim().ifEmpty { null },
            startLat = drive.startLat,
            startLon = drive.startLon,
            endAddress = result.endAddress.trim().ifEmpty { null },
            endLat = drive.endLat,
            endLon = drive.endLon,
            purpose = result.purpose.trim(),
            privateDetourKm = if (result.type == TripType.BUSINESS) result.privateDetourKm.coerceIn(0, km) else 0,
            gpsMeters = drive.gpsMeters.roundToInt().takeIf { points.size > 1 },
            route = if (settings.keepRoutes.value && points.size > 1) Polyline.encode(points) else null,
        )
        db.trips().insert(listOf(trip))
        if (trip.endLat != null && trip.endLon != null) {
            db.parking().save(
                ParkingSpot(
                    carId = trip.carId, lat = trip.endLat, lon = trip.endLon,
                    address = trip.endAddress, time = trip.endTime, source = ParkingSource.DRIVE,
                ),
            )
        }
        db.drive().clear()
        db.drive().clearPoints()
        trip
    }

    private suspend fun change(edit: (ActiveDrive) -> ActiveDrive) = db.withTransaction {
        val drive = db.drive().current() ?: return@withTransaction
        val next = edit(drive)
        if (next != drive) db.drive().save(next)
    }

    private companion object {
        const val LATE_START_MILLIS = 5 * 60_000L
    }
}
