package app.odo

import app.odo.data.FuelEntry
import app.odo.data.TripType
import app.odo.logic.fuelSummary
import app.odo.logic.leaseStatus
import app.odo.logic.privateKmInYear
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class LeaseTest {
    private val leased = car().copy(
        leaseStart = LocalDate.of(2026, 1, 1).toEpochDay(),
        leaseEnd = LocalDate.of(2030, 1, 1).toEpochDay(),
        leaseKmPerYear = 20_000, leaseStartOdo = 1000, excessCentsPerKm = 10,
    )

    @Test
    fun forecastFollowsThePace() {
        val status = leaseStatus(leased, 26_000, LocalDate.of(2027, 1, 1))!!
        assertEquals(80_000, status.allowedTotal)
        assertEquals(25_000, status.driven)
        assertEquals(19_986, status.allowedToday)
        assertEquals(100_068, status.forecast)
        assertEquals(200_680, status.excessCostCents)
    }

    @Test
    fun noForecastInTheFirstDays() =
        assertNull(leaseStatus(leased, 1500, LocalDate.of(2026, 1, 5))!!.forecast)

    @Test
    fun incompleteContractGivesNothing() =
        assertNull(leaseStatus(leased.copy(leaseEnd = null), 1500, LocalDate.of(2026, 2, 5)))

    @Test
    fun privateLimitCountsOnlyTheCalendarYear() {
        val trips = listOf(
            trip("a", 0, 100, TripType.PRIVATE, start = "2025-12-31T23:30"),
            trip("b", 100, 130, TripType.PRIVATE, start = "2026-01-01T00:10"),
            trip("c", 130, 180, detour = 5, start = "2026-06-01T10:00"),
        )
        assertEquals(35, privateKmInYear(trips, 2026, zone))
    }

    @Test
    fun consumptionIsMeasuredBetweenFullTanks() {
        fun fill(odo: Int, amount: Double, cents: Int, full: Boolean) =
            FuelEntry(carId = "car", time = 0, odo = odo, amount = amount, costCents = cents, full = full)
        val summary = fuelSummary(listOf(fill(1000, 40.0, 8000, true), fill(1300, 10.0, 2000, false), fill(1500, 20.0, 4000, true)))
        assertEquals(6.0, summary.per100Km!!, 0.001)
        assertEquals(12.0, summary.centsPerKm!!, 0.001)
        assertEquals(14_000, summary.totalCents)
        assertNull(fuelSummary(listOf(fill(1000, 40.0, 8000, true))).per100Km)
    }
}
