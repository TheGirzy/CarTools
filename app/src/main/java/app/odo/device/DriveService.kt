package app.odo.device

import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import app.odo.OdoApp
import app.odo.logic.LatLon
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class DriveService : LifecycleService() {
    private var tracking: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        val started = runCatching {
            ServiceCompat.startForeground(this, Notifications.DRIVE_ID, Notifications.drive(this, null, 0), type)
        }.isSuccess
        if (!started) {
            Notifications.paused(this)
            stopSelf()
            return START_NOT_STICKY
        }
        if (tracking == null) tracking = track()
        return START_STICKY
    }

    private fun track() = lifecycleScope.launch {
        val app = application as OdoApp
        launch {
            app.drives.active.distinctUntilChanged { old, new ->
                old?.stoppedAt == new?.stoppedAt && old?.type == new?.type && km(old?.gpsMeters) == km(new?.gpsMeters)
            }.collect { drive ->
                if (drive == null || drive.stoppedAt != null) {
                    stopSelf()
                } else {
                    Notifications.show(this@DriveService, Notifications.DRIVE_ID, Notifications.drive(this@DriveService, drive.type, km(drive.gpsMeters)))
                }
            }
        }
        launch {
            app.drives.active.map { drive -> drive?.startLat?.takeIf { drive.startAddress == null }?.let { lat -> drive.startLon?.let { LatLon(lat, it) } } }
                .distinctUntilChanged()
                .collectLatest { start ->
                    if (start == null) return@collectLatest
                    delay(ADDRESS_DELAY_MILLIS)
                    app.addresses.describe(start)?.let { app.drives.setStartPlace(start, it) }
                }
        }
        app.locations.updates(UPDATE_MILLIS).collect { fix ->
            app.drives.addFix(fix)
        }
    }

    private fun km(meters: Double?) = ((meters ?: 0.0) / 1000).toInt()

    companion object {
        private const val UPDATE_MILLIS = 2_000L
        private const val ADDRESS_DELAY_MILLIS = 4_000L

        fun start(context: Context) {
            val app = context.applicationContext as OdoApp
            if (!app.locations.allowed()) return
            runCatching { ContextCompat.startForegroundService(context, Intent(context, DriveService::class.java)) }
        }
    }
}
