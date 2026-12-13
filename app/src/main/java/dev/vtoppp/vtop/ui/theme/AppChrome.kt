package dev.vtoppp.vtop.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.vtoppp.vtop.R
import kotlin.math.absoluteValue

/** Shared spacing and sizing tokens across screens and sheets. */
object AppDimens {
    val ScreenHorizontal = 20.dp
    val ScreenTop = 12.dp
    val ScreenBottom = 24.dp
    val FloatingNavClearance = 96.dp
    val SectionGap = 18.dp
    val ItemGap = 12.dp
    val CompactGap = 8.dp
    val CardPadding = 16.dp
    val CompactPadding = 12.dp
    val SheetHorizontal = 24.dp
    val SheetBottom = 24.dp
    val ButtonHeightPrimary = 52.dp
}

/** Expressive tonal back button used in sub-page headers. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        modifier = modifier.size(40.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_arrow_back),
            contentDescription = "Back",
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Uniform page header with optional back button, subtitle, and trailing content. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppPageHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        if (onBack != null) {
            AppBackButton(onClick = onBack)
            Spacer(Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLargeEmphasized,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(AppDimens.CompactGap))
            trailing()
        }
    }
}

/** Uniform Material 3 modal bottom sheet with consistent surface, drag handle, and inset padding. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppModalBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    ),
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        contentWindowInsets = { WindowInsets.navigationBars },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = AppDimens.SheetHorizontal,
                    end = AppDimens.SheetHorizontal,
                    bottom = AppDimens.SheetBottom,
                ),
            content = content,
        )
    }
}

/** Subtle divider matching the app's card and list hairline styling. */
@Composable
fun AppDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
    )
}

/**
 * Card-deck layer for pager carousels. Scale/alpha/pivot are read inside
 * [graphicsLayer] (draw phase), so swiping does not recompose pages per
 * frame; blur applies only once a page settles off-center.
 */
@Composable
fun Modifier.pagerDeckLayer(pagerState: PagerState, pageIndex: Int): Modifier {
    val currentPage by remember(pagerState) { derivedStateOf { pagerState.currentPage } }
    val settledPage by remember(pagerState) { derivedStateOf { pagerState.settledPage } }
    val blurEnabled = LocalBlurEnabled.current
    return this
        .zIndex(1f - (currentPage - pageIndex).absoluteValue.toFloat())
        .graphicsLayer {
            val delta = (pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction
            val offset = delta.absoluteValue
            val scale = (1f - offset * 0.08f).coerceIn(0.92f, 1f)
            scaleX = scale
            scaleY = scale
            alpha = (1f - offset * 0.60f).coerceIn(0.40f, 1f)
            transformOrigin = TransformOrigin(
                pivotFractionX = when {
                    delta > 0.05f -> 0.95f
                    delta < -0.05f -> 0.05f
                    else -> 0.5f
                },
                pivotFractionY = 0.5f,
            )
        }
        .then(
            if (blurEnabled && settledPage != pageIndex) Modifier.blur(8.dp) else Modifier,
        )
}

/** True while [pageIndex] is the pager's center page; flips once per settle, not per frame. */
@Composable
fun rememberPagerIsCenter(pagerState: PagerState, pageIndex: Int): Boolean {
    val isCenter by remember(pagerState, pageIndex) {
        derivedStateOf {
            ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction)
                .absoluteValue < 0.5f
        }
    }
    return isCenter
}

/** Consistent section header label used across Settings, Marks, and Dashboard. */
@Composable
fun AppSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 4.dp),
    )
}

/** Small tonal label pill. Defaults match the common countdown/badge chips; pass only deviations. */
@Composable
fun AppChip(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    border: BorderStroke? = null,
    shape: Shape = MaterialTheme.shapes.small,
    baseStyle: TextStyle = MaterialTheme.typography.labelSmall,
    fontSize: TextUnit? = 10.sp,
    fontWeight: FontWeight = FontWeight.ExtraBold,
    paddingHorizontal: androidx.compose.ui.unit.Dp = 6.dp,
    paddingVertical: androidx.compose.ui.unit.Dp = 2.dp,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    Surface(shape = shape, color = containerColor, border = border, modifier = modifier) {
        Text(
            text = text,
            style = if (fontSize != null) baseStyle.copy(fontSize = fontSize) else baseStyle,
            fontWeight = fontWeight,
            color = contentColor,
            modifier = Modifier.padding(horizontal = paddingHorizontal, vertical = paddingVertical),
            maxLines = maxLines,
            overflow = overflow,
        )
    }
}

/** Pulsing-context LIVE chip shared by attendance and upcoming-exam cards. */
@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = AttendanceGreen.copy(alpha = 0.2f),
        border = BorderStroke(1.dp, AttendanceGreen.copy(alpha = 0.6f)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .background(AttendanceGreen, CircleShape),
            )
            Text(
                text = "LIVE",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                fontWeight = FontWeight.ExtraBold,
                color = AttendanceGreen,
            )
        }
    }
}

@Preview(name = "AppChip")
@Composable
private fun AppChipPreview() {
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
