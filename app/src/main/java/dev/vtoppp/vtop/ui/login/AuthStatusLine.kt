package dev.vtoppp.vtop.ui.login

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vtoppp.vtop.ui.theme.AppDimens
import dev.vtoppp.vtop.ui.theme.Motion
import dev.vtoppp.vtop.ui.theme.StatusColors

internal enum class AuthStatusKind { Info, Busy, Success, Error }

/**
 * The one status line for auth screens: an optional dot plus one sentence,
 * swapped with a fade and announced politely (login) or assertively (PIN).
 */
@Composable
internal fun AuthStatusLine(
    text: String?,
    kind: AuthStatusKind = AuthStatusKind.Info,
    modifier: Modifier = Modifier,
    assertive: Boolean = false,
    showDot: Boolean = true,
    minHeight: Dp = 26.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .semantics { liveRegion = if (assertive) LiveRegionMode.Assertive else LiveRegionMode.Polite },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                fadeIn(tween(Motion.Quick)) togetherWith fadeOut(tween(Motion.Fast))
            },
            label = "authStatusLine",
        ) { shown ->
            if (shown == null) {
                Spacer(Modifier.height(1.dp))
            } else if (showDot) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppDimens.CompactGap),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when (kind) {
                                    AuthStatusKind.Error -> MaterialTheme.colorScheme.error
                                    AuthStatusKind.Busy -> MaterialTheme.colorScheme.primary
                                    AuthStatusKind.Success -> StatusColors.Success
                                    AuthStatusKind.Info -> MaterialTheme.colorScheme.outline
                                },
                            ),
                    )
                    Text(
                        text = shown,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    text = shown,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = if (kind == AuthStatusKind.Error) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}
