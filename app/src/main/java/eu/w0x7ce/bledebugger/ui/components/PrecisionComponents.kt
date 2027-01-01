package eu.w0x7ce.bledebugger.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.w0x7ce.bledebugger.core.model.ConsoleEntry
import eu.w0x7ce.bledebugger.core.model.GattProperty
import eu.w0x7ce.bledebugger.core.model.LogDirection
import eu.w0x7ce.bledebugger.ui.theme.LabColors
import eu.w0x7ce.bledebugger.ui.theme.MonoStyle

/**
 * Calm squircle surface card with translucent hairline stroke (Apple × Nordic style).
 */
@Composable
fun PrecisionCard(
    modifier: Modifier = Modifier,
    borderColor: Color = LabColors.Hairline,
    backgroundColor: Color = LabColors.Card,
    cornerRadius: Dp = 16.dp,
    padding: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(backgroundColor)
            .border(0.75.dp, borderColor, shape)
            .padding(padding),
        content = content
    )
}

/**
 * Soft tonal pill without heavy neon border by default.
 */
@Composable
fun LabBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    bordered: Boolean = false
) {
    val bg = when {
        filled -> color
        else -> color.copy(alpha = 0.14f)
    }
    val fg = if (filled) Color.White else color
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .let { if (bordered) it.border(0.75.dp, color.copy(alpha = 0.4f), shape) else it }
            .padding(horizontal = 7.dp, vertical = 2.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MonoStyle.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.sp,
                color = fg
            ),
            maxLines = 1
        )
    }
}

@Composable
fun GattPropertyBadge(property: GattProperty) {
    val color = when (property) {
        GattProperty.NOTIFY -> LabColors.NtfTeal
        GattProperty.INDICATE -> LabColors.AiViolet
        GattProperty.AUTH_SIGNED -> LabColors.SysAmber
        GattProperty.READ -> LabColors.ReadCyan
        GattProperty.WRITE, GattProperty.WRITE_NO_RESPONSE -> LabColors.TxBlue
    }
    LabBadge(text = property.badge, color = color)
}

/**
 * iOS / Nordic style recessed segmented control.
 */
@Composable
fun <T> SegmentedControl(
    items: List<T>,
    selectedItem: T,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(LabColors.ControlTrack)
            .border(0.5.dp, LabColors.Hairline, RoundedCornerShape(11.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items.forEach { item ->
            val selected = item == selectedItem
            val bg by animateColorAsState(
                if (selected) LabColors.ControlThumb else Color.Transparent,
                animationSpec = tween(160),
                label = "segBg"
            )
            val fg by animateColorAsState(
                if (selected) LabColors.TextPrimary else LabColors.TextMuted,
                animationSpec = tween(160),
                label = "segFg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.5.dp))
                    .background(bg)
                    .let { if (selected) it.border(0.5.dp, LabColors.HairlineStrong, RoundedCornerShape(8.5.dp)) else it }
                    .clickable { onSelect(item) }
                    .padding(vertical = 6.5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelProvider(item),
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Clean 4-bar RF signal strength meter (iOS / Nordic style).
 */
@Composable
fun SignalBarsIcon(
    rssiDbm: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val activeBars = when {
        rssiDbm >= -52f -> 4
        rssiDbm >= -64f -> 3
        rssiDbm >= -76f -> 2
        else -> 1
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(5.dp, 8.dp, 11.dp, 14.dp).forEachIndexed { idx, barHeight ->
            val active = idx < activeBars
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(barHeight)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(if (active) color else LabColors.HairlineStrong)
            )
        }
    }
}

@Composable
fun LivePulseDot(color: Color, active: Boolean = true, size: Dp = 7.dp) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (active) 0.30f else 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulseAlpha"
    )
    Box(
        modifier = Modifier
            .size(size)
            .alpha(alpha)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun TerminalLogRow(
    entry: ConsoleEntry,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val dirColor = when (entry.direction) {
        LogDirection.TX -> LabColors.TxBlue
        LogDirection.RX -> LabColors.RxGreen
        LogDirection.NTF -> LabColors.NtfTeal
        LogDirection.IND -> LabColors.AiViolet
        LogDirection.RD -> LabColors.ReadCyan
        LogDirection.SYS -> LabColors.SysAmber
        LogDirection.ERR -> LabColors.ErrRed
    }
    val rowBg = if (entry.isHighlighted) Color.White.copy(alpha = 0.045f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(rowBg)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = entry.timestampLabel,
            style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextDim),
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .width(30.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(dirColor.copy(alpha = 0.16f))
                .padding(vertical = 1.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = entry.direction.tag,
                style = MonoStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = dirColor),
                maxLines = 1
            )
        }
        Text(
            text = entry.channel,
            style = MonoStyle.copy(fontSize = 9.5.sp, color = LabColors.TextMuted),
            maxLines = 1
        )
        Text(
            text = entry.message,
            style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextSecondary, lineHeight = 14.sp),
            maxLines = if (compact) 1 else 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Calm hardware-grade activity pill: subtle recessed surface when idle,
 * crisp colored accent dot + tinted border only when traffic is actively flowing.
 */
@Composable
fun ActivityLedPill(
    label: String,
    countText: String,
    subText: String,
    color: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        if (isActive) color.copy(alpha = 0.12f) else LabColors.Card,
        animationSpec = tween(180),
        label = "ledBg"
    )
    val border by animateColorAsState(
        if (isActive) color.copy(alpha = 0.45f) else LabColors.Hairline,
        animationSpec = tween(180),
        label = "ledBorder"
    )
    val shape = RoundedCornerShape(11.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(0.75.dp, border, shape)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.5.dp)
                .clip(CircleShape)
                .background(if (isActive) color else color.copy(alpha = 0.28f))
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    label,
                    style = MonoStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp, color = if (isActive) color else LabColors.TextMuted)
                )
                Text(
                    countText,
                    style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LabColors.TextPrimary)
                )
            }
            Text(
                subText,
                style = MonoStyle.copy(fontSize = 9.sp, color = if (isActive) color.copy(alpha = 0.9f) else LabColors.TextDim),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
