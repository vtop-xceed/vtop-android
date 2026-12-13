package dev.vtoppp.vtop.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Preview(name = "AppChip")
@Composable
internal fun AppChipPreview() {
    VtopTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppChip(
                text = "NEXT · 10:05",
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                contentColor = MaterialTheme.colorScheme.primary,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                fontSize = 9.sp,
            )
            AppChip(
                text = "75%",
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                baseStyle = MaterialTheme.typography.labelMedium,
                fontSize = null,
                paddingHorizontal = 10.dp,
                paddingVertical = 3.dp,
            )
        }
    }
}
