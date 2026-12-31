package app.odo.transfer

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream

data class ExportFile(val name: String, val mime: String, val write: (OutputStream) -> Unit)

object FileShare {
    const val MAX_BACKUP_BYTES = 30 * 1024 * 1024
    private const val MAX_IMPORT_BYTES = 20 * 1024 * 1024

    suspend fun save(context: Context, target: Uri, export: ExportFile) = withContext(Dispatchers.IO) {
        checkNotNull(context.contentResolver.openOutputStream(target, "wt")) { "The file could not be opened." }.use(export.write)
    }

    suspend fun shareIntent(context: Context, export: ExportFile): Intent {
        val uri = withContext(Dispatchers.IO) {
            val folder = File(context.cacheDir, "exports").apply {
                deleteRecursively()
                mkdirs()
            }
            val file = File(folder, export.name)
            file.outputStream().use(export.write)
            FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        }
        val send = Intent(Intent.ACTION_SEND)
            .setType(export.mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, export.name.substringBeforeLast('.'))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        return Intent.createChooser(send, "Share ${export.name}")
    }

    suspend fun read(context: Context, source: Uri, limit: Int = MAX_IMPORT_BYTES): String = withContext(Dispatchers.IO) {
        val bytes = checkNotNull(context.contentResolver.openInputStream(source)) { "The file could not be opened." }.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                out.write(buffer, 0, count)
                require(out.size() <= limit) { "This file is too large." }
            }
            out.toByteArray()
        }
        bytes.toString(Charsets.UTF_8)
    }
}
