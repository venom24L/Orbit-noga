package com.example

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.OrbitRadii
import com.example.ui.components.OrbitSectionCard
import com.example.ui.theme.OrbitTheme

@Composable
fun IntroSequenceScreen(
    accentColor: Color,
    onFinished: () -> Unit
) {
    val ext = OrbitTheme.colors
    val primary = MaterialTheme.colorScheme.primary
    var currentStep by remember { mutableStateOf(0) }
    var isTextVisible by remember { mutableStateOf(true) }
    var isButtonVisible by remember { mutableStateOf(false) }

    val alpha by animateFloatAsState(
        targetValue = if (isTextVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 500),
        finishedListener = { endedAlpha ->
            if (endedAlpha == 0f) {
                if (currentStep < 2) {
                    currentStep++
                    isTextVisible = true
                } else {
                    onFinished()
                }
            }
        },
        label = "TextAlphaAnimation"
    )

    val buttonAlpha by animateFloatAsState(
        targetValue = if (isButtonVisible && isTextVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 350),
        label = "ButtonAlphaAnimation"
    )

    LaunchedEffect(currentStep, isTextVisible) {
        if (isTextVisible) {
            isButtonVisible = false
            kotlinx.coroutines.delay(500)
            isButtonVisible = true
        }
    }

    val messageText = when (currentStep) {
        0 -> stringResource(id = R.string.intro_msg_1)
        1 -> stringResource(id = R.string.intro_msg_2)
        else -> stringResource(id = R.string.intro_msg_3)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = if (ext.isDark) 0.14f else 0.08f),
                        Color.Transparent
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 20.dp)
            .testTag("intro_sequence_screen")
    ) {
        // Top Step Indicator + Subtle Skip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { idx ->
                    val isActive = idx == currentStep
                    val isDone = idx < currentStep
                    Box(
                        modifier = Modifier
                            .width(if (isActive) 28.dp else 10.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                when {
                                    isActive -> primary
                                    isDone -> ext.telemetryCyan
                                    else -> ext.borderSubtle
                                }
                            )
                    )
                }
            }

            TextButton(
                onClick = onFinished,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.live_tour_skip),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Center Hero Card
        OrbitSectionCard(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .align(Alignment.Center)
                .alpha(alpha),
            borderColor = primary.copy(alpha = 0.35f),
            cornerRadius = OrbitRadii.cardLarge,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 36.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .border(1.5.dp, primary.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = safePainterResource(id = R.drawable.ic_orbit_neon),
                        contentDescription = null,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = messageText,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("intro_message_text")
                )
            }
        }

        // Bottom CTA
        Box(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
                .alpha(buttonAlpha)
        ) {
            Button(
                onClick = {
                    if (isTextVisible && isButtonVisible) {
                        isTextVisible = false
                    }
                },
                enabled = isButtonVisible && isTextVisible,
                colors = ButtonDefaults.buttonColors(
                    containerColor = primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = primary.copy(alpha = 0.25f)
                ),
                shape = RoundedCornerShape(OrbitRadii.control),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("intro_next_button")
            ) {
                Text(
                    text = stringResource(id = R.string.intro_next),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
