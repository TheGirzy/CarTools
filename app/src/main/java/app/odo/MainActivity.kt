package app.odo

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.odo.data.TripType
import app.odo.ui.OdoRoot
import app.odo.ui.OdoViewModel
import app.odo.ui.Request
import app.odo.ui.theme.OdoTheme
import app.odo.ui.theme.isDark

class MainActivity : ComponentActivity() {
    private val model: OdoViewModel by viewModels {
        viewModelFactory { initializer { OdoViewModel(application as OdoApp) } }
    }
    private var request by mutableStateOf<Request?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) request = intent.toRequest()
        setContent {
            val choice by model.app.settings.theme.collectAsStateWithLifecycle()
            val dark = isDark(choice)
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(style, style)
            }
            OdoTheme(dark) { OdoRoot(model, request) { request = null } }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        request = intent.toRequest()
    }

    private fun Intent.toRequest(): Request? {
        if (flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
        val carId = getStringExtra(EXTRA_CAR)
        return when (action) {
            ACTION_START -> Request.Start(carId, null)
            ACTION_START_BUSINESS -> Request.Start(carId, TripType.BUSINESS)
            ACTION_START_PRIVATE -> Request.Start(carId, TripType.PRIVATE)
            ACTION_STOP -> Request.Stop
            ACTION_FIND -> Request.Find
            ACTION_HOME -> Request.Home
            else -> null
        }
    }

    companion object {
        const val ACTION_HOME = "app.odo.HOME"
        const val ACTION_START = "app.odo.START"
        const val ACTION_START_BUSINESS = "app.odo.START_BUSINESS"
        const val ACTION_START_PRIVATE = "app.odo.START_PRIVATE"
        const val ACTION_STOP = "app.odo.STOP"
        const val ACTION_FIND = "app.odo.FIND_CAR"
        const val EXTRA_CAR = "car"
    }
}
