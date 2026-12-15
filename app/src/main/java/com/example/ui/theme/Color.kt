package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils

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
    val previewSwatch: Color,
    val previewSecondarySwatch: Color = previewSwatch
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

        "mix_black_red" -> if (darkTheme) {
            AccentTokens(
                id = "mix_black_red",
                primary = Color(0xFFEF4444),
                onPrimary = Color.White,
                primaryContainer = Color(0xFF3A1014),
                onPrimaryContainer = Color(0xFFFFDADC),
                secondary = Color(0xFFF87171),
                onSecondary = Color(0xFF280508),
                secondaryContainer = Color(0xFF1F1719),
                onSecondaryContainer = Color(0xFFFECACA),
                tertiary = Color(0xFFE4E4E7),
                previewSwatch = Color(0xFFEF4444),
                previewSecondarySwatch = Color(0xFF09090B)
            )
        } else {
            AccentTokens(
                id = "mix_black_red",
                primary = Color(0xFFDC2626),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFEE2E2),
                onPrimaryContainer = Color(0xFF7F1D1D),
                secondary = Color(0xFF18181B),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE4E4E7),
                onSecondaryContainer = Color(0xFF18181B),
                tertiary = Color(0xFF52525B),
                previewSwatch = Color(0xFFDC2626),
                previewSecondarySwatch = Color(0xFF18181B)
            )
        }

        "mix_black_gold" -> if (darkTheme) {
            AccentTokens(
                id = "mix_black_gold",
                primary = Color(0xFFFACC15),
                onPrimary = Color(0xFF1C1600),
                primaryContainer = Color(0xFF332908),
                onPrimaryContainer = Color(0xFFFEF08A),
                secondary = Color(0xFFFB923C),
                onSecondary = Color(0xFF261202),
                secondaryContainer = Color(0xFF241B10),
                onSecondaryContainer = Color(0xFFFED7AA),
                tertiary = Color(0xFFE4E4E7),
                previewSwatch = Color(0xFFFACC15),
                previewSecondarySwatch = Color(0xFF09090B)
            )
        } else {
            AccentTokens(
                id = "mix_black_gold",
                primary = Color(0xFFB45309),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFEF3C7),
                onPrimaryContainer = Color(0xFF78350F),
                secondary = Color(0xFF18181B),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE4E4E7),
                onSecondaryContainer = Color(0xFF18181B),
                tertiary = Color(0xFFD97706),
                previewSwatch = Color(0xFFD97706),
                previewSecondarySwatch = Color(0xFF18181B)
            )
        }

        "mix_cyber_pink_cyan" -> if (darkTheme) {
            AccentTokens(
                id = "mix_cyber_pink_cyan",
                primary = Color(0xFFFF3B8D),
                onPrimary = Color(0xFF290012),
                primaryContainer = Color(0xFF4B122C),
                onPrimaryContainer = Color(0xFFFFD6E6),
                secondary = Color(0xFF22D3EE),
                onSecondary = Color(0xFF041E24),
                secondaryContainer = Color(0xFF0F3642),
                onSecondaryContainer = Color(0xFFCFFAFE),
                tertiary = Color(0xFFC084FC),
                previewSwatch = Color(0xFFFF3B8D),
                previewSecondarySwatch = Color(0xFF22D3EE)
            )
        } else {
            AccentTokens(
                id = "mix_cyber_pink_cyan",
                primary = Color(0xFFDB2777),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFCE7F3),
                onPrimaryContainer = Color(0xFF831843),
                secondary = Color(0xFF0284C7),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE0F2FE),
                onSecondaryContainer = Color(0xFF075985),
                tertiary = Color(0xFF7E22CE),
                previewSwatch = Color(0xFFDB2777),
                previewSecondarySwatch = Color(0xFF0284C7)
            )
        }

        "mix_emerald_cobalt" -> if (darkTheme) {
            AccentTokens(
                id = "mix_emerald_cobalt",
                primary = Color(0xFF10E882),
                onPrimary = Color(0xFF032112),
                primaryContainer = Color(0xFF0D3D27),
                onPrimaryContainer = Color(0xFFC4FDE0),
                secondary = Color(0xFF4F8BFF),
                onSecondary = Color(0xFF041738),
                secondaryContainer = Color(0xFF152B54),
                onSecondaryContainer = Color(0xFFD6E4FF),
                tertiary = Color(0xFF2DD4BF),
                previewSwatch = Color(0xFF10E882),
                previewSecondarySwatch = Color(0xFF4F8BFF)
            )
        } else {
            AccentTokens(
                id = "mix_emerald_cobalt",
                primary = Color(0xFF059669),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFD1FAE5),
                onPrimaryContainer = Color(0xFF064E3B),
                secondary = Color(0xFF2563EB),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFDBEAFE),
                onSecondaryContainer = Color(0xFF1E3A8A),
                tertiary = Color(0xFF0F766E),
                previewSwatch = Color(0xFF059669),
                previewSecondarySwatch = Color(0xFF2563EB)
            )
        }

        "mix_violet_coral" -> if (darkTheme) {
            AccentTokens(
                id = "mix_violet_coral",
                primary = Color(0xFFC084FC),
                onPrimary = Color(0xFF230338),
                primaryContainer = Color(0xFF3E155E),
                onPrimaryContainer = Color(0xFFF3E8FF),
                secondary = Color(0xFFFB7185),
                onSecondary = Color(0xFF2E050E),
                secondaryContainer = Color(0xFF4D1422),
                onSecondaryContainer = Color(0xFFFFE4E6),
                tertiary = Color(0xFFF472B6),
                previewSwatch = Color(0xFFC084FC),
                previewSecondarySwatch = Color(0xFFFB7185)
            )
        } else {
            AccentTokens(
                id = "mix_violet_coral",
                primary = Color(0xFF7E22CE),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFF3E8FF),
                onPrimaryContainer = Color(0xFF581C87),
                secondary = Color(0xFFE11D48),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFFFE4E6),
                onSecondaryContainer = Color(0xFF881337),
                tertiary = Color(0xFFDB2777),
                previewSwatch = Color(0xFF7E22CE),
                previewSecondarySwatch = Color(0xFFE11D48)
            )
        }

        "mix_black_lime" -> if (darkTheme) {
            AccentTokens(
                id = "mix_black_lime",
                primary = Color(0xFFA3E635),
                onPrimary = Color(0xFF1A2903),
                primaryContainer = Color(0xFF293B0C),
                onPrimaryContainer = Color(0xFFECFCCB),
                secondary = Color(0xFF2DD4BF),
                onSecondary = Color(0xFF042420),
                secondaryContainer = Color(0xFF132623),
                onSecondaryContainer = Color(0xFFCCFBF1),
                tertiary = Color(0xFFE4E4E7),
                previewSwatch = Color(0xFFA3E635),
                previewSecondarySwatch = Color(0xFF09090B)
            )
        } else {
            AccentTokens(
                id = "mix_black_lime",
                primary = Color(0xFF4D7C0F),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFECFCCB),
                onPrimaryContainer = Color(0xFF365314),
                secondary = Color(0xFF18181B),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE4E4E7),
                onSecondaryContainer = Color(0xFF18181B),
                tertiary = Color(0xFF0F766E),
                previewSwatch = Color(0xFF4D7C0F),
                previewSecondarySwatch = Color(0xFF18181B)
            )
        }

        "mix_crimson_amber" -> if (darkTheme) {
            AccentTokens(
                id = "mix_crimson_amber",
                primary = Color(0xFFFF5722),
                onPrimary = Color(0xFF2B0900),
                primaryContainer = Color(0xFF4E1B0A),
                onPrimaryContainer = Color(0xFFFFDDD2),
                secondary = Color(0xFFFBBF24),
                onSecondary = Color(0xFF241A00),
                secondaryContainer = Color(0xFF423107),
                onSecondaryContainer = Color(0xFFFEF3C7),
                tertiary = Color(0xFFFB7185),
                previewSwatch = Color(0xFFFF5722),
                previewSecondarySwatch = Color(0xFFFBBF24)
            )
        } else {
            AccentTokens(
                id = "mix_crimson_amber",
                primary = Color(0xFFC2410C),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFEDD5),
                onPrimaryContainer = Color(0xFF7C2D12),
                secondary = Color(0xFFD97706),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFFEF3C7),
                onSecondaryContainer = Color(0xFF78350F),
                tertiary = Color(0xFFE11D48),
                previewSwatch = Color(0xFFC2410C),
                previewSecondarySwatch = Color(0xFFD97706)
            )
        }

        "mix_mint_indigo" -> if (darkTheme) {
            AccentTokens(
                id = "mix_mint_indigo",
                primary = Color(0xFF2DD4BF),
                onPrimary = Color(0xFF042420),
                primaryContainer = Color(0xFF0E3D38),
                onPrimaryContainer = Color(0xFFCCFBF1),
                secondary = Color(0xFF818CF8),
                onSecondary = Color(0xFF0E1342),
                secondaryContainer = Color(0xFF1E2563),
                onSecondaryContainer = Color(0xFFE0E7FF),
                tertiary = Color(0xFF38BDF8),
                previewSwatch = Color(0xFF2DD4BF),
                previewSecondarySwatch = Color(0xFF818CF8)
            )
        } else {
            AccentTokens(
                id = "mix_mint_indigo",
                primary = Color(0xFF0F766E),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFCCFBF1),
                onPrimaryContainer = Color(0xFF134E4A),
                secondary = Color(0xFF4338CA),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE0E7FF),
                onSecondaryContainer = Color(0xFF312E81),
                tertiary = Color(0xFF0284C7),
                previewSwatch = Color(0xFF0F766E),
                previewSecondarySwatch = Color(0xFF4338CA)
            )
        }

        "mix_navy_sakura" -> if (darkTheme) {
            AccentTokens(
                id = "mix_navy_sakura",
                primary = Color(0xFFF472B6),
                onPrimary = Color(0xFF2B0619),
                primaryContainer = Color(0xFF4B1633),
                onPrimaryContainer = Color(0xFFFCE7F3),
                secondary = Color(0xFF38BDF8),
                onSecondary = Color(0xFF052030),
                secondaryContainer = Color(0xFF103452),
                onSecondaryContainer = Color(0xFFE0F2FE),
                tertiary = Color(0xFF818CF8),
                previewSwatch = Color(0xFFF472B6),
                previewSecondarySwatch = Color(0xFF38BDF8)
            )
        } else {
            AccentTokens(
                id = "mix_navy_sakura",
                primary = Color(0xFFBE185D),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFCE7F3),
                onPrimaryContainer = Color(0xFF831843),
                secondary = Color(0xFF1D4ED8),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFDBEAFE),
                onSecondaryContainer = Color(0xFF1E3A8A),
                tertiary = Color(0xFF4F46E5),
                previewSwatch = Color(0xFFBE185D),
                previewSecondarySwatch = Color(0xFF1D4ED8)
            )
        }

        "mix_ice_cobalt" -> if (darkTheme) {
            AccentTokens(
                id = "mix_ice_cobalt",
                primary = Color(0xFFE2E8F0),
                onPrimary = Color(0xFF0F172A),
                primaryContainer = Color(0xFF25324B),
                onPrimaryContainer = Color(0xFFF8FAFC),
                secondary = Color(0xFF3B82F6),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFF172D5C),
                onSecondaryContainer = Color(0xFFDBEAFE),
                tertiary = Color(0xFF38BDF8),
                previewSwatch = Color(0xFFE2E8F0),
                previewSecondarySwatch = Color(0xFF3B82F6)
            )
        } else {
            AccentTokens(
                id = "mix_ice_cobalt",
                primary = Color(0xFF1E293B),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE2E8F0),
                onPrimaryContainer = Color(0xFF0F172A),
                secondary = Color(0xFF2563EB),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFDBEAFE),
                onSecondaryContainer = Color(0xFF1E3A8A),
                tertiary = Color(0xFF0284C7),
                previewSwatch = Color(0xFF1E293B),
                previewSecondarySwatch = Color(0xFF2563EB)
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
            "mix_black_red" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF050507),
                card = Color(0xFF0E0E12),
                cardElevated = Color(0xFF17171D),
                overlayCard = Color(0xFF202028),
                borderSubtle = Color(0xFF2E1A1E),
                telemetryCyan = Color(0xFFF87171),
                telemetryBlue = Color(0xFFEF4444)
            )
            "mix_black_gold" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF050507),
                card = Color(0xFF0F0E0A),
                cardElevated = Color(0xFF181610),
                overlayCard = Color(0xFF221F16),
                borderSubtle = Color(0xFF332C18),
                telemetryCyan = Color(0xFFFB923C),
                telemetryBlue = Color(0xFFFACC15)
            )
            "mix_cyber_pink_cyan" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF0A0914),
                card = Color(0xFF131122),
                cardElevated = Color(0xFF1B1931),
                overlayCard = Color(0xFF252140),
                borderSubtle = Color(0xFF34274A),
                telemetryCyan = Color(0xFF22D3EE),
                telemetryBlue = Color(0xFFFF3B8D)
            )
            "mix_emerald_cobalt" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF060E12),
                card = Color(0xFF0D1921),
                cardElevated = Color(0xFF142530),
                overlayCard = Color(0xFF1B3140),
                borderSubtle = Color(0xFF213A4B),
                telemetryCyan = Color(0xFF4F8BFF),
                telemetryBlue = Color(0xFF10E882)
            )
            "mix_violet_coral" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF0E0914),
                card = Color(0xFF171022),
                cardElevated = Color(0xFF211730),
                overlayCard = Color(0xFF2B1E3E),
                borderSubtle = Color(0xFF3A284E),
                telemetryCyan = Color(0xFFFB7185),
                telemetryBlue = Color(0xFFC084FC)
            )
            "mix_black_lime" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF050705),
                card = Color(0xFF0C100C),
                cardElevated = Color(0xFF141B14),
                overlayCard = Color(0xFF1D261D),
                borderSubtle = Color(0xFF273524),
                telemetryCyan = Color(0xFF2DD4BF),
                telemetryBlue = Color(0xFFA3E635)
            )
            "mix_crimson_amber" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF120A08),
                card = Color(0xFF1D110D),
                cardElevated = Color(0xFF281812),
                overlayCard = Color(0xFF342018),
                borderSubtle = Color(0xFF472A1E),
                telemetryCyan = Color(0xFFFBBF24),
                telemetryBlue = Color(0xFFFF5722)
            )
            "mix_mint_indigo" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF070B16),
                card = Color(0xFF0F1526),
                cardElevated = Color(0xFF172038),
                overlayCard = Color(0xFF1F2A4A),
                borderSubtle = Color(0xFF28375E),
                telemetryCyan = Color(0xFF818CF8),
                telemetryBlue = Color(0xFF2DD4BF)
            )
            "mix_navy_sakura" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF070D1A),
                card = Color(0xFF0F182D),
                cardElevated = Color(0xFF162340),
                overlayCard = Color(0xFF1E2E52),
                borderSubtle = Color(0xFF283D69),
                telemetryCyan = Color(0xFF38BDF8),
                telemetryBlue = Color(0xFFF472B6)
            )
            "mix_ice_cobalt" -> DarkOrbitExtendedColors.copy(
                canvas = Color(0xFF080C14),
                card = Color(0xFF111827),
                cardElevated = Color(0xFF192338),
                overlayCard = Color(0xFF222F4A),
                borderSubtle = Color(0xFF2C3D5E),
                telemetryCyan = Color(0xFF3B82F6),
                telemetryBlue = Color(0xFFE2E8F0)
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
            "mix_black_red" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFF6F5F6),
                cardElevated = Color(0xFFECEAED),
                borderSubtle = Color(0xFFDFD4D7),
                telemetryCyan = Color(0xFF18181B),
                telemetryBlue = Color(0xFFDC2626)
            )
            "mix_black_gold" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFFAF7F0),
                cardElevated = Color(0xFFF2EDE0),
                borderSubtle = Color(0xFFE2D9C3),
                telemetryCyan = Color(0xFF18181B),
                telemetryBlue = Color(0xFFB45309)
            )
            "mix_cyber_pink_cyan" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFFBF3F8),
                cardElevated = Color(0xFFF2E7F2),
                borderSubtle = Color(0xFFE4CEDF),
                telemetryCyan = Color(0xFF0284C7),
                telemetryBlue = Color(0xFFDB2777)
            )
            "mix_emerald_cobalt" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFF1F9F7),
                cardElevated = Color(0xFFE4F2EF),
                borderSubtle = Color(0xFFC5E2DC),
                telemetryCyan = Color(0xFF2563EB),
                telemetryBlue = Color(0xFF059669)
            )
            "mix_violet_coral" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFF9F3FA),
                cardElevated = Color(0xFFF2E7F4),
                borderSubtle = Color(0xFFE2CEE6),
                telemetryCyan = Color(0xFFE11D48),
                telemetryBlue = Color(0xFF7E22CE)
            )
            "mix_black_lime" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFF4F8EF),
                cardElevated = Color(0xFFE9F1DF),
                borderSubtle = Color(0xFFD2DFC2),
                telemetryCyan = Color(0xFF18181B),
                telemetryBlue = Color(0xFF4D7C0F)
            )
            "mix_crimson_amber" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFFCF5F0),
                cardElevated = Color(0xFFF7EAE0),
                borderSubtle = Color(0xFFEBD2C0),
                telemetryCyan = Color(0xFFD97706),
                telemetryBlue = Color(0xFFC2410C)
            )
            "mix_mint_indigo" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFF1F7FA),
                cardElevated = Color(0xFFE5EFF6),
                borderSubtle = Color(0xFFCBDCED),
                telemetryCyan = Color(0xFF4338CA),
                telemetryBlue = Color(0xFF0F766E)
            )
            "mix_navy_sakura" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFF5F6FC),
                cardElevated = Color(0xFFEAEFF9),
                borderSubtle = Color(0xFFD2DDF0),
                telemetryCyan = Color(0xFF1D4ED8),
                telemetryBlue = Color(0xFFBE185D)
            )
            "mix_ice_cobalt" -> LightOrbitExtendedColors.copy(
                canvas = Color(0xFFF2F5FA),
                cardElevated = Color(0xFFE7ECF5),
                borderSubtle = Color(0xFFCFD8E8),
                telemetryCyan = Color(0xFF2563EB),
                telemetryBlue = Color(0xFF1E293B)
            )
            else -> LightOrbitExtendedColors
        }
    }
}

