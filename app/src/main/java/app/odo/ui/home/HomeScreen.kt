package app.odo.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.odo.data.Car
import app.odo.data.CareItem
import app.odo.data.Trip
import app.odo.logic.CareState
import app.odo.logic.Period
import app.odo.logic.PeriodKind
import app.odo.logic.careState
import app.odo.logic.latestTrip
import app.odo.logic.toDay
import app.odo.logic.totalsOf
import app.odo.logic.tripsBetween
import app.odo.ui.parts.CarScene
import app.odo.ui.parts.OdometerDisplay
import app.odo.ui.parts.PagePadding
import app.odo.ui.parts.Plate
import app.odo.ui.parts.SectionTitle
import app.odo.ui.parts.SplitBar
import app.odo.ui.parts.ToyButton
import app.odo.ui.parts.ToyCard
import app.odo.ui.parts.TripCard
import app.odo.ui.parts.day
import app.odo.ui.parts.km
import app.odo.ui.theme.Odo
import java.time.LocalDate

@Composable
fun HomeScreen(
    car: Car,
    odometer: Int,
    trips: List<Trip>,
    care: List<CareItem>,
    onSwitchCar: () -> Unit,
    onStart: () -> Unit,
    onOpenTrips: () -> Unit,
    onOpenTrip: (Trip) -> Unit,
    onOpenCare: () -> Unit,
) {
    val today = LocalDate.now()
    val month = Period.of(PeriodKind.MONTH, today)
    val monthTotals = totalsOf(tripsBetween(trips, month.from, month.to))
    val due = care.filter { careState(it, odometer, today) in setOf(CareState.LATE, CareState.SOON) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(PagePadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CarHeader(car, onSwitchCar)
        ToyCard(padding = 0.dp) {
            CarScene(Color(car.color), car.shape, false, Modifier.fillMaxWidth().height(190.dp))
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                OdometerDisplay(odometer)
            }
        }
        ToyButton("Start drive", onStart, Modifier.fillMaxWidth(), Icons.Rounded.PlayArrow, tall = true)
        if (due.isNotEmpty()) {
            ToyCard(onClick = onOpenCare, padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Build, null, tint = Odo.colors.brand.takeIf { Odo.colors.dark } ?: Odo.colors.text)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        due.joinToString(", ") { it.title } + if (due.size == 1) " needs attention" else " need attention",
                        style = Odo.type.titleSmall, color = Odo.colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        ToyCard(onClick = onOpenTrips) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("This month", Modifier.weight(1f))
                Text(km(monthTotals.km), style = Odo.type.titleLarge, color = Odo.colors.text)
            }
            Spacer(Modifier.height(12.dp))
            SplitBar(monthTotals)
        }
        latestTrip(trips)?.let { trip ->
            SectionTitle("Latest drive · ${day(trip.startTime.toDay())}")
            TripCard(trip, { onOpenTrip(trip) })
        }
    }
}

@Composable
fun CarHeader(car: Car, onSwitchCar: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .then(if (onSwitchCar != null) Modifier.clickable(onClickLabel = "Switch car", role = Role.Button, onClick = onSwitchCar) else Modifier)
                .padding(vertical = 10.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                car.name, Modifier.weight(1f, fill = false), style = Odo.type.headlineMedium,
                color = Odo.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (onSwitchCar != null) Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Odo.colors.muted)
        }
        Spacer(Modifier.width(8.dp))
        Plate(car.plate)
    }
}
