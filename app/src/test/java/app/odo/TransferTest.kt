package app.odo

import app.odo.data.TripSource
import app.odo.data.TripType
import app.odo.logic.planImport
import app.odo.transfer.OdoFile
import app.odo.transfer.OdoFileKind
import app.odo.transfer.TripCsv
import app.odo.transfer.readTrips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferTest {
    private val rich = trip("a", 1000, 1040, start = "2026-12-14T23:50", end = "2026-12-15T00:20", detour = 4).copy(
        startAddress = "Main Street 1; \"Yard\"",
        endAddress = "Line one\nLine two",
        purpose = "=SUM(A1)",
        startLat = 52.1, startLon = 4.9, endLat = -1.5, endLon = -70.25,
    )

    @Test
    fun csvSurvivesARoundTrip() {
        val back = TripCsv.read(TripCsv.write(listOf(rich), zone), zone)
        assertEquals(0, back.unreadable)
        assertEquals(rich.copy(carId = ""), back.trips.single())
    }

    @Test
    fun csvNeutralisesFormulas() = assertTrue(TripCsv.write(listOf(rich), zone).contains(";'=SUM(A1);"))

    @Test
    fun csvAcceptsCommasAndSkipsBrokenRows() {
        val text = "Type,Start date,Start time,Start km,End km\nPrivate,2026-12-01,08:00,10,20\nHoliday,2026-12-01,08:00,20,30\n"
        val parsed = TripCsv.read(text, zone)
        assertEquals(TripType.PRIVATE, parsed.trips.single().type)
        assertEquals(1, parsed.unreadable)
    }

    @Test
    fun foreignFilesAreRefused() {
        assertThrows(IllegalArgumentException::class.java) { readTrips("name;age\nx;1") }
        assertThrows(IllegalArgumentException::class.java) { readTrips("{\"a\":1}") }
        assertThrows(IllegalArgumentException::class.java) { readTrips("") }
    }

    @Test
    fun odoFileSurvivesARoundTrip() {
        val file = OdoFile(kind = OdoFileKind.TRIPS, cars = listOf(car().copy(plate = "T-001-ST")), trips = listOf(rich))
        val back = readTrips(OdoFile.write(file))
        assertEquals(listOf(rich), back.trips)
        assertEquals("T-001-ST", back.plate)
    }

    @Test
    fun backupIsNotATripFile() {
        val text = OdoFile.write(OdoFile(kind = OdoFileKind.BACKUP, cars = listOf(car()), trips = emptyList()))
        assertThrows(IllegalArgumentException::class.java) { readTrips(text) }
    }

    @Test
    fun importSkipsDuplicatesConflictsAndNonsense() {
        val existing = listOf(trip("a", 1000, 1040))
        val plan = planImport(
            "car", existing, setOf("a"),
            listOf(
                trip("a", 1000, 1040),
                trip("copy", 1000, 1040),
                trip("overlap", 1030, 1060),
                trip("negative", 1100, 1090),
                trip("ok", 1040, 1050),
            ),
        )
        assertEquals(listOf("ok"), plan.fresh.map { it.id })
        assertEquals(TripSource.IMPORTED, plan.fresh.single().source)
        assertEquals(2, plan.duplicates)
        assertEquals(1, plan.conflicts)
        assertEquals(1, plan.invalid)
    }

    @Test
    fun importIntoAnotherCarGetsItsOwnIds() {
        val plan = planImport("other", emptyList(), setOf("a"), listOf(trip("a", 1000, 1040)))
        assertTrue(plan.fresh.single().id != "a")
        assertEquals("other", plan.fresh.single().carId)
    }
}