private fun ensureOpaqueColor(color: Color): Color {
    return Color((color.toArgb().toLong() and 0x00FFFFFFL) or 0xFF000000L)
}

private fun ensureReadableAccentOnBackground(
    rawColor: Color,
    backgroundColor: Color,
    darkTheme: Boolean,
    minContrast: Double = 4.2
): Color {
    val opaqueArgb = ensureOpaqueColor(rawColor).toArgb()
    val bgArgb = backgroundColor.toArgb()
    if (ColorUtils.calculateContrast(opaqueArgb, bgArgb) >= minContrast) {
        return Color(opaqueArgb)
    }

    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(opaqueArgb, hsl)
    var low = if (darkTheme) hsl[2] else 0.08f
    var high = if (darkTheme) 0.92f else hsl[2]
    var bestArgb = if (darkTheme) 0xFFE2E8F0.toInt() else 0xFF1E293B.toInt()

    // Binary search lightness along the same hue & saturation to satisfy contrast cleanly
    repeat(18) {
        val mid = (low + high) / 2f
        val candidateHsl = floatArrayOf(hsl[0], hsl[1], mid)
        val candidateArgb = ColorUtils.HSLToColor(candidateHsl)
        val contrast = ColorUtils.calculateContrast(candidateArgb, bgArgb)
        if (contrast >= minContrast) {
            bestArgb = candidateArgb
            if (darkTheme) {
                high = mid
            } else {
                low = mid
            }
        } else {
            if (darkTheme) {
                low = mid
            } else {
                high = mid
            }
        }
    }
    return Color(bestArgb)
}

