package dev.vtoppp.vtop.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.tween

// ponytail: one duration ladder for the whole app; callers read from here, never raw numbers
// Scheme tokens: MarksBits reads MotionScheme via MaterialTheme.motionScheme; the ladder
// stays at tuned tween durations because scheme specs are springs with different timing.
object Motion {
    const val Fast = 150
    const val Quick = 200
    const val Content = 250
    const val Color = 350
    const val Slow = 800
    const val PulseMs = 700
    const val PulseMinAlpha = 0.3f

    val BannerEnter: EnterTransition = fadeIn(tween(Quick)) + expandVertically(tween(Content))
    val BannerExit: ExitTransition = fadeOut(tween(Fast)) + shrinkVertically(tween(Fast))
}

/** Horizontal refusal shake. Re-runs when [trigger] changes; [runOnFirst] shakes on first composition too. */
@Composable
fun Modifier.shakeX(trigger: Any?, runOnFirst: Boolean = false): Modifier {
    val shake = remember { Animatable(0f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(trigger) {
        if (first) {
            first = false
            if (!runOnFirst) return@LaunchedEffect
        }
        shake.snapTo(0f)
        shake.animateTo(
            1f,
            keyframes {
                durationMillis = 280
                0f at 0
                -8f at 60
                8f at 140
                -4f at 210
                0f at 280
            },
        )
    }
    return this.offset(x = shake.value.dp)
}

/** Gentle 1.00 <-> [peak] pulse while [active], settling back to 1.00 when it stops. */
@Composable
fun Modifier.pulseScale(active: Boolean, peak: Float = 1.04f): Modifier {
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(active) {
        if (active) {
            while (true) {
                pulse.animateTo(peak, tween(600))
                pulse.animateTo(1f, tween(600))
            }
        } else {
            pulse.animateTo(1f, tween(Motion.Fast))
        }
    }
    return this.graphicsLayer {
        scaleX = pulse.value
        scaleY = pulse.value
    }
}
