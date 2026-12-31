package app.odo.ui.parts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.odo.data.Trip
import app.odo.data.TripSource
import app.odo.data.TripType
import app.odo.logic.Bar
import app.odo.logic.Totals
import app.odo.ui.theme.Odo

@Composable
fun SplitBar(totals: Totals, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(14.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            val shape = RoundedCornerShape(4.dp)
            if (totals.km == 0) {
                Box(Modifier.fillMaxWidth().fillMaxHeight().clip(shape).background(Odo.colors.raised))
            } else {
                if (totals.businessKm > 0) Box(Modifier.weight(totals.businessKm.toFloat()).fillMaxHeight().clip(shape).background(Odo.colors.business))
                if (totals.privateKm > 0) Box(Modifier.weight(totals.privateKm.toFloat()).fillMaxHeight().clip(shape).background(Odo.colors.privateTrip))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            SplitLegend(TripType.BUSINESS, totals.businessKm, totals.businessTrips, Modifier.weight(1f))
            SplitLegend(TripType.PRIVATE, totals.privateKm, totals.privateTrips, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SplitLegend(type: TripType, km: Int, drives: Int, modifier: Modifier) {
    Row(modifier) {
        Box(Modifier.padding(top = 5.dp).size(12.dp).clip(RoundedCornerShape(4.dp)).background(Odo.colors.of(type)))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(type.label, style = Odo.type.bodySmall, color = Odo.colors.muted)
            Text(km(km), style = Odo.type.titleMedium, color = Odo.colors.text)
            Text(if (drives == 1) "1 drive" else "$drives drives", style = Odo.type.bodySmall, color = Odo.colors.muted)
        }
    }
}

@Composable
fun TripBars(bars: List<Bar>, modifier: Modifier = Modifier) {
    var picked by remember(bars) { mutableStateOf<Int?>(null) }
    val top = bars.maxOfOrNull { it.km }?.takeIf { it > 0 } ?: return
    val chosen = picked?.let(bars::getOrNull)
    Column(modifier.fillMaxWidth()) {
        Text(
            chosen?.let { "${it.title}: ${number(it.businessKm)} business, ${number(it.privateKm)} private km" } ?: "Highest: ${km(top)}. Tap a bar for details.",
            style = Odo.type.bodySmall,
            color = Odo.colors.muted,
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(120.dp), verticalAlignment = Alignment.Bottom) {
            bars.forEachIndexed { index, bar ->
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (picked == index) Odo.colors.raised else Odo.colors.card)
                        .clickable(remember { MutableInteractionSource() }, null) { picked = if (picked == index) null else index }
                        .clearAndSetSemantics { contentDescription = "${bar.title}: ${bar.businessKm} kilometers business, ${bar.privateKm} private" }
                        .padding(horizontal = if (bars.size > 12) 1.dp else 5.dp),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val full = 112f
                    val round = if (bars.size > 12) 2.dp else 4.dp
                    if (bar.privateKm > 0) {
                        Box(
                            Modifier.fillMaxWidth().height((full * bar.privateKm / top).coerceAtLeast(3f).dp)
                                .clip(RoundedCornerShape(topStart = round, topEnd = round)).background(Odo.colors.privateTrip),
                        )
                    }
                    if (bar.privateKm > 0 && bar.businessKm > 0) Spacer(Modifier.height(2.dp))
                    if (bar.businessKm > 0) {
                        val cap = if (bar.privateKm > 0) 0.dp else round
                        Box(
                            Modifier.fillMaxWidth().height((full * bar.businessKm / top).coerceAtLeast(3f).dp)
                                .clip(RoundedCornerShape(topStart = cap, topEnd = cap)).background(Odo.colors.business),
                        )
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(Odo.colors.outline))
        Spacer(Modifier.height(4.dp))
        if (bars.size > 12) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(0, bars.size / 4, bars.size / 2, bars.size * 3 / 4, bars.lastIndex).forEach {
                    Text(bars[it].label, style = Odo.type.labelSmall, color = Odo.colors.muted)
                }
            }
        } else {
            Row(Modifier.fillMaxWidth()) {
                bars.forEach {
                    Text(it.label, Modifier.weight(1f), style = Odo.type.labelSmall, color = Odo.colors.muted, textAlign = TextAlign.Center, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun TripCard(trip: Trip, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ToyCard(modifier, onClick = onClick, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TypeBadge(trip.type)
            Spacer(Modifier.width(10.dp))
            Text(
                if (trip.source == TripSource.GAP) time(trip.startTime) else "${time(trip.startTime)} – ${time(trip.endTime)}",
                Modifier.weight(1f),
                style = Odo.type.bodySmall,
                color = Odo.colors.muted,
            )
            Text(km(trip.km), style = Odo.type.titleLarge, color = Odo.colors.text)
        }
        Spacer(Modifier.height(10.dp))
        if (trip.source == TripSource.GAP) {
            Text("Kilometers not recorded", style = Odo.type.bodyMedium, color = Odo.colors.text)
        } else {
            FromTo(trip.startAddress, trip.endAddress)
            if (trip.purpose.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(trip.purpose, style = Odo.type.bodySmall, color = Odo.colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun FromTo(from: String?, to: String?, modifier: Modifier = Modifier) {
    Column(modifier) {
        listOf(from to Odo.colors.good, to to Odo.colors.brand).forEach { (place, color) ->
            Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(color))
                Spacer(Modifier.width(10.dp))
                Text(
                    place ?: "Location not recorded",
                    style = Odo.type.bodyMedium,
                    color = if (place == null) Odo.colors.muted else Odo.colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
