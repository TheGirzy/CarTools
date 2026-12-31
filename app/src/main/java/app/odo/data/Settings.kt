package app.odo.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeChoice { DARK, LIGHT, SYSTEM }

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _carId = MutableStateFlow(prefs.getString("carId", null))
    val carId: StateFlow<String?> = _carId

    private val _theme = MutableStateFlow(
        ThemeChoice.entries.find { it.name == prefs.getString("theme", null) } ?: ThemeChoice.DARK,
    )
    val theme: StateFlow<ThemeChoice> = _theme

    private val _driverName = MutableStateFlow(prefs.getString("driverName", "").orEmpty())
    val driverName: StateFlow<String> = _driverName

    private val _keepRoutes = MutableStateFlow(prefs.getBoolean("keepRoutes", true))
    val keepRoutes: StateFlow<Boolean> = _keepRoutes

    fun selectCar(id: String?) {
        prefs.edit { putString("carId", id) }
        _carId.value = id
    }

    fun setTheme(choice: ThemeChoice) {
        prefs.edit { putString("theme", choice.name) }
        _theme.value = choice
    }

    fun setDriverName(name: String) {
        prefs.edit { putString("driverName", name) }
        _driverName.value = name
    }

    fun setKeepRoutes(keep: Boolean) {
        prefs.edit { putBoolean("keepRoutes", keep) }
        _keepRoutes.value = keep
    }
}
