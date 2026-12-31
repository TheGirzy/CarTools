package app.odo.ui.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.odo.data.Trip
import app.odo.data.TripType
import app.odo.logic.Period
import app.odo.logic.PeriodKind
import app.odo.logic.barsFor
import app.odo.logic.toDay
import app.odo.logic.totalsOf
import app.odo.logic.tripsBetween
import app.odo.ui.parts.ChoiceRow
import app.odo.ui.parts.EmptyNote
import app.odo.ui.parts.PagePadding
import app.odo.ui.parts.PageTitle
import app.odo.ui.parts.Pill
import app.odo.ui.parts.SectionTitle
import app.odo.ui.parts.SplitBar
import app.odo.ui.parts.ToyCard
import app.odo.ui.parts.TripBars
import app.odo.ui.parts.TripCard
import app.odo.ui.parts.day
import app.odo.ui.parts.km
import app.odo.ui.parts.label
import app.odo.ui.theme.Odo
import java.time.LocalDate

@Composable
fun TripsScreen(trips: List<Trip>, odometer: Int, onOpen: (Trip) -> Unit, onAdd: () -> Unit, onExport: () -> Unit) {
    var kind by rememberSaveable { mutableStateOf(PeriodKind.MONTH) }
    var anchor by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var filter by rememberSaveable { mutableStateOf<TripType?>(null) }
    val period = Period.of(kind, LocalDate.ofEpochDay(anchor))
    val inside = remember(trips, period) { tripsBetween(trips, period.from, period.to) }
    val totals = remember(inside) { totalsOf(inside) }
    val bars = remember(inside, period) { barsFor(period, inside) }
    val days = remember(inside, filter) {
        inside.filter { filter == null || it.type == filter }.groupBy { it.startTime.toDay() }.toSortedMap(reverseOrder())
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PagePadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            PageTitle("Trips") {
                IconButton(onAdd) { Icon(Icons.Rounded.Add, "Add a drive by hand", tint = Odo.colors.text) }
                IconButton(onExport) { Icon(Icons.Rounded.IosShare, "Export and import", tint = Odo.colors.text) }
            }
            ChoiceRow(
                PeriodKind.entries, kind, { it.name.lowercase().replaceFirstChar(Char::uppercase) },
                { kind = it; anchor = LocalDate.now().toEpochDay() },
            )
        }
        item {
            ToyCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ anchor = period.shift(-1).from.toEpochDay() }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Earlier", tint = Odo.colors.text)
                    }
                    Text(period.label(), Modifier.weight(1f), style = Odo.type.titleMedium, color = Odo.colors.text, textAlign = TextAlign.Center)
                    IconButton({ anchor = period.shift(1).from.toEpochDay() }, enabled = period.to < LocalDate.now()) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Later",
                            tint = if (period.to < LocalDate.now()) Odo.colors.text else Odo.colors.outline,
                        )
                    }
                }
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(km(totals.km), style = Odo.type.displayMedium, color = Odo.colors.text)
                    Text("Current mileage ${km(odometer)}", style = Odo.type.bodySmall, color = Odo.colors.muted)
                }
                Spacer(Modifier.height(16.dp))
                SplitBar(totals)
                if (bars.isNotEmpty() && totals.km > 0) {
                    Spacer(Modifier.height(18.dp))
                    TripBars(bars)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("All", filter == null, { filter = null })
                TripType.entries.forEach { Pill(it.label, filter == it, { filter = it }) }
            }
        }
        if (days.isEmpty()) {
            item {
                if (trips.isEmpty()) {
                    EmptyNote("No drives yet", "Go to Home and press Start drive. Your first trip shows up here.")
                } else {
                    EmptyNote("Nothing here", "There are no drives like this in this period.")
                }
            }
        }
        days.forEach { (date, list) ->
            item(key = "day-$date") {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(day(date), Modifier.weight(1f))
                    Text(km(list.sumOf { it.km }), style = Odo.type.bodyMedium, color = Odo.colors.muted)
                }
            }
            items(list, key = { it.id }) { TripCard(it, { onOpen(it) }) }
        }
    }
}
