package app.odo.ui.finder

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.odo.data.Car
import app.odo.data.ParkingSpot
import app.odo.logic.toDay
import app.odo.ui.OdoViewModel
import app.odo.ui.parts.Field
import app.odo.ui.parts.Pill
import app.odo.ui.parts.QuietButton
import app.odo.ui.parts.SectionTitle
import app.odo.ui.parts.Sheet
import app.odo.ui.parts.ToyButton
import app.odo.ui.parts.day
import app.odo.ui.parts.time
import app.odo.ui.theme.Odo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val SAMPLE_EDGE = 1000

@Composable
fun SpotSheet(model: OdoViewModel, car: Car, spot: ParkingSpot, older: List<ParkingSpot>, onPhoto: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var note by remember(spot.id) { mutableStateOf(spot.note) }
    val picture by produceState<ImageBitmap?>(null, spot.photo) {
        value = spot.photo?.let { withContext(Dispatchers.IO) { readPhoto(photoFile(context, it)) } }
    }

    Sheet("Parking details", onDismiss) {
        picture?.let {
            Image(it, "Photo of the parking spot", Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
        }
        Field(note, { note = it }, "Note, for example level 2, spot 114")
        if (note.trim() != spot.note) {
            ToyButton("Save note", { model.updateSpot(spot.copy(note = note.trim())) }, Modifier.fillMaxWidth())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuietButton(
                if (spot.photo == null) "Photo" else "New photo",
                onPhoto,
                Modifier.weight(1f), Icons.Rounded.PhotoCamera,
            )
            QuietButton(
                "Share",
                {
                    val link = "https://www.google.com/maps/search/?api=1&query=${spot.lat},${spot.lon}"
                    val text = listOfNotNull("${car.name} is parked here", spot.address, spot.note.ifBlank { null }, link).joinToString("\n")
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share the parking spot"))
                },
                Modifier.weight(1f), Icons.Rounded.IosShare,
            )
        }
        SectionTitle("Parking timer")
        val running = spot.timerEnd?.takeIf { it > System.currentTimeMillis() }
        if (running != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ends at ${time(running)}. Odo warns you about 10 minutes before.", Modifier.weight(1f), style = Odo.type.bodyMedium, color = Odo.colors.text)
                IconButton({ model.updateSpot(spot.copy(timerEnd = null)) }) { Icon(Icons.Rounded.Close, "Stop the timer", tint = Odo.colors.text) }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30 to "30 min", 60 to "1 h", 120 to "2 h", 240 to "4 h").forEach { (minutes, label) ->
                    Pill(label, false, { model.updateSpot(spot.copy(timerEnd = System.currentTimeMillis() + minutes * 60_000L)) })
                }
            }
        }
        if (older.isNotEmpty()) {
            SectionTitle("Earlier spots")
            older.take(10).forEach { old ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(old.address ?: "Unknown address", style = Odo.type.bodyMedium, color = Odo.colors.text)
                        Text("${day(old.time.toDay())}, ${time(old.time)}", style = Odo.type.bodySmall, color = Odo.colors.muted)
                    }
                    IconButton({ model.deleteSpot(old) }) { Icon(Icons.Rounded.Close, "Forget this spot", tint = Odo.colors.muted) }
                }
            }
        }
    }
}

fun photoFile(context: Context, name: String): File = File(File(context.filesDir, "photos").apply { mkdirs() }, name)

private fun readPhoto(file: File): ImageBitmap? {
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, size)
    val options = BitmapFactory.Options().apply { inSampleSize = (maxOf(size.outWidth, size.outHeight) / SAMPLE_EDGE).coerceAtLeast(1) }
    return BitmapFactory.decodeFile(file.path, options)?.asImageBitmap()
}
