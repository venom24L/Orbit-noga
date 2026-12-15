package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// --- Default Slate Neutrals ---
val SlateDarkBackground = Color(0xFF0B0E14)
val SlateDarkSurface = Color(0xFF131822)
val SlateDarkSurfaceHigh = Color(0xFF1A2130)
val SlateDarkSurfaceHighest = Color(0xFF222B3D)
val SlateDarkOutline = Color(0xFF263042)
val SlateDarkInkPrimary = Color(0xFFF1F5F9)
val SlateDarkInkSecondary = Color(0xFF94A3B8)
val SlateDarkScrim = Color(0xC806080C)

val SlateLightBackground = Color(0xFFF3F6FA)
val SlateLightSurface = Color(0xFFFFFFFF)
val SlateLightSurfaceHigh = Color(0xFFEEF2F7)
val SlateLightSurfaceHighest = Color(0xFFFFFFFF)
val SlateLightOutline = Color(0xFFD5DEE9)
val SlateLightInkPrimary = Color(0xFF0F172A)
val SlateLightInkSecondary = Color(0xFF475569)
val SlateLightScrim = Color(0x700F172A)

val InkMuted = Color(0xFF64748B)

// --- Semantic Telemetry & Status Colors ---
val TelemetryCyanDark = Color(0xFF22D3EE)
val TelemetryCyanLight = Color(0xFF0284C7)

val TelemetryBlueDark = Color(0xFF4F8BFF)
val TelemetryBlueLight = Color(0xFF2563EB)

val StatusSuccessDark = Color(0xFF10E882)
val StatusSuccessLight = Color(0xFF059669)

val StatusWarningDark = Color(0xFFFB923C)
val StatusWarningLight = Color(0xFFD97706)

val StatusDangerDark = Color(0xFFF43F5E)
val StatusDangerLight = Color(0xFFDC2626)

val FavoriteGoldDark = Color(0xFFFBBF24)
val FavoriteGoldLight = Color(0xFFD97706)

@Immutable
data class AccentTokens(
    val id: String,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val previewSwatch: Color
)

