package app.odo.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odo.data.TripType
import app.odo.ui.parts.Field
import app.odo.ui.parts.QuietButton
import app.odo.ui.parts.Sheet
import app.odo.ui.parts.ToyButton
import app.odo.ui.parts.TypeChooser
import app.odo.ui.parts.icon
import app.odo.ui.parts.km
import app.odo.ui.parts.label
import app.odo.ui.theme.Odo

@Composable
fun StartSheet(odometer: Int, suggested: TripType?, onStart: (TripType, Int, TripType) -> Unit, onDismiss: () -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable(odometer) { mutableStateOf(odometer.toString()) }
    var missingType by rememberSaveable { mutableStateOf(TripType.PRIVATE) }
    val value = text.toIntOrNull()
    val valid = value != null && value >= odometer

    Sheet("What kind of drive?", onDismiss) {
        val order = if (suggested == TripType.PRIVATE) TripType.entries.reversed() else TripType.entries
        order.forEach { type ->
            ToyButton(
                type.label,
                { if (value != null) onStart(type, value, missingType) },
                Modifier.fillMaxWidth(),
                type.icon,
                Odo.colors.of(type),
                Odo.colors.lipOf(type),
                enabled = valid,
                tall = true,
            )
        }
        if (editing) {
            Field(
                text, { text = it }, "Mileage now", number = true, suffix = "km",
                error = if (valid) null else "Your latest drive ended at ${km(odometer)}. Is that wrong? Change or delete that drive.",
            )
            if (valid && value!! > odometer) {
                Text("${km(value - odometer)} not recorded. What were they?", style = Odo.type.bodyMedium, color = Odo.colors.text)
                TypeChooser(missingType, { missingType = it })
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Starts at ${km(odometer)}", Modifier.weight(1f), style = Odo.type.bodyLarge, color = Odo.colors.muted)
                QuietButton("Not right?", { editing = true })
            }
        }
    }
}
