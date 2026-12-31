package app.odo

import app.odo.data.TripType
import app.odo.logic.OdoCheck
import app.odo.logic.OdoGap
import app.odo.logic.Period
import app.odo.logic.PeriodKind
import app.odo.logic.barsFor
import app.odo.logic.checkEndOdo
import app.odo.logic.currentOdo
import app.odo.logic.findGaps
import app.odo.logic.latestTrip
import app.odo.logic.totalsOf
import app.odo.logic.tripsBetween
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LogbookTest {
    @Test
    fun removingTheLatestTripRevertsTheOdometer() {
        val trips = listOf(trip("a", 1000, 1040), trip("b", 1040, 1100))
        assertEquals(1100, currentOdo(car(), trips))
        val left = trips - latestTrip(trips)!!
        assertEquals(1040, currentOdo(car(), left))
        assertEquals(1000, currentOdo(car(), left - latestTrip(left)!!))
    }

    @Test
    fun zeroKilometerTripAfterAnotherIsTheLatest() {
        val trips = listOf(
            trip("a", 1000, 1040, end = "2026-12-14T09:00"),
            trip("b", 1040, 1040, end = "2026-12-14T10:00"),
        )
        assertEquals("b", latestTrip(trips)?.id)
    }

    @Test
    fun detourCountsAsPrivate() {
        val totals = totalsOf(listOf(trip("a", 0, 100, detour = 15), trip("b", 100, 130, TripType.PRIVATE)))
        assertEquals(130, totals.km)
        assertEquals(85, totals.businessKm)
        assertEquals(45, totals.privateKm)
    }

    @Test
    fun detourNeverExceedsTheTrip() {
        assertEquals(0, trip("a", 0, 10, detour = 50).businessKm)
    }

    @Test
    fun rangeIncludesBothEndDays() {
        val trips = listOf(
            trip("before", 0, 1, start = "2026-11-30T23:59"),
            trip("first", 1, 2, start = "2026-12-01T00:00"),
            trip("last", 2, 3, start = "2026-12-31T23:59"),
            trip("after", 3, 4, start = "2027-01-01T00:00"),
        )
        val inside = tripsBetween(trips, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), zone)
        assertEquals(listOf("first", "last"), inside.map { it.id })
    }

    @Test
    fun weekStartsOnMondayAcrossTheYearBorder() {
        val week = Period.of(PeriodKind.WEEK, LocalDate.of(2027, 1, 1))
        assertEquals(LocalDate.of(2026, 12, 28), week.from)
        assertEquals(LocalDate.of(2027, 1, 3), week.to)
        assertEquals(LocalDate.of(2027, 1, 4), week.shift(1).from)
    }

    @Test
    fun monthsShiftFromTheLongestToTheShortest() {
        val january = Period.of(PeriodKind.MONTH, LocalDate.of(2027, 1, 31))
        assertEquals(LocalDate.of(2027, 2, 28), january.shift(1).to)
    }

    @Test
    fun barsHoldTheSameKilometersAsTheTotals() {
        val trips = listOf(
            trip("a", 0, 40, start = "2026-02-03T08:00"),
            trip("b", 40, 55, TripType.PRIVATE, start = "2026-11-08T08:00"),
        )
        val bars = barsFor(Period.of(PeriodKind.YEAR, LocalDate.of(2026, 5, 1)), trips, zone)
        assertEquals(12, bars.size)
        assertEquals(40, bars[1].businessKm)
        assertEquals(15, bars[10].privateKm)
        assertEquals(31, barsFor(Period.of(PeriodKind.MONTH, LocalDate.of(2026, 12, 1)), trips, zone).size)
    }

    @Test
    fun gapsAreFound() {
        val trips = listOf(trip("b", 120, 150), trip("a", 100, 110), trip("c", 150, 160))
        assertEquals(listOf(OdoGap(110, 120)), findGaps(trips))
    }

    @Test
    fun endOdometerIsChecked() {
        assertEquals(OdoCheck.TooLow(1000), checkEndOdo(1000, 999, 0.0))
        assertEquals(OdoCheck.Fine, checkEndOdo(1000, 1024, 23_000.0))
        assertEquals(OdoCheck.Suspicious(230, 23), checkEndOdo(1000, 1230, 23_000.0))
        assertTrue(checkEndOdo(1000, 9000, 0.0) is OdoCheck.Suspicious)
    }
}
