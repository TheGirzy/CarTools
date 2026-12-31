package app.odo.device

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import app.odo.logic.GpsFix
import app.odo.logic.LatLon
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withTimeoutOrNull

class LocationReader(private val context: Context) {
    private val manager = context.getSystemService(LocationManager::class.java)

    fun allowed(): Boolean = granted(Manifest.permission.ACCESS_FINE_LOCATION) || granted(Manifest.permission.ACCESS_COARSE_LOCATION)

    fun precise(): Boolean = granted(Manifest.permission.ACCESS_FINE_LOCATION)

    fun switchedOn(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        manager.isLocationEnabled
    } else {
        manager.getProviders(true).any { it != LocationManager.PASSIVE_PROVIDER }
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun providers(): List<String> {
        val available = manager.allProviders
        val fused = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && LocationManager.FUSED_PROVIDER in available
        val wanted = if (fused) {
            listOf(LocationManager.FUSED_PROVIDER)
        } else {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        }
        return wanted.filter { it in available }
    }

    @SuppressLint("MissingPermission")
    fun updates(intervalMillis: Long): Flow<GpsFix> = callbackFlow {
        if (!allowed()) {
            close()
            return@callbackFlow
        }
        val listener = LocationListenerCompat { trySend(it.toFix()) }
        val request = LocationRequestCompat.Builder(intervalMillis)
            .setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY)
            .setMinUpdateIntervalMillis(intervalMillis / 2)
            .build()
        providers().forEach { provider ->
            runCatching { LocationManagerCompat.requestLocationUpdates(manager, provider, request, listener, Looper.getMainLooper()) }
        }
        awaitClose { LocationManagerCompat.removeUpdates(manager, listener) }
    }

    suspend fun current(timeoutMillis: Long = 12_000): LatLon? {
        if (!allowed()) return null
        var best: GpsFix? = null
        val sharp = withTimeoutOrNull(timeoutMillis) {
            updates(500)
                .onEach { fix -> if (fix.accuracy < (best?.accuracy ?: Float.MAX_VALUE)) best = fix }
                .firstOrNullSafe { it.accuracy <= GOOD_ACCURACY_METERS }
        }
        return (sharp ?: best)?.at
    }

    private suspend fun Flow<GpsFix>.firstOrNullSafe(match: (GpsFix) -> Boolean): GpsFix? =
        runCatching { first { match(it) } }.getOrElse { if (it is NoSuchElementException) null else throw it }

    private fun Location.toFix() = GpsFix(LatLon(latitude, longitude), if (hasAccuracy()) accuracy else 100f, time)

    private companion object {
        const val GOOD_ACCURACY_METERS = 30f
    }
}
