package app.odo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.odo.R
import app.odo.data.ThemeChoice
import app.odo.data.TripType

@Immutable
data class OdoColors(
    val dark: Boolean,
    val background: Color,
    val card: Color,
    val raised: Color,
    val outline: Color,
    val lip: Color,
    val text: Color,
    val muted: Color,
    val brand: Color,
    val brandLip: Color,
    val onBright: Color,
    val business: Color,
    val businessLip: Color,
    val privateTrip: Color,
    val privateLip: Color,
    val good: Color,
    val danger: Color,
    val sky: Color,
    val hill: Color,
    val road: Color,
) {
    fun of(type: TripType) = if (type == TripType.BUSINESS) business else privateTrip
    fun lipOf(type: TripType) = if (type == TripType.BUSINESS) businessLip else privateLip
}

private val Dark = OdoColors(
    dark = true,
    background = Color(0xFF16171D),
    card = Color(0xFF1E2029),
    raised = Color(0xFF2B2E3B),
    outline = Color(0xFF3A3E4D),
    lip = Color(0xFF0C0D11),
    text = Color(0xFFF7F4EC),
    muted = Color(0xFFABAEBD),
    brand = Color(0xFFFFC629),
    brandLip = Color(0xFFB98A0D),
    onBright = Color(0xFF14151A),
    business = Color(0xFF2F8FE0),
    businessLip = Color(0xFF1B5F9C),
    privateTrip = Color(0xFFE8703A),
    privateLip = Color(0xFFA34619),
    good = Color(0xFF4CC38A),
    danger = Color(0xFFFF6B6B),
    sky = Color(0xFF232A45),
    hill = Color(0xFF2F3B5E),
    road = Color(0xFF3A3E4D),
)

private val Light = OdoColors(
    dark = false,
    background = Color(0xFFFFF8E8),
    card = Color(0xFFFFFFFF),
    raised = Color(0xFFF3EDDD),
    outline = Color(0xFF24262F),
    lip = Color(0xFF24262F),
    text = Color(0xFF1B1D25),
    muted = Color(0xFF5E6170),
    brand = Color(0xFFFFC629),
    brandLip = Color(0xFF24262F),
    onBright = Color(0xFF14151A),
    business = Color(0xFF4A9FE8),
    businessLip = Color(0xFF24262F),
    privateTrip = Color(0xFFF0824F),
    privateLip = Color(0xFF24262F),
    good = Color(0xFF1C7F50),
    danger = Color(0xFFC4313A),
    sky = Color(0xFFBFE6FF),
    hill = Color(0xFF9BD48C),
    road = Color(0xFF6A6E7D),
)

val LocalOdoColors = staticCompositionLocalOf { Dark }

val Rubik = FontFamily(Font(R.font.rubik_regular, FontWeight.Normal), Font(R.font.rubik_bold, FontWeight.Bold))

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Rubik, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

private val OdoTypography = Typography(
    displayLarge = style(44, 50, FontWeight.Bold),
    displayMedium = style(38, 44, FontWeight.Bold),
    displaySmall = style(32, 38, FontWeight.Bold),
    headlineLarge = style(28, 34, FontWeight.Bold),
    headlineMedium = style(26, 32, FontWeight.Bold),
    headlineSmall = style(22, 28, FontWeight.Bold),
    titleLarge = style(20, 26, FontWeight.Bold),
    titleMedium = style(17, 23, FontWeight.Bold),
    titleSmall = style(15, 20, FontWeight.Bold),
    bodyLarge = style(16, 23),
    bodyMedium = style(15, 21),
    bodySmall = style(13, 18),
    labelLarge = style(16, 20, FontWeight.Bold),
    labelMedium = style(13, 17, FontWeight.Bold),
    labelSmall = style(12, 16, FontWeight.Bold),
)

object Odo {
    val colors: OdoColors
        @Composable @ReadOnlyComposable get() = LocalOdoColors.current
    val type: Typography
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography
}

@Composable
fun isDark(choice: ThemeChoice): Boolean = when (choice) {
    ThemeChoice.DARK -> true
    ThemeChoice.LIGHT -> false
    ThemeChoice.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun OdoTheme(dark: Boolean, content: @Composable () -> Unit) {
    val odo = if (dark) Dark else Light
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = odo.brand,
        onPrimary = odo.onBright,
        primaryContainer = odo.brand,
        onPrimaryContainer = odo.onBright,
        secondary = odo.business,
        onSecondary = odo.onBright,
        secondaryContainer = odo.raised,
        onSecondaryContainer = odo.text,
        background = odo.background,
        onBackground = odo.text,
        surface = odo.card,
        onSurface = odo.text,
        onSurfaceVariant = odo.muted,
        surfaceVariant = odo.raised,
        surfaceContainerLowest = odo.background,
        surfaceContainerLow = odo.card,
        surfaceContainer = odo.card,
        surfaceContainerHigh = odo.card,
        surfaceContainerHighest = odo.raised,
        surfaceTint = odo.card,
        outline = odo.outline,
        outlineVariant = odo.outline,
        error = odo.danger,
        inverseSurface = odo.text,
        inverseOnSurface = odo.background,
        inversePrimary = if (dark) Color(0xFF7A5600) else odo.brand,
    )
    CompositionLocalProvider(LocalOdoColors provides odo) {
        MaterialTheme(colorScheme = scheme, typography = OdoTypography, content = content)
    }
}
