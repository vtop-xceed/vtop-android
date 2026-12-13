package dev.vtoppp.vtop.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import dev.vtoppp.vtop.ui.theme.VtopTheme

@Preview(name = "Deck section", widthDp = 400)
@Composable
internal fun DeckSectionPreview() {
    VtopTheme {
        Column {
            DeckSectionHeader(title = "Attendance", onOpen = {}, countText = "3/9")
            DeckEmptyCard(
                title = "No attendance cached yet",
                body = "Sync when online to load attendance",
                onClick = {},
            )
        }
    }
}
