package dev.vtoppp.vtop.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.vtoppp.vtop.R
import dev.vtoppp.vtop.ui.theme.StatusColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun FluidStatusPill(
        isReady: Boolean,
        label: String,
        readyLabel: String,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
        isError: Boolean = false,
        readyIcon: Int = R.drawable.ic_check,
) {
    var userToggled by remember { mutableStateOf(false) }
    // Terminal states (ready or failure) keep the result label visible for 3s,
    // then collapse to a colored dot. Ongoing stages always stay expanded.
    var terminalVisible by remember { mutableStateOf(false) }

    LaunchedEffect(isReady, isError) {
        if (isReady || isError) {
            terminalVisible = true
            delay(3000L)
            terminalVisible = false
        } else {
            terminalVisible = false
        }
    }

    LaunchedEffect(userToggled) {
        if (userToggled) {
            delay(4000L)
            userToggled = false
        }
    }

    val showExpanded = (!isReady && !isError) || terminalVisible || userToggled
    val pillColorEffects = MaterialTheme.motionScheme.fastEffectsSpec<Color>()

    val backgroundColor by
            animateColorAsState(
                    targetValue =
                            when {
                                isError -> MaterialTheme.colorScheme.errorContainer
                                isReady && !userToggled -> StatusColors.Success
                                isReady && userToggled -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                    animationSpec = pillColorEffects,
                    label = "pillBg",
            )

    val contentColor by
            animateColorAsState(
                    targetValue =
                            when {
                                isError -> MaterialTheme.colorScheme.onErrorContainer
                                isReady && !userToggled -> Color.White
                                isReady && userToggled ->
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    animationSpec = pillColorEffects,
                    label = "pillContent",
            )

    val pillFadeEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val pillScaleSpatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

    Box(
            contentAlignment = Alignment.Center,
            modifier =
                    modifier.animateContentSize(
                                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                            )
                            .clip(CircleShape)
                            .background(backgroundColor)
                            .clickable(
                                    onClickLabel = if (isReady) readyLabel else label,
                            ) {
                                if (isReady || isError) {
                                    userToggled = !userToggled
                                }
                                onClick()
                            },
    ) {
        AnimatedContent(
                targetState = showExpanded,
                transitionSpec = {
                    fadeIn(pillFadeEffects) +
                            scaleIn(pillScaleSpatial) togetherWith
                            fadeOut(pillFadeEffects) +
                            scaleOut(pillFadeEffects)
                },
                label = "pillContent",
        ) { expanded ->
            if (expanded) {
                Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier =
                                Modifier.height(20.dp).padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    MorphingStatusIcon(
                            isReady = isReady,
                            isError = isError,
                            contentColor = contentColor,
                            readyLabel = readyLabel,
                            readyIcon = readyIcon,
                            modifier = Modifier.size(10.dp),
                    )

                    Spacer(Modifier.width(4.dp))
                    Text(
                            text = if (isReady) readyLabel else label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                    )
                }
            } else {
                // Settled dot: green for ready, red for failure (background is the dot).
                Box(modifier = Modifier.size(8.dp))
            }
        }
    }
}