private fun pickReadableOnColor(background: Color): Color {
    val bgArgb = background.toArgb()
    val whiteContrast = ColorUtils.calculateContrast(0xFFFFFFFF.toInt(), bgArgb)
    val darkInk = 0xFF0B0E14.toInt()
    val darkContrast = ColorUtils.calculateContrast(darkInk, bgArgb)
    return if (whiteContrast >= darkContrast) Color.White else Color(darkInk)
}

private fun pickReadableOnContainer(accent: Color, container: Color, darkTheme: Boolean): Color {
    val containerArgb = container.toArgb()
    val candidateTint = if (darkTheme) {
        Color(ColorUtils.blendARGB(accent.toArgb(), 0xFFFFFFFF.toInt(), 0.78f))
    } else {
        Color(ColorUtils.blendARGB(accent.toArgb(), 0xFF0F172A.toInt(), 0.55f))
    }
    if (ColorUtils.calculateContrast(candidateTint.toArgb(), containerArgb) >= 6.0) {
        return candidateTint
    }
    return if (darkTheme) SlateDarkInkPrimary else SlateLightInkPrimary
}

fun resolveCustomOrbitExtendedColors(
    rawMainColor: Color,
    rawSecondaryColor: Color,
    darkTheme: Boolean
): OrbitExtendedColors {
    val mainOpaque = ensureOpaqueColor(rawMainColor)
    val secOpaque = ensureOpaqueColor(rawSecondaryColor)
    val base = if (darkTheme) DarkOrbitExtendedColors else LightOrbitExtendedColors

    val canvas = if (darkTheme) {
        mainOpaque.copy(alpha = 0.06f).compositeOver(SlateDarkBackground)
    } else {
        mainOpaque.copy(alpha = 0.035f).compositeOver(SlateLightBackground)
    }
    val card = if (darkTheme) {
        mainOpaque.copy(alpha = 0.05f).compositeOver(SlateDarkSurface)
    } else {
        SlateLightSurface
    }
    val cardElevated = if (darkTheme) {
        mainOpaque.copy(alpha = 0.07f).compositeOver(SlateDarkSurfaceHigh)
    } else {
        mainOpaque.copy(alpha = 0.05f).compositeOver(SlateLightSurfaceHigh)
    }
    val overlayCard = if (darkTheme) {
        mainOpaque.copy(alpha = 0.08f).compositeOver(SlateDarkSurfaceHighest)
    } else {
        SlateLightSurfaceHighest
    }
    val borderSubtle = if (darkTheme) {
        mainOpaque.copy(alpha = 0.22f).compositeOver(SlateDarkOutline)
    } else {
        mainOpaque.copy(alpha = 0.16f).compositeOver(SlateLightOutline)
    }

    val safeMain = ensureReadableAccentOnBackground(mainOpaque, card, darkTheme)
    val safeSecondary = ensureReadableAccentOnBackground(secOpaque, card, darkTheme)

    return base.copy(
        canvas = canvas,
        card = card,
        cardElevated = cardElevated,
        overlayCard = overlayCard,
        borderSubtle = borderSubtle,
        telemetryBlue = safeMain,
        telemetryCyan = safeSecondary
    )
}

