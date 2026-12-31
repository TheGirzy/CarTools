package app.odo.device

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import app.odo.OdoApp
import kotlinx.coroutines.launch

data class PairedDevice(val name: String, val address: String)

fun bluetoothAllowed(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission")
fun pairedDevices(context: Context): List<PairedDevice> {
    if (!bluetoothAllowed(context)) return emptyList()
    val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return emptyList()
    return runCatching { adapter.bondedDevices.map { PairedDevice(it.name ?: it.address, it.address) } }
        .getOrDefault(emptyList())
        .sortedBy { it.name }
}

class CarBluetoothReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val connected = when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> true
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> false
            else -> return
        }
        val address = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)?.address ?: return
        val app = context.applicationContext as OdoApp
        val pending = goAsync()
        app.scope.launch {
            try {
                val car = app.db.cars().all().find { it.bluetoothAddress == address } ?: return@launch
                val drive = app.drives.current()
                when {
                    connected && drive == null -> Notifications.carConnected(context, car.id, car.name)
                    !connected && drive?.carId == car.id && drive.stoppedAt == null -> Notifications.carDisconnected(context, car.name)
                    !connected && drive == null -> Notifications.clearBluetooth(context)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
