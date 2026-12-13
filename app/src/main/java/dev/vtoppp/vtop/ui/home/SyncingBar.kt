package dev.vtoppp.vtop.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vtoppp.vtop.ui.theme.Motion

// ponytail: one in-flow syncing bar for every page; never an overlay — titles never scrolled under
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SyncingBar(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = Motion.BannerEnter,
        exit = Motion.BannerExit,
        modifier = modifier.fillMaxWidth(),
    ) {
        LinearWavyProgressIndicator(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }
}

/**
 * Page shell: syncing bar plus pull-to-refresh. [syncingBarFirst] preserves the
 * two orders already in use (bar above the pull box vs inside it).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppPageScaffold(
    isSyncing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    syncingBarFirst: Boolean = true,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (syncingBarFirst) SyncingBar(visible = isSyncing)
        PullToRefreshBox(
            state = rememberPullToRefreshState(),
            isRefreshing = isSyncing,
            onRefresh = onRefresh,
            modifier = modifier.fillMaxSize(),
            indicator = {},
        ) {
            if (syncingBarFirst) {
                content()
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    SyncingBar(visible = isSyncing)
                    content()
                }
            }
        }
    }
}
