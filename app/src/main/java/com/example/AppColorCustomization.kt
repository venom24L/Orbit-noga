package com.example

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.example.ui.components.OrbitRadii
import com.example.ui.components.OrbitSectionCard
import com.example.ui.theme.OrbitTheme
import com.example.ui.theme.resolveAccentTokens
import com.example.ui.theme.resolveCustomAccentTokens
import com.example.ui.theme.resolveCustomOrbitExtendedColors
import com.example.ui.theme.resolveOrbitExtendedColors
import com.example.ui.theme.rtlSafeLetterSpacing
import kotlin.math.roundToInt

@Composable
fun AppColorSetSection(
    context: Context,
    activeTheme: NeonTheme,
    onThemeChanged: (NeonTheme) -> Unit,
    isServiceRunning: Boolean,
    onNavigateToStudioCustomColor: (() -> Unit)? = null
) {
    val primary = MaterialTheme.colorScheme.primary
    val ext = OrbitTheme.colors

    // Default to Mixes tab if a mix theme is active; otherwise Solids tab
    var selectedSubTab by remember(activeTheme.id) {
        mutableIntStateOf(if (activeTheme.isMix && !activeTheme.isCustom) 1 else 0)
    }

    fun selectTheme(theme: NeonTheme) {
        ThemePreferences.setSelectedTheme(context, theme.id)
        onThemeChanged(theme)
        if (isServiceRunning) {
            val serviceIntent = Intent(context, FloatingLauncherService::class.java).apply {
                action = FloatingLauncherService.ACTION_UPDATE_THEME
            }
            context.startService(serviceIntent)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(OrbitRadii.control))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.color_palette_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(id = R.string.color_palette_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (activeTheme.isCustom) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(OrbitRadii.control),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        DualColorOrb(
                            primaryColor = activeTheme.getColor(),
                            secondaryColor = activeTheme.getSecondaryColor(),
                            borderColor = primary,
                            sizeDp = 22
                        )
                        Text(
                            text = stringResource(id = R.string.custom_color_active_banner),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (onNavigateToStudioCustomColor != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(OrbitRadii.badge))
                                .background(primary)
                                .clickable { onNavigateToStudioCustomColor() }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("edit_custom_colors_in_studio_btn")
                        ) {
                            Text(
                                text = stringResource(id = R.string.custom_color_edit_in_studio),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Small Tab Switcher: Colors | Mixes
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 40.dp),
            shape = RoundedCornerShape(10.dp),
            color = ext.cardElevated,
            border = BorderStroke(1.dp, ext.borderSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    0 to stringResource(id = R.string.color_set_tab_solids),
                    1 to stringResource(id = R.string.color_set_tab_mixes)
                ).forEach { (tabIdx, title) ->
                    val isSelected = selectedSubTab == tabIdx
                    val bg by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        animationSpec = tween(160),
                        label = "color_set_tab_bg"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(bg)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) primary.copy(alpha = 0.55f) else Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedSubTab = tabIdx }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("color_set_subtab_${if (tabIdx == 0) "colors" else "mixes"}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (selectedSubTab == 0) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("settings_color_palette_grid")
            ) {
                ThemePreferences.themes.chunked(4).forEach { rowThemes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowThemes.forEach { theme ->
                            val isSelected = theme.id == activeTheme.id
                            val adapted = resolveAccentTokens(theme.id, ext.isDark)
                            val adaptedExt = resolveOrbitExtendedColors(theme.id, ext.isDark)
                            val themeLabelRes = when (theme.id) {
                                "cyan" -> R.string.theme_name_cyan
                                "blue" -> R.string.theme_name_blue
                                "teal" -> R.string.theme_name_teal
                                "green" -> R.string.theme_name_green
                                "lime" -> R.string.theme_name_lime
                                "yellow" -> R.string.theme_name_yellow
                                "orange" -> R.string.theme_name_orange
                                "coral" -> R.string.theme_name_coral
                                "pink" -> R.string.theme_name_pink
                                "purple" -> R.string.theme_name_purple
                                "indigo" -> R.string.theme_name_indigo
                                "slate" -> R.string.theme_name_slate
                                else -> R.string.theme_name_cyan
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 64.dp)
                                    .clip(RoundedCornerShape(OrbitRadii.control))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer else ext.cardElevated
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) primary else ext.borderSubtle,
                                        shape = RoundedCornerShape(OrbitRadii.control)
                                    )
                                    .clickable { selectTheme(theme) }
                                    .padding(horizontal = 4.dp, vertical = 8.dp)
                                    .testTag("settings_theme_chip_${theme.id}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(adaptedExt.canvas)
                                        .border(2.dp, adapted.primary, CircleShape)
                                        .padding(4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(adapted.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = adapted.onPrimary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = stringResource(id = themeLabelRes),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        letterSpacing = 0.sp
                                    ),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Mixes Tab: 10 dual-tone / combined color themes
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("settings_color_mixes_grid")
            ) {
                ThemePreferences.mixThemes.chunked(2).forEach { rowMixes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowMixes.forEach { mixTheme ->
                            val isSelected = mixTheme.id == activeTheme.id
                            val adapted = resolveAccentTokens(mixTheme.id, ext.isDark)
                            val mixLabelRes = when (mixTheme.id) {
                                "mix_black_red" -> R.string.mix_name_black_red
                                "mix_black_gold" -> R.string.mix_name_black_gold
                                "mix_cyber_pink_cyan" -> R.string.mix_name_cyber_pink_cyan
                                "mix_emerald_cobalt" -> R.string.mix_name_emerald_cobalt
                                "mix_violet_coral" -> R.string.mix_name_violet_coral
                                "mix_black_lime" -> R.string.mix_name_black_lime
                                "mix_crimson_amber" -> R.string.mix_name_crimson_amber
                                "mix_mint_indigo" -> R.string.mix_name_mint_indigo
                                "mix_navy_sakura" -> R.string.mix_name_navy_sakura
                                "mix_ice_cobalt" -> R.string.mix_name_ice_cobalt
                                else -> R.string.mix_name_black_red
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 52.dp)
                                    .clip(RoundedCornerShape(OrbitRadii.control))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer else ext.cardElevated
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) primary else ext.borderSubtle,
                                        shape = RoundedCornerShape(OrbitRadii.control)
                                    )
                                    .clickable { selectTheme(mixTheme) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("settings_mix_chip_${mixTheme.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DualColorOrb(
                                    primaryColor = adapted.previewSwatch,
                                    secondaryColor = adapted.previewSecondarySwatch,
                                    borderColor = if (isSelected) primary else ext.borderSubtle,
                                    sizeDp = 28,
                                    showCheck = isSelected,
                                    checkTint = adapted.onPrimary
                                )
                                Text(
                                    text = stringResource(id = mixLabelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DualColorOrb(
    primaryColor: Color,
    secondaryColor: Color,
    borderColor: Color,
    sizeDp: Int = 28,
    showCheck: Boolean = false,
    checkTint: Color = Color.White
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .border(1.5.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawArc(
                color = secondaryColor,
                startAngle = 90f,
                sweepAngle = 180f,
                useCenter = true
            )
            drawArc(
                color = primaryColor,
                startAngle = -90f,
                sweepAngle = 180f,
                useCenter = true
            )
        }
        if (showCheck) {
            Box(
                modifier = Modifier
                    .size((sizeDp * 0.56f).dp)
                    .clip(CircleShape)
                    .background(primaryColor.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = checkTint,
                    modifier = Modifier.size((sizeDp * 0.38f).dp)
                )
            }
        }
    }
}

@Composable
fun StudioCustomAppColorCard(
    context: Context,
    activeTheme: NeonTheme,
    onThemeChanged: (NeonTheme) -> Unit,
    isServiceRunning: Boolean
) {
    val primary = MaterialTheme.colorScheme.primary
    val ext = OrbitTheme.colors
    val layoutDirection = LocalLayoutDirection.current

    var mainColorLong by remember { mutableStateOf(ThemePreferences.getCustomMainColor(context)) }
    var secondaryColorLong by remember { mutableStateOf(ThemePreferences.getCustomSecondaryColor(context)) }
    var editingSlot by remember { mutableIntStateOf(0) } // 0 = Main, 1 = Secondary

    val currentSlotColorInt = (if (editingSlot == 0) mainColorLong else secondaryColorLong).toInt()
    val initialHsv = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(currentSlotColorInt, it) }
    }

    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }

    // Keep HSV sliders synchronized if quick swatches or slot switches happen
    LaunchedEffect(editingSlot) {
        val hsv = FloatArray(3)
        val col = (if (editingSlot == 0) mainColorLong else secondaryColorLong).toInt()
        android.graphics.Color.colorToHSV(col, hsv)
        hue = hsv[0]
        saturation = hsv[1]
        value = hsv[2]
    }

    fun updateActiveSlotFromHsv(newH: Float, newS: Float, newV: Float) {
        hue = newH
        saturation = newS
        value = newV
        val argb = android.graphics.Color.HSVToColor(floatArrayOf(newH, newS, newV))
        val colorLong = (argb.toLong() and 0x00FFFFFFL) or 0xFF000000L
        if (editingSlot == 0) {
            mainColorLong = colorLong
        } else {
            secondaryColorLong = colorLong
        }
    }

    fun updateActiveSlotFromLong(colorLong: Long) {
        val safeLong = (colorLong and 0x00FFFFFFL) or 0xFF000000L
        if (editingSlot == 0) {
            mainColorLong = safeLong
        } else {
            secondaryColorLong = safeLong
        }
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(safeLong.toInt(), hsv)
        hue = hsv[0]
        saturation = hsv[1]
        value = hsv[2]
    }

    val mainColor = Color(mainColorLong)
    val secondaryColor = Color(secondaryColorLong)

    // Preview using the exact contrast-safe theme engine so user sees guaranteed-readable results
    val previewAccent = remember(mainColorLong, secondaryColorLong, ext.isDark) {
        resolveCustomAccentTokens(mainColor, secondaryColor, ext.isDark)
    }
    val previewExt = remember(mainColorLong, secondaryColorLong, ext.isDark) {
        resolveCustomOrbitExtendedColors(mainColor, secondaryColor, ext.isDark)
    }

    val quickSwatches = listOf(
        0xFF09090BL, // Obsidian Black
        0xFFFFFFFFL, // Pure White
        0xFFEF4444L, // Crimson Red
        0xFFFF6B35L, // Solar Orange
        0xFFFACC15L, // Molten Gold
        0xFF10E882L, // Emerald
        0xFF22D3EEL, // Ocean Cyan
        0xFF4F8BFFL, // Electric Cobalt
        0xFFC084FCL, // Royal Purple
        0xFFFF3B8DL  // Neon Pink
    )

    OrbitSectionCard(
        cornerRadius = OrbitRadii.cardMedium,
        borderColor = if (activeTheme.isCustom) primary.copy(alpha = 0.55f) else ext.borderSubtle,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(id = R.string.studio_custom_app_color_header),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = rtlSafeLetterSpacing(1.sp, layoutDirection)
                ),
                color = primary
            )
            if (activeTheme.isCustom) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, primary.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = stringResource(id = R.string.active),
                        style = MaterialTheme.typography.labelSmall,
                        color = primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(id = R.string.studio_custom_app_color_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(id = R.string.studio_custom_app_color_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Main & Secondary Color Selector Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(
                Triple(0, stringResource(id = R.string.studio_main_color_label), mainColorLong),
                Triple(1, stringResource(id = R.string.studio_secondary_color_label), secondaryColorLong)
            ).forEach { (slotIdx, label, colorLong) ->
                val isSlotSelected = editingSlot == slotIdx
                val hexStr = String.format("#%06X", (colorLong and 0xFFFFFFL))
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .background(
                            if (isSlotSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else ext.cardElevated
                        )
                        .border(
                            width = if (isSlotSelected) 1.5.dp else 1.dp,
                            color = if (isSlotSelected) primary else ext.borderSubtle,
                            shape = RoundedCornerShape(OrbitRadii.control)
                        )
                        .clickable { editingSlot = slotIdx }
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .testTag("studio_custom_color_slot_${if (slotIdx == 0) "main" else "secondary"}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(colorLong))
                            .border(1.5.dp, ext.borderSubtle, CircleShape)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSlotSelected) FontWeight.Bold else FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = hexStr,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
                                textDirection = TextDirection.Ltr
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Interactive HSV Sliders for the selected slot
        val pureHueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
        val satStartColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0f, value.coerceAtLeast(0.25f))))
        val satEndColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, value.coerceAtLeast(0.25f))))
        val valEndColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, 1f)))

        GradientColorSlider(
            label = stringResource(id = R.string.studio_color_hue),
            fraction = (hue / 360f).coerceIn(0f, 1f),
            gradientColors = listOf(
                Color.Red,
                Color.Yellow,
                Color.Green,
                Color.Cyan,
                Color.Blue,
                Color.Magenta,
                Color.Red
            ),
            thumbColor = pureHueColor,
            onFractionChange = { f -> updateActiveSlotFromHsv(f * 360f, saturation, value) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        GradientColorSlider(
            label = stringResource(id = R.string.studio_color_saturation),
            fraction = saturation.coerceIn(0f, 1f),
            gradientColors = listOf(satStartColor, satEndColor),
            thumbColor = Color(currentSlotColorInt),
            onFractionChange = { f -> updateActiveSlotFromHsv(hue, f, value) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        GradientColorSlider(
            label = stringResource(id = R.string.studio_color_brightness),
            fraction = value.coerceIn(0f, 1f),
            gradientColors = listOf(Color.Black, valEndColor),
            thumbColor = Color(currentSlotColorInt),
            onFractionChange = { f -> updateActiveSlotFromHsv(hue, saturation, f) }
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(id = R.string.studio_color_quick_swatches),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            quickSwatches.forEach { swatchLong ->
                val isSelected = (currentSlotColorInt.toLong() and 0xFFFFFFL) == (swatchLong and 0xFFFFFFL)
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(swatchLong))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) primary else ext.borderSubtle,
                            shape = CircleShape
                        )
                        .clickable { updateActiveSlotFromLong(swatchLong) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        val lum = ColorUtils.calculateLuminance(swatchLong.toInt())
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = if (lum > 0.5) Color.Black else Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Live Dual-Color Contrast-Safe Preview Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(OrbitRadii.control),
            color = previewExt.card,
            border = BorderStroke(1.dp, previewExt.borderSubtle)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(previewAccent.primary, previewAccent.secondary)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(id = R.string.studio_color_preview_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = previewExt.inkPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = previewAccent.secondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.studio_color_preview_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = previewAccent.secondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(OrbitRadii.badge),
                            color = previewAccent.primary
                        ) {
                            Text(
                                text = stringResource(id = R.string.studio_color_preview_sample_btn),
                                style = MaterialTheme.typography.labelMedium,
                                color = previewAccent.onPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(OrbitRadii.badge),
                            color = previewAccent.secondaryContainer,
                            border = BorderStroke(1.dp, previewAccent.secondary.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = stringResource(id = R.string.studio_color_preview_sample_chip),
                                style = MaterialTheme.typography.labelMedium,
                                color = previewAccent.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(previewAccent.primary, previewAccent.secondary)
                                    )
                                )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = {
                ThemePreferences.setCustomColors(
                    context = context,
                    mainColor = mainColorLong,
                    secondaryColor = secondaryColorLong,
                    selectImmediately = true
                )
                onThemeChanged(ThemePreferences.getCustomTheme(context))
                Toast.makeText(
                    context,
                    context.getString(R.string.studio_custom_colors_applied),
                    Toast.LENGTH_SHORT
                ).show()
                if (isServiceRunning) {
                    val serviceIntent = Intent(context, FloatingLauncherService::class.java).apply {
                        action = FloatingLauncherService.ACTION_UPDATE_THEME
                    }
                    context.startService(serviceIntent)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("apply_custom_app_colors_button"),
            shape = RoundedCornerShape(OrbitRadii.control),
            colors = ButtonDefaults.buttonColors(
                containerColor = previewAccent.primary,
                contentColor = previewAccent.onPrimary
            )
        ) {
            Icon(
                imageVector = Icons.Default.ColorLens,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(id = R.string.studio_apply_custom_colors),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun GradientColorSlider(
    label: String,
    fraction: Float,
    gradientColors: List<Color>,
    thumbColor: Color,
    onFractionChange: (Float) -> Unit
) {
    val ext = OrbitTheme.colors
    val density = LocalDensity.current
    val currentOnFractionChange by rememberUpdatedState(onFractionChange)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${(fraction * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Ltr),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            currentOnFractionChange((offset.x / w).coerceIn(0f, 1f))
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            currentOnFractionChange((change.position.x / w).coerceIn(0f, 1f))
                        }
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                val trackHeight = 12.dp
                val thumbSize = 22.dp
                val maxWidthPx = with(density) { maxWidth.toPx() }
                val thumbSizePx = with(density) { thumbSize.toPx() }
                val usablePx = (maxWidthPx - thumbSizePx).coerceAtLeast(1f)
                val thumbOffsetPx = (fraction.coerceIn(0f, 1f) * usablePx).roundToInt()

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(trackHeight)
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(gradientColors))
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(50))
                )

                Box(
                    modifier = Modifier
                        .offset { IntOffset(thumbOffsetPx, 0) }
                        .size(thumbSize)
                        .clip(CircleShape)
                        .background(thumbColor)
                        .border(2.5.dp, Color.White, CircleShape)
                        .border(1.dp, Color.Black.copy(alpha = 0.35f), CircleShape)
                )
            }
        }
    }
}
