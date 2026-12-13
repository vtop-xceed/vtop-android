package dev.vtoppp.vtop.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import dev.vtoppp.vtop.R
import dev.vtoppp.vtop.ui.theme.AppDimens
import dev.vtoppp.vtop.ui.theme.Motion
import dev.vtoppp.vtop.ui.theme.pulseScale
import androidx.compose.ui.tooling.preview.Preview
import dev.vtoppp.vtop.ui.theme.VtopTheme
import androidx.compose.ui.unit.dp

// ponytail: one empty-state shell for every "nothing here yet"; callers pass the copy
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun EmptyState(
    title: String,
    body: String,
    onRefresh: () -> Unit,
    isSyncing: Boolean,
    iconRes: Int = R.drawable.ic_grade,
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 64.dp, start = AppDimens.ScreenHorizontal, end = AppDimens.ScreenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(
            visible = entered,
            enter = fadeIn(tween(Motion.Content)) + scaleIn(initialScale = 0.8f, animationSpec = tween(Motion.Content)),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(56.dp),
            )
        }
        Spacer(Modifier.height(AppDimens.CardPadding))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(AppDimens.CardPadding))
        FilledTonalButton(
            onClick = onRefresh,
            shapes = ButtonDefaults.shapes(),
            enabled = !isSyncing,
            modifier = Modifier.pulseScale(isSyncing, peak = 1.02f),
        ) {
            AnimatedContent(
                targetState = isSyncing,
                transitionSpec = { fadeIn(tween(Motion.Quick)) togetherWith fadeOut(tween(Motion.Fast)) },
                label = "syncLabel",
            ) { syncing ->
                Text(if (syncing) "Syncing…" else "Sync now")
            }
        }
    }
}

@Preview(name = "EmptyState", widthDp = 400, heightDp = 500)
@Composable
private fun EmptyStatePreview() {
    VtopTheme {
        EmptyState(
            title = "No marks yet",
            body = "Marks and grades sync from VTOP when you're online.",
            onRefresh = {},
            isSyncing = false,
        )
    }
}
