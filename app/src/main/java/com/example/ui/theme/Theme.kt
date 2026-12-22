package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class SuitAccent(val label: String, val code: String) {
    TERMINAL_CYBER_AMOLED("Stark Terminal HUD", "STR-85"),
    RED_QLED_AMOLED("QLED Red AMOLED", "MK-85R"),
    BLUE_HACKER_GLASS("Blue Cyber AMOLED", "SYS-01"),
    STEALTH_EMERALD("Matrix Stealth", "MK-15"),
}

private val TerminalCyberAmoledColorScheme = darkColorScheme(
    primary = TerminalHoloBlue,
    onPrimary = AmoledBlack,
    primaryContainer = TerminalHoloContainer,
    onPrimaryContainer = TerminalHoloBright,
    secondary = VisorCyan,
    onSecondary = AmoledBlack,
    secondaryContainer = VisorCyanContainer,
    onSecondaryContainer = VisorCyanBright,
    tertiary = QledCrimson,
    onTertiary = Color.White,
    tertiaryContainer = QledCrimsonContainer,
    onTertiaryContainer = QledCrimsonBright,
    background = AmoledBlack,
    onBackground = HudTextPrimary,
    surface = AmoledBlack,
    onSurface = HudTextPrimary,
    surfaceVariant = AmoledDeep,
    onSurfaceVariant = HudTextSecondary,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = AmoledBlack,
    surfaceContainer = AmoledDeep,
    surfaceContainerHigh = AmoledElevated,
    surfaceContainerHighest = Color(0xFF121C29),
    outline = AmoledBorder,
    outlineVariant = Color(0xCCFFFFFF),
    error = CodeBlackCrimson,
    onError = Color(0xFFFFFFFF),
    errorContainer = CodeBlackDark,
    onErrorContainer = Color(0xFFFF8A9B),
)

private val RedQledAmoledColorScheme = TerminalCyberAmoledColorScheme.copy(
    primary = QledCrimson,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = QledCrimsonContainer,
    onPrimaryContainer = QledCrimsonBright,
    secondary = VisorCyan,
    tertiary = StarkGold,
    outline = Color(0xFF3A101A),
)

private val BlueCyberAmoledColorScheme = TerminalCyberAmoledColorScheme.copy(
    primary = VisorCyan,
    secondary = TerminalDeepBlue,
    tertiary = MatrixMint,
)

private val StealthColorScheme = TerminalCyberAmoledColorScheme.copy(
    primary = MatrixMint,
    onPrimary = AmoledBlack,
    primaryContainer = MatrixMintContainer,
    onPrimaryContainer = MatrixMintBright,
    secondary = VisorCyan,
    tertiary = StarkGold,
)

private val CodeBlackColorScheme = RedQledAmoledColorScheme.copy(
    primary = CodeBlackCrimson,
    secondary = WarningAmber,
    background = AmoledBlack,
    surface = AmoledBlack,
)

val JarvisShapes = Shapes(
    extraSmall = CutCornerShape(2.dp),
    small = CutCornerShape(4.dp),
    medium = CutCornerShape(6.dp),
    large = CutCornerShape(8.dp),
    extraLarge = CutCornerShape(12.dp),
)

@Composable
fun JarvisTheme(
    suitAccent: SuitAccent = SuitAccent.TERMINAL_CYBER_AMOLED,
    codeBlackActive: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        codeBlackActive -> CodeBlackColorScheme
        suitAccent == SuitAccent.RED_QLED_AMOLED -> RedQledAmoledColorScheme
        suitAccent == SuitAccent.BLUE_HACKER_GLASS -> BlueCyberAmoledColorScheme
        suitAccent == SuitAccent.STEALTH_EMERALD -> StealthColorScheme
        else -> TerminalCyberAmoledColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content,
    )
}