fun resolveAccentTokens(themeId: String, darkTheme: Boolean): AccentTokens {
    return when (themeId) {
        "blue" -> if (darkTheme) {
            AccentTokens(
                id = "blue",
                primary = Color(0xFF4F8BFF),
                onPrimary = Color(0xFF041738),
                primaryContainer = Color(0xFF142A52),
                onPrimaryContainer = Color(0xFFD6E4FF),
                secondary = Color(0xFF38BDF8),
                onSecondary = Color(0xFF052030),
                secondaryContainer = Color(0xFF12344D),
                onSecondaryContainer = Color(0xFFD1EEFF),
                tertiary = Color(0xFF818CF8),
                previewSwatch = Color(0xFF4F8BFF)
            )
        } else {
            AccentTokens(
                id = "blue",
                primary = Color(0xFF1D4ED8),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFDBEAFE),
                onPrimaryContainer = Color(0xFF1E3A8A),
                secondary = Color(0xFF0284C7),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE0F2FE),
                onSecondaryContainer = Color(0xFF075985),
                tertiary = Color(0xFF4F46E5),
                previewSwatch = Color(0xFF1D4ED8)
            )
        }

        "teal" -> if (darkTheme) {
            AccentTokens(
                id = "teal",
                primary = Color(0xFF2DD4BF),
                onPrimary = Color(0xFF042420),
                primaryContainer = Color(0xFF0E3D37),
                onPrimaryContainer = Color(0xFFCCFBF1),
                secondary = Color(0xFF38BDF8),
                onSecondary = Color(0xFF062133),
                secondaryContainer = Color(0xFF10354A),
                onSecondaryContainer = Color(0xFFD0F0FF),
                tertiary = Color(0xFF34D399),
                previewSwatch = Color(0xFF2DD4BF)
            )
        } else {
            AccentTokens(
                id = "teal",
                primary = Color(0xFF0F766E),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFCCFBF1),
                onPrimaryContainer = Color(0xFF134E4A),
                secondary = Color(0xFF0284C7),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE0F2FE),
                onSecondaryContainer = Color(0xFF0C4A6E),
                tertiary = Color(0xFF059669),
                previewSwatch = Color(0xFF0F766E)
            )
        }

        "green" -> if (darkTheme) {
            AccentTokens(
                id = "green",
                primary = Color(0xFF10E882),
                onPrimary = Color(0xFF032112),
                primaryContainer = Color(0xFF0C3D24),
                onPrimaryContainer = Color(0xFFC4FDE0),
                secondary = Color(0xFF2DD4BF),
                onSecondary = Color(0xFF03211E),
                secondaryContainer = Color(0xFF0D3B35),
                onSecondaryContainer = Color(0xFFCCFBF1),
                tertiary = Color(0xFF4F8BFF),
                previewSwatch = Color(0xFF10E882)
            )
        } else {
            AccentTokens(
                id = "green",
                primary = Color(0xFF047857),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFD1FAE5),
                onPrimaryContainer = Color(0xFF064E3B),
                secondary = Color(0xFF0F766E),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFCCFBF1),
                onSecondaryContainer = Color(0xFF134E4A),
                tertiary = Color(0xFF2563EB),
                previewSwatch = Color(0xFF047857)
            )
        }

        "lime" -> if (darkTheme) {
            AccentTokens(
                id = "lime",
                primary = Color(0xFFA3E635),
                onPrimary = Color(0xFF1A2903),
                primaryContainer = Color(0xFF2C4209),
                onPrimaryContainer = Color(0xFFECFCCB),
                secondary = Color(0xFF2DD4BF),
                onSecondary = Color(0xFF03211E),
                secondaryContainer = Color(0xFF0E3934),
                onSecondaryContainer = Color(0xFFCCFBF1),
                tertiary = Color(0xFF38BDF8),
                previewSwatch = Color(0xFFA3E635)
            )
        } else {
            AccentTokens(
                id = "lime",
                primary = Color(0xFF4D7C0F),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFECFCCB),
                onPrimaryContainer = Color(0xFF365314),
                secondary = Color(0xFF0F766E),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFCCFBF1),
                onSecondaryContainer = Color(0xFF134E4A),
                tertiary = Color(0xFF0284C7),
                previewSwatch = Color(0xFF4D7C0F)
            )
        }

        "yellow" -> if (darkTheme) {
            AccentTokens(
                id = "yellow",
                primary = Color(0xFFFACC15),
                onPrimary = Color(0xFF221B00),
                primaryContainer = Color(0xFF403407),
                onPrimaryContainer = Color(0xFFFEF3C7),
                secondary = Color(0xFFFB923C),
                onSecondary = Color(0xFF2B1303),
                secondaryContainer = Color(0xFF47250B),
                onSecondaryContainer = Color(0xFFFFEDD5),
                tertiary = Color(0xFF38BDF8),
                previewSwatch = Color(0xFFFACC15)
            )
        } else {
            AccentTokens(
                id = "yellow",
                primary = Color(0xFFB45309),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFEF3C7),
                onPrimaryContainer = Color(0xFF78350F),
                secondary = Color(0xFF0284C7),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE0F2FE),
                onSecondaryContainer = Color(0xFF075985),
                tertiary = Color(0xFF0D9488),
                previewSwatch = Color(0xFFB45309)
            )
        }

        "orange" -> if (darkTheme) {
            AccentTokens(
                id = "orange",
                primary = Color(0xFFFF6B35),
                onPrimary = Color(0xFF2C0D02),
                primaryContainer = Color(0xFF4D1E0C),
                onPrimaryContainer = Color(0xFFFFE0D3),
                secondary = Color(0xFFFBBF24),
                onSecondary = Color(0xFF241A00),
                secondaryContainer = Color(0xFF423107),
                onSecondaryContainer = Color(0xFFFEF3C7),
                tertiary = Color(0xFF38BDF8),
                previewSwatch = Color(0xFFFF6B35)
            )
        } else {
            AccentTokens(
                id = "orange",
                primary = Color(0xFFC2410C),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFEDD5),
                onPrimaryContainer = Color(0xFF7C2D12),
                secondary = Color(0xFF0284C7),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE0F2FE),
                onSecondaryContainer = Color(0xFF075985),
                tertiary = Color(0xFFD97706),
                previewSwatch = Color(0xFFC2410C)
            )
        }

        "coral" -> if (darkTheme) {
            AccentTokens(
                id = "coral",
                primary = Color(0xFFFB7185),
                onPrimary = Color(0xFF2E050E),
                primaryContainer = Color(0xFF4F1220),
                onPrimaryContainer = Color(0xFFFFE4E6),
                secondary = Color(0xFFFB923C),
                onSecondary = Color(0xFF2B1303),
                secondaryContainer = Color(0xFF47250B),
                onSecondaryContainer = Color(0xFFFFEDD5),
                tertiary = Color(0xFF38BDF8),
                previewSwatch = Color(0xFFFB7185)
            )
        } else {
            AccentTokens(
                id = "coral",
                primary = Color(0xFFE11D48),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFE4E6),
                onPrimaryContainer = Color(0xFF881337),
                secondary = Color(0xFF0284C7),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE0F2FE),
                onSecondaryContainer = Color(0xFF075985),
                tertiary = Color(0xFFD97706),
                previewSwatch = Color(0xFFE11D48)
            )
        }

        "pink" -> if (darkTheme) {
            AccentTokens(
                id = "pink",
                primary = Color(0xFFFF3B8D),
                onPrimary = Color(0xFF290011),
                primaryContainer = Color(0xFF4A102A),
                onPrimaryContainer = Color(0xFFFFD8E6),
                secondary = Color(0xFFC084FC),
                onSecondary = Color(0xFF24073D),
                secondaryContainer = Color(0xFF3C145E),
                onSecondaryContainer = Color(0xFFF3E8FF),
                tertiary = Color(0xFF22D3EE),
                previewSwatch = Color(0xFFFF3B8D)
            )
        } else {
            AccentTokens(
                id = "pink",
                primary = Color(0xFFBE185D),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFCE7F3),
                onPrimaryContainer = Color(0xFF831843),
                secondary = Color(0xFF7E22CE),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFF3E8FF),
                onSecondaryContainer = Color(0xFF581C87),
                tertiary = Color(0xFF0284C7),
                previewSwatch = Color(0xFFBE185D)
            )
        }

        "purple" -> if (darkTheme) {
            AccentTokens(
                id = "purple",
                primary = Color(0xFFC084FC),
                onPrimary = Color(0xFF230338),
                primaryContainer = Color(0xFF3B1259),
                onPrimaryContainer = Color(0xFFF3E8FF),
                secondary = Color(0xFF38BDF8),
                onSecondary = Color(0xFF052030),
                secondaryContainer = Color(0xFF10354A),
                onSecondaryContainer = Color(0xFFE0F2FE),
                tertiary = Color(0xFFFF3B8D),
                previewSwatch = Color(0xFFC084FC)
            )
        } else {
            AccentTokens(
                id = "purple",
                primary = Color(0xFF7E22CE),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFF3E8FF),
                onPrimaryContainer = Color(0xFF581C87),
                secondary = Color(0xFF0284C7),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE0F2FE),
                onSecondaryContainer = Color(0xFF075985),
                tertiary = Color(0xFFBE185D),
                previewSwatch = Color(0xFF7E22CE)
            )
        }

        "indigo" -> if (darkTheme) {
            AccentTokens(
                id = "indigo",
                primary = Color(0xFF818CF8),
                onPrimary = Color(0xFF0E1342),
                primaryContainer = Color(0xFF1E2563),
                onPrimaryContainer = Color(0xFFE0E7FF),
                secondary = Color(0xFF22D3EE),
                onSecondary = Color(0xFF041E24),
                secondaryContainer = Color(0xFF0E3A45),
                onSecondaryContainer = Color(0xFFCFFAFE),
                tertiary = Color(0xFFC084FC),
                previewSwatch = Color(0xFF818CF8)
            )
        } else {
            AccentTokens(
                id = "indigo",
                primary = Color(0xFF4338CA),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE0E7FF),
                onPrimaryContainer = Color(0xFF312E81),
                secondary = Color(0xFF0284C7),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE0F2FE),
                onSecondaryContainer = Color(0xFF075985),
                tertiary = Color(0xFF7E22CE),
                previewSwatch = Color(0xFF4338CA)
            )
        }

        "slate" -> if (darkTheme) {
            AccentTokens(
                id = "slate",
                primary = Color(0xFFE2E8F0),
                onPrimary = Color(0xFF0F172A),
                primaryContainer = Color(0xFF273244),
                onPrimaryContainer = Color(0xFFF8FAFC),
                secondary = Color(0xFF38BDF8),
                onSecondary = Color(0xFF052030),
                secondaryContainer = Color(0xFF10354A),
                onSecondaryContainer = Color(0xFFE0F2FE),
                tertiary = Color(0xFF94A3B8),
                previewSwatch = Color(0xFFE2E8F0)
            )
        } else {
            AccentTokens(
                id = "slate",
                primary = Color(0xFF1E293B),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE2E8F0),
                onPrimaryContainer = Color(0xFF0F172A),
                secondary = Color(0xFF0284C7),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE0F2FE),
                onSecondaryContainer = Color(0xFF075985),
                tertiary = Color(0xFF475569),
                previewSwatch = Color(0xFF1E293B)
            )
        }

        else -> if (darkTheme) { // "cyan" default
            AccentTokens(
                id = "cyan",
                primary = Color(0xFF22D3EE),
                onPrimary = Color(0xFF041E24),
                primaryContainer = Color(0xFF0E3A45),
                onPrimaryContainer = Color(0xFFCFFAFE),
                secondary = Color(0xFF4F8BFF),
                onSecondary = Color(0xFF041738),
                secondaryContainer = Color(0xFF142A52),
                onSecondaryContainer = Color(0xFFD6E4FF),
                tertiary = Color(0xFF2DD4BF),
                previewSwatch = Color(0xFF22D3EE)
            )
        } else {
            AccentTokens(
                id = "cyan",
                primary = Color(0xFF007A99),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFD4F4FC),
                onPrimaryContainer = Color(0xFF002D3A),
                secondary = Color(0xFF2563EB),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFDBEAFE),
                onSecondaryContainer = Color(0xFF1E3A8A),
                tertiary = Color(0xFF0F766E),
                previewSwatch = Color(0xFF007A99)
            )
        }
    }
}

