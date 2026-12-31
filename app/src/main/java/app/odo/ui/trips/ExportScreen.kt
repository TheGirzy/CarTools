package app.odo.ui.trips

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.odo.data.Car
import app.odo.data.Trip
import app.odo.data.TripType
import app.odo.logic.ImportPlan
import app.odo.logic.Period
import app.odo.logic.PeriodKind
import app.odo.logic.totalsOf
import app.odo.logic.tripsBetween
import app.odo.device.plainPlate
import app.odo.transfer.ExportFile
import app.odo.transfer.FileShare
import app.odo.transfer.OdoFile
import app.odo.transfer.OdoFileKind
import app.odo.transfer.ParsedTrips
import app.odo.transfer.PdfReport
import app.odo.transfer.ReportInput
import app.odo.transfer.TripCsv
import app.odo.transfer.readTrips
import app.odo.ui.Message
import app.odo.ui.OdoViewModel
import app.odo.ui.parts.ChoiceRow
import app.odo.ui.parts.DateButton
import app.odo.ui.parts.PagePadding
import app.odo.ui.parts.PageTitle
import app.odo.ui.parts.Pill
import app.odo.ui.parts.QuietButton
import app.odo.ui.parts.SectionTitle
import app.odo.ui.parts.Sheet
import app.odo.ui.parts.SplitBar
import app.odo.ui.parts.ToyButton
import app.odo.ui.parts.ToyCard
import app.odo.ui.parts.km
import app.odo.ui.parts.label
import app.odo.ui.parts.prettyPlate
import app.odo.ui.theme.Odo
import java.time.LocalDate

private enum class Format(val label: String, val hint: String, val mime: String, val ending: String) {
    PDF("PDF report", "A neat report to show or send, for example to your boss.", "application/pdf", "pdf"),
    CSV("Spreadsheet", "Opens in Excel or Google Sheets. Odo can import it again.", "text/csv", "csv"),
    ODO("Odo file", "Keeps everything, also the routes, to import in Odo.", "application/json", "json"),
}

private class PendingImport(val parsed: ParsedTrips, val plan: ImportPlan)

