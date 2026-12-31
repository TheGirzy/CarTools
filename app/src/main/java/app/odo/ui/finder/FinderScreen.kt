package app.odo.ui.finder

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.odo.data.Car
import app.odo.data.ParkingSource
import app.odo.data.ParkingSpot
import app.odo.data.newId
import app.odo.logic.LatLon
import app.odo.logic.bearingDegrees
import app.odo.logic.metersBetween
import app.odo.ui.OdoViewModel
import app.odo.ui.parts.Focus
import app.odo.ui.parts.Mark
import app.odo.ui.parts.MarkKind
import app.odo.ui.parts.OdoMap
import app.odo.ui.parts.QuietButton
import app.odo.ui.parts.Sheet
import app.odo.ui.parts.ToyButton
import app.odo.ui.parts.ToyCard
import app.odo.ui.parts.duration
import app.odo.ui.parts.meters
import app.odo.ui.parts.rememberHeading
import app.odo.ui.parts.time
import app.odo.ui.theme.Odo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val WALKING_METERS_PER_MINUTE = 80.0

@Composable
fun FinderScreen(
    model: OdoViewModel,
    car: Car,
    spots: List<ParkingSpot>,
    drivingAt: LatLon?,
    driving: Boolean,
    askLocation: (onReady: () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val spot = spots.firstOrNull()
    val carAt = if (driving) drivingAt else spot?.let { LatLon(it.lat, it.lon) }
    var me by remember { mutableStateOf<LatLon?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    var details by rememberSaveable { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var permissionRound by remember { mutableIntStateOf(0) }
    var focusRound by remember { mutableIntStateOf(0) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var photoName by rememberSaveable { mutableStateOf<String?>(null) }
    var photoSpot by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val name = photoName
        val spotId = photoSpot
        if (name != null && spotId != null) {
            if (taken) model.attachPhoto(spotId, name) else photoFile(context, name).delete()
        }
    }

    LaunchedEffect(permissionRound) { model.app.locations.updates(3_000).collect { if (it.accuracy < 100) me = it.at } }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }

    if (picking) {
        PickOnMap(model, carAt ?: me, { picking = false }) { at, address ->
            picking = false
            model.saveSpot(ParkingSpot(carId = car.id, lat = at.lat, lon = at.lon, address = address, time = System.currentTimeMillis(), source = ParkingSource.MAP))
        }
        return
    }

    fun parkHere() = askLocation {
        permissionRound++
        choosing = false
        scope.launch {
            searching = true
            val at = model.app.locations.current()
            searching = false
            if (at == null) {
                model.say("Your location was not found. Is location switched on?")
            } else {
                model.saveSpot(ParkingSpot(carId = car.id, lat = at.lat, lon = at.lon, time = System.currentTimeMillis(), source = ParkingSource.HERE))
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val start = remember(spot?.id, driving, focusRound, me != null, carAt != null) {
                Focus(listOfNotNull(carAt, me), 16.0, focusRound)
            }
            OdoMap(
                Modifier.fillMaxSize(),
                marks = listOfNotNull(me?.let { Mark(it, MarkKind.ME) }, carAt?.let { Mark(it, MarkKind.CAR) }),
                focus = start,
            )
            IconButton(
                { askLocation { permissionRound++; focusRound++ } },
                Modifier.align(Alignment.BottomEnd).padding(14.dp).size(52.dp).background(Odo.colors.card, CircleShape),
            ) { Icon(Icons.Rounded.MyLocation, "Show me and the car", tint = Odo.colors.text) }
        }
        ToyCard(Modifier.padding(horizontal = 12.dp).padding(top = 8.dp, bottom = 12.dp)) {
            when {
                driving -> {
                    Text("${car.name} is on the road", style = Odo.type.titleLarge, color = Odo.colors.text)
                    Text("The parking spot is saved when you finish the drive.", style = Odo.type.bodyMedium, color = Odo.colors.muted)
                }
                spot == null -> {
                    Text("Where is ${car.name}?", style = Odo.type.titleLarge, color = Odo.colors.text)
                    Text(
                        "Odo remembers the spot after each drive. You can also save it now.",
                        Modifier.padding(top = 2.dp, bottom = 14.dp), style = Odo.type.bodyMedium, color = Odo.colors.muted,
                    )
                    ToyButton(
                        if (searching) "Finding your location…" else "Save the car's spot", { choosing = true },
                        Modifier.fillMaxWidth(), Icons.Rounded.EditLocationAlt, enabled = !searching,
                    )
                }
                else -> ParkedCard(
                    spot, me, now, searching,
                    onNavigate = {
                        val uri = Uri.parse("geo:${spot.lat},${spot.lon}?q=${spot.lat},${spot.lon}(${Uri.encode(car.name)})")
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                            .onFailure { model.say("No maps app was found on this phone.") }
                    },
                    onMove = { choosing = true },
                    onDetails = { details = true },
                )
            }
        }
    }

    if (choosing) {
        Sheet("Where is the car now?", { choosing = false }) {
            ToyButton("I am at the car", ::parkHere, Modifier.fillMaxWidth(), Icons.Rounded.MyLocation, tall = true)
            QuietButton("Pick a place on the map", { choosing = false; picking = true }, Modifier.fillMaxWidth(), Icons.Rounded.EditLocationAlt)
        }
    }
    if (details && spot != null) SpotSheet(
        model, car, spot, spots.drop(1),
        onPhoto = {
            val name = "${newId()}.jpg"
            photoName = name
            photoSpot = spot.id
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", photoFile(context, name))
            runCatching { camera.launch(uri) }.onFailure { model.say("No camera app was found.") }
        },
        onDismiss = { details = false },
    )
}

@Composable
private fun ParkedCard(
    spot: ParkingSpot,
    me: LatLon?,
    now: Long,
    searching: Boolean,
    onNavigate: () -> Unit,
    onMove: () -> Unit,
    onDetails: () -> Unit,
) {
    val at = LatLon(spot.lat, spot.lon)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                spot.address ?: "%.5f, %.5f".format(java.util.Locale.ENGLISH, spot.lat, spot.lon),
                style = Odo.type.titleLarge, color = Odo.colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text("Parked ${duration(now - spot.time)} ago", style = Odo.type.bodyMedium, color = Odo.colors.muted)
            if (spot.note.isNotBlank()) Text(spot.note, style = Odo.type.titleSmall, color = Odo.colors.text)
            spot.timerEnd?.let {
                Text(
                    if (it > now) "Parking time ends at ${time(it)}" else "Parking time ended at ${time(it)}",
                    style = Odo.type.titleSmall, color = if (it > now) Odo.colors.text else Odo.colors.danger,
                )
            }
        }
        if (me != null) {
            val distance = metersBetween(me, at)
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val heading = rememberHeading()
                if (distance > 15 && heading != null) {
                    Icon(
                        Icons.Rounded.Navigation, "Direction of the car",
                        Modifier.size(36.dp).rotate((bearingDegrees(me, at) - heading).toFloat()),
                        tint = if (Odo.colors.dark) Odo.colors.brand else Odo.colors.text,
                    )
                }
                Text(if (distance <= 15) "Here!" else meters(distance), style = Odo.type.titleMedium, color = Odo.colors.text)
                if (distance in 100.0..5000.0) {
                    Text("${(distance / WALKING_METERS_PER_MINUTE).toInt() + 1} min walk", style = Odo.type.bodySmall, color = Odo.colors.muted)
                }
            }
        }
    }
    ToyButton("Navigate to the car", onNavigate, Modifier.fillMaxWidth().padding(top = 14.dp), Icons.Rounded.Navigation)
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuietButton(if (searching) "Locating…" else "New location", { if (!searching) onMove() }, Modifier.weight(1f), Icons.Rounded.EditLocationAlt)
        QuietButton("Details", onDetails, Modifier.weight(1f), Icons.Rounded.MoreHoriz)
    }
}
