package app.odo.ui.tools

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.odo.data.CareItem
import app.odo.logic.CareState
import app.odo.logic.careState
import app.odo.logic.toDay
import app.odo.ui.parts.DateButton
import app.odo.ui.parts.EmptyNote
import app.odo.ui.parts.Field
import app.odo.ui.parts.PagePadding
import app.odo.ui.parts.PageTitle
import app.odo.ui.parts.Pill
import app.odo.ui.parts.QuietButton
import app.odo.ui.parts.Sheet
import app.odo.ui.parts.ToyButton
import app.odo.ui.parts.ToyCard
import app.odo.ui.parts.fullDay
import app.odo.ui.parts.km
import app.odo.ui.theme.Odo
import java.time.LocalDate

@Composable
fun CareScreen(carId: String, odometer: Int, items: List<CareItem>, onSave: (CareItem) -> Unit, onDelete: (CareItem) -> Unit, onBack: () -> Unit) {
    var editing by remember { mutableStateOf<CareItem?>(null) }
    val today = LocalDate.now()
    val sorted = items.sortedWith(compareBy({ careState(it, odometer, today) }, { it.dueDay ?: Long.MAX_VALUE }))
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PagePadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { PageTitle("Car care", onBack) }
        if (items.isEmpty()) item { EmptyNote("Nothing planned", "Add your inspection, service or tyre change. Odo reminds you in time.") }
        item { ToyButton("Add a reminder", { editing = CareItem(carId = carId, title = "") }, Modifier.fillMaxWidth(), Icons.Rounded.Add) }
        items(sorted, key = { it.id }) { item ->
            val state = careState(item, odometer, today)
            ToyCard(onClick = { editing = item }, padding = 10.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        item.doneAt != null, { onSave(item.copy(doneAt = if (it) System.currentTimeMillis() else null)) },
                        Modifier.semantics { contentDescription = "${item.title} is done" },
                    )
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = Odo.type.titleMedium, color = if (state == CareState.DONE) Odo.colors.muted else Odo.colors.text)
                        val due = listOfNotNull(item.dueDay?.let { fullDay(LocalDate.ofEpochDay(it)) }, item.dueOdo?.let { "at ${km(it)}" }).joinToString(" or ")
                        Text(
                            when (state) {
                                CareState.DONE -> "Done on ${fullDay(item.doneAt!!.toDay())}"
                                CareState.LATE -> "Overdue: $due"
                                CareState.SOON -> "Soon: $due"
                                CareState.PLANNED -> due.ifEmpty { "No date" }
                            },
                            style = Odo.type.bodySmall, color = if (state == CareState.LATE) Odo.colors.danger else Odo.colors.muted,
                        )
                    }
                }
            }
        }
    }
    editing?.let { item ->
        CareSheet(item, items.any { it.id == item.id }, { editing = null; onSave(it) }, { editing = null; onDelete(item) }, { editing = null })
    }
}

@Composable
private fun CareSheet(item: CareItem, known: Boolean, onSave: (CareItem) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf(item.title) }
    var date by remember { mutableStateOf(item.dueDay?.let(LocalDate::ofEpochDay)) }
    var odo by remember { mutableStateOf(item.dueOdo?.toString().orEmpty()) }
    Sheet(if (known) "Reminder" else "New reminder", onDismiss) {
        if (!known) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("APK inspection", "Service", "Winter tyres", "Summer tyres", "Return lease car").forEach { Pill(it, title == it, { title = it }) }
            }
        }
        Field(title, { title = it }, "What")
        DateButton(date, { date = it }, Modifier.fillMaxWidth(), "On a date")
        Field(odo, { odo = it }, "Or at this mileage", number = true, suffix = "km")
        ToyButton(
            "Save", { onSave(item.copy(title = title.trim(), dueDay = date?.toEpochDay(), dueOdo = odo.toIntOrNull())) },
            Modifier.fillMaxWidth(), enabled = title.isNotBlank() && (date != null || odo.isNotBlank()),
        )
        if (known) QuietButton("Delete", onDelete, Modifier.fillMaxWidth(), tint = Odo.colors.danger)
    }
}
