package app.odo.ui.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odo.data.Trip
import app.odo.data.TripSource
import app.odo.data.TripType
import app.odo.ui.parts.DateButton
import app.odo.ui.parts.Field
import app.odo.ui.parts.Sheet
import app.odo.ui.parts.TimeButton
import app.odo.ui.parts.ToyButton
import app.odo.ui.parts.TypeChooser
import app.odo.ui.parts.km
import app.odo.ui.theme.Odo
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Composable
fun AddTripSheet(carId: String, odometer: Int, onSave: (Trip) -> Unit, onDismiss: () -> Unit) {
    var type by remember { mutableStateOf(TripType.BUSINESS) }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var leave by remember { mutableStateOf(LocalTime.now().minusHours(1).withSecond(0).withNano(0)) }
    var arrive by remember { mutableStateOf(LocalTime.now().withSecond(0).withNano(0)) }
    var start by remember { mutableStateOf(odometer.toString()) }
    var end by remember { mutableStateOf("") }
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    var purpose by remember { mutableStateOf("") }
    val startOdo = start.toIntOrNull()
    val endOdo = end.toIntOrNull()
    val startValid = startOdo != null && startOdo >= odometer
    val endValid = endOdo != null && startOdo != null && endOdo >= startOdo
    val overnight = arrive < leave

    fun millis(day: LocalDate, time: LocalTime) = day.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    Sheet("Add a drive", onDismiss) {
        TypeChooser(type, { type = it })
        DateButton(date, { date = it }, Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimeButton(leave, { leave = it }, Modifier.weight(1f))
            TimeButton(arrive, { arrive = it }, Modifier.weight(1f))
        }
        if (overnight) Text("Arrives the next day.", style = Odo.type.bodySmall, color = Odo.colors.muted)
        Field(
            start, { start = it }, "Start mileage", number = true, suffix = "km",
            error = if (startValid) null else "Your latest drive ended at ${km(odometer)}.",
        )
        Field(
            end, { end = it }, "End mileage", number = true, suffix = "km",
            error = if (end.isEmpty() || endValid) null else "Lower than the start mileage.",
        )
        Field(from, { from = it }, "From")
        Field(to, { to = it }, "To")
        Field(purpose, { purpose = it }, if (type == TripType.BUSINESS) "Reason" else "Note (optional)")
        ToyButton(
            "Add drive",
            {
                if (startOdo != null && endOdo != null) {
                    onSave(
                        Trip(
                            carId = carId, type = type,
                            startTime = millis(date, leave),
                            endTime = millis(if (overnight) date.plusDays(1) else date, arrive),
                            startOdo = startOdo, endOdo = endOdo,
                            startAddress = from.trim().ifEmpty { null }, endAddress = to.trim().ifEmpty { null },
                            purpose = purpose.trim(), source = TripSource.MANUAL,
                        ),
                    )
                }
            },
            Modifier.fillMaxWidth(), enabled = startValid && endValid,
        )
    }
}
