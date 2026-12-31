package app.odo

import app.odo.data.Car
import app.odo.data.Trip
import app.odo.data.TripType
import java.time.LocalDateTime
import java.time.ZoneId

val zone: ZoneId = ZoneId.of("Europe/Amsterdam")

fun millis(text: String): Long = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

fun trip(
    id: String,
    from: Int,
    to: Int,
    type: TripType = TripType.BUSINESS,
    start: String = "2026-12-14T08:00",
    end: String = start,
    detour: Int = 0,
) = Trip(
    id = id, carId = "car", type = type, startTime = millis(start), endTime = millis(end),
    startOdo = from, endOdo = to, privateDetourKm = detour,
)

fun car(odo: Int = 1000) = Car(id = "car", name = "Test", color = 0, initialOdo = odo)
