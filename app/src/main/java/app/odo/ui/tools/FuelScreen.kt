package app.odo.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odo.data.Car
import app.odo.data.FuelEntry
import app.odo.data.FuelKind
import app.odo.logic.fuelSummary
import app.odo.logic.toDay
import app.odo.ui.parts.DateButton
import app.odo.ui.parts.EmptyNote
import app.odo.ui.parts.Field
import app.odo.ui.parts.PagePadding
import app.odo.ui.parts.PageTitle
import app.odo.ui.parts.QuietButton
import app.odo.ui.parts.Sheet
import app.odo.ui.parts.ToyButton
import app.odo.ui.parts.ToyCard
import app.odo.ui.parts.day
import app.odo.ui.parts.decimal
import app.odo.ui.parts.euros
import app.odo.ui.parts.km
import app.odo.ui.parts.parseDecimal
import app.odo.ui.theme.Odo
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun FuelScreen(car: Car, odometer: Int, entries: List<FuelEntry>, onSave: (FuelEntry) -> Unit, onDelete: (FuelEntry) -> Unit, onBack: () -> Unit) {
    val electric = car.fuel == FuelKind.ELECTRIC
    val unit = if (electric) "kWh" else "L"
    var editing by remember { mutableStateOf<FuelEntry?>(null) }
    val fresh = { FuelEntry(carId = car.id, time = System.currentTimeMillis(), odo = odometer, amount = 0.0, costCents = 0, full = true) }
    val summary = remember(entries) { fuelSummary(entries) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PagePadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { PageTitle(if (electric) "Charging" else "Fuel", onBack) }
        if (entries.isEmpty()) {
            item { EmptyNote(if (electric) "No charging yet" else "No fuel yet", "Add each stop to see what your car uses and costs.") }
        } else {
            item {
                ToyCard {
                    Fact("Average use", summary.per100Km?.let { "${decimal(it)} $unit per 100 km" } ?: "After two full ${if (electric) "charges" else "tanks"}")
                    Fact("Cost per 100 km", summary.centsPerKm?.let { euros((it * 100).roundToInt()) } ?: "–")
                    Fact("Total spent", euros(summary.totalCents))
                }
            }
        }
        item { ToyButton(if (electric) "Add a charge" else "Add fuel", { editing = fresh() }, Modifier.fillMaxWidth(), Icons.Rounded.Add) }
        items(entries, key = { it.id }) { entry ->
            ToyCard(onClick = { editing = entry }, padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${decimal(entry.amount, 2)} $unit", style = Odo.type.titleMedium, color = Odo.colors.text)
                        Text("${day(entry.time.toDay())} · ${km(entry.odo)}", style = Odo.type.bodySmall, color = Odo.colors.muted)
                    }
                    Text(euros(entry.costCents), style = Odo.type.titleMedium, color = Odo.colors.text)
                }
            }
        }
    }
    editing?.let { entry ->
        FuelSheet(entry, entries.any { it.id == entry.id }, electric, { editing = null; onSave(it) }, { editing = null; onDelete(entry) }, { editing = null })
    }
}

@Composable
private fun FuelSheet(entry: FuelEntry, known: Boolean, electric: Boolean, onSave: (FuelEntry) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var date by remember { mutableStateOf(entry.time.toDay()) }
    var amount by remember { mutableStateOf(if (known) entry.amount.toString() else "") }
    var cost by remember { mutableStateOf(if (known) "%d.%02d".format(entry.costCents / 100, entry.costCents % 100) else "") }
    var odo by remember { mutableStateOf(entry.odo.toString()) }
    var full by remember { mutableStateOf(entry.full) }
    val amountValue = parseDecimal(amount)?.takeIf { it > 0 }
    val costValue = parseDecimal(cost)
    val odoValue = odo.toIntOrNull()

    Sheet(if (electric) "Charge" else "Fuel", onDismiss) {
        DateButton(date, { date = it }, Modifier.fillMaxWidth())
        Field(amount, { amount = it }, "Amount", decimal = true, suffix = if (electric) "kWh" else "L")
        Field(cost, { cost = it }, "Total price", decimal = true, suffix = "€")
        Field(odo, { odo = it }, "Mileage", number = true, suffix = "km")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (electric) "Charged to full" else "Full tank", Modifier.weight(1f), style = Odo.type.bodyLarge, color = Odo.colors.text)
            Switch(full, { full = it })
        }
        ToyButton(
            "Save",
            {
                if (amountValue != null && costValue != null && odoValue != null) {
                    val time = if (date == entry.time.toDay()) entry.time else date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    onSave(entry.copy(time = time, amount = amountValue, costCents = (costValue * 100).roundToInt(), odo = odoValue, full = full))
                }
            },
            Modifier.fillMaxWidth(), enabled = amountValue != null && costValue != null && odoValue != null,
        )
        if (known) QuietButton("Delete", onDelete, Modifier.fillMaxWidth(), tint = Odo.colors.danger)
    }
}
