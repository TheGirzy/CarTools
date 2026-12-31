package app.odo.ui.garage

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.odo.data.BodyShape
import app.odo.data.Car
import app.odo.data.FuelKind
import app.odo.device.PairedDevice
import app.odo.device.VehicleRegistry
import app.odo.device.bluetoothAllowed
import app.odo.device.pairedDevices
import app.odo.device.plainPlate
import app.odo.ui.parts.CarColors
import app.odo.ui.parts.CarScene
import app.odo.ui.parts.ConfirmDialog
import app.odo.ui.parts.Field
import app.odo.ui.parts.PagePadding
import app.odo.ui.parts.PageTitle
import app.odo.ui.parts.Pill
import app.odo.ui.parts.QuietButton
import app.odo.ui.parts.SectionTitle
import app.odo.ui.parts.Sheet
import app.odo.ui.parts.ToyButton
import app.odo.ui.parts.ToyCard
import app.odo.ui.theme.Odo
import kotlinx.coroutines.launch

private val dutchColors = mapOf(
    "blauw" to "Blue", "rood" to "Red", "groen" to "Green", "geel" to "Yellow", "oranje" to "Orange", "paars" to "Purple",
    "bruin" to "Brown", "wit" to "White", "beige" to "White", "creme" to "White", "grijs" to "Silver", "zwart" to "Black",
)

