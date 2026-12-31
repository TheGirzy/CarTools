package app.odo.device

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.odo.MainActivity
import app.odo.R
import app.odo.data.TripType

object Notifications {
    const val DRIVE_ID = 1
    private const val BLUETOOTH_ID = 2
    private const val PARKING_ID = 3
    private const val CARE_ID = 4
    private const val DRIVE_CHANNEL = "drive"
    private const val HINT_CHANNEL = "hints"
    private const val REMINDER_CHANNEL = "reminders"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(DRIVE_CHANNEL, "Current drive", NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(HINT_CHANNEL, "Start and stop hints", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(REMINDER_CHANNEL, "Parking and car care", NotificationManager.IMPORTANCE_HIGH),
            ),
        )
    }

    fun drive(context: Context, type: TripType?, km: Int): Notification {
        val kind = when (type) {
            TripType.BUSINESS -> "Business drive"
            TripType.PRIVATE -> "Private drive"
            null -> "Drive"
        }
        return NotificationCompat.Builder(context, DRIVE_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("$kind in progress")
            .setContentText("$km km by GPS. Tap when you arrive.")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open(context, MainActivity.ACTION_HOME))
            .addAction(0, "Stop drive", open(context, MainActivity.ACTION_STOP))
            .build()
    }

    fun paused(context: Context) = show(
        context, DRIVE_ID,
        hint(context, HINT_CHANNEL, "Your drive is paused", "Tap to go on recording the route.", open(context, MainActivity.ACTION_HOME)).build(),
    )

    fun carConnected(context: Context, carId: String, carName: String) = show(
        context, BLUETOOTH_ID,
        hint(context, HINT_CHANNEL, "Hi, $carName!", "Do you want to start a drive?", open(context, MainActivity.ACTION_START, carId))
            .addAction(0, "Business", open(context, MainActivity.ACTION_START_BUSINESS, carId))
            .addAction(0, "Private", open(context, MainActivity.ACTION_START_PRIVATE, carId))
            .build(),
    )

    fun carDisconnected(context: Context, carName: String) = show(
        context, BLUETOOTH_ID,
        hint(context, HINT_CHANNEL, "Arrived with $carName?", "Tap to stop the drive and enter the mileage.", open(context, MainActivity.ACTION_STOP)).build(),
    )

    fun clearBluetooth(context: Context) = NotificationManagerCompat.from(context).cancel(BLUETOOTH_ID)

    fun parking(context: Context, text: String) = show(
        context, PARKING_ID,
        hint(context, REMINDER_CHANNEL, "Your parking time ends soon", text, open(context, MainActivity.ACTION_FIND)).build(),
    )

    fun care(context: Context, text: String) = show(
        context, CARE_ID,
        hint(context, REMINDER_CHANNEL, "Your car needs attention", text, open(context, MainActivity.ACTION_HOME)).build(),
    )

    fun show(context: Context, id: Int, notification: Notification) {
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (allowed) NotificationManagerCompat.from(context).notify(id, notification)
    }

    private fun hint(context: Context, channel: String, title: String, text: String, tap: PendingIntent) =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(tap)

    private fun open(context: Context, action: String, carId: String? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).setAction(action).putExtra(MainActivity.EXTRA_CAR, carId)
        return PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
