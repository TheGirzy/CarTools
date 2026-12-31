package app.odo.device

import android.content.Context
import android.location.Address
import android.location.Geocoder
import app.odo.data.PlaceDao
import app.odo.logic.LatLon
import app.odo.logic.metersBetween
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull

data class FoundPlace(val label: String, val at: LatLon)

class AddressFinder(private val context: Context, private val places: PlaceDao) {
    suspend fun describe(at: LatLon): String? {
        val place = places.all()
            .minByOrNull { metersBetween(LatLon(it.lat, it.lon), at) }
            ?.takeIf { metersBetween(LatLon(it.lat, it.lon), at) <= PLACE_RADIUS_METERS }
        val address = lookUp { getFromLocation(at.lat, at.lon, 1) }.firstOrNull()?.let(::line)
        return when {
            place != null -> listOfNotNull(place.name, address ?: place.address).joinToString(" · ")
            else -> address
        }
    }

    suspend fun search(text: String): List<FoundPlace> =
        lookUp { getFromLocationName(text, 5) }.map { FoundPlace(line(it), LatLon(it.latitude, it.longitude)) }

    @Suppress("DEPRECATION")
    private suspend fun lookUp(query: Geocoder.() -> List<Address>?): List<Address> {
        if (!Geocoder.isPresent()) return emptyList()
        return withTimeoutOrNull(8_000) {
            runInterruptible(Dispatchers.IO) { runCatching { Geocoder(context).query() }.getOrNull() }
        }.orEmpty()
    }

    private fun line(address: Address): String {
        val street = listOfNotNull(address.thoroughfare, address.subThoroughfare).joinToString(" ")
        val town = address.locality ?: address.subAdminArea
        return listOf(street, town.orEmpty()).filter { it.isNotBlank() }.joinToString(", ")
            .ifEmpty { address.getAddressLine(0) ?: "Unknown address" }
    }

    private companion object {
        const val PLACE_RADIUS_METERS = 150.0
    }
}
