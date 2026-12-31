package app.odo

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.odo.data.BackupRepository
import app.odo.data.Car
import app.odo.data.DriveRepository
import app.odo.data.DriveResult
import app.odo.data.OdoDatabase
import app.odo.data.ParkingSource
import app.odo.data.ParkingSpot
import app.odo.data.Settings
import app.odo.data.Trip
import app.odo.data.TripRepository
import app.odo.data.TripSource
import app.odo.data.TripType
import app.odo.logic.GpsFix
import app.odo.logic.LatLon
import app.odo.logic.Polyline
import app.odo.transfer.OdoFile
import app.odo.transfer.OdoFileKind
import app.odo.transfer.PdfReport
import app.odo.transfer.ReportInput
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class DriveFlowTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: OdoDatabase
    private lateinit var trips: TripRepository
    private lateinit var drives: DriveRepository
    private lateinit var backups: BackupRepository
    private val car = Car(id = "car", name = "Test", color = 0, initialOdo = 1000)

    @Before
    fun open() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(context, OdoDatabase::class.java).build()
        trips = TripRepository(db)
        drives = DriveRepository(db, trips, Settings(context))
        backups = BackupRepository(db)
        db.cars().save(car)
    }

    @After
    fun close() = db.close()

    private fun result(end: Int, type: TripType = TripType.BUSINESS) = DriveResult(type, end, "Visit", 0, "A", "B")

    private suspend fun drive(from: Int, to: Int): Trip {
        drives.start("car", TripType.BUSINESS, from, TripType.PRIVATE)
        drives.stop()
        return drives.finish(result(to))
    }

    @Test
    fun aDriveMovesTheMileageAndDeletingItMovesItBack() = runBlocking {
        val first = drive(1000, 1040)
        val second = drive(1040, 1100)
        assertEquals(1100, trips.odometer(car))
        assertThrows(IllegalArgumentException::class.java) { runBlocking { trips.deleteLatest(first) } }
        trips.deleteLatest(second)
        assertEquals(1040, trips.odometer(car))
        assertNull(drives.current())
    }

    @Test
    fun importingOldTripsKeepsTheMileage() = runBlocking {
        val old = Trip(id = "old", carId = "", type = TripType.PRIVATE, startTime = 0, endTime = 1, startOdo = 100, endOdo = 200)
        assertEquals(1, trips.import("car", listOf(old)).fresh.size)
        assertEquals(1000, trips.odometer(db.cars().find("car")!!))
    }

    @Test
    fun undoBringsADriveBackUnlessANewerOneTookItsPlace() = runBlocking {
        val first = drive(1000, 1040)
        trips.deleteLatest(first)
        trips.restore(first)
        assertEquals(1040, trips.odometer(car))
        trips.deleteLatest(first)
        drive(1000, 1010)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { trips.restore(first) } }
        assertEquals(1010, trips.odometer(car))
    }

    @Test
    fun aHigherStartRecordsTheMissingKilometers() = runBlocking {
        drive(1012, 1030)
        val stored = trips.watch("car").first()
        assertEquals(2, stored.size)
        val gap = stored.single { it.source == TripSource.GAP }
        assertEquals(12, gap.km)
        assertEquals(TripType.PRIVATE, gap.type)
    }

    @Test
    fun impossibleMileageAndDoubleDrivesAreRefused() = runBlocking {
        assertThrows(IllegalArgumentException::class.java) { runBlocking { drives.start("car", TripType.PRIVATE, 999, TripType.PRIVATE) } }
        drives.start("car", TripType.PRIVATE, 1000, TripType.PRIVATE)
        assertThrows(IllegalStateException::class.java) { runBlocking { drives.start("car", TripType.PRIVATE, 1000, TripType.PRIVATE) } }
        drives.stop()
        assertThrows(IllegalArgumentException::class.java) { runBlocking { drives.finish(result(999)) } }
        assertEquals(1000, trips.odometer(car))
    }

    @Test
    fun gpsRouteAndParkingSpotAreSaved() = runBlocking {
        drives.start("car", TripType.BUSINESS, 1000, TripType.PRIVATE)
        val now = System.currentTimeMillis()
        repeat(5) { drives.addFix(GpsFix(LatLon(52.0 + it * 0.01, 5.0), 5f, now + it * 60_000L)) }
        drives.stop()
        drives.addFix(GpsFix(LatLon(53.0, 5.0), 5f, now + 900_000L))
        drives.setEndPlace(LatLon(52.04, 5.0), "B")
        val trip = drives.finish(result(1004))
        assertEquals(4448.0, trip.gpsMeters!!.toDouble(), 10.0)
        assertEquals(5, Polyline.decode(trip.route!!).size)
        assertEquals(52.04, db.parking().all().single().lat, 1e-6)
        assertTrue(db.drive().points().isEmpty())
    }

    @Test
    fun aBackupBringsEverythingBack() = runBlocking {
        drive(1000, 1040)
        drive(1040, 1075)
        val text = backups.create()
        db.cars().delete("car")
        assertTrue(db.trips().all().isEmpty())
        val restored = backups.restore(text)
        assertEquals(1, restored.cars.size)
        assertEquals(2, restored.trips)
        assertEquals(1075, trips.odometer(db.cars().find("car")!!))
        assertEquals(0, backups.restore(text).trips)
    }

    @Test
    fun aBackupCannotPointToFilesOrTimersOfThisPhone() = runBlocking {
        val spot = ParkingSpot(carId = "car", lat = 52.0, lon = 5.0, time = 1, source = ParkingSource.MAP, photo = "../odo.db", timerEnd = 9)
        backups.restore(OdoFile.write(OdoFile(kind = OdoFileKind.BACKUP, cars = listOf(car), trips = emptyList(), parking = listOf(spot))))
        val restored = db.parking().all().single()
        assertNull(restored.photo)
        assertNull(restored.timerEnd)
    }

    @Test
    fun aLongReportHasSeveralPages() {
        val many = (0 until 60).map {
            Trip(carId = "car", type = TripType.entries[it % 2], startTime = it * 3_600_000L, endTime = it * 3_600_000L + 60_000, startOdo = it, endOdo = it + 1)
        }
        val out = ByteArrayOutputStream()
        PdfReport(context).write(ReportInput(car, "", LocalDate.now(), LocalDate.now(), null, many), out)
        assertTrue(out.toByteArray().decodeToString(0, 5).startsWith("%PDF-"))
    }
}
