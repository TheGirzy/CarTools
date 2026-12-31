package app.odo.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.EvStation
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.odo.data.Car
import app.odo.data.FuelKind
import app.odo.ui.parts.PagePadding
import app.odo.ui.parts.PageTitle
import app.odo.ui.parts.SectionTitle
import app.odo.ui.parts.ToyCard
import app.odo.ui.theme.Odo

@Composable
fun ToolsScreen(car: Car, onOpen: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(PagePadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PageTitle("Tools")
        SectionTitle("For ${car.name}")
        ToolCard(Icons.Rounded.Speed, "Lease meter", "Are you within your yearly kilometers?") { onOpen("lease") }
        ToolCard(
            if (car.fuel == FuelKind.ELECTRIC) Icons.Rounded.EvStation else Icons.Rounded.LocalGasStation,
            if (car.fuel == FuelKind.ELECTRIC) "Charging" else "Fuel", "Costs and consumption",
        ) { onOpen("fuel") }
        ToolCard(Icons.Rounded.Build, "Car care", "Inspection, service and tyres") { onOpen("care") }
        ToolCard(Icons.Rounded.IosShare, "Export and import", "Reports and trip files") { onOpen("export") }
        SectionTitle("General", Modifier.padding(top = 8.dp))
        ToolCard(Icons.Rounded.Bookmark, "Saved places", "Names like Home and Office in your trips") { onOpen("places") }
        ToolCard(Icons.Rounded.Settings, "Settings", "Look, your name and backups") { onOpen("settings") }
    }
}

@Composable
private fun ToolCard(icon: ImageVector, title: String, text: String, onClick: () -> Unit) {
    ToyCard(onClick = onClick, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.background(Odo.colors.brand, RoundedCornerShape(14.dp)).padding(10.dp)) {
                Icon(icon, null, Modifier.size(24.dp), tint = Odo.colors.onBright)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = Odo.type.titleMedium, color = Odo.colors.text)
                Text(text, style = Odo.type.bodySmall, color = Odo.colors.muted)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Odo.colors.muted)
        }
    }
}
