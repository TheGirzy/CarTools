package app.odo.ui.finder

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import app.odo.device.FoundPlace
import app.odo.logic.LatLon
import app.odo.ui.OdoViewModel
import app.odo.ui.parts.Field
import app.odo.ui.parts.Focus
import app.odo.ui.parts.OdoMap
import app.odo.ui.parts.PageTitle
import app.odo.ui.parts.ToyButton
import app.odo.ui.parts.ToyCard
import app.odo.ui.theme.Odo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PickOnMap(
    model: OdoViewModel,
    start: LatLon?,
    onBack: () -> Unit,
    title: String = "Pick a place",
    confirm: String = "The car is here",
    onPicked: (LatLon, String?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalFocusManager.current
    var center by remember { mutableStateOf<LatLon?>(null) }
    var address by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<FoundPlace>>(emptyList()) }
    var focus by remember { mutableStateOf(start?.let { Focus(listOf(it), 16.5) }) }

    BackHandler(onBack = onBack)
    LaunchedEffect(center) {
        address = null
        delay(500)
        address = center?.let { model.app.addresses.describe(it) }
    }

    fun search() {
        keyboard.clearFocus()
        scope.launch {
            results = model.app.addresses.search(query)
            if (results.isEmpty()) model.say("That address was not found.")
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            PageTitle(title, onBack)
            Field(
                query, { query = it }, "Search an address",
                trailing = { IconButton(::search, enabled = query.isNotBlank()) { Icon(Icons.Rounded.Search, "Search") } },
            )
            results.forEach { place ->
                Text(
                    place.label,
                    Modifier.fillMaxWidth().clickable {
                        focus = Focus(listOf(place.at), 16.5, place)
                        results = emptyList()
                    }.padding(vertical = 14.dp, horizontal = 8.dp),
                    style = Odo.type.titleSmall, color = Odo.colors.text,
                )
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 10.dp)) {
            OdoMap(Modifier.fillMaxSize(), focus = focus, onCenter = { center = it })
            Icon(
                Icons.Rounded.LocationOn, null,
                Modifier.align(Alignment.Center).offset(y = (-24).dp).size(54.dp), tint = Odo.colors.privateTrip,
            )
        }
        ToyCard(Modifier.padding(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(address ?: "Move the map under the pin", style = Odo.type.titleMedium, color = Odo.colors.text)
                ToyButton(confirm, { center?.let { onPicked(it, address) } }, Modifier.fillMaxWidth(), Icons.Rounded.Check, enabled = center != null)
            }
        }
    }
}