fun resolveCustomAccentTokens(
    rawMainColor: Color,
    rawSecondaryColor: Color,
    darkTheme: Boolean
): AccentTokens {
    val ext = resolveCustomOrbitExtendedColors(rawMainColor, rawSecondaryColor, darkTheme)
    val mainOpaque = ensureOpaqueColor(rawMainColor)
    val secOpaque = ensureOpaqueColor(rawSecondaryColor)

    val safePrimary = ensureReadableAccentOnBackground(mainOpaque, ext.card, darkTheme)
    val safeSecondary = ensureReadableAccentOnBackground(secOpaque, ext.card, darkTheme)
    val safeTertiary = Color(ColorUtils.blendARGB(safePrimary.toArgb(), safeSecondary.toArgb(), 0.5f))

    val onPrimary = pickReadableOnColor(safePrimary)
    val onSecondary = pickReadableOnColor(safeSecondary)

    val primaryContainer = safePrimary.copy(alpha = if (darkTheme) 0.22f else 0.14f).compositeOver(ext.card)
    val onPrimaryContainer = pickReadableOnContainer(safePrimary, primaryContainer, darkTheme)

    val secondaryContainer = safeSecondary.copy(alpha = if (darkTheme) 0.22f else 0.14f).compositeOver(ext.card)
    val onSecondaryContainer = pickReadableOnContainer(safeSecondary, secondaryContainer, darkTheme)

    return AccentTokens(
        id = "custom",
        primary = safePrimary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = safeSecondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = safeTertiary,
        previewSwatch = mainOpaque,
        previewSecondarySwatch = secOpaque
    )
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
