package app.odo.device

import app.odo.data.BodyShape
import app.odo.data.FuelKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class RegisteredCar(
    val make: String,
    val model: String,
    val color: String,
    val shape: BodyShape,
    val fuel: FuelKind,
    val inspectionDay: LocalDate?,
)

fun plainPlate(text: String): String = text.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }

object VehicleRegistry {
    private const val BASE = "https://opendata.rdw.nl/resource"

    suspend fun find(plate: String): RegisteredCar? = withContext(Dispatchers.IO) {
        val number = plainPlate(plate)
        if (number.length != 6) return@withContext null
        val car = rows("$BASE/m9d7-ebf2.json?kenteken=$number").firstOrNull() ?: return@withContext null
        val fuels = runCatching { rows("$BASE/8ys7-d773.json?kenteken=$number") }.getOrDefault(emptyList())
        parse(car, fuels)
    }

    fun parse(car: JsonObject, fuels: List<JsonObject>): RegisteredCar {
        val names = fuels.map { it.text("brandstof_omschrijving").lowercase() }
        val body = car.text("inrichting").lowercase()
        val make = tidy(car.text("merk"))
        return RegisteredCar(
            make = make,
            model = tidy(car.text("handelsbenaming")).removePrefix(make).trim(),
            color = car.text("eerste_kleur").lowercase(),
            shape = when {
                "station" in body -> BodyShape.ESTATE
                "sedan" in body -> BodyShape.SEDAN
                "mpv" in body || "terrein" in body -> BodyShape.SUV
                "gesloten" in body || "bestel" in body -> BodyShape.VAN
                else -> BodyShape.HATCHBACK
            },
            fuel = when {
                names.any { "elektr" in it } -> if (names.size > 1) FuelKind.HYBRID else FuelKind.ELECTRIC
                names.any { "diesel" in it } -> FuelKind.DIESEL
                else -> FuelKind.PETROL
            },
            inspectionDay = runCatching {
                LocalDate.parse(car.text("vervaldatum_apk"), DateTimeFormatter.BASIC_ISO_DATE)
            }.getOrNull(),
        )
    }

    private fun tidy(text: String) = text.split(" ").joinToString(" ") { word ->
        if (word.length <= 3 || word.any(Char::isDigit)) word else word.lowercase().replaceFirstChar(Char::uppercase)
    }

    private fun JsonObject.text(name: String) = this[name]?.jsonPrimitive?.content.orEmpty()

    private fun rows(url: String): List<JsonObject> {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        return try {
            Json.parseToJsonElement(connection.inputStream.bufferedReader().readText()).jsonArray.map { it.jsonObject }
        } finally {
            connection.disconnect()
        }
    }
}
