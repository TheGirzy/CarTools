package app.odo.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.odo.data.Car
import app.odo.data.Trip
import app.odo.logic.leaseStatus
import app.odo.logic.privateKmInYear
import app.odo.ui.parts.DateButton
import app.odo.ui.parts.EmptyNote
import app.odo.ui.parts.Field
import app.odo.ui.parts.PagePadding
import app.odo.ui.parts.PageTitle
import app.odo.ui.parts.QuietButton
import app.odo.ui.parts.SectionTitle
import app.odo.ui.parts.Sheet
import app.odo.ui.parts.ToyButton
import app.odo.ui.parts.ToyCard
import app.odo.ui.parts.euros
import app.odo.ui.parts.km
import app.odo.ui.parts.parseDecimal
import app.odo.ui.theme.Odo
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun LeaseScreen(car: Car, odometer: Int, trips: List<Trip>, onSave: (Car) -> Unit, onBack: () -> Unit) {
    var editing by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val status = leaseStatus(car, odometer, today)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(PagePadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PageTitle("Lease meter", onBack)
        if (status == null) {
            EmptyNote("How far may you drive?", "Fill in your lease contract and Odo keeps an eye on your kilometers.")
        } else {
            ToyCard {
                val behind = status.aheadBy <= 0
                Text(
                    if (behind) "You are on track" else "You drive a bit too much",
                    style = Odo.type.headlineSmall, color = if (behind) Odo.colors.good else Odo.colors.danger,
                )
                Text(
                    "${km(abs(status.aheadBy))} ${if (behind) "below" else "above"} your allowance until today",
                    style = Odo.type.bodyMedium, color = Odo.colors.muted,
                )
                Spacer(Modifier.height(16.dp))
                Meter(status.driven, status.allowedTotal, if (behind) Odo.colors.good else Odo.colors.danger)
                Spacer(Modifier.height(8.dp))
                Text("${km(status.driven)} of ${km(status.allowedTotal)}", style = Odo.type.titleMedium, color = Odo.colors.text)
            }
            ToyCard {
                Fact("Left per month", km(status.kmPerMonthLeft))
                Fact("Contract ends in", if (status.daysLeft > 60) "${(status.daysLeft / 30.44).roundToInt()} months" else "${status.daysLeft} days")
                Fact("Expected at the end", status.forecast?.let(::km) ?: "After two weeks")
                status.excessCostCents?.let { Fact("Expected extra costs", euros(it)) }
            }
        }
        car.privateLimitKm?.let { limit ->
            val used = privateKmInYear(trips, today.year)
            ToyCard {
                SectionTitle("Private in ${today.year}")
                Spacer(Modifier.height(12.dp))
                Meter(used, limit, if (used > limit) Odo.colors.danger else Odo.colors.privateTrip)
                Spacer(Modifier.height(8.dp))
                Text("${km(used)} of ${km(limit)}", style = Odo.type.titleMedium, color = Odo.colors.text)
                Text(
                    if (used > limit) "You are ${km(used - limit)} over your limit." else "${km(limit - used)} left this year.",
                    style = Odo.type.bodyMedium, color = if (used > limit) Odo.colors.danger else Odo.colors.muted,
                )
            }
        }
        if (status == null) {
            ToyButton("Fill in my contract", { editing = true }, Modifier.fillMaxWidth())
        } else {
            QuietButton("Edit contract", { editing = true }, Modifier.fillMaxWidth(), Icons.Rounded.Edit)
        }
    }
    if (editing) ContractSheet(car, { editing = false; onSave(it) }, { editing = false })
}

@Composable
private fun Meter(value: Int, limit: Int, color: Color) {
    val share = if (limit <= 0) 1f else (value.toFloat() / limit).coerceIn(0f, 1f)
    Box(Modifier.fillMaxWidth().height(20.dp).clip(RoundedCornerShape(10.dp)).background(Odo.colors.raised)) {
        if (share > 0) Box(Modifier.fillMaxWidth(share).fillMaxHeight().clip(RoundedCornerShape(10.dp)).background(color))
    }
}

@Composable
fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, Modifier.weight(1f), style = Odo.type.bodyLarge, color = Odo.colors.muted)
        Text(value, style = Odo.type.titleMedium, color = Odo.colors.text)
    }
}

@Composable
private fun ContractSheet(car: Car, onSave: (Car) -> Unit, onDismiss: () -> Unit) {
    var start by remember { mutableStateOf(car.leaseStart?.let(LocalDate::ofEpochDay)) }
    var end by remember { mutableStateOf(car.leaseEnd?.let(LocalDate::ofEpochDay)) }
    var perYear by remember { mutableStateOf(car.leaseKmPerYear?.toString().orEmpty()) }
    var startOdo by remember { mutableStateOf((car.leaseStartOdo ?: car.initialOdo).toString()) }
    var price by remember { mutableStateOf(car.excessCentsPerKm?.let { "%d.%02d".format(it / 100, it % 100) }.orEmpty()) }
    var limit by remember { mutableStateOf(car.privateLimitKm?.toString().orEmpty()) }
    val ordered = start == null || end == null || end!! > start!!

    Sheet("My lease contract", onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Start", style = Odo.type.bodySmall, color = Odo.colors.muted)
                DateButton(start, { start = it }, Modifier.fillMaxWidth())
            }
            Column(Modifier.weight(1f)) {
                Text("End", style = Odo.type.bodySmall, color = Odo.colors.muted)
                DateButton(end, { end = it }, Modifier.fillMaxWidth())
            }
        }
        if (!ordered) Text("The end must be after the start.", style = Odo.type.bodySmall, color = Odo.colors.danger)
        Field(perYear, { perYear = it }, "Kilometers per year", number = true, suffix = "km")
        Field(startOdo, { startOdo = it }, "Mileage at the start", number = true, suffix = "km")
        Field(price, { price = it }, "Price per extra kilometer (optional)", decimal = true, suffix = "€")
        Field(limit, { limit = it }, "Private limit per year (optional)", number = true, suffix = "km")
        Text("In the Netherlands, 500 km is the usual private limit if you do not pay tax (bijtelling) for the car.", style = Odo.type.bodySmall, color = Odo.colors.muted)
        ToyButton(
            "Save",
            {
                onSave(
                    car.copy(
                        leaseStart = start?.toEpochDay(), leaseEnd = end?.toEpochDay(),
                        leaseKmPerYear = perYear.toIntOrNull()?.takeIf { it > 0 }, leaseStartOdo = startOdo.toIntOrNull(),
                        excessCentsPerKm = parseDecimal(price)?.let { (it * 100).roundToInt() },
                        privateLimitKm = limit.toIntOrNull()?.takeIf { it > 0 },
                    ),
                )
            },
            Modifier.fillMaxWidth(), enabled = ordered,
        )
    }
}