fun inferAccentIdFromColor(color: Color): String {
    return when (color.value.toLong() ushr 32) {
        0xFF4F8BFFL, 0xFF1D4ED8L -> "blue"
        0xFF2DD4BFL, 0xFF0F766EL -> "teal"
        0xFF00E676L, 0xFF10E882L, 0xFF047857L, 0xFF048A49L -> "green"
        0xFFA3E635L, 0xFF4D7C0FL -> "lime"
        0xFFFFD600L, 0xFFFACC15L, 0xFFB45309L, 0xFFB07D00L -> "yellow"
        0xFFFF6B35L, 0xFFC2410CL -> "orange"
        0xFFFB7185L, 0xFFE11D48L -> "coral"
        0xFFFF2A85L, 0xFFFF3B8DL, 0xFFBE185DL, 0xFFC81461L -> "pink"
        0xFFD500F9L, 0xFFC084FCL, 0xFFD946EFL, 0xFF7E22CEL, 0xFF9A1CC2L -> "purple"
        0xFF818CF8L, 0xFF4338CAL -> "indigo"
        0xFFE2E8F0L, 0xFF1E293BL -> "slate"
        else -> "cyan"
    }
}

@Immutable
data class OrbitExtendedColors(
    val isDark: Boolean,
    val canvas: Color,
    val card: Color,
    val cardElevated: Color,
    val overlayCard: Color,
    val borderSubtle: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val scrim: Color,
    val telemetryCyan: Color,
    val telemetryBlue: Color,
    val statusSuccess: Color,
    val statusWarning: Color,
    val statusDanger: Color,
    val favoriteGold: Color
)