@Composable
fun CarEditor(
    car: Car?,
    firstCar: Boolean,
    odometerFixed: Boolean,
    onBack: (() -> Unit)?,
    onSave: (Car, Long?) -> Unit,
    onRestore: (Uri) -> Unit = {},
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var plate by rememberSaveable { mutableStateOf(car?.plate.orEmpty()) }
    var name by rememberSaveable { mutableStateOf(car?.name.orEmpty()) }
    var make by rememberSaveable { mutableStateOf(car?.make.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(car?.model.orEmpty()) }
    var odo by rememberSaveable { mutableStateOf(car?.initialOdo?.toString().orEmpty()) }
    var color by rememberSaveable { mutableIntStateOf(car?.color ?: CarColors.first().second.toArgb()) }
    var shape by rememberSaveable { mutableStateOf(car?.shape ?: BodyShape.HATCHBACK) }
    var fuel by rememberSaveable { mutableStateOf(car?.fuel ?: FuelKind.PETROL) }
    var bluetoothAddress by rememberSaveable { mutableStateOf(car?.bluetoothAddress) }
    var bluetoothName by rememberSaveable { mutableStateOf(car?.bluetoothName) }
    var inspectionDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var lookup by rememberSaveable { mutableStateOf<String?>(null) }
    var devices by remember { mutableStateOf<List<PairedDevice>?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val bluetoothPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) devices = pairedDevices(context)
    }

    val restorer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source -> if (source != null) onRestore(source) }

    fun find() {
        focus.clearFocus()
        scope.launch {
            lookup = "Looking…"
            val result = runCatching { VehicleRegistry.find(plate) }
            val found = result.getOrNull()
            lookup = when {
                result.isFailure -> "No connection. You can fill it in yourself."
                found == null -> "This plate was not found. You can fill it in yourself."
                else -> {
                    make = found.make
                    type = found.model
                    shape = found.shape
                    fuel = found.fuel
                    CarColors.find { it.first == dutchColors[found.color] }?.let { color = it.second.toArgb() }
                    if (name.isBlank()) name = "${found.make} ${found.model}".trim()
                    inspectionDay = found.inspectionDay?.toEpochDay()
                    "Found: ${found.make} ${found.model}"
                }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(PagePadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (firstCar) {
            Text("Hi, I am Odo!", Modifier.padding(top = 12.dp), style = Odo.type.headlineLarge, color = Odo.colors.text)
            Text("I keep track of your drives. Which car do you have?", style = Odo.type.bodyLarge, color = Odo.colors.muted)
        } else {
            PageTitle(if (car == null) "New car" else "Edit car", onBack)
        }
        ToyCard(padding = 0.dp) { CarScene(Color(color), shape, false, Modifier.fillMaxWidth().height(160.dp)) }
        Field(plate, { plate = it.take(12); lookup = null; inspectionDay = null }, "License plate (optional)", capitals = KeyboardCapitalization.Characters)
        if (plainPlate(plate).length == 6) QuietButton("Look up this Dutch plate", ::find, Modifier.fillMaxWidth(), Icons.Rounded.Search)
        lookup?.let { Text(it, style = Odo.type.titleSmall, color = Odo.colors.text) }
        Field(name, { name = it }, "Name of the car", capitals = KeyboardCapitalization.Words)
        if (!odometerFixed) Field(odo, { odo = it }, "Current mileage", number = true, suffix = "km")
        SectionTitle("Color")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CarColors.forEach { (label, value) ->
                val active = value.toArgb() == color
                Box(
                    Modifier.size(48.dp).clip(CircleShape)
                        .border(if (active) 4.dp else 0.dp, if (active) Odo.colors.text else Color.Transparent, CircleShape)
                        .padding(7.dp).clip(CircleShape).background(value)
                        .selectable(active) { color = value.toArgb() }
                        .semantics { contentDescription = label },
                )
            }
        }
        SectionTitle("Shape")
        PillRow(BodyShape.entries, shape, { if (it == BodyShape.SUV) "SUV" else it.name.lowercase().replaceFirstChar(Char::uppercase) }) { shape = it }
        SectionTitle("Runs on")
        PillRow(FuelKind.entries, fuel, { it.name.lowercase().replaceFirstChar(Char::uppercase) }) { fuel = it }
        if (!firstCar) {
            SectionTitle("Car Bluetooth")
            Text(
                bluetoothName?.let { "Linked to $it. Odo asks to start a drive when your phone connects." }
                    ?: "Link your car's Bluetooth and Odo asks to start a drive when you get in.",
                style = Odo.type.bodyMedium, color = Odo.colors.muted,
            )
            QuietButton(
                if (bluetoothAddress == null) "Link Bluetooth" else "Change Bluetooth",
                {
                    if (bluetoothAllowed(context)) {
                        devices = pairedDevices(context)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        bluetoothPermission.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    }
                },
                Modifier.fillMaxWidth(), Icons.Rounded.Bluetooth,
            )
        }
        val odoValue = odo.toIntOrNull()
        ToyButton(
            if (car == null) "Let's go" else "Save",
            {
                val base = car ?: Car(name = "", color = color, initialOdo = 0)
                onSave(
                    base.copy(
                        name = name.trim(), plate = plate.trim(), make = make, model = type, color = color, shape = shape, fuel = fuel,
                        initialOdo = odoValue ?: base.initialOdo, bluetoothAddress = bluetoothAddress, bluetoothName = bluetoothName,
                    ),
                    if (car == null) inspectionDay else null,
                )
            },
            Modifier.fillMaxWidth(), enabled = name.isNotBlank() && odoValue != null, tall = true,
        )
        if (firstCar) QuietButton("I have a backup", { restorer.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), Icons.Rounded.Restore)
        if (car != null) QuietButton("Delete this car", { deleting = true }, Modifier.fillMaxWidth(), Icons.Rounded.Delete, Odo.colors.danger)
    }

    devices?.let { list ->
        Sheet("Which one is the car?", { devices = null }) {
            if (list.isEmpty()) Text("No devices found. Pair your phone with the car first, and switch Bluetooth on.", style = Odo.type.bodyMedium, color = Odo.colors.muted)
            list.forEach { device ->
                QuietButton(device.name, { bluetoothAddress = device.address; bluetoothName = device.name; devices = null }, Modifier.fillMaxWidth(), Icons.Rounded.Bluetooth)
            }
            if (bluetoothAddress != null) {
                QuietButton("Unlink", { bluetoothAddress = null; bluetoothName = null; devices = null }, Modifier.fillMaxWidth(), tint = Odo.colors.danger)
            }
        }
    }
    if (deleting && car != null) {
        ConfirmDialog(
            "Delete ${car.name}?", "All drives, parking spots and other data of this car are deleted. You cannot undo this.", "Delete all",
            { deleting = false; onDelete() }, { deleting = false }, danger = true,
        )
    }
}

@Composable
private fun <T> PillRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        options.forEach { Pill(label(it), it == selected, { onSelect(it) }) }
    }
}
