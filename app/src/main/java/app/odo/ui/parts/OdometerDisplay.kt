package app.odo.ui.parts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import app.odo.ui.theme.Odo

@Composable
fun OdometerDisplay(value: Int, modifier: Modifier = Modifier) {
    val digits = value.toString().padStart(6, '0')
    val firstReal = digits.length - value.toString().length
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f))) {
        Row(
            modifier.clearAndSetSemantics { contentDescription = "Mileage $value kilometers" },
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            digits.forEachIndexed { index, digit -> Drum(digit, index < firstReal) }
            Spacer(Modifier.width(5.dp))
            Text("km", style = Odo.type.titleMedium, color = Odo.colors.muted)
        }
    }
}

@Composable
private fun Drum(digit: Char, leading: Boolean) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        Modifier
            .width(33.dp)
            .height(46.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF08090C), Color(0xFF2A2D38), Color(0xFF08090C))))
            .border(2.dp, if (Odo.colors.dark) Odo.colors.outline else Color(0xFF14151A), shape),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            digit,
            transitionSpec = {
                (slideInVertically(tween(450)) { it } togetherWith slideOutVertically(tween(450)) { -it })
                    .using(SizeTransform(clip = false))
            },
            label = "digit",
        ) {
            Text(
                it.toString(),
                style = Odo.type.headlineLarge,
                color = if (leading) Color(0xFF8A8E9E) else Color(0xFFF7F4EC),
            )
        }
    }
}