fun resolveOrbitExtendedColors(themeId: String, darkTheme: Boolean): OrbitExtendedColors {
    return if (darkTheme) {
        when (themeId) {
            "blue" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF080D18),
                card = Color(0xFF101829),
                cardElevated = Color(0xFF172238),
                overlayCard = Color(0xFF1D2B45),
                borderSubtle = Color(0xFF253554),
                telemetryCyan = Color(0xFF38BDF8),
                telemetryBlue = Color(0xFF4F8BFF)
            )
            "teal" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF071112),
                card = Color(0xFF0F1B1D),
                cardElevated = Color(0xFF162729),
                overlayCard = Color(0xFF1D3336),
                borderSubtle = Color(0xFF233F42),
                telemetryCyan = Color(0xFF2DD4BF)
            )
            "green" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF07100C),
                card = Color(0xFF0F1B15),
                cardElevated = Color(0xFF16271F),
                overlayCard = Color(0xFF1D3329),
                borderSubtle = Color(0xFF233F32)
            )
            "lime" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF0C1009),
                card = Color(0xFF141A10),
                cardElevated = Color(0xFF1D2517),
                overlayCard = Color(0xFF25301E),
                borderSubtle = Color(0xFF303D27)
            )
            "yellow" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF110F09),
                card = Color(0xFF1A170F),
                cardElevated = Color(0xFF242016),
                overlayCard = Color(0xFF2E291C),
                borderSubtle = Color(0xFF3B3423)
            )
            "orange" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF120C09),
                card = Color(0xFF1C1410),
                cardElevated = Color(0xFF261C17),
                overlayCard = Color(0xFF32251E),
                borderSubtle = Color(0xFF423027)
            )
            "coral" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF130B0E),
                card = Color(0xFF1D1216),
                cardElevated = Color(0xFF28191E),
                overlayCard = Color(0xFF332027),
                borderSubtle = Color(0xFF422932)
            )
            "pink" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF120B12),
                card = Color(0xFF1C121B),
                cardElevated = Color(0xFF261925),
                overlayCard = Color(0xFF312030),
                borderSubtle = Color(0xFF40293E)
            )
            "purple" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF0E0B16),
                card = Color(0xFF171224),
                cardElevated = Color(0xFF201A31),
                overlayCard = Color(0xFF2A223F),
                borderSubtle = Color(0xFF362C52)
            )
            "indigo" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF090B17),
                card = Color(0xFF111528),
                cardElevated = Color(0xFF191F38),
                overlayCard = Color(0xFF212947),
                borderSubtle = Color(0xFF2B355B)
            )
            "slate" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF090B0E),
                card = Color(0xFF12151A),
                cardElevated = Color(0xFF1A1E25),
                overlayCard = Color(0xFF232830),
                borderSubtle = Color(0xFF2D333D)
            )
            else -> DarkOrbitExtendedColors
        }
    } else {
        when (themeId) {
            "blue" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFF1F5FD),
                cardElevated = Color(0xFFE7EFFB),
                borderSubtle = Color(0xFFCEDCF2),
                telemetryCyan = Color(0xFF0284C7),
                telemetryBlue = Color(0xFF1D4ED8)
            )
            "teal" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFF0FAF8),
                cardElevated = Color(0xFFE5F4F1),
                borderSubtle = Color(0xFFC8E4DF),
                telemetryCyan = Color(0xFF0F766E)
            )
            "green" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFF1FAF5),
                cardElevated = Color(0xFFE6F4EC),
                borderSubtle = Color(0xFFC9E5D5)
            )
            "lime" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFF5F9EE),
                cardElevated = Color(0xFFEBF2DF),
                borderSubtle = Color(0xFFD5E3BF)
            )
            "yellow" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFFAF7EE),
                cardElevated = Color(0xFFF3ECD9),
                borderSubtle = Color(0xFFE4D8B9)
            )
            "orange" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFFBF5F1),
                cardElevated = Color(0xFFF5EAE3),
                borderSubtle = Color(0xFFE7D4C8)
            )
            "coral" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFFDF3F5),
                cardElevated = Color(0xFFF7E7EA),
                borderSubtle = Color(0xFFEACDD3)
            )
            "pink" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFFDF2F7),
                cardElevated = Color(0xFFF6E6EE),
                borderSubtle = Color(0xFFE7CCDA)
            )
            "purple" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFF7F3FC),
                cardElevated = Color(0xFFEEE7F7),
                borderSubtle = Color(0xFFDBD0EC)
            )
            "indigo" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFF2F4FC),
                cardElevated = Color(0xFFE8ECF9),
                borderSubtle = Color(0xFFD0D8F0)
            )
            "slate" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFF4F5F7),
                cardElevated = Color(0xFFEBEDF1),
                borderSubtle = Color(0xFFD5D9E0)
            )
            else -> LightOrbitExtendedColors
        }
    }
}

