package app.odo.ui.tools

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.odo.BuildConfig
import app.odo.data.ThemeChoice
import app.odo.transfer.ExportFile
import app.odo.transfer.FileShare
import app.odo.ui.Message
import app.odo.ui.OdoViewModel
import app.odo.ui.parts.ChoiceRow
import app.odo.ui.parts.Field
import app.odo.ui.parts.PagePadding
import app.odo.ui.parts.PageTitle
import app.odo.ui.parts.QuietButton
import app.odo.ui.parts.SectionTitle
import app.odo.ui.theme.Odo
import java.time.LocalDate

@Composable
fun SettingsScreen(model: OdoViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = model.app.settings
    val theme by settings.theme.collectAsStateWithLifecycle()
    val name by settings.driverName.collectAsStateWithLifecycle()
    val routes by settings.keepRoutes.collectAsStateWithLifecycle()
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { target: Uri? ->
        if (target != null) {
            model.act(Message("Backup saved.")) {
                val text = model.app.backups.create()
                FileShare.save(context, target, ExportFile("backup", "application/json") { it.write(text.toByteArray()) })
            }
        }
    }
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source: Uri? ->
        if (source != null) model.restoreBackup(source)
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(PagePadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PageTitle("Settings", onBack)
        SectionTitle("Look")
        ChoiceRow(ThemeChoice.entries, theme, { it.name.lowercase().replaceFirstChar(Char::uppercase) }, settings::setTheme)
        SectionTitle("Reports", Modifier.padding(top = 8.dp))
        Field(name, settings::setDriverName, "Your name on reports", capitals = KeyboardCapitalization.Words)
        SectionTitle("Drives", Modifier.padding(top = 8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Keep the route on the map", style = Odo.type.bodyLarge, color = Odo.colors.text)
                Text("Off: only the start and end places are saved.", style = Odo.type.bodySmall, color = Odo.colors.muted)
            }
            Switch(routes, settings::setKeepRoutes)
        }
        SectionTitle("Backup", Modifier.padding(top = 8.dp))
        Text(
            "Your data is on this phone, and in the Google backup of your phone if you use that. Save your own backup now and then, for example in Google Drive. Restoring only adds what is missing. Parking photos are not in the backup.",
            style = Odo.type.bodyMedium, color = Odo.colors.muted,
        )
        QuietButton("Save backup", { saver.launch("Odo backup ${LocalDate.now()}.json") }, Modifier.fillMaxWidth(), Icons.Rounded.SaveAlt)
        QuietButton("Restore backup", { opener.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), Icons.Rounded.Restore)
        Text(
            "Odo ${BuildConfig.VERSION_NAME} · Maps by OpenFreeMap, © OpenMapTiles, data from OpenStreetMap · Vehicle data by RDW",
            Modifier.padding(top = 12.dp), style = Odo.type.bodySmall, color = Odo.colors.muted,
        )
    }
}
