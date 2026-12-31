package app.odo.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect

@Stable
class LocationAccess(private val model: OdoViewModel) {
    var ready by mutableStateOf(isReady())
        private set
    internal var launch: () -> Unit = {}
    private var waiting: (() -> Unit)? = null

    fun ask(then: () -> Unit) {
        refresh()
        if (model.app.locations.precise()) {
            then()
        } else {
            waiting = then
            launch()
        }
    }

    fun fix(context: Context, then: () -> Unit) {
        if (model.app.locations.precise() && !model.app.locations.switchedOn()) {
            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        } else {
            ask(then)
        }
    }

    fun refresh() {
        ready = isReady()
    }

    internal fun answered() {
        refresh()
        waiting?.invoke()
        waiting = null
        if (!model.app.locations.allowed()) {
            model.say("Without location, Odo cannot fill in places. Allow it in the settings of your phone.")
        }
    }

    private fun isReady() = model.app.locations.precise() && model.app.locations.switchedOn()
}

@Composable
fun rememberLocationAccess(model: OdoViewModel): LocationAccess {
    val access = remember(model) { LocationAccess(model) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { access.answered() }
    access.launch = {
        val wanted = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) wanted += Manifest.permission.POST_NOTIFICATIONS
        launcher.launch(wanted.toTypedArray())
    }
    LifecycleResumeEffect(model) {
        access.refresh()
        onPauseOrDispose { }
    }
    return access
}
