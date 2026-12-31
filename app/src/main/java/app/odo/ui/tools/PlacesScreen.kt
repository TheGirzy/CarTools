package app.odo.ui.tools

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odo.data.Place
import app.odo.logic.LatLon
import app.odo.ui.OdoViewModel
import app.odo.ui.finder.PickOnMap
import app.odo.ui.parts.EmptyNote
import app.odo.ui.parts.Field
import app.odo.ui.parts.PagePadding
import app.odo.ui.parts.PageTitle
import app.odo.ui.parts.Pill
import app.odo.ui.parts.Sheet
import app.odo.ui.parts.ToyButton
import app.odo.ui.parts.ToyCard
import app.odo.ui.theme.Odo

@Composable
fun PlacesScreen(model: OdoViewModel, places: List<Place>, near: LatLon?, onBack: () -> Unit) {
    var picking by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf<Place?>(null) }
    var here by remember { mutableStateOf(near) }
    LaunchedEffect(Unit) { model.app.locations.current(6_000)?.let { here = it } }

    if (picking) {
        PickOnMap(model, here, { picking = false }, "New place", "Use this place") { at, address ->
            picking = false
            naming = Place(name = "", lat = at.lat, lon = at.lon, address = address)
        }
    } else {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PagePadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { PageTitle("Saved places", onBack) }
            if (places.isEmpty()) item { EmptyNote("No places yet", "Save Home or Office. New drives that start or end there show the name.") }
            item { ToyButton("Add a place", { picking = true }, Modifier.fillMaxWidth(), Icons.Rounded.Add) }
            items(places, key = { it.id }) { place ->
                ToyCard(padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(place.name, style = Odo.type.titleMedium, color = Odo.colors.text)
                            place.address?.let { Text(it, style = Odo.type.bodySmall, color = Odo.colors.muted) }
                        }
                        IconButton({ model.deletePlace(place) }) { Icon(Icons.Rounded.Close, "Remove ${place.name}", tint = Odo.colors.muted) }
                    }
                }
            }
        }
    }
    naming?.let { place ->
        var name by remember(place.id) { mutableStateOf("") }
        Sheet("Name this place", { naming = null }) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Home", "Office", "Client", "Garage").forEach { Pill(it, name == it, { name = it }) }
            }
            Field(name, { name = it }, "Name")
            ToyButton("Save", { model.savePlace(place.copy(name = name.trim())); naming = null }, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
        }
    }
}
