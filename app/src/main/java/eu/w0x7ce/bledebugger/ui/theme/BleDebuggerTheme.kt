package eu.w0x7ce.bledebugger.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Apple × Nordic Precision Dark UI.
 * Calm obsidian layered surfaces with subtle translucent hairlines (zero harsh box soup),
 * paired with Apple HIG dark system accents and Nordic RF telemetry colors.
 */
object LabColors {
    val Background = Color(0xFF090C11)
    val NavBackground = Color(0xFF0B0F16)
    val Surface = Color(0xFF11161F)
    val Card = Color(0xFF161D28)
    val CardElevated = Color(0xFF1E2736)
    val ControlTrack = Color(0xFF0C1118)
    val ControlThumb = Color(0xFF253042)

    val ScopeCanvas = Color(0xFF06080D)
    val ScopeGrid = Color(0x14FFFFFF)
    val TerminalBg = Color(0xFF070A0F)

    // Translucent hairline borders (iOS Dark Mode / macOS Instruments style)
    val Hairline = Color(0x14FFFFFF)
    val HairlineStrong = Color(0x26FFFFFF)
    val Border = Hairline
    val BorderHi = HairlineStrong
    val Divider = Color(0x10FFFFFF)

    // Typography hierarchy
    val TextPrimary = Color(0xFFF2F5FA)
    val TextSecondary = Color(0xFFBAC4D4)
    val TextMuted = Color(0xFF8391A8)
    val TextDim = Color(0xFF556278)

    // Harmonized Apple System × Nordic Telemetry accents
    val TxBlue = Color(0xFF2997FF)
    val RxGreen = Color(0xFF30D158)
    val NtfTeal = Color(0xFF32D2C4)
    val ReadCyan = Color(0xFF64D2FF)
    val SysAmber = Color(0xFFFF9F0A)
    val ErrRed = Color(0xFFFF453A)
    val AiViolet = Color(0xFFBF5AF2)

    /** Fixed 4-slot high-contrast palette for pinned multi-device RSSI tracking. */
    val PinSlots = listOf(RxGreen, TxBlue, SysAmber, AiViolet)
}

val MonoStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum"
)

private val LabColorScheme = darkColorScheme(
    primary = LabColors.TxBlue,
    onPrimary = Color.White,
    secondary = LabColors.RxGreen,
    onSecondary = LabColors.Background,
    tertiary = LabColors.AiViolet,
    background = LabColors.Background,
    onBackground = LabColors.TextPrimary,
    surface = LabColors.Surface,
    onSurface = LabColors.TextPrimary,
    surfaceVariant = LabColors.Card,
    onSurfaceVariant = LabColors.TextMuted,
    outline = LabColors.Hairline,
    outlineVariant = LabColors.Divider,
    error = LabColors.ErrRed,
    onError = Color.White
)

private val LabTypography = Typography(
    titleMedium = TextStyle(
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        color = LabColors.TextPrimary
    ),
    titleSmall = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp,
        color = LabColors.TextPrimary
    ),
    bodyMedium = TextStyle(fontSize = 13.sp, color = LabColors.TextPrimary),
    bodySmall = TextStyle(fontSize = 12.sp, color = LabColors.TextMuted),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = LabColors.TextPrimary),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = LabColors.TextMuted)
)

@Composable
fun BleDebuggerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LabColorScheme,
        typography = LabTypography,
        content = content
    )
}
