package dev.vtoppp.vtop.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import dev.vtoppp.vtop.ui.theme.VtopTheme

@Preview(name = "EmptyState", widthDp = 400, heightDp = 500)
@Composable
internal fun EmptyStatePreview() {
    VtopTheme {
        EmptyState(
            title = "No marks yet",
            body = "Marks and grades sync from VTOP when you're online.",
            onRefresh = {},
            isSyncing = false,
        )
    }
}
