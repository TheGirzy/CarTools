package app.odo.ui.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.odo.data.ActiveDrive
import app.odo.data.DriveResult
import app.odo.data.TripType
import app.odo.logic.OdoCheck
import app.odo.logic.checkEndOdo
import app.odo.ui.parts.ConfirmDialog
import app.odo.ui.parts.Field
import app.odo.ui.parts.PagePadding
import app.odo.ui.parts.Pill
import app.odo.ui.parts.QuietButton
import app.odo.ui.parts.SectionTitle
import app.odo.ui.parts.ToyButton
import app.odo.ui.parts.ToyCard
import app.odo.ui.parts.TypeChooser
import app.odo.ui.parts.km
import app.odo.ui.parts.time
import app.odo.ui.theme.Odo
import kotlin.math.roundToInt

@Composable
fun FinishScreen(
    drive: ActiveDrive,
    locating: Boolean,
    purposes: List<String>,
    onType: (TripType) -> Unit,
    onSave: (DriveResult) -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
) {
    val guess = if (drive.gpsMeters >= 100) drive.startOdo + (drive.gpsMeters / 1000).roundToInt() else null
    var odoText by rememberSaveable(drive.startTime) { mutableStateOf(guess?.toString().orEmpty()) }
    var from by rememberSaveable(drive.startTime) { mutableStateOf(drive.startAddress.orEmpty()) }
    var to by rememberSaveable(drive.startTime) { mutableStateOf(drive.endAddress.orEmpty()) }
    var purpose by rememberSaveable(drive.startTime) { mutableStateOf("") }
    var detour by rememberSaveable(drive.startTime) { mutableStateOf("") }
    var showDetour by rememberSaveable(drive.startTime) { mutableStateOf(false) }
    var warning by rememberSaveable { mutableStateOf<String?>(null) }
    var cancelling by rememberSaveable { mutableStateOf(false) }
    val endOdo = odoText.toIntOrNull()
    val check = endOdo?.let { checkEndOdo(drive.startOdo, it, drive.gpsMeters) }
    val km = endOdo?.minus(drive.startOdo)?.takeIf { it >= 0 }

    LaunchedEffect(drive.startAddress) { if (from.isBlank()) from = drive.startAddress.orEmpty() }
    LaunchedEffect(drive.endAddress) { if (to.isBlank()) to = drive.endAddress.orEmpty() }

    fun save() {
        if (endOdo == null) return
        onSave(DriveResult(drive.type, endOdo, purpose, detour.toIntOrNull() ?: 0, from, to))
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(PagePadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("You have arrived!", style = Odo.type.headlineMedium, color = Odo.colors.text, modifier = Modifier.padding(top = 8.dp))
        ToyCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("What is the mileage now?", style = Odo.type.titleMedium, color = Odo.colors.text)
                OutlinedTextField(
                    odoText,
                    { odoText = it.filter(Char::isDigit).take(7) },
                    Modifier.width(230.dp),
                    textStyle = Odo.type.displaySmall.copy(textAlign = TextAlign.Center, color = Odo.colors.text),
                    singleLine = true,
                    isError = check is OdoCheck.TooLow,
                    placeholder = { Text(drive.startOdo.toString(), Modifier.fillMaxWidth(), style = Odo.type.displaySmall, color = Odo.colors.outline, textAlign = TextAlign.Center) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Odo.colors.brand, unfocusedBorderColor = Odo.colors.outline, cursorColor = Odo.colors.text),
                )
                Text(
                    when {
                        check is OdoCheck.TooLow -> "Must be ${km(check.minimum)} or more."
                        km == null -> "You started at ${km(drive.startOdo)}."
                        guess != null && endOdo == guess -> "${km(km)} driven, estimated by GPS. Check your dashboard."
                        else -> "${km(km)} driven."
                    },
                    style = Odo.type.bodyMedium,
                    color = if (check is OdoCheck.TooLow) Odo.colors.danger else Odo.colors.muted,
                    textAlign = TextAlign.Center,
                )
            }
        }
        TypeChooser(drive.type, onType)
        Field(purpose, { purpose = it }, if (drive.type == TripType.BUSINESS) "Reason, for example a client visit" else "Note (optional)")
        if (purposes.isNotEmpty() && purpose.isBlank()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                purposes.forEach { Pill(it, false, { purpose = it }) }
            }
        }
        SectionTitle("${time(drive.startTime)} to ${time(drive.stoppedAt ?: drive.startTime)}")
        Field(from, { from = it }, "From", placeholder = "Street, town")
        Field(to, { to = it }, "To", placeholder = if (locating) "Finding your location…" else "Street, town")
        if (drive.type == TripType.BUSINESS && !showDetour) {
            TextButton({ showDetour = true }) {
                Text("Was a part of it private?", style = Odo.type.labelLarge, color = Odo.colors.muted)
            }
        }
        if (drive.type == TripType.BUSINESS && showDetour) {
            Field(
                detour, { detour = it }, "Private kilometers in this drive", number = true, suffix = "km", placeholder = "0",
                error = if (km != null && (detour.toIntOrNull() ?: 0) > km) "More than the whole drive." else null,
            )
        }
        ToyButton(
            "Save drive",
            {
                val result = check
                if (result is OdoCheck.Suspicious) {
                    warning = if (result.gpsKm != null) {
                        "You entered ${km(result.km)}, but GPS measured about ${km(result.gpsKm)}."
                    } else {
                        "${km(result.km)} is a very long drive."
                    }
                } else {
                    save()
                }
            },
            Modifier.fillMaxWidth(),
            Icons.Rounded.Check,
            enabled = km != null && (detour.toIntOrNull() ?: 0) <= km,
            tall = true,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuietButton("Keep driving", onResume, Modifier.weight(1f))
            QuietButton("Discard", { cancelling = true }, Modifier.weight(1f))
        }
    }
    warning?.let {
        ConfirmDialog("Is the mileage right?", "$it Check your dashboard.", "Yes, save", { warning = null; save() }, { warning = null })
    }
    if (cancelling) {
        ConfirmDialog(
            "Discard this drive?", "The drive is not saved and your mileage stays the same.", "Discard",
            { cancelling = false; onCancel() }, { cancelling = false }, danger = true,
        )
    }
}
