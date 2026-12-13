package dev.vtoppp.vtop.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vtoppp.vtop.R
import dev.vtoppp.vtop.ui.theme.AppDimens

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun FloatingDashboardNavBar(
        selectedTab: Int,
        onTabSelected: (Int) -> Unit,
        modifier: Modifier = Modifier,
) {
    Surface(
            modifier = modifier.padding(horizontal = 28.dp).height(64.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f),
            tonalElevation = 8.dp,
            shadowElevation = 12.dp,
            border =
                    BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    ),
    ) {
        Row(
                modifier =
                        Modifier.fillMaxSize()
                                .padding(horizontal = AppDimens.CompactGap, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically,
        ) {
            val items =
                    listOf(
                            Pair(R.drawable.ic_home, "Home"),
                            Pair(R.drawable.ic_calendar, "Academic Calendar"),
                            Pair(R.drawable.ic_grade, "Marks"),
                            Pair(R.drawable.ic_settings, "Settings"),
                    )

            items.forEachIndexed { index, (iconRes, label) ->
                val isSelected = selectedTab == index
                val iconScale by
                        animateFloatAsState(
                                targetValue = if (isSelected) 1.15f else 1f,
                                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                                label = "tab_icon_$index",
                        )

                IconToggleButton(
                        checked = isSelected,
                        onCheckedChange = { onTabSelected(index) },
                        shapes =
                                IconButtonDefaults.toggleableShapes(
                                        shape = CircleShape,
                                        pressedShape = CircleShape,
                                        checkedShape = CircleShape,
                                ),
                        colors =
                                IconButtonDefaults.iconToggleButtonColors(
                                        containerColor = Color.Transparent,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        checkedContainerColor =
                                                MaterialTheme.colorScheme.primaryContainer,
                                        checkedContentColor =
                                                MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                        modifier = Modifier.height(48.dp).weight(1f).padding(horizontal = 4.dp),
                ) {
                    Icon(
                            painter = painterResource(iconRes),
                            contentDescription = label,
                            modifier =
                                    Modifier.size(24.dp).graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    },
                    )
                }
            }
        }
    }
}
