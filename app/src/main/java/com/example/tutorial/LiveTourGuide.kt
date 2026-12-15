package com.example.tutorial

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.OrbitRadii
import com.example.ui.theme.OrbitTheme
import com.example.ui.theme.rtlSafeLetterSpacing

/**
 * Complete 9-step live interactive tour covering every Orbit feature.
 * Users can advance, go back, or skip at any step via the Skip Tour button.
 */
enum class TourStep(
    val stepIndex: Int,
    val totalSteps: Int = 9
) {
    ACTIVATE_ORBIT(1),
    HOME_RAM_AND_TELEMETRY(2),
    ORBIT_OVERLAY_TOOLS(3),
    TOOLS_TOGGLES(4),
    STUDIO_BUBBLE_AND_COLLECTION(5),
    STUDIO_PROFILE_AND_COLORS(6),
    PIN_SYSTEM_SHORTCUTS(7),
    WIFI_MONTHLY_AND_APPS(8),
    SETUP_AND_PREFERENCES(9)
}

/**
 * Live interactive guide overlay that navigates across Orbit, Tools, Studio,
 * Shortcuts, Wi-Fi, and Setup while letting users skip at any time.
 */
@Composable
fun LiveTourGuideOverlay(
    currentStep: TourStep,
    isServiceRunning: Boolean,
    onStepChange: (TourStep) -> Unit,
    onDismissTour: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val ext = OrbitTheme.colors
    val layoutDirection = LocalLayoutDirection.current
    val scrollState = rememberScrollState()

    val accentForStep = when (currentStep) {
        TourStep.ACTIVATE_ORBIT,
        TourStep.ORBIT_OVERLAY_TOOLS,
        TourStep.STUDIO_BUBBLE_AND_COLLECTION,
        TourStep.PIN_SYSTEM_SHORTCUTS,
        TourStep.SETUP_AND_PREFERENCES -> cs.primary
        TourStep.HOME_RAM_AND_TELEMETRY,
        TourStep.TOOLS_TOGGLES,
        TourStep.STUDIO_PROFILE_AND_COLORS,
        TourStep.WIFI_MONTHLY_AND_APPS -> ext.telemetryCyan
    }

    val infiniteTransition = rememberInfiniteTransition(label = "tour_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tour_pulse_scale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tour_pulse_alpha"
    )

    val blockingInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ext.scrim)
            .clickable(interactionSource = blockingInteraction, indication = null) { }
            .padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(OrbitRadii.cardLarge))
                .background(ext.overlayCard)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(cs.primary.copy(alpha = 0.65f), ext.borderSubtle)
                    ),
                    shape = RoundedCornerShape(OrbitRadii.cardLarge)
                )
                .verticalScroll(scrollState)
                .padding(22.dp)
        ) {
            // Top Bar: 9 step progress pills + Skip Tour button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (1..currentStep.totalSteps).forEach { stepNum ->
                        val isActive = stepNum == currentStep.stepIndex
                        val isPast = stepNum < currentStep.stepIndex
                        val pillWidth by animateDpAsState(
                            targetValue = if (isActive) 20.dp else 8.dp,
                            label = "tour_pill_$stepNum"
                        )
                        Box(
                            modifier = Modifier
                                .width(pillWidth)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    when {
                                        isActive -> cs.primary
                                        isPast -> ext.telemetryCyan
                                        else -> ext.borderSubtle
                                    }
                                )
                        )
                    }
                }

                TextButton(
                    onClick = onDismissTour,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("live_tour_skip_button"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.live_tour_skip),
                        color = cs.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Step Badge & Icon Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val stepIcon: ImageVector = when (currentStep) {
                    TourStep.ACTIVATE_ORBIT -> Icons.Default.PlayCircle
                    TourStep.HOME_RAM_AND_TELEMETRY -> Icons.Default.Memory
                    TourStep.ORBIT_OVERLAY_TOOLS -> Icons.Default.RadioButtonChecked
                    TourStep.TOOLS_TOGGLES -> Icons.Default.Tune
                    TourStep.STUDIO_BUBBLE_AND_COLLECTION -> Icons.Default.Palette
                    TourStep.STUDIO_PROFILE_AND_COLORS -> Icons.Default.ColorLens
                    TourStep.PIN_SYSTEM_SHORTCUTS -> Icons.Default.NotificationsActive
                    TourStep.WIFI_MONTHLY_AND_APPS -> Icons.Default.Wifi
                    TourStep.SETUP_AND_PREFERENCES -> Icons.Default.Settings
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(accentForStep.copy(alpha = pulseAlpha * 0.24f))
                        .border(1.dp, accentForStep.copy(alpha = pulseAlpha), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = stepIcon,
                        contentDescription = null,
                        tint = accentForStep,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (currentStep) {
                            TourStep.ACTIVATE_ORBIT -> stringResource(id = R.string.live_tour_step1_badge)
                            TourStep.HOME_RAM_AND_TELEMETRY -> stringResource(id = R.string.live_tour_step2_badge)
                            TourStep.ORBIT_OVERLAY_TOOLS -> stringResource(id = R.string.live_tour_step3_badge)
                            TourStep.TOOLS_TOGGLES -> stringResource(id = R.string.live_tour_step4_badge)
                            TourStep.STUDIO_BUBBLE_AND_COLLECTION -> stringResource(id = R.string.live_tour_step5_badge)
                            TourStep.STUDIO_PROFILE_AND_COLORS -> stringResource(id = R.string.live_tour_step6_badge)
                            TourStep.PIN_SYSTEM_SHORTCUTS -> stringResource(id = R.string.live_tour_step7_badge)
                            TourStep.WIFI_MONTHLY_AND_APPS -> stringResource(id = R.string.live_tour_step8_badge)
                            TourStep.SETUP_AND_PREFERENCES -> stringResource(id = R.string.live_tour_step9_badge)
                        },
                        color = accentForStep,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = rtlSafeLetterSpacing(0.8.sp, layoutDirection)
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when (currentStep) {
                            TourStep.ACTIVATE_ORBIT -> stringResource(id = R.string.live_tour_step1_title)
                            TourStep.HOME_RAM_AND_TELEMETRY -> stringResource(id = R.string.live_tour_step2_title)
                            TourStep.ORBIT_OVERLAY_TOOLS -> stringResource(id = R.string.live_tour_step3_title)
                            TourStep.TOOLS_TOGGLES -> stringResource(id = R.string.live_tour_step4_title)
                            TourStep.STUDIO_BUBBLE_AND_COLLECTION -> stringResource(id = R.string.live_tour_step5_title)
                            TourStep.STUDIO_PROFILE_AND_COLORS -> stringResource(id = R.string.live_tour_step6_title)
                            TourStep.PIN_SYSTEM_SHORTCUTS -> stringResource(id = R.string.live_tour_step7_title)
                            TourStep.WIFI_MONTHLY_AND_APPS -> stringResource(id = R.string.live_tour_step8_title)
                            TourStep.SETUP_AND_PREFERENCES -> stringResource(id = R.string.live_tour_step9_title)
                        },
                        color = cs.onSurface,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Informational Description
            Text(
                text = when (currentStep) {
                    TourStep.ACTIVATE_ORBIT -> stringResource(id = R.string.live_tour_step1_desc)
                    TourStep.HOME_RAM_AND_TELEMETRY -> stringResource(id = R.string.live_tour_step2_desc)
                    TourStep.ORBIT_OVERLAY_TOOLS -> stringResource(id = R.string.live_tour_step3_desc)
                    TourStep.TOOLS_TOGGLES -> stringResource(id = R.string.live_tour_step4_desc)
                    TourStep.STUDIO_BUBBLE_AND_COLLECTION -> stringResource(id = R.string.live_tour_step5_desc)
                    TourStep.STUDIO_PROFILE_AND_COLORS -> stringResource(id = R.string.live_tour_step6_desc)
                    TourStep.PIN_SYSTEM_SHORTCUTS -> stringResource(id = R.string.live_tour_step7_desc)
                    TourStep.WIFI_MONTHLY_AND_APPS -> stringResource(id = R.string.live_tour_step8_desc)
                    TourStep.SETUP_AND_PREFERENCES -> stringResource(id = R.string.live_tour_step9_desc)
                },
                color = cs.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Step-Specific Live Context Card
            when (currentStep) {
                TourStep.ACTIVATE_ORBIT -> {
                    val statusTint = if (isServiceRunning) ext.statusSuccess else ext.statusWarning
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                            .background(statusTint.copy(alpha = 0.12f))
                            .border(1.dp, statusTint.copy(alpha = 0.4f), RoundedCornerShape(OrbitRadii.cardMedium))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusTint)
                        )
                        Text(
                            text = if (isServiceRunning) {
                                stringResource(id = R.string.live_tour_step1_active)
                            } else {
                                stringResource(id = R.string.live_tour_step1_inactive)
                            },
                            color = statusTint,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                TourStep.HOME_RAM_AND_TELEMETRY -> {
                    TourContextCallout(
                        icon = Icons.Default.Speed,
                        tint = ext.telemetryCyan,
                        text = stringResource(id = R.string.live_tour_step2_context)
                    )
                }
                TourStep.ORBIT_OVERLAY_TOOLS -> {
                    TourContextCallout(
                        icon = Icons.Default.Widgets,
                        tint = cs.primary,
                        text = stringResource(id = R.string.live_tour_step3_context)
                    )
                }
                TourStep.TOOLS_TOGGLES -> {
                    TourContextCallout(
                        icon = Icons.Default.Tune,
                        tint = ext.telemetryCyan,
                        text = stringResource(id = R.string.live_tour_step4_context)
                    )
                }
                TourStep.STUDIO_BUBBLE_AND_COLLECTION -> {
                    TourContextCallout(
                        icon = Icons.Default.AutoAwesome,
                        tint = cs.primary,
                        text = stringResource(id = R.string.live_tour_step5_context)
                    )
                }
                TourStep.STUDIO_PROFILE_AND_COLORS -> {
                    TourContextCallout(
                        icon = Icons.Default.AccountCircle,
                        tint = ext.telemetryCyan,
                        text = stringResource(id = R.string.live_tour_step6_context)
                    )
                }
                TourStep.PIN_SYSTEM_SHORTCUTS -> {
                    TourContextCallout(
                        icon = Icons.Default.AltRoute,
                        tint = cs.primary,
                        text = stringResource(id = R.string.live_tour_step7_callout)
                    )
                }
                TourStep.WIFI_MONTHLY_AND_APPS -> {
                    TourContextCallout(
                        icon = Icons.Default.DataUsage,
                        tint = ext.telemetryCyan,
                        text = stringResource(id = R.string.live_tour_step8_context)
                    )
                }
                TourStep.SETUP_AND_PREFERENCES -> {
                    TourContextCallout(
                        icon = Icons.Default.Settings,
                        tint = cs.primary,
                        text = stringResource(id = R.string.live_tour_step9_context)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Navigation Buttons Row: Back + Next/Finish
            val steps = TourStep.entries
            val currentIdx = steps.indexOf(currentStep)
            val isLastStep = currentIdx == steps.lastIndex

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentIdx > 0) {
                    OutlinedButton(
                        onClick = { onStepChange(steps[currentIdx - 1]) },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("live_tour_back_button"),
                        shape = RoundedCornerShape(OrbitRadii.control),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.onSurface),
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(id = R.string.live_tour_back),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Button(
                    onClick = {
                        if (isLastStep) {
                            onDismissTour()
                        } else {
                            onStepChange(steps[currentIdx + 1])
                        }
                    },
                    modifier = Modifier
                        .weight(if (currentIdx > 0) 1.5f else 1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("live_tour_next_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cs.primary,
                        contentColor = cs.onPrimary
                    ),
                    shape = RoundedCornerShape(OrbitRadii.control),
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 16.dp)
                ) {
                    Text(
                        text = if (isLastStep) {
                            stringResource(id = R.string.live_tour_finish)
                        } else {
                            stringResource(id = R.string.live_tour_next)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (isLastStep) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TourContextCallout(
    icon: ImageVector,
    tint: Color,
    text: String
) {
    val cs = MaterialTheme.colorScheme
    val ext = OrbitTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OrbitRadii.cardMedium))
            .background(ext.cardElevated)
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(OrbitRadii.cardMedium))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            color = cs.onSurface,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
        )
    }
}
