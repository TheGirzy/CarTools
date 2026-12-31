package app.odo.ui.parts

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.odo.data.TripType
import app.odo.ui.theme.Odo

private val CardShape = RoundedCornerShape(22.dp)
private val ButtonShape = RoundedCornerShape(18.dp)
private val LipHeight = 5.dp

@Composable
fun ToyCard(
    modifier: Modifier = Modifier,
    color: Color = Odo.colors.card,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.background(Odo.colors.lip, CardShape).padding(bottom = 4.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(color)
                .border(2.dp, Odo.colors.outline, CardShape)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(padding),
            content = content,
        )
    }
}

@Composable
fun ToyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color = Odo.colors.brand,
    lip: Color = Odo.colors.brandLip,
    enabled: Boolean = true,
    tall: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val drop by animateDpAsState(if (pressed) LipHeight else 0.dp, label = "press")
    val fill = if (enabled) color else Odo.colors.raised
    val ink = if (enabled) Odo.colors.onBright else Odo.colors.muted
    Box(modifier.background(if (enabled) lip else Odo.colors.lip, ButtonShape).padding(bottom = LipHeight)) {
        Row(
            Modifier
                .fillMaxWidth()
                .offset(y = drop)
                .clip(ButtonShape)
                .background(fill)
                .then(if (Odo.colors.dark) Modifier else Modifier.border(2.dp, Odo.colors.outline, ButtonShape))
                .clickable(interaction, null, enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = if (tall) 68.dp else 52.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, null, Modifier.size(if (tall) 28.dp else 22.dp), tint = ink)
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text,
                style = if (tall) Odo.type.titleLarge else Odo.type.labelLarge,
                color = ink,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, tint: Color = Odo.colors.text) {
    Row(
        modifier
            .clip(ButtonShape)
            .background(Odo.colors.raised)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp), tint = tint)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Odo.type.titleSmall, color = tint, textAlign = TextAlign.Center)
    }
}

@Composable
fun <T> ChoiceRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(ButtonShape)
            .background(Odo.colors.raised)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { option ->
            val active = option == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (active) Odo.colors.brand else Color.Transparent)
                    .selectable(active, role = Role.Tab) { onSelect(option) }
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(option),
                    style = Odo.type.labelMedium,
                    color = if (active) Odo.colors.onBright else Odo.colors.text,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun Pill(text: String, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .clip(shape)
            .background(if (active) Odo.colors.brand else Odo.colors.raised)
            .selectable(active, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Odo.type.labelMedium, color = if (active) Odo.colors.onBright else Odo.colors.text)
    }
}

val TripType.label: String get() = if (this == TripType.BUSINESS) "Business" else "Private"
val TripType.icon: ImageVector get() = if (this == TripType.BUSINESS) Icons.Rounded.BusinessCenter else Icons.Rounded.Home

@Composable
fun TypeBadge(type: TripType, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(10.dp)).background(Odo.colors.of(type)).padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(type.icon, null, Modifier.size(15.dp), tint = Odo.colors.onBright)
        Spacer(Modifier.width(5.dp))
        Text(type.label, style = Odo.type.labelMedium, color = Odo.colors.onBright)
    }
}

@Composable
fun TypeChooser(selected: TripType, onSelect: (TripType) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TripType.entries.forEach { type ->
            val active = type == selected
            Row(
                Modifier
                    .weight(1f)
                    .clip(ButtonShape)
                    .background(if (active) Odo.colors.of(type) else Odo.colors.raised)
                    .selectable(active, role = Role.RadioButton) { onSelect(type) }
                    .heightIn(min = 52.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val ink = if (active) Odo.colors.onBright else Odo.colors.muted
                Icon(type.icon, null, Modifier.size(20.dp), tint = ink)
                Spacer(Modifier.width(8.dp))
                Text(type.label, style = Odo.type.labelLarge, color = ink)
            }
        }
    }
}

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    number: Boolean = false,
    decimal: Boolean = false,
    capitals: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    placeholder: String? = null,
    error: String? = null,
    suffix: String? = null,
    singleLine: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { text ->
            onChange(
                when {
                    number -> text.filter(Char::isDigit).take(7)
                    decimal -> text.filter { it.isDigit() || it == '.' || it == ',' }.take(9)
                    else -> text.take(300)
                },
            )
        },
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = Odo.colors.muted) } },
        supportingText = error?.let { { Text(it) } },
        isError = error != null,
        suffix = suffix?.let { { Text(it, color = Odo.colors.muted) } },
        trailingIcon = trailing,
        singleLine = singleLine,
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(
            capitalization = capitals,
            keyboardType = if (number) KeyboardType.Number else if (decimal) KeyboardType.Decimal else KeyboardType.Text,
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Odo.colors.brand,
            focusedLabelColor = if (Odo.colors.dark) Odo.colors.brand else Odo.colors.text,
            cursorColor = Odo.colors.text,
            unfocusedBorderColor = Odo.colors.outline,
        ),
    )
}

@Composable
fun PageTitle(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Odo.colors.text) }
            Spacer(Modifier.width(4.dp))
        }
        Text(title, Modifier.weight(1f).semantics { heading() }, style = Odo.type.headlineMedium, color = Odo.colors.text)
        actions()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.semantics { heading() }, style = Odo.type.titleMedium, color = Odo.colors.text)
}

@Composable
fun InfoLine(icon: ImageVector, title: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(22.dp), tint = Odo.colors.muted)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = Odo.type.bodySmall, color = Odo.colors.muted)
            Text(value, style = Odo.type.bodyLarge, color = Odo.colors.text)
        }
    }
}

@Composable
fun EmptyNote(title: String, text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = Odo.type.titleMedium, color = Odo.colors.text, textAlign = TextAlign.Center)
        Spacer(Modifier.size(6.dp))
        Text(text, style = Odo.type.bodyMedium, color = Odo.colors.muted, textAlign = TextAlign.Center)
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, danger: Boolean = false) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onConfirm) {
                Text(confirm, color = if (danger) Odo.colors.danger else Odo.colors.text, style = Odo.type.labelLarge)
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Go back", color = Odo.colors.muted, style = Odo.type.labelLarge) } },
        shape = CardShape,
    )
}

@Composable
fun Plate(text: String, modifier: Modifier = Modifier) {
    if (text.isBlank()) return
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier
            .clip(shape)
            .background(Color(0xFFFFC629))
            .border(BorderStroke(1.5.dp, Color(0xFF14151A)), shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.background(Color(0xFF1F5FBF)).padding(horizontal = 5.dp, vertical = 5.dp)) {
            Text("NL", style = Odo.type.labelSmall, color = Color.White)
        }
        Text(
            prettyPlate(text),
            Modifier.padding(horizontal = 8.dp),
            style = Odo.type.titleSmall,
            color = Color(0xFF14151A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

val PagePadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
