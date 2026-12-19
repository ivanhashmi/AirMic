package com.airmic.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.airmic.app.ui.model.MicMode
import com.airmic.app.ui.theme.LiveRed
import com.airmic.app.ui.theme.LiveRedGlow
import com.airmic.app.ui.theme.MutedSlate
import com.airmic.app.ui.theme.SurfaceBorderDark
import com.airmic.app.ui.theme.SurfaceElevatedDark
import com.airmic.app.ui.theme.TextPrimary
import com.airmic.app.ui.theme.TextSecondary

@Composable
fun MicControlButton(
    isLive: Boolean,
    micMode: MicMode,
    rmsLevel: Float,
    enabled: Boolean,
    onSetLive: (Boolean) -> Unit,
    onToggleLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current

    val scale by animateFloatAsState(
        targetValue = if (isLive) 0.96f + (rmsLevel * 0.06f) else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f),
        label = "micScale"
    )
    val outerRingSize by animateDpAsState(
        targetValue = if (isLive) 232.dp else 204.dp,
        animationSpec = tween(220),
        label = "ringSize"
    )
    val innerColor by animateColorAsState(
        targetValue = if (isLive) LiveRed else SurfaceElevatedDark,
        animationSpec = tween(160),
        label = "micBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isLive) Color(0xFFFF8590) else SurfaceBorderDark,
        animationSpec = tween(160),
        label = "micBorder"
    )

    val pointerModifier = if (!enabled) {
        Modifier
    } else if (micMode == MicMode.PUSH_TO_TALK) {
        Modifier.pointerInput(micMode) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onSetLive(true)
                waitForUpOrCancellation()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSetLive(false)
            }
        }
    } else {
        Modifier.pointerInput(micMode) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                val up = waitForUpOrCancellation()
                if (up != null) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleLive()
                }
            }
        }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(240.dp),
            contentAlignment = Alignment.Center
        ) {
            // Subtle outer glow ring
            Box(
                modifier = Modifier
                    .size(outerRingSize)
                    .scale(scale)
                    .clip(CircleShape)
                    .background(
                        if (isLive) {
                            Brush.radialGradient(listOf(LiveRedGlow, Color.Transparent))
                        } else {
                            Brush.radialGradient(listOf(MutedSlate.copy(alpha = 0.35f), Color.Transparent))
                        }
                    )
            )

            // Main tactile button
            Box(
                modifier = Modifier
                    .size(176.dp)
                    .scale(scale)
                    .clip(CircleShape)
                    .background(innerColor)
                    .border(3.dp, borderColor, CircleShape)
                    .then(pointerModifier),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (isLive) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        contentDescription = if (isLive) "Microphone live" else "Microphone muted",
                        tint = if (isLive) Color.White else TextPrimary,
                        modifier = Modifier.size(62.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isLive) "LIVE" else "MUTED",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (isLive) Color.White else TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = when {
                !enabled -> "Microphone permission required"
                micMode == MicMode.PUSH_TO_TALK -> "Press & hold to speak"
                isLive -> "Tap to mute"
                else -> "Tap to go live"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}
