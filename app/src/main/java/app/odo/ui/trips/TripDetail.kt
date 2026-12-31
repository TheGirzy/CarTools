package app.odo.ui.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TripOrigin
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.odo.data.Trip
import app.odo.data.TripSource
import app.odo.data.TripType
import app.odo.logic.LatLon
import app.odo.logic.Polyline
import app.odo.logic.toDay
import app.odo.ui.parts.ConfirmDialog
import app.odo.ui.parts.Field
import app.odo.ui.parts.Focus
import app.odo.ui.parts.InfoLine
import app.odo.ui.parts.Mark
import app.odo.ui.parts.MarkKind
import app.odo.ui.parts.OdoMap
import app.odo.ui.parts.PagePadding
import app.odo.ui.parts.PageTitle
import app.odo.ui.parts.QuietButton
import app.odo.ui.parts.Sheet
import app.odo.ui.parts.ToyButton
import app.odo.ui.parts.ToyCard
import app.odo.ui.parts.TypeBadge
import app.odo.ui.parts.TypeChooser
import app.odo.ui.parts.duration
import app.odo.ui.parts.fullDay
import app.odo.ui.parts.km
import app.odo.ui.parts.number
import app.odo.ui.parts.time
import app.odo.ui.theme.Odo

@Composable
fun TripDetail(trip: Trip, isLatest: Boolean, mileageAfterDelete: Int, onBack: () -> Unit, onSave: (Trip) -> Unit, onDelete: () -> Unit) {
    var editing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val route = remember(trip.route) { trip.route?.let(Polyline::decode).orEmpty() }
    val start = trip.startLat?.let { lat -> trip.startLon?.let { LatLon(lat, it) } }
    val end = trip.endLat?.let { lat -> trip.endLon?.let { LatLon(lat, it) } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(PagePadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PageTitle(fullDay(trip.startTime.toDay()), onBack)
        if (start != null || end != null) {
            ToyCard(padding = 0.dp) {
                OdoMap(
                    Modifier.fillMaxWidth().height(240.dp),
                    marks = listOfNotNull(start?.let { Mark(it, MarkKind.START) }, end?.let { Mark(it, MarkKind.END) }),
                    route = route,
                    focus = remember(trip.id, route) { Focus(route + listOfNotNull(start, end), 14.0) },
                    interactive = false,
                )
            }
        }
        ToyCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(km(trip.km), Modifier.weight(1f), style = Odo.type.displaySmall, color = Odo.colors.text)
                TypeBadge(trip.type)
            }
            if (trip.type == TripType.BUSINESS && trip.privateKm > 0) {
                Text("${km(trip.businessKm)} business and ${km(trip.privateKm)} private", style = Odo.type.bodyMedium, color = Odo.colors.muted)
            }
            InfoLine(Icons.Rounded.Speed, "Mileage", "${number(trip.startOdo)} to ${number(trip.endOdo)}")
            if (trip.source != TripSource.GAP) {
                InfoLine(Icons.Rounded.Schedule, duration(trip.endTime - trip.startTime), "${time(trip.startTime)} to ${time(trip.endTime)}")
                InfoLine(Icons.Rounded.TripOrigin, "From", trip.startAddress ?: "Not recorded")
                InfoLine(Icons.Rounded.Flag, "To", trip.endAddress ?: "Not recorded")
            }
            if (trip.purpose.isNotBlank()) InfoLine(Icons.Rounded.Notes, if (trip.type == TripType.BUSINESS) "Reason" else "Note", trip.purpose)
        }
        QuietButton("Edit", { editing = true }, Modifier.fillMaxWidth(), Icons.Rounded.Edit)
        if (isLatest) {
            QuietButton("Delete this drive", { deleting = true }, Modifier.fillMaxWidth(), Icons.Rounded.Delete, Odo.colors.danger)
        } else {
            Text(
                "Only your latest drive can be deleted, so your mileage always adds up.",
                Modifier.fillMaxWidth(), style = Odo.type.bodySmall, color = Odo.colors.muted, textAlign = TextAlign.Center,
            )
        }
    }
    if (editing) EditTripSheet(trip, isLatest, { editing = false; onSave(it) }, { editing = false })
    if (deleting) {
        ConfirmDialog(
            "Delete this drive?", "Your mileage goes back to ${km(mileageAfterDelete)}.", "Delete",
            { deleting = false; onDelete() }, { deleting = false }, danger = true,
        )
    }
}

@Composable
private fun EditTripSheet(trip: Trip, isLatest: Boolean, onSave: (Trip) -> Unit, onDismiss: () -> Unit) {
    var type by remember { mutableStateOf(trip.type) }
    var purpose by remember { mutableStateOf(trip.purpose) }
    var from by remember { mutableStateOf(trip.startAddress.orEmpty()) }
    var to by remember { mutableStateOf(trip.endAddress.orEmpty()) }
    var end by remember { mutableStateOf(trip.endOdo.toString()) }
    var detour by remember { mutableStateOf(trip.privateDetourKm.takeIf { it > 0 }?.toString().orEmpty()) }
    val endOdo = end.toIntOrNull()
    val endValid = endOdo != null && endOdo >= trip.startOdo
    val detourKm = detour.toIntOrNull() ?: 0
    val detourValid = type == TripType.PRIVATE || !endValid || detourKm <= endOdo!! - trip.startOdo

    Sheet("Edit drive", onDismiss) {
        TypeChooser(type, { type = it })
        Field(purpose, { purpose = it }, if (type == TripType.BUSINESS) "Reason" else "Note")
        Field(from, { from = it }, "From")
        Field(to, { to = it }, "To")
        if (isLatest) {
            Field(
                end, { end = it }, "End mileage", number = true, suffix = "km",
                error = if (endValid) null else "Must be ${km(trip.startOdo)} or more.",
            )
        }
        if (type == TripType.BUSINESS) {
            Field(
                detour, { detour = it }, "Private kilometers in this drive", number = true, suffix = "km",
                error = if (detourValid) null else "More than the whole drive.",
            )
        }
        ToyButton(
            "Save",
            {
                onSave(
                    trip.copy(
                        type = type, purpose = purpose.trim(),
                        startAddress = from.trim().ifEmpty { null }, endAddress = to.trim().ifEmpty { null },
                        endOdo = endOdo ?: trip.endOdo,
                        privateDetourKm = if (type == TripType.BUSINESS) detourKm else 0,
                    ),
                )
            },
            Modifier.fillMaxWidth(), enabled = endValid && detourValid,
        )
    }
}
