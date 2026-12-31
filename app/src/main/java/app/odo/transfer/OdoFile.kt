package app.odo.transfer

import app.odo.data.Car
import app.odo.data.CareItem
import app.odo.data.FuelEntry
import app.odo.data.ParkingSpot
import app.odo.data.Place
import app.odo.data.Trip
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class ParsedTrips(val trips: List<Trip>, val unreadable: Int, val plate: String?)

@Serializable
enum class OdoFileKind { TRIPS, BACKUP }

@Serializable
data class OdoFile(
    val format: String = FORMAT,
    val version: Int = VERSION,
    val kind: OdoFileKind,
    val cars: List<Car>,
    val trips: List<Trip>,
    val parking: List<ParkingSpot> = emptyList(),
    val fuel: List<FuelEntry> = emptyList(),
    val care: List<CareItem> = emptyList(),
    val places: List<Place> = emptyList(),
) {
    companion object {
        const val FORMAT = "odo"
        const val VERSION = 1
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun write(file: OdoFile): String = json.encodeToString(serializer(), file)

        fun read(text: String): OdoFile {
            val file = runCatching { json.decodeFromString(serializer(), text) }
                .getOrElse { throw IllegalArgumentException("This is not an Odo file.") }
            require(file.format == FORMAT) { "This is not an Odo file." }
            require(file.version <= VERSION) { "This file comes from a newer version of Odo. Update the app first." }
            return file
        }
    }
}

fun readTrips(text: String): ParsedTrips {
    if (!text.removePrefix("\uFEFF").trimStart().startsWith("{")) return TripCsv.read(text)
    val file = OdoFile.read(text)
    require(file.kind == OdoFileKind.TRIPS) { "This is a full backup. Use Settings, Restore backup." }
    return ParsedTrips(file.trips, 0, file.cars.firstOrNull()?.plate)
}
