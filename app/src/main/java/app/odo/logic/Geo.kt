package app.odo.logic

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class LatLon(val lat: Double, val lon: Double)

data class GpsFix(val at: LatLon, val accuracy: Float, val time: Long)

private const val EARTH_RADIUS_METERS = 6_371_000.0

fun metersBetween(a: LatLon, b: LatLon): Double {
    val dLat = Math.toRadians(b.lat - a.lat)
    val dLon = Math.toRadians(b.lon - a.lon)
    val h = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
    return 2 * EARTH_RADIUS_METERS * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

fun bearingDegrees(from: LatLon, to: LatLon): Double {
    val lat1 = Math.toRadians(from.lat)
    val lat2 = Math.toRadians(to.lat)
    val dLon = Math.toRadians(to.lon - from.lon)
    val y = sin(dLon) * cos(lat2)
    val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
    return (Math.toDegrees(atan2(y, x)) + 360) % 360
}

object GpsFilter {
    private const val MAX_ACCURACY_METERS = 40f
    private const val MIN_STEP_METERS = 15.0
    private const val MAX_SPEED_METERS_PER_SECOND = 70.0

    fun stepMeters(last: GpsFix?, next: GpsFix): Double? {
        if (next.accuracy > MAX_ACCURACY_METERS) return null
        if (last == null) return 0.0
        val seconds = (next.time - last.time) / 1000.0
        if (seconds <= 0) return null
        val meters = metersBetween(last.at, next.at)
        if (meters < max(MIN_STEP_METERS, next.accuracy.toDouble())) return null
        if (meters / seconds > MAX_SPEED_METERS_PER_SECOND) return null
        return meters
    }
}

object Polyline {
    fun encode(points: List<LatLon>): String {
        val out = StringBuilder()
        var lastLat = 0
        var lastLon = 0
        points.forEach { point ->
            val lat = (point.lat * 1e5).roundToInt()
            val lon = (point.lon * 1e5).roundToInt()
            append(out, lat - lastLat)
            append(out, lon - lastLon)
            lastLat = lat
            lastLon = lon
        }
        return out.toString()
    }

    private fun append(out: StringBuilder, delta: Int) {
        var value = if (delta < 0) (delta shl 1).inv() else delta shl 1
        while (value >= 0x20) {
            out.append(((0x20 or (value and 0x1f)) + 63).toChar())
            value = value shr 5
        }
        out.append((value + 63).toChar())
    }

    fun decode(text: String): List<LatLon> {
        val points = mutableListOf<LatLon>()
        var index = 0
        var lat = 0
        var lon = 0
        fun next(): Int? {
            var result = 0
            var shift = 0
            while (index < text.length && shift < 32) {
                val chunk = text[index++].code - 63
                if (chunk < 0) return null
                result = result or ((chunk and 0x1f) shl shift)
                shift += 5
                if (chunk < 0x20) return if (result and 1 != 0) (result shr 1).inv() else result shr 1
            }
            return null
        }
        while (index < text.length) {
            lat += next() ?: break
            lon += next() ?: break
            points += LatLon(lat / 1e5, lon / 1e5)
        }
        return points
    }
}
