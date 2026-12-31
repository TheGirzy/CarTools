package app.odo.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.odo.OdoApp
import app.odo.data.ActiveDrive
import app.odo.data.Car
import app.odo.data.CareItem
import app.odo.data.DriveResult
import app.odo.data.FuelEntry
import app.odo.data.ParkingSpot
import app.odo.data.Place
import app.odo.data.Trip
import app.odo.data.TripType
import app.odo.device.ParkingAlarm
import app.odo.logic.LatLon
import app.odo.logic.currentOdo
import app.odo.transfer.FileShare
import app.odo.ui.parts.km
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class Message(val text: String, val action: String? = null, val onAction: (() -> Unit)? = null)

data class Garage(val cars: List<Car>, val selected: Car?)

@OptIn(ExperimentalCoroutinesApi::class)
class OdoViewModel(val app: OdoApp) : ViewModel() {
    private val messageQueue = Channel<Message>(Channel.BUFFERED)
    val messages: Flow<Message> = messageQueue.receiveAsFlow()

    val garage: StateFlow<Garage?> = combine(app.db.cars().watchAll(), app.settings.carId) { cars, id ->
        Garage(cars, cars.find { it.id == id } ?: cars.firstOrNull())
    }.keep(null)

    private val carId = garage.map { it?.selected?.id }.distinctUntilChanged()

    val trips: StateFlow<List<Trip>?> = carId.flatMapLatest { if (it == null) flowOf(null) else app.trips.watch(it) }.keep(null)
    val odometer: StateFlow<Int> = combine(garage, trips) { garage, trips ->
        garage?.selected?.let { car -> currentOdo(car, trips.orEmpty().filter { it.carId == car.id }) } ?: 0
    }.keep(0)
    val drive: StateFlow<ActiveDrive?> = app.drives.active.keep(null)
    val route: StateFlow<List<LatLon>> = app.drives.route.keep(emptyList())
    val parking: StateFlow<List<ParkingSpot>> = forCar { app.db.parking().watch(it) }
    val fuel: StateFlow<List<FuelEntry>> = forCar { app.db.care().watchFuel(it) }
    val care: StateFlow<List<CareItem>> = forCar { app.db.care().watchItems(it) }
    val places: StateFlow<List<Place>> = app.db.places().watch().keep(emptyList())

    init {
        app.scope.launch {
            runCatching { app.controller.continueAfterRestart() }
            runCatching { app.controller.fillMissingAddresses() }
        }
    }

    private fun <T> forCar(source: (String) -> Flow<List<T>>): StateFlow<List<T>> =
        carId.flatMapLatest { if (it == null) flowOf(emptyList()) else source(it) }.keep(emptyList())