@Composable
fun ExportScreen(model: OdoViewModel, car: Car, trips: List<Trip>, driver: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val today = LocalDate.now()
    var fromDay by rememberSaveable { mutableStateOf(today.withDayOfMonth(1).toEpochDay()) }
    var toDay by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    var filter by rememberSaveable { mutableStateOf<TripType?>(null) }
    var format by rememberSaveable { mutableStateOf(Format.PDF) }
    var pending by remember { mutableStateOf<PendingImport?>(null) }
    val from = LocalDate.ofEpochDay(fromDay)
    val to = LocalDate.ofEpochDay(toDay)
    val chosen = remember(trips, fromDay, toDay, filter) {
        tripsBetween(trips, from, to).filter { filter == null || it.type == filter }
    }
    val lastMonth = Period.of(PeriodKind.MONTH, today.minusMonths(1))
    val presets = listOf(
        "This month" to (today.withDayOfMonth(1) to today),
        "Last month" to (lastMonth.from to lastMonth.to),
        "This year" to (today.withDayOfYear(1) to today),
        "Last year" to (LocalDate.of(today.year - 1, 1, 1) to LocalDate.of(today.year - 1, 12, 31)),
    )

    fun export(): ExportFile {
        val base = "Odo ${car.name.filter { it.isLetterOrDigit() || it == ' ' || it == '-' }.trim()} $from to $to"
        return ExportFile("$base.${format.ending}", format.mime) { out ->
            when (format) {
                Format.PDF -> PdfReport(context).write(ReportInput(car.copy(plate = prettyPlate(car.plate)), driver, from, to, filter, chosen), out)
                Format.CSV -> out.write(TripCsv.write(chosen).toByteArray())
                Format.ODO -> out.write(
                    OdoFile.write(OdoFile(kind = OdoFileKind.TRIPS, cars = listOf(car.withoutPrivateDetails()), trips = chosen)).toByteArray(),
                )
            }
        }
    }

    val saver = rememberLauncherForActivityResult(remember(format) { ActivityResultContracts.CreateDocument(format.mime) }) { target: Uri? ->
        if (target != null) model.act(Message("Saved to your phone.")) { FileShare.save(context, target, export()) }
    }
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source: Uri? ->
        if (source != null) {
            model.act {
                val parsed = readTrips(FileShare.read(context, source))
                pending = PendingImport(parsed, model.app.trips.plan(car.id, parsed.trips))
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(PagePadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PageTitle("Export trips", onBack)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { (name, range) ->
                Pill(name, from == range.first && to == range.second, { fromDay = range.first.toEpochDay(); toDay = range.second.toEpochDay() })
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("From", style = Odo.type.bodySmall, color = Odo.colors.muted)
                DateButton(from, { fromDay = it.toEpochDay(); if (toDay < fromDay) toDay = fromDay }, Modifier.fillMaxWidth())
            }
            Column(Modifier.weight(1f)) {
                Text("Until", style = Odo.type.bodySmall, color = Odo.colors.muted)
                DateButton(to, { toDay = it.toEpochDay(); if (fromDay > toDay) fromDay = toDay }, Modifier.fillMaxWidth())
            }
        }
        ChoiceRow(listOf(null) + TripType.entries, filter, { it?.label ?: "Both" }, { filter = it })
        ToyCard {
            val totals = totalsOf(chosen)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionTitle(if (totals.trips == 1) "1 drive" else "${totals.trips} drives", Modifier.weight(1f))
                Text(km(totals.km), style = Odo.type.titleLarge, color = Odo.colors.text)
            }
            Spacer(Modifier.height(12.dp))
            SplitBar(totals)
        }
        ChoiceRow(Format.entries, format, { it.label }, { format = it })
        Text(format.hint, style = Odo.type.bodySmall, color = Odo.colors.muted)
        ToyButton(
            "Share", { model.act { context.startActivity(FileShare.shareIntent(context, export())) } },
            Modifier.fillMaxWidth(), Icons.Rounded.IosShare, enabled = chosen.isNotEmpty(), tall = true,
        )
        if (chosen.isNotEmpty()) {
            QuietButton("Save on this phone", { saver.launch(export().name) }, Modifier.fillMaxWidth(), Icons.Rounded.SaveAlt)
        }
        SectionTitle("Import", Modifier.padding(top = 12.dp))
        Text("Add trips from an Odo file or an Odo spreadsheet to ${car.name}.", style = Odo.type.bodyMedium, color = Odo.colors.muted)
        QuietButton("Choose a file", { opener.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), Icons.Rounded.FileDownload)
    }

    pending?.let { waiting ->
        ImportSheet(waiting, car, { pending = null }) {
            pending = null
            model.act {
                val plan = model.app.trips.import(car.id, waiting.parsed.trips)
                model.say(if (plan.fresh.size == 1) "1 drive imported." else "${plan.fresh.size} drives imported.")
            }
        }
    }
}

private fun Car.withoutPrivateDetails() = Car(
    id = id, name = name, plate = plate, make = make, model = model, color = color, shape = shape, fuel = fuel, initialOdo = initialOdo, createdAt = createdAt,
)

@Composable
private fun ImportSheet(pending: PendingImport, car: Car, onDismiss: () -> Unit, onImport: () -> Unit) {
    val plan = pending.plan
    val otherPlate = pending.parsed.plate?.takeIf { it.isNotBlank() && car.plate.isNotBlank() && plainPlate(it) != plainPlate(car.plate) }
    val unreadable = plan.invalid + pending.parsed.unreadable
    Sheet("Import trips", onDismiss) {
        if (otherPlate != null) {
            Text("Careful: this file is from ${prettyPlate(otherPlate)}, not from ${car.name}.", style = Odo.type.titleSmall, color = Odo.colors.danger)
        }
        Text("${plan.fresh.size} new, ${km(plan.fresh.sumOf { it.km })}", style = Odo.type.titleLarge, color = Odo.colors.text)
        if (plan.duplicates > 0) Text("${plan.duplicates} already in Odo, skipped", style = Odo.type.bodyMedium, color = Odo.colors.muted)
        if (plan.conflicts > 0) Text("${plan.conflicts} skipped, the mileage overlaps with your trips", style = Odo.type.bodyMedium, color = Odo.colors.muted)
        if (unreadable > 0) Text("$unreadable could not be read", style = Odo.type.bodyMedium, color = Odo.colors.muted)
        ToyButton("Import into ${car.name}", onImport, Modifier.fillMaxWidth(), enabled = plan.fresh.isNotEmpty())
    }
}
