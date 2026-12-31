package app.odo.transfer

import app.odo.data.Trip
import app.odo.data.TripType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object TripCsv {
    private val columns = listOf(
        "Type", "Start date", "Start time", "End date", "End time", "From", "To", "Purpose",
        "Start km", "End km", "Total km", "Business km", "Private km",
        "Start latitude", "Start longitude", "End latitude", "End longitude", "ID",
    )
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
    private const val FORMULA_STARTS = "=+-@\t\r"

    fun write(trips: List<Trip>, zone: ZoneId = ZoneId.systemDefault()): String {
        val rows = trips.sortedWith(compareBy({ it.startOdo }, { it.startTime })).map { trip ->
            val start = Instant.ofEpochMilli(trip.startTime).atZone(zone)
            val end = Instant.ofEpochMilli(trip.endTime).atZone(zone)
            listOf(
                if (trip.type == TripType.BUSINESS) "Business" else "Private",
                start.toLocalDate().toString(), start.format(timeFormat),
                end.toLocalDate().toString(), end.format(timeFormat),
                safe(trip.startAddress.orEmpty()), safe(trip.endAddress.orEmpty()), safe(trip.purpose),
                trip.startOdo.toString(), trip.endOdo.toString(), trip.km.toString(),
                trip.businessKm.toString(), trip.privateKm.toString(),
                trip.startLat?.toString().orEmpty(), trip.startLon?.toString().orEmpty(),
                trip.endLat?.toString().orEmpty(), trip.endLon?.toString().orEmpty(),
                trip.id,
            )
        }
        return "\uFEFF" + (listOf(columns) + rows).joinToString("\r\n", postfix = "\r\n") { row ->
            row.joinToString(";", transform = ::quote)
        }
    }

    fun read(text: String, zone: ZoneId = ZoneId.systemDefault()): ParsedTrips {
        val content = text.removePrefix("\uFEFF")
        val header = content.lineSequence().firstOrNull().orEmpty()
        val delimiter = listOf(';', ',', '\t').maxBy { candidate -> header.count { it == candidate } }
        val rows = split(content, delimiter).filter { row -> row.any { it.isNotBlank() } }
        val names = rows.firstOrNull()?.map { it.trim().lowercase() }.orEmpty()
        val required = listOf("type", "start date", "start time", "start km", "end km")
        require(names.containsAll(required)) { "This file does not have the columns of an Odo trip list." }
        val positions = names.withIndex().associate { it.value to it.index }
        var unreadable = 0
        val trips = rows.drop(1).mapNotNull { row ->
            fun cell(name: String) = positions[name]?.let(row::getOrNull)?.trim().orEmpty()
            runCatching {
                val startDate = LocalDate.parse(cell("start date"))
                val endDate = cell("end date").ifEmpty { null }?.let(LocalDate::parse) ?: startDate
                val startTime = LocalTime.parse(cell("start time"))
                val endTime = cell("end time").ifEmpty { null }?.let(LocalTime::parse) ?: startTime
                val type = when (cell("type").lowercase()) {
                    "business" -> TripType.BUSINESS
                    "private" -> TripType.PRIVATE
                    else -> error("Unknown trip type")
                }
                Trip(
                    id = cell("id"),
                    carId = "",
                    type = type,
                    startTime = startDate.atTime(startTime).atZone(zone).toInstant().toEpochMilli(),
                    endTime = endDate.atTime(endTime).atZone(zone).toInstant().toEpochMilli(),
                    startOdo = cell("start km").toInt(),
                    endOdo = cell("end km").toInt(),
                    startAddress = unsafe(cell("from")).ifEmpty { null },
                    endAddress = unsafe(cell("to")).ifEmpty { null },
                    purpose = unsafe(cell("purpose")),
                    privateDetourKm = if (type == TripType.BUSINESS) cell("private km").toIntOrNull() ?: 0 else 0,
                    startLat = latitude(cell("start latitude")),
                    startLon = longitude(cell("start longitude")),
                    endLat = latitude(cell("end latitude")),
                    endLon = longitude(cell("end longitude")),
                )
            }.getOrElse {
                unreadable++
                null
            }
        }
        return ParsedTrips(trips, unreadable, plate = null)
    }

    private fun latitude(text: String) = text.toDoubleOrNull()?.takeIf { it in -90.0..90.0 }

    private fun longitude(text: String) = text.toDoubleOrNull()?.takeIf { it in -180.0..180.0 }

    private fun safe(text: String) = if (text.isNotEmpty() && text.first() in FORMULA_STARTS) "'$text" else text

    private fun unsafe(text: String) =
        if (text.length > 1 && text.first() == '\'' && text[1] in FORMULA_STARTS) text.drop(1) else text

    private fun quote(text: String) =
        if (text.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) "\"${text.replace("\"", "\"\"")}\"" else text

    private fun split(text: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var index = 0
        while (index < text.length) {
            val char = text[index]
            when {
                quoted && char == '"' && text.getOrNull(index + 1) == '"' -> {
                    cell.append('"')
                    index++
                }
                char == '"' -> quoted = !quoted
                !quoted && char == delimiter -> {
                    row += cell.toString()
                    cell.clear()
                }
                !quoted && char == '\n' -> {
                    row += cell.toString()
                    cell.clear()
                    rows += row
                    row = mutableListOf()
                }
                !quoted && char == '\r' -> Unit
                else -> cell.append(char)
            }
            index++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row += cell.toString()
            rows += row
        }
        return rows
    }
}
