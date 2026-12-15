package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import java.io.File

data class NeonTheme(
    val id: String,
    val displayName: String,
    val colorValue: Long,
    val colorHexStr: String,
    val secondaryColorValue: Long = colorValue,
    val isMix: Boolean = false,
    val isCustom: Boolean = false
) {
    fun getColor(): Color = Color(colorValue)
    fun getSecondaryColor(): Color = Color(secondaryColorValue)
}

object ThemePreferences {
    private const val PREFS_NAME = "floating_launcher_theme_prefs"
    private const val KEY_COLOR_ID = "neon_color_id"
    private const val KEY_CUSTOM_MAIN_COLOR = "custom_main_color_argb"
    private const val KEY_CUSTOM_SECONDARY_COLOR = "custom_secondary_color_argb"
    private const val KEY_BUBBLE_SIZE = "bubble_size_dp"
    private const val KEY_LANGUAGE = "app_language"
    private const val KEY_FIRST_RUN = "is_first_run"
    private const val KEY_USAGE_PERMISSION_SKIPPED = "usage_permission_skipped"
    private const val KEY_USAGE_WARNING_DISMISSED = "usage_warning_dismissed"
    private const val KEY_INTRO_SEEN = "intro_seen"
    private const val KEY_LIVE_TOUR_COMPLETED = "live_interactive_tour_completed"
    private const val KEY_LANG_SELECTED = "lang_selected_v2"
    private const val KEY_USERNAME = "user_profile_name"
    private const val KEY_THEME_APPEARANCE = "theme_appearance_mode"

    const val CUSTOM_THEME_ID = "custom"

    const val APPEARANCE_SYSTEM = "system"
    const val APPEARANCE_LIGHT = "light"
    const val APPEARANCE_DARK = "dark"

