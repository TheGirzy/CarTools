package app.odo.ui.home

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
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TripOrigin
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.odo.data.ActiveDrive
import app.odo.data.Car
import app.odo.data.TripType
import app.odo.logic.LatLon
import app.odo.ui.parts.CarScene
import app.odo.ui.parts.ConfirmDialog
import app.odo.ui.parts.Focus
import app.odo.ui.parts.InfoLine
import app.odo.ui.parts.Mark
import app.odo.ui.parts.MarkKind
import app.odo.ui.parts.OdoMap
import app.odo.ui.parts.PagePadding
import app.odo.ui.parts.QuietButton
import app.odo.ui.parts.ToyButton
import app.odo.ui.parts.ToyCard
import app.odo.ui.parts.TypeChooser
import app.odo.ui.parts.decimal
import app.odo.ui.parts.duration
import app.odo.ui.parts.km
import app.odo.ui.parts.time
import app.odo.ui.theme.Odo
import kotlinx.coroutines.delay

@Composable
fun DrivingScreen(
    car: Car,
    drive: ActiveDrive,
    route: List<LatLon>,
    locating: Boolean,
    locationReady: Boolean,
    onFixLocation: () -> Unit,
    onType: (TripType) -> Unit,
    onStop: () -> Unit,
    onCancel: () -> Unit,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var cancelling by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val start = drive.startLat?.let { lat -> drive.startLon?.let { LatLon(lat, it) } }
    val position = route.lastOrNull() ?: start

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(PagePadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CarHeader(car, null)
        ToyCard(padding = 0.dp) {
            CarScene(Color(car.color), car.shape, true, Modifier.fillMaxWidth().height(150.dp))
            Row(Modifier.fillMaxWidth().padding(16.dp)) {
                BigValue(duration(now - drive.startTime), "driving time", Modifier.weight(1f))
                BigValue("${decimal(drive.gpsMeters / 1000)} km", "by GPS", Modifier.weight(1f))
            }
        }
        ToyButton("Stop drive", onStop, Modifier.fillMaxWidth(), Icons.Rounded.Stop, tall = true)
        TypeChooser(drive.type, onType)
        ToyCard(padding = 14.dp) {
            val place = drive.startAddress ?: when {
                start != null -> "Location saved, address follows"
                locating -> "Finding your location…"
                else -> "Location not found. You can type it when you stop."
            }
            InfoLine(Icons.Rounded.TripOrigin, "Started at ${time(drive.startTime)} · ${km(drive.startOdo)}", place)
            if (!locationReady) {
                QuietButton("Turn on location for this drive", onFixLocation, Modifier.fillMaxWidth(), Icons.Rounded.LocationOff)
            }
        }
        if (position != null) {
            ToyCard(padding = 0.dp) {
                OdoMap(
                    Modifier.fillMaxWidth().height(220.dp),
                    marks = listOfNotNull(start?.let { Mark(it, MarkKind.START) }, Mark(position, MarkKind.CAR)),
                    route = route,
                    focus = Focus(listOf(position), 15.0),
                    interactive = false,
                )
            }
        }
        TextButton({ cancelling = true }, Modifier.align(Alignment.CenterHorizontally)) {
            Text("Discard this drive", style = Odo.type.labelLarge, color = Odo.colors.muted)
        }
    }
    if (cancelling) {
        ConfirmDialog(
            "Discard this drive?", "The drive is not saved and your mileage stays the same.", "Discard",
            { cancelling = false; onCancel() }, { cancelling = false }, danger = true,
        )
    }
}

@Composable
private fun BigValue(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = Odo.type.headlineMedium, color = Odo.colors.text)
        Text(label, style = Odo.type.bodySmall, color = Odo.colors.muted)
    }
}
