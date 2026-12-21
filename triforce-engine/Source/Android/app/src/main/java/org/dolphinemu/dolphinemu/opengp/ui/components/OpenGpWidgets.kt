package org.dolphinemu.dolphinemu.opengp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.dolphinemu.dolphinemu.opengp.model.NoticeKind
import org.dolphinemu.dolphinemu.opengp.model.NoticeMessage
import org.dolphinemu.dolphinemu.opengp.ui.theme.OpenGpPalette
import kotlin.math.roundToInt

enum class ButtonKind { Quiet, Primary, Danger }

@Composable
fun OpenGpPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Quiet,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val tagged = if (testTag != null) modifier.testTag(testTag) else modifier
    when (kind) {
        ButtonKind.Primary -> {
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OpenGpPalette.Navy,
                    contentColor = OpenGpPalette.InkOnNavy,
                    disabledContainerColor = OpenGpPalette.CreamSoft,
                    disabledContentColor = OpenGpPalette.Faint
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                modifier = tagged.minimumInteractiveComponentSize()
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        ButtonKind.Danger -> {
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OpenGpPalette.Red,
                    contentColor = OpenGpPalette.InkOnNavy
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                modifier = tagged.minimumInteractiveComponentSize()
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        ButtonKind.Quiet -> {
            OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, OpenGpPalette.Line),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = OpenGpPalette.CreamCard,
                    contentColor = OpenGpPalette.Navy,
                    disabledContainerColor = OpenGpPalette.CreamSoft,
                    disabledContentColor = OpenGpPalette.Faint
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = tagged.minimumInteractiveComponentSize()
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun OpenGpBigButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Quiet,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val tagged = if (testTag != null) modifier.testTag(testTag) else modifier
    val bg = when (kind) {
        ButtonKind.Primary -> OpenGpPalette.Navy
        ButtonKind.Danger -> OpenGpPalette.Red
        ButtonKind.Quiet -> OpenGpPalette.CreamCard
    }
    val fg = when (kind) {
        ButtonKind.Primary -> OpenGpPalette.InkOnNavy
        ButtonKind.Danger -> OpenGpPalette.InkOnNavy
        ButtonKind.Quiet -> OpenGpPalette.Navy
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        border = if (kind == ButtonKind.Quiet) BorderStroke(1.dp, OpenGpPalette.Line) else null,
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = fg,
            disabledContainerColor = OpenGpPalette.CreamSoft,
            disabledContentColor = OpenGpPalette.Faint
        ),
        modifier = tagged
            .fillMaxWidth()
            .height(50.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun OpenGpSectionHeader(
    title: String,
    note: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = OpenGpPalette.Navy
        )
        if (!note.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = OpenGpPalette.Dim
            )
        }
    }
}

@Composable
fun OpenGpInfoBox(
    message: String,
    isProblem: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accent = if (isProblem) OpenGpPalette.Red else OpenGpPalette.Navy
    Surface(
        color = accent.copy(alpha = 0.08f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isProblem) Icons.Rounded.Warning else Icons.Rounded.Info,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = OpenGpPalette.Ink
            )
        }
    }
}

@Composable
fun OpenGpSettingToggleRow(
    label: String,
    help: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val mod = if (testTag != null) Modifier.testTag(testTag) else Modifier
    Surface(
        color = OpenGpPalette.CreamCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, OpenGpPalette.Line),
        modifier = mod
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (enabled) OpenGpPalette.Ink else OpenGpPalette.Faint
                )
                if (help.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = help,
                        style = MaterialTheme.typography.bodySmall,
                        color = OpenGpPalette.Dim
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = if (enabled) onCheckedChange else null,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = OpenGpPalette.InkOnNavy,
                    checkedTrackColor = OpenGpPalette.Navy,
                    uncheckedThumbColor = OpenGpPalette.Navy,
                    uncheckedTrackColor = OpenGpPalette.CreamSoft,
                    uncheckedBorderColor = OpenGpPalette.Line
                )
            )
        }
    }
}

@Composable
fun OpenGpSettingSliderRow(
    label: String,
    help: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    valueText: String,
    onValueChange: (Float) -> Unit
) {
    Surface(
        color = OpenGpPalette.CreamCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, OpenGpPalette.Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Ink)
                Text(
                    valueText,
                    style = MaterialTheme.typography.labelLarge,
                    color = OpenGpPalette.Navy
                )
            }
            if (help.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(help, style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Dim)
            }
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = { raw ->
                    val snapped = ((raw / step).roundToInt() * step)
                        .coerceIn(valueRange.start, valueRange.endInclusive)
                    onValueChange(snapped)
                },
                valueRange = valueRange,
                colors = SliderDefaults.colors(
                    thumbColor = OpenGpPalette.Navy,
                    activeTrackColor = OpenGpPalette.Navy,
                    inactiveTrackColor = OpenGpPalette.CreamSoft
                )
            )
        }
    }
}