    fun getAppearanceMode(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_THEME_APPEARANCE, APPEARANCE_SYSTEM) ?: APPEARANCE_SYSTEM
    }

    fun setAppearanceMode(context: Context, mode: String) {
        val sanitized = when (mode) {
            APPEARANCE_LIGHT, APPEARANCE_DARK -> mode
            else -> APPEARANCE_SYSTEM
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_THEME_APPEARANCE, sanitized).apply()
    }

    fun getUsername(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_USERNAME, "") ?: ""
    }

    fun setUsername(context: Context, username: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_USERNAME, username.trim()).apply()
    }

    fun hasUsername(context: Context): Boolean {
        return getUsername(context).trim().isNotEmpty()
    }

    fun isLangSelected(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_LANG_SELECTED, false)
    }

    fun setLangSelected(context: Context, selected: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_LANG_SELECTED, selected).apply()
    }
    const val DEFAULT_BUBBLE_SIZE = 56

    fun isIntroSeen(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_INTRO_SEEN, false)
    }

    fun setIntroSeen(context: Context, seen: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_INTRO_SEEN, seen).apply()
    }

    fun isLiveTourCompleted(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_LIVE_TOUR_COMPLETED, false)
    }

    fun setLiveTourCompleted(context: Context, completed: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_LIVE_TOUR_COMPLETED, completed).apply()
    }

    fun isUsagePermissionSkipped(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_USAGE_PERMISSION_SKIPPED, false)
    }

    fun setUsagePermissionSkipped(context: Context, skipped: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_USAGE_PERMISSION_SKIPPED, skipped).apply()
    }

    private const val KEY_SERVICE_USER_ENABLED = "service_user_enabled"

    fun isServiceUserEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SERVICE_USER_ENABLED, true)
    }

    fun setServiceUserEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_SERVICE_USER_ENABLED, enabled).apply()
    }

    fun isUsageWarningDismissed(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_USAGE_WARNING_DISMISSED, false)
    }

    fun setUsageWarningDismissed(context: Context, dismissed: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_USAGE_WARNING_DISMISSED, dismissed).apply()
    }

    val themes = listOf(
        NeonTheme("cyan", "Ocean Cyan", 0xFF22D3EE, "#22D3EE"),
        NeonTheme("blue", "Electric Cobalt", 0xFF4F8BFF, "#4F8BFF"),
        NeonTheme("teal", "Teal Aurora", 0xFF2DD4BF, "#2DD4BF"),
        NeonTheme("green", "Emerald Pulse", 0xFF10E882, "#10E882"),
        NeonTheme("lime", "Lime Volt", 0xFFA3E635, "#A3E635"),
        NeonTheme("yellow", "Amber Gold", 0xFFFACC15, "#FACC15"),
        NeonTheme("orange", "Solar Ember", 0xFFFF6B35, "#FF6B35"),
        NeonTheme("coral", "Coral Sunset", 0xFFFB7185, "#FB7185"),
        NeonTheme("pink", "Crimson Rose", 0xFFFF3B8D, "#FF3B8D"),
        NeonTheme("purple", "Royal Amethyst", 0xFFC084FC, "#C084FC"),
        NeonTheme("indigo", "Cosmic Indigo", 0xFF818CF8, "#818CF8"),
        NeonTheme("slate", "Titanium Mono", 0xFFE2E8F0, "#E2E8F0")
    )

    val mixThemes = listOf(
        NeonTheme("mix_black_red", "Black & Red", 0xFFEF4444, "#EF4444", secondaryColorValue = 0xFF09090B, isMix = true),
        NeonTheme("mix_black_gold", "Black & Gold", 0xFFFACC15, "#FACC15", secondaryColorValue = 0xFF09090B, isMix = true),
        NeonTheme("mix_cyber_pink_cyan", "Pink & Cyan", 0xFFFF3B8D, "#FF3B8D", secondaryColorValue = 0xFF22D3EE, isMix = true),
        NeonTheme("mix_emerald_cobalt", "Emerald & Blue", 0xFF10E882, "#10E882", secondaryColorValue = 0xFF4F8BFF, isMix = true),
        NeonTheme("mix_violet_coral", "Violet & Coral", 0xFFC084FC, "#C084FC", secondaryColorValue = 0xFFFB7185, isMix = true),
        NeonTheme("mix_black_lime", "Black & Lime", 0xFFA3E635, "#A3E635", secondaryColorValue = 0xFF09090B, isMix = true),
        NeonTheme("mix_crimson_amber", "Red & Amber", 0xFFFF5722, "#FF5722", secondaryColorValue = 0xFFFBBF24, isMix = true),
        NeonTheme("mix_mint_indigo", "Mint & Indigo", 0xFF2DD4BF, "#2DD4BF", secondaryColorValue = 0xFF818CF8, isMix = true),
        NeonTheme("mix_navy_sakura", "Navy & Sakura", 0xFFF472B6, "#F472B6", secondaryColorValue = 0xFF38BDF8, isMix = true),
        NeonTheme("mix_ice_cobalt", "Frost & Cobalt", 0xFFE2E8F0, "#E2E8F0", secondaryColorValue = 0xFF3B82F6, isMix = true)
    )

    fun getLanguage(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LANGUAGE, "en") ?: "en"
    }

    fun setLanguage(context: Context, langCode: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LANGUAGE, langCode).apply()
    }

    fun isFirstRun(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_FIRST_RUN, true)
    }

    fun setFirstRun(context: Context, isFirstRun: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_FIRST_RUN, isFirstRun).apply()
    }

    fun getCustomMainColor(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return (prefs.getLong(KEY_CUSTOM_MAIN_COLOR, 0xFF22D3EEL) or 0xFF000000L)
    }

    fun getCustomSecondaryColor(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return (prefs.getLong(KEY_CUSTOM_SECONDARY_COLOR, 0xFFFF3B8DL) or 0xFF000000L)
    }

    fun setCustomColors(context: Context, mainColor: Long, secondaryColor: Long, selectImmediately: Boolean = true) {
        val safeMain = mainColor or 0xFF000000L
        val safeSecondary = secondaryColor or 0xFF000000L
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putLong(KEY_CUSTOM_MAIN_COLOR, safeMain)
            putLong(KEY_CUSTOM_SECONDARY_COLOR, safeSecondary)
            if (selectImmediately) {
                putString(KEY_COLOR_ID, CUSTOM_THEME_ID)
            }
            apply()
        }
    }

    fun getCustomTheme(context: Context): NeonTheme {
        val main = getCustomMainColor(context)
        val secondary = getCustomSecondaryColor(context)
        val hex = String.format("#%06X", (main and 0xFFFFFFL))
        return NeonTheme(
            id = CUSTOM_THEME_ID,
            displayName = "Custom",
            colorValue = main,
            colorHexStr = hex,
            secondaryColorValue = secondary,
            isMix = true,
            isCustom = true
        )
    }

    fun getSelectedTheme(context: Context): NeonTheme {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val id = prefs.getString(KEY_COLOR_ID, "cyan") ?: "cyan"
        if (id == CUSTOM_THEME_ID) {
            return getCustomTheme(context)
        }
        return themes.find { it.id == id }
            ?: mixThemes.find { it.id == id }
            ?: themes[0]
    }

    fun setSelectedTheme(context: Context, themeId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_COLOR_ID, themeId).apply()
    }

    fun getBubbleSize(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_BUBBLE_SIZE, DEFAULT_BUBBLE_SIZE)
    }

    fun setBubbleSize(context: Context, sizeDp: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_BUBBLE_SIZE, sizeDp).apply()
    }

    private const val KEY_BUBBLE_SYMBOL = "bubble_symbol"
    private const val KEY_GLOW_INTENSITY = "glow_intensity"
    private const val KEY_BUBBLE_OPACITY = "bubble_opacity"
    private const val KEY_BORDER_STROKE = "border_stroke_dp"
    private const val KEY_BUBBLE_LABEL = "bubble_label"

    data class BubbleIconItem(
        val id: String,
        val name: String,
        val drawableRes: Int
    )

    fun getBubbleIconDrawableRes(symbolKey: String): Int {
        return when (symbolKey) {
            "crescent_moon", "🪐", "🌙" -> R.drawable.ic_bubble_crescent_moon
            "orbit_ring", "⚡" -> R.drawable.ic_bubble_orbit_ring
            "atom_core", "🌀" -> R.drawable.ic_bubble_atom_core
            "cyber_spark", "🚀" -> R.drawable.ic_bubble_cyber_spark
            "energy_matrix", "💎" -> R.drawable.ic_bubble_energy_matrix
            "galaxy_vortex", "🌐" -> R.drawable.ic_bubble_galaxy_vortex
            "crystal_hex", "🔮" -> R.drawable.ic_bubble_crystal_hex
            "terminal_code" -> R.drawable.ic_bubble_terminal_code
            else -> R.drawable.ic_bubble_crescent_moon
        }
    }

    val bubbleIcons = listOf(
        BubbleIconItem("crescent_moon", "Crescent Moon", R.drawable.ic_bubble_crescent_moon),
        BubbleIconItem("orbit_ring", "Orbit Ring", R.drawable.ic_bubble_orbit_ring),
        BubbleIconItem("atom_core", "Atom Core", R.drawable.ic_bubble_atom_core),
        BubbleIconItem("cyber_spark", "Cyber Spark", R.drawable.ic_bubble_cyber_spark),
        BubbleIconItem("energy_matrix", "Energy Matrix", R.drawable.ic_bubble_energy_matrix),
        BubbleIconItem("galaxy_vortex", "Galaxy Vortex", R.drawable.ic_bubble_galaxy_vortex),
        BubbleIconItem("crystal_hex", "Crystal Hex", R.drawable.ic_bubble_crystal_hex),
        BubbleIconItem("terminal_code", "Terminal Code", R.drawable.ic_bubble_terminal_code)
    )

    fun loadCustomBubbleBitmap(context: Context): Bitmap? {
        val file = File(context.filesDir, "custom_bubble_icon.png")
        return if (file.exists()) {
            try {
                BitmapFactory.decodeFile(file.absolutePath)
            } catch (e: Exception) {
                null
            }
        } else null
    }

    fun isCustomBubbleImageAvailable(context: Context): Boolean {
        return File(context.filesDir, "custom_bubble_icon.png").exists()
    }

    fun getBubbleSymbol(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val symbol = prefs.getString(KEY_BUBBLE_SYMBOL, "crescent_moon") ?: "crescent_moon"
        return if (symbol in listOf("🪐", "🌙", "⚡", "🌀", "🚀", "💎", "🌐", "🔮")) "crescent_moon" else symbol
    }

    fun setBubbleSymbol(context: Context, symbol: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_BUBBLE_SYMBOL, symbol).apply()
    }

    fun getGlowIntensity(context: Context): Float {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getFloat(KEY_GLOW_INTENSITY, 0.7f)
    }

    fun setGlowIntensity(context: Context, intensity: Float) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putFloat(KEY_GLOW_INTENSITY, intensity).apply()
    }

    fun getBubbleOpacity(context: Context): Float {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getFloat(KEY_BUBBLE_OPACITY, 1.0f)
    }

    fun setBubbleOpacity(context: Context, opacity: Float) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putFloat(KEY_BUBBLE_OPACITY, opacity).apply()
    }

    fun getBorderStrokeDp(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_BORDER_STROKE, 2)
    }

    fun setBorderStrokeDp(context: Context, strokeDp: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_BORDER_STROKE, strokeDp).apply()
    }

    private const val KEY_INNER_TINT_COLOR = "inner_tint_color"

    fun getInnerTintColor(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_INNER_TINT_COLOR, 0L)
    }

    fun setInnerTintColor(context: Context, colorValue: Long) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(KEY_INNER_TINT_COLOR, colorValue).apply()
    }

    private const val ORBIT_HEADER_PICTURE_FILENAME = "orbit_header_picture.png"
    private const val KEY_ORBIT_HEADER_PICTURE_SIZE_DP = "orbit_header_picture_size_dp"
    const val DEFAULT_ORBIT_HEADER_PICTURE_SIZE_DP = 64
    const val MIN_ORBIT_HEADER_PICTURE_SIZE_DP = 44
    const val MAX_ORBIT_HEADER_PICTURE_SIZE_DP = 108

    fun getOrbitHeaderPictureSizeDp(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_ORBIT_HEADER_PICTURE_SIZE_DP, DEFAULT_ORBIT_HEADER_PICTURE_SIZE_DP)
            .coerceIn(MIN_ORBIT_HEADER_PICTURE_SIZE_DP, MAX_ORBIT_HEADER_PICTURE_SIZE_DP)
    }

    fun setOrbitHeaderPictureSizeDp(context: Context, sizeDp: Int) {
        val clamped = sizeDp.coerceIn(MIN_ORBIT_HEADER_PICTURE_SIZE_DP, MAX_ORBIT_HEADER_PICTURE_SIZE_DP)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_ORBIT_HEADER_PICTURE_SIZE_DP, clamped).apply()
    }

    fun loadOrbitHeaderBitmap(context: Context): Bitmap? {
        val file = File(context.filesDir, ORBIT_HEADER_PICTURE_FILENAME)
        return if (file.exists()) {
            try {
                BitmapFactory.decodeFile(file.absolutePath)
            } catch (e: Exception) {
                null
            }
        } else null
    }

    fun isOrbitHeaderPictureAvailable(context: Context): Boolean {
        return File(context.filesDir, ORBIT_HEADER_PICTURE_FILENAME).exists()
    }

    fun saveOrbitHeaderBitmap(context: Context, bitmap: Bitmap): Boolean {
        return try {
            val file = File(context.filesDir, ORBIT_HEADER_PICTURE_FILENAME)
            file.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    data class OrbitRingColorOption(
        val id: String,
        val colorHex: Long?,
        val labelResId: Int
    )

    private const val KEY_ORBIT_AVATAR_RING_COLOR = "orbit_avatar_ring_color"
    const val RING_COLOR_RED = "red"
    const val RING_COLOR_WHITE = "white"
    const val RING_COLOR_GREEN = "green"
    const val RING_COLOR_AMBER = "amber"
    const val RING_COLOR_VIOLET = "violet"
    const val RING_COLOR_GREY = "grey"

    val orbitAvatarRingColors = listOf(
        OrbitRingColorOption(RING_COLOR_RED, 0xFFD8342FL, R.string.ring_color_red),
        OrbitRingColorOption(RING_COLOR_WHITE, 0xFFFFFFFFL, R.string.ring_color_white),
        OrbitRingColorOption(RING_COLOR_GREEN, 0xFF3FBF6AL, R.string.ring_color_green),
        OrbitRingColorOption(RING_COLOR_AMBER, 0xFFE8A33DL, R.string.ring_color_amber),
        OrbitRingColorOption(RING_COLOR_VIOLET, 0xFF8B5CF6L, R.string.ring_color_violet),
        OrbitRingColorOption(RING_COLOR_GREY, null, R.string.ring_color_grey)
    )

    fun getOrbitAvatarRingColorId(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_ORBIT_AVATAR_RING_COLOR, RING_COLOR_RED) ?: RING_COLOR_RED
        return if (orbitAvatarRingColors.any { it.id == saved }) saved else RING_COLOR_RED
    }

    fun setOrbitAvatarRingColorId(context: Context, colorId: String) {
        val validId = if (orbitAvatarRingColors.any { it.id == colorId }) colorId else RING_COLOR_RED
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_ORBIT_AVATAR_RING_COLOR, validId).apply()
    }

    fun clearOrbitHeaderPicture(context: Context): Boolean {
        return try {
            val file = File(context.filesDir, ORBIT_HEADER_PICTURE_FILENAME)
            if (file.exists()) file.delete() else true
        } catch (e: Exception) {
            false
        }
    }
}
