package app.odo

import app.odo.logic.GpsFilter
import app.odo.logic.GpsFix
import app.odo.logic.LatLon
import app.odo.logic.Polyline
import app.odo.logic.bearingDegrees
import app.odo.logic.metersBetween
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GeoTest {
    private val amsterdam = LatLon(52.3791, 4.9003)
    private val utrecht = LatLon(52.0894, 5.1101)

    @Test
    fun distanceMatchesAKnownPair() = assertEquals(35_300.0, metersBetween(amsterdam, utrecht), 400.0)

    @Test
    fun bearingPointsEast() = assertEquals(90.0, bearingDegrees(LatLon(0.0, 0.0), LatLon(0.0, 1.0)), 0.01)

    @Test
    fun polylineSurvivesARoundTrip() {
        val route = listOf(amsterdam, LatLon(-33.86785, 151.20732), utrecht)
        val back = Polyline.decode(Polyline.encode(route))
        assertEquals(route.size, back.size)
        route.zip(back).forEach { (a, b) ->
            assertEquals(a.lat, b.lat, 1e-5)
            assertEquals(a.lon, b.lon, 1e-5)
        }
        assertEquals("_p~iF~ps|U", Polyline.encode(listOf(LatLon(38.5, -120.2))))
    }

    @Test
    fun brokenPolylineDoesNotCrash() {
        Polyline.decode("_p~iF~ps|")
        Polyline.decode("\u0001\u0002")
    }

    @Test
    fun standingStillAddsNoDistance() {
        val anchor = GpsFix(amsterdam, 5f, 0)
        assertNull(GpsFilter.stepMeters(anchor, GpsFix(LatLon(52.37915, 4.9003), 5f, 5_000)))
    }

    @Test
    fun jumpsAndPoorFixesAreIgnored() {
        val anchor = GpsFix(amsterdam, 5f, 0)
        assertNull(GpsFilter.stepMeters(anchor, GpsFix(utrecht, 5f, 10_000)))
        assertNull(GpsFilter.stepMeters(anchor, GpsFix(LatLon(52.3891, 4.9003), 90f, 60_000)))
        assertEquals(1112.0, GpsFilter.stepMeters(anchor, GpsFix(LatLon(52.3891, 4.9003), 5f, 60_000))!!, 2.0)
    }
}