@Composable
fun <T> OpenGpSettingChoiceRow(
    label: String,
    help: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        color = OpenGpPalette.CreamCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, OpenGpPalette.Line),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { expanded = true }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(label, style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Ink)
                if (help.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(help, style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Dim)
                }
            }
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(OpenGpPalette.CreamSoft)
                        .border(1.dp, OpenGpPalette.Line, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = OpenGpPalette.Navy,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 150.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.ArrowDropDown,
                        contentDescription = null,
                        tint = OpenGpPalette.Navy,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    containerColor = OpenGpPalette.CreamCard
                ) {
                    options.forEach { (item, itemLabel) ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = itemLabel,
                                    fontWeight = if (itemLabel == selectedLabel) FontWeight.Bold else FontWeight.Normal,
                                    color = if (itemLabel == selectedLabel) OpenGpPalette.Navy else OpenGpPalette.Ink
                                )
                            },
                            onClick = {
                                expanded = false
                                onSelect(item)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OpenGpSettingButtonRow(
    label: String,
    help: String,
    buttonLabel: String,
    kind: ButtonKind = ButtonKind.Quiet,
    onClick: () -> Unit
) {
    Surface(
        color = OpenGpPalette.CreamCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, OpenGpPalette.Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(label, style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Ink)
                if (help.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(help, style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Dim)
                }
            }
            OpenGpPillButton(label = buttonLabel, kind = kind, onClick = onClick)
        }
    }
}

@Composable
fun OpenGpSettingValueRow(
    label: String,
    help: String,
    value: String
) {
    Surface(
        color = OpenGpPalette.CreamCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, OpenGpPalette.Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val stackVertically = maxWidth < 360.dp && value.length > 18
            if (stackVertically) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(label, style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Ink)
                    if (help.isNotBlank()) {
                        Text(help, style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Dim)
                    }
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = OpenGpPalette.Navy
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(label, style = MaterialTheme.typography.titleMedium, color = OpenGpPalette.Ink)
                        if (help.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(help, style = MaterialTheme.typography.bodySmall, color = OpenGpPalette.Dim)
                        }
                    }
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = OpenGpPalette.Navy,
                        textAlign = TextAlign.End,
                        modifier = Modifier.widthIn(max = 220.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun OpenGpDivider() {
    HorizontalDivider(
        color = OpenGpPalette.Line,
        thickness = 1.dp,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
fun OpenGpToastOverlay(
    notices: List<NoticeMessage>,
    modifier: Modifier = Modifier
) {
    if (notices.isEmpty()) return
    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        notices.forEach { notice ->
            val bg = if (notice.kind == NoticeKind.Problem) OpenGpPalette.Red else OpenGpPalette.Navy
            Surface(
                color = bg.copy(alpha = 0.96f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, OpenGpPalette.InkOnNavy.copy(alpha = 0.25f)),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(OpenGpPalette.InkOnNavy)
                    )
                    Text(
                        text = notice.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = OpenGpPalette.InkOnNavy,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun NamCamTestPattern(modifier: Modifier = Modifier) {
    val bars = remember {
        listOf(
            Color(0xFFC0C0C0),
            Color(0xFFC0C000),
            Color(0xFF00C0C0),
            Color(0xFF00C000),
            Color(0xFFC000C0),
            Color(0xFFC00000),
            Color(0xFF0000C0)
        )
    }
    val bottomColors = remember {
        listOf(Color(0xFF001D4A), Color.White, Color(0xFF310066), Color(0xFF121212))
    }
    Canvas(modifier = modifier) {
        val barW = size.width / bars.size
        val topH = size.height * 0.72f
        bars.forEachIndexed { i, color ->
            drawRect(
                color = color,
                topLeft = Offset(i * barW, 0f),
                size = Size(barW + 1f, topH)
            )
        }
        val botW = size.width / bottomColors.size
        bottomColors.forEachIndexed { i, color ->
            drawRect(
                color = color,
                topLeft = Offset(i * botW, topH),
                size = Size(botW + 1f, size.height - topH)
            )
        }
    }
}