    private fun <T> Flow<T>.keep(first: T): StateFlow<T> = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), first)

    fun say(text: String) {
        messageQueue.trySend(Message(text))
    }

    fun act(done: Message? = null, work: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                work()
                done?.let { messageQueue.send(it) }
            } catch (stop: CancellationException) {
                throw stop
            } catch (problem: Exception) {
                messageQueue.send(Message(problem.message?.takeIf { problem is IllegalArgumentException || problem is IllegalStateException } ?: "Something went wrong. Please try again."))
            }
        }
    }

    fun selectCar(id: String) = act {
        val drive = app.drives.current()
        require(drive == null || drive.carId == id) { "Finish the current drive first." }
        app.settings.selectCar(id)
    }

    fun saveCar(car: Car, isNew: Boolean, inspectionDay: Long? = null) = act(Message(if (isNew) "${car.name} is ready to go!" else "Saved.")) {
        app.db.cars().save(car)
        if (inspectionDay != null) app.db.care().saveItem(CareItem(carId = car.id, title = "APK inspection", dueDay = inspectionDay))
        if (isNew) app.settings.selectCar(car.id)
    }

    fun deleteCar(car: Car) = act(Message("${car.name} is deleted.")) {
        require(app.drives.current()?.carId != car.id) { "Finish the current drive first." }
        ParkingAlarm.clear(app, app.db, car.id)
        app.db.parking().all().filter { it.carId == car.id }.forEach(::forgetPhoto)
        app.db.cars().delete(car.id)
        if (app.settings.carId.value == car.id) app.settings.selectCar(null)
    }

    fun startDrive(car: Car, type: TripType, odo: Int, missingKmType: TripType) = act {
        app.settings.selectCar(car.id)
        app.controller.start(car.id, type, odo, missingKmType)
    }

    fun setDriveType(type: TripType) = act { app.drives.setType(type) }

    fun stopDrive() = act { app.controller.stop() }

    fun resumeDrive() = act { app.controller.resume() }

    fun discardDrive() = act(Message("The drive is discarded.")) { app.controller.discard() }

    fun finishDrive(result: DriveResult) = act {
        val trip = app.controller.finish(result)
        messageQueue.send(Message("Saved: ${trip.km} km ${if (trip.type == TripType.BUSINESS) "business" else "private"}."))
    }

    fun addTrip(trip: Trip) = act(Message("Drive added.")) { app.trips.add(trip) }

    fun updateTrip(trip: Trip) = act(Message("Saved.")) { app.trips.update(trip) }

    fun deleteLatest(trip: Trip) = act {
        app.trips.deleteLatest(trip)
        val mileage = app.db.cars().find(trip.carId)?.let { app.trips.odometer(it) } ?: trip.startOdo
        messageQueue.send(Message("Drive deleted. Your mileage is ${km(mileage)}.", "Undo") { act { app.trips.restore(trip) } })
    }

    fun saveSpot(spot: ParkingSpot) = act(Message("Parking spot saved.")) {
        ParkingAlarm.clear(app, app.db, spot.carId)
        app.db.parking().save(spot)
        if (spot.address == null) {
            app.scope.launch {
                app.addresses.describe(LatLon(spot.lat, spot.lon))?.let { app.db.parking().fillAddress(spot.id, it) }
            }
        }
    }

    fun attachPhoto(spotId: String, photo: String) = act {
        val spot = app.db.parking().find(spotId) ?: return@act
        forgetPhoto(spot)
        app.db.parking().save(spot.copy(photo = photo))
    }

    fun restoreBackup(source: Uri) = act {
        val result = app.backups.restore(FileShare.read(app, source, FileShare.MAX_BACKUP_BYTES))
        val current = garage.value?.selected
        if (current == null || app.db.trips().forCar(current.id).isEmpty()) {
            result.cars.firstOrNull()?.let { app.settings.selectCar(it.id) }
        }
        say("Restored: ${result.cars.size} new cars and ${result.trips} drives.")
    }

    fun updateSpot(spot: ParkingSpot) = act {
        app.db.parking().save(spot)
        if (spot.timerEnd == null) ParkingAlarm.cancel(app, spot.id) else ParkingAlarm.set(app, spot)
    }

    fun deleteSpot(spot: ParkingSpot) = act {
        forgetPhoto(spot)
        ParkingAlarm.cancel(app, spot.id)
        app.db.parking().delete(spot.id)
    }

    private fun forgetPhoto(spot: ParkingSpot) {
        spot.photo?.let { java.io.File(app.filesDir, "photos/$it").delete() }
    }

    fun saveFuel(entry: FuelEntry) = act(Message("Saved.")) { app.db.care().saveFuel(entry) }

    fun deleteFuel(entry: FuelEntry) = act(Message("Deleted.")) { app.db.care().deleteFuel(entry.id) }

    fun saveCare(item: CareItem) = act { app.db.care().saveItem(item) }

    fun deleteCare(item: CareItem) = act { app.db.care().deleteItem(item.id) }

    fun savePlace(place: Place) = act(Message("${place.name} is saved.")) { app.db.places().save(place) }

    fun deletePlace(place: Place) = act { app.db.places().delete(place.id) }
}
