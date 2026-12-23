package com.purescan.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// --- Light Palette (温暖实验室纸面 + 高对比度交通灯语义色) ---
val LightTealPrimary = Color(0xFF0F766E)       // vs #FFFFFF = 5.4:1 (AA)
val LightTealContainer = Color(0xFFCCFBF1)
val LightOnTealContainer = Color(0xFF115E59)   // vs #CCFBF1 = 7.1:1 (AAA)

val LightBackground = Color(0xFFF3F6F5)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFE7EEEC)
val LightOutline = Color(0xFFC8D5D1)
val LightLabelInk = Color(0xFF0F172A)          // vs #FFFFFF = 17.8:1
val LightLabelRuleHeavy = Color(0xFF1E293B)
val LightLabelRuleLight = Color(0xFFE2E8F0)
val LightTextPrimary = Color(0xFF0F172A)
val LightTextSecondary = Color(0xFF475569)     // vs #FFFFFF = 7.5:1
val LightTextMuted = Color(0xFF5A687B)         // vs #FFFFFF = 5.6:1 (AA)

val LightRiskRed = Color(0xFFB91C1C)           // vs #FEE2E2 = 5.2:1 (AA)
val LightRiskRedContainer = Color(0xFFFEE2E2)
val LightRiskYellow = Color(0xFF92400E)        // vs #FEF3C7 = 6.5:1 (AA)
val LightRiskYellowContainer = Color(0xFFFEF3C7)
val LightRiskGreen = Color(0xFF047857)         // vs #D1FAE5 = 5.1:1 (AA)
val LightRiskGreenContainer = Color(0xFFD1FAE5)
val LightRiskUnknown = Color(0xFF475569)
val LightRiskUnknownContainer = Color(0xFFF1F5F9)

// --- Dark Palette (深灰青暗色表面，非纯黑反色，保持清晰层次与 AA 对比度) ---
val DarkTealPrimary = Color(0xFF2DD4BF)        // vs #0D1413 = 11.4:1
val DarkOnTealPrimary = Color(0xFF042F2E)
val DarkTealContainer = Color(0xFF134E4A)
val DarkOnTealContainer = Color(0xFFCCFBF1)    // vs #134E4A = 9.0:1

val DarkBackground = Color(0xFF0D1312)
val DarkSurface = Color(0xFF161F1E)
val DarkSurfaceVariant = Color(0xFF212E2C)
val DarkOutline = Color(0xFF334442)
val DarkLabelInk = Color(0xFFF1F5F9)           // vs #161F1E = 15.1:1
val DarkLabelRuleHeavy = Color(0xFFCBD5E1)
val DarkLabelRuleLight = Color(0xFF283634)
val DarkTextPrimary = Color(0xFFF1F5F9)
val DarkTextSecondary = Color(0xFFCBD5E1)      // vs #161F1E = 11.5:1
val DarkTextMuted = Color(0xFF94A3B8)          // vs #161F1E = 6.4:1 (AA)

val DarkRiskRed = Color(0xFFFCA5A5)            // vs #450A0A = 8.4:1
val DarkRiskRedContainer = Color(0xFF450A0A)
val DarkRiskYellow = Color(0xFFFCD34D)         // vs #451A03 = 10.6:1
val DarkRiskYellowContainer = Color(0xFF451A03)
val DarkRiskGreen = Color(0xFF6EE7B7)          // vs #064E3B = 7.4:1
val DarkRiskGreenContainer = Color(0xFF064E3B)
val DarkRiskUnknown = Color(0xFFCBD5E1)
val DarkRiskUnknownContainer = Color(0xFF24302E)

@Immutable
data class PureScanExtendedColors(
    val labelInk: Color,
    val labelRuleHeavy: Color,
    val labelRuleLight: Color,
    val textMuted: Color,
    val riskRed: Color,
    val riskRedContainer: Color,
    val riskYellow: Color,
    val riskYellowContainer: Color,
    val riskGreen: Color,
    val riskGreenContainer: Color,
    val riskUnknown: Color,
    val riskUnknownContainer: Color
)

val LightExtendedColors = PureScanExtendedColors(
    labelInk = LightLabelInk,
    labelRuleHeavy = LightLabelRuleHeavy,
    labelRuleLight = LightLabelRuleLight,
    textMuted = LightTextMuted,
    riskRed = LightRiskRed,
    riskRedContainer = LightRiskRedContainer,
    riskYellow = LightRiskYellow,
    riskYellowContainer = LightRiskYellowContainer,
    riskGreen = LightRiskGreen,
    riskGreenContainer = LightRiskGreenContainer,
    riskUnknown = LightRiskUnknown,
    riskUnknownContainer = LightRiskUnknownContainer
)

val DarkExtendedColors = PureScanExtendedColors(
    labelInk = DarkLabelInk,
    labelRuleHeavy = DarkLabelRuleHeavy,
    labelRuleLight = DarkLabelRuleLight,
    textMuted = DarkTextMuted,
    riskRed = DarkRiskRed,
    riskRedContainer = DarkRiskRedContainer,
    riskYellow = DarkRiskYellow,
    riskYellowContainer = DarkRiskYellowContainer,
    riskGreen = DarkRiskGreen,
    riskGreenContainer = DarkRiskGreenContainer,
    riskUnknown = DarkRiskUnknown,
    riskUnknownContainer = DarkRiskUnknownContainer
)

val LocalPureScanColors = staticCompositionLocalOf { LightExtendedColors }