val DarkOrbitExtendedColors = OrbitExtendedColors(
    isDark = true,
    canvas = SlateDarkBackground,
    card = SlateDarkSurface,
    cardElevated = SlateDarkSurfaceHigh,
    overlayCard = SlateDarkSurfaceHighest,
    borderSubtle = SlateDarkOutline,
    inkPrimary = SlateDarkInkPrimary,
    inkSecondary = SlateDarkInkSecondary,
    inkMuted = InkMuted,
    scrim = SlateDarkScrim,
    telemetryCyan = TelemetryCyanDark,
    telemetryBlue = TelemetryBlueDark,
    statusSuccess = StatusSuccessDark,
    statusWarning = StatusWarningDark,
    statusDanger = StatusDangerDark,
    favoriteGold = FavoriteGoldDark
)

val LightOrbitExtendedColors = OrbitExtendedColors(
    isDark = false,
    canvas = SlateLightBackground,
    card = SlateLightSurface,
    cardElevated = SlateLightSurfaceHigh,
    overlayCard = SlateLightSurfaceHighest,
    borderSubtle = SlateLightOutline,
    inkPrimary = SlateLightInkPrimary,
    inkSecondary = SlateLightInkSecondary,
    inkMuted = InkMuted,
    scrim = SlateLightScrim,
    telemetryCyan = TelemetryCyanLight,
    telemetryBlue = TelemetryBlueLight,
    statusSuccess = StatusSuccessLight,
    statusWarning = StatusWarningLight,
    statusDanger = StatusDangerLight,
    favoriteGold = FavoriteGoldLight
)

val LocalOrbitColors = staticCompositionLocalOf { DarkOrbitExtendedColors }
