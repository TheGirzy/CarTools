package app.odo.device

import android.content.Context
import app.odo.data.DriveRepository
import app.odo.data.DriveResult
import app.odo.data.OdoDatabase
import app.odo.data.Trip
import app.odo.data.TripType
import app.odo.logic.LatLon
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class DriveController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val db: OdoDatabase,
    private val drives: DriveRepository,
    private val locations: LocationReader,
    private val addresses: AddressFinder,
) {
    private val _locating = MutableStateFlow(false)
    val locating: StateFlow<Boolean> = _locating
    private var placeJob: Job? = null

    suspend fun start(carId: String, type: TripType, startOdo: Int, missingKmType: TripType) {
        drives.start(carId, type, startOdo, missingKmType)
        ParkingAlarm.clear(context, db, carId)
        DriveService.start(context)
        locate({ locations.current() }) { drives.setStartPlace(it, addresses.describe(it)) }
    }

    suspend fun stop() {
        drives.stop()
        Notifications.clearBluetooth(context)
        drives.lastRecentPoint(LAST_POINT_AGE_MILLIS)?.let { drives.setEndPlace(it, null) }
        locate({ locations.current() ?: drives.lastRecentPoint(ANY_AGE_MILLIS) }) { at ->
            drives.setEndPlace(at, null)
            addresses.describe(at)?.let { drives.setEndPlace(at, it) }
        }
    }

    suspend fun resume() {
        placeJob?.cancel()
        drives.resume()
        DriveService.start(context)
    }

    suspend fun discard() {
        placeJob?.cancel()
        drives.discard()
    }

    suspend fun finish(result: DriveResult): Trip {
        placeJob?.cancel()
        val trip = drives.finish(result)
        scope.launch { runCatching { fillMissingAddresses() } }
        return trip
    }

    suspend fun continueAfterRestart() {
        val drive = drives.current() ?: return
        if (drive.stoppedAt == null) DriveService.start(context)
        val start = drive.startLat?.let { lat -> drive.startLon?.let { LatLon(lat, it) } }
        if (start != null && drive.startAddress == null) {
            addresses.describe(start)?.let { drives.setStartPlace(start, it) }
        }
    }

    suspend fun fillMissingAddresses() {
        db.trips().withoutAddress().forEach { trip ->
            if (trip.startAddress == null && trip.startLat != null && trip.startLon != null) {
                addresses.describe(LatLon(trip.startLat, trip.startLon))?.let { db.trips().fillStartAddress(trip.id, it) }
            }
            if (trip.endAddress == null && trip.endLat != null && trip.endLon != null) {
                addresses.describe(LatLon(trip.endLat, trip.endLon))?.let { db.trips().fillEndAddress(trip.id, it) }
            }
        }
        db.parking().withoutAddress().forEach { spot ->
            addresses.describe(LatLon(spot.lat, spot.lon))?.let { db.parking().fillAddress(spot.id, it) }
        }
    }

    private fun locate(find: suspend () -> LatLon?, found: suspend (LatLon) -> Unit) {
        placeJob?.cancel()
        placeJob = scope.launch {
            _locating.value = true
            try {
                find()?.let { found(it) }
            } finally {
                _locating.value = false
            }
        }
    }

    private companion object {
        const val LAST_POINT_AGE_MILLIS = 120_000L
        const val ANY_AGE_MILLIS = 30L * 24 * 60 * 60 * 1000
    }
}
