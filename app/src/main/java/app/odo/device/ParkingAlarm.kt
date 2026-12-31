package app.odo.device

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import app.odo.OdoApp
import app.odo.data.OdoDatabase
import app.odo.data.ParkingSpot
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

object ParkingAlarm {
    private const val WARNING_MILLIS = 10 * 60_000L

    fun set(context: Context, spot: ParkingSpot) {
        val end = spot.timerEnd?.takeIf { it > System.currentTimeMillis() } ?: return
        val at = (end - WARNING_MILLIS).takeIf { it > System.currentTimeMillis() } ?: end
        val manager = context.getSystemService(AlarmManager::class.java)
        val alarm = intent(context, spot.id, end)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm)
        }
    }

    fun cancel(context: Context, spotId: String) =
        context.getSystemService(AlarmManager::class.java).cancel(intent(context, spotId, 0))

    suspend fun clear(context: Context, db: OdoDatabase, carId: String) =
        db.parking().withTimer().filter { it.carId == carId }.forEach { spot ->
            cancel(context, spot.id)
            db.parking().save(spot.copy(timerEnd = null))
        }

    private fun intent(context: Context, spotId: String, end: Long) = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, ParkingAlarmReceiver::class.java)
            .setData(Uri.fromParts("odo-spot", spotId, null))
            .putExtra(ParkingAlarmReceiver.EXTRA_END, end),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

class ParkingAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(intent.getLongExtra(EXTRA_END, 0)))
        Notifications.parking(context, "It ends at $time. Tap to find your car.")
    }

    companion object {
        const val EXTRA_END = "end"
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as OdoApp
        val pending = goAsync()
        app.scope.launch {
            try {
                app.db.parking().withTimer().forEach { ParkingAlarm.set(app, it) }
            } finally {
                pending.finish()
            }
        }
    }
}
