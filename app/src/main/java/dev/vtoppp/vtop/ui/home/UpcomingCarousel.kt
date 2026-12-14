@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package dev.vtoppp.vtop.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vtoppp.vtop.R
import dev.vtoppp.vtop.data.CalendarAgenda
import dev.vtoppp.vtop.data.CalendarDayEvent
import dev.vtoppp.vtop.data.toLocalDateOrNull
import dev.vtoppp.vtop.data.ExamScheduleEntry
import dev.vtoppp.vtop.data.UpcomingItem
import dev.vtoppp.vtop.ui.theme.AppDimens
import dev.vtoppp.vtop.ui.theme.LiveBadge
import dev.vtoppp.vtop.ui.theme.pagerDeckLayer
import dev.vtoppp.vtop.ui.theme.AppChip
import dev.vtoppp.vtop.ui.theme.rememberPagerIsCenter
import dev.vtoppp.vtop.ui.theme.AttendanceGreen
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

@Composable
internal fun UpcomingCarouselSection(
    events: List<CalendarDayEvent>,
    exams: List<ExamScheduleEntry>,
    now: LocalDateTime,
    onOpenCalendarDay: (String) -> Unit,
    onOpenUpcoming: () -> Unit,
) {
    val (upcomingItems, focusIndex) = remember(events, exams, now) {
        CalendarAgenda.buildUpcomingItems(events, exams, now)
    }

    val initialPage = focusIndex.coerceIn(0, (upcomingItems.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { upcomingItems.size },
    )
    var lastFocusedKey by remember { mutableStateOf<String?>(null) }
    val targetFocusKey = upcomingItems.getOrNull(focusIndex)?.key
    LaunchedEffect(focusIndex, upcomingItems.size, targetFocusKey) {
        if (upcomingItems.isNotEmpty() && !pagerState.isScrollInProgress) {
            val target = focusIndex.coerceIn(0, upcomingItems.size - 1)
            if (lastFocusedKey != targetFocusKey) {
                lastFocusedKey = targetFocusKey
                if (pagerState.currentPage != target) {
                    pagerState.animateScrollToPage(target)
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        DeckSectionHeader(
            title = "Upcoming",
            onOpen = onOpenUpcoming,
        )

        Spacer(Modifier.height(10.dp))

        if (upcomingItems.isEmpty()) {
            DeckEmptyCard(
                title = "No upcoming exams or events",
                body = "Pull down to sync latest schedule when online",
                onClick = onOpenUpcoming,
            )
        } else {
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = 40.dp),
                beyondViewportPageCount = 1,
                pageSpacing = (-6).dp,
                verticalAlignment = Alignment.CenterVertically,
                flingBehavior = PagerDefaults.flingBehavior(
                    pagerState,
                    snapAnimationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
            ) { pageIndex ->
                val item = upcomingItems[pageIndex]
                val isOngoing = (item as? UpcomingItem.Exam)?.isOngoing == true
                val isHighlightedNext = when (item) {
                    is UpcomingItem.Exam -> item.isNextClosest
                    is UpcomingItem.CalendarEvent -> item.isNextExamFallback
                }
                val isHoliday = item is UpcomingItem.CalendarEvent &&
                    (item.row.category.equals("HOLIDAY", true) || item.row.category.equals("NO_CLASS", true))

                val isCenter = rememberPagerIsCenter(pagerState, pageIndex)

                val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
                val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Dp>()
                val elevation by animateDpAsState(
                    targetValue = when {
                        isCenter && isOngoing -> 12.dp
                        isCenter && isHighlightedNext -> 10.dp
                        isCenter -> 8.dp
                        else -> 1.dp
                    },
                    animationSpec = spatial,
                    label = "upcomingCardElevation",
                )
                val containerColor by animateColorAsState(
                    targetValue = if (isCenter) {
                        if (isOngoing || isHighlightedNext) MaterialTheme.colorScheme.surfaceContainerHighest
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    animationSpec = effects,
                    label = "upcomingContainer",
                )
                val borderColor by animateColorAsState(
                    targetValue = when {
                        isOngoing -> AttendanceGreen.copy(alpha = if (isCenter) 0.85f else 0.45f)
                        isHighlightedNext -> MaterialTheme.colorScheme.primary.copy(alpha = if (isCenter) 0.85f else 0.45f)
                        isHoliday -> MaterialTheme.colorScheme.error.copy(alpha = if (isCenter) 0.45f else 0.20f)
                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isCenter) 0.35f else 0.15f)
                    },
                    animationSpec = effects,
                    label = "upcomingBorder",
                )
                Card(
                    onClick = {
                        when (item) {
                            is UpcomingItem.Exam -> onOpenUpcoming()
                            is UpcomingItem.CalendarEvent -> onOpenCalendarDay(item.row.startIso)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 132.dp)
                        .pagerDeckLayer(pagerState, pageIndex),
                    shape = MaterialTheme.shapes.largeIncreased,
                    colors = CardDefaults.cardColors(containerColor = containerColor),
                    elevation = CardDefaults.cardElevation(defaultElevation = elevation),
                    border = BorderStroke(
                        width = if ((isOngoing || isHighlightedNext) && isCenter) 1.5.dp else 1.dp,
                        color = borderColor,
                    ),
                ) {
                    when (item) {
                        is UpcomingItem.Exam -> UpcomingExamCardContent(item = item, isCenter = isCenter)
                        is UpcomingItem.CalendarEvent -> UpcomingCalendarCardContent(item = item, isCenter = isCenter)
                    }
                }
            }
        }
    }
}

@Composable
private fun UpcomingExamCardContent(
    item: UpcomingItem.Exam,
    isCenter: Boolean,
) {
    val entry = item.entry
    val parsedDate = item.isoDate.toLocalDateOrNull()
    val dayShort = parsedDate?.format(DAY_ONLY_FORMATTER) ?: ""
    val dateShort = parsedDate?.let {
        "${it.dayOfMonth} ${it.format(MONTH_SHORT_UPPER_FORMATTER).uppercase(Locale.US)}"
    }
    val compactExamRange = remember(entry.examTime) { formatCompactExamRange(entry.examTime) }
    val timeDetail = listOfNotNull(
        dayShort.takeIf { it.isNotBlank() },
        compactExamRange.ifBlank { entry.examSession.takeIf { it.isNotBlank() } },
    ).joinToString(" · ")
    val countdownLabel = compactCountdownLabel(item.daysUntil)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 132.dp)
            .padding(horizontal = AppDimens.CardPadding, vertical = AppDimens.CompactPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = AppDimens.CompactPadding),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = entry.courseCode,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                when {
                    item.isOngoing -> {
                        LiveBadge()
                    }
                    item.isNextClosest -> {
                        AppChip(
                            text = countdownLabel,
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                            contentColor = MaterialTheme.colorScheme.primary,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        )
                    }
                    else -> {
                        AppChip(
                            text = countdownLabel,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                if (entry.examType.isNotBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                    ) {
                        Text(
                            text = entry.examType,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = entry.courseTitle.ifBlank { "Examination" },
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, lineHeight = 17.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (timeDetail.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = timeDetail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Right Block: Date -> highlighted Reporting Time pill -> Venue / Venue TBA + Seat
        ExamRightScheduleBadge(
            dateShort = dateShort,
            reportingTime = entry.reportingTime,
            venue = entry.venue,
            seatNo = entry.seatNo,
            seatLocation = entry.seatLocation,
            examSession = entry.examSession,
            emphasize = isCenter && (item.isNextClosest || item.isOngoing),
            modifier = Modifier
                .width(112.dp)
                .defaultMinSize(minHeight = 104.dp),
        )
    }
}

internal fun formatExamSeatSummary(seatNo: String, seatLocation: String): String =
    buildString {
        if (seatNo.isNotBlank()) append("Seat $seatNo")
        if (seatLocation.isNotBlank()) {
            if (isNotEmpty()) append(" · ")
            append(seatLocation)
        }
    }

@Composable
internal fun ExamRightScheduleBadge(
    dateShort: String?,
    reportingTime: String,
    venue: String,
    seatNo: String,
    seatLocation: String,
    examSession: String,
    emphasize: Boolean,
    modifier: Modifier = Modifier,
) {
    val hasVenue = venue.isNotBlank()
    val seatSummary = remember(seatNo, seatLocation) { formatExamSeatSummary(seatNo, seatLocation) }
    val hasSeat = seatSummary.isNotBlank()
    val hasLocationInfo = hasVenue || hasSeat
    val boxBg = when {
        hasLocationInfo && emphasize -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        hasLocationInfo -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
    }
    val boxFg = MaterialTheme.colorScheme.onSurface

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = boxBg,
        border = BorderStroke(
            1.dp,
            if (hasLocationInfo && emphasize) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (hasLocationInfo) 0.35f else 0.22f),
        ),
        modifier = modifier,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = dateShort ?: examSession.ifBlank { "SOON" },
                    style = MaterialTheme.typography.titleSmall.copy(lineHeight = 18.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = boxFg,
                    maxLines = 1,
                )

                if (reportingTime.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = reportingTime,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 12.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                if (hasVenue) {
                    Text(
                        text = venue,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                        fontWeight = FontWeight.Black,
                        color = if (emphasize) MaterialTheme.colorScheme.primary else boxFg,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Text(
                        text = "Venue TBA",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 12.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                    )
                }

                if (hasSeat) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = seatSummary,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 12.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun UpcomingCalendarCardContent(
    item: UpcomingItem.CalendarEvent,
    isCenter: Boolean,
) {
    val row = item.row
    val daysLabel = compactCountdownLabel(item.daysUntil, isToday = row.isToday, isMultiDay = row.dayCount > 1)
    val startParsed = row.startIso.toLocalDateOrNull()
    val endParsed = row.endIso.toLocalDateOrNull()
    val dayOnly = startParsed?.format(DAY_ONLY_FORMATTER).orEmpty()
    val dateLabel = if (row.dayCount > 1) rangeLabel(row.startIso, row.endIso) else monthDay(row.startIso)
    val (pillBg, pillFg) = categoryColors(row.category)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 132.dp)
            .padding(horizontal = AppDimens.CardPadding, vertical = AppDimens.CompactPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = AppDimens.CompactPadding),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (item.isNextExamFallback) {
                    AppChip(
                        text = daysLabel,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                        contentColor = MaterialTheme.colorScheme.primary,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    )
                } else {
                    Text(
                        text = daysLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
                CategoryPill(category = row.category)
            }

            Spacer(Modifier.height(6.dp))

            val resolvedTitle = CalendarAgenda.displayTitle(row)
            val resolvedSubtitle = row.subtitle.trim().takeIf {
                it.isNotEmpty() && !it.equals(resolvedTitle, ignoreCase = true)
            }
            val spanDayLabel = when {
                resolvedTitle.equals("Sunday", ignoreCase = true) -> null
                row.dayCount > 1 && endParsed != null && dayOnly.isNotBlank() ->
                    "$dayOnly–${endParsed.format(DAY_ONLY_FORMATTER)}"
                else -> dayOnly.takeIf { it.isNotBlank() }
            }

            Text(
                text = resolvedTitle,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.5.sp, lineHeight = 17.sp),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            val subLabel = listOfNotNull(
                spanDayLabel,
                resolvedSubtitle,
            ).joinToString(" · ")
            if (subLabel.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (isCenter) pillBg.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerHighest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
            modifier = Modifier
                .width(96.dp)
                .defaultMinSize(minHeight = 104.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val dayNumLabel = if (startParsed != null && endParsed != null && row.dayCount > 1 && startParsed.month == endParsed.month) {
                        "${startParsed.dayOfMonth}–${endParsed.dayOfMonth}"
                    } else if (startParsed != null) {
                        startParsed.dayOfMonth.toString()
                    } else {
                        dateLabel
                    }
                    val monthLabel = startParsed?.format(MONTH_SHORT_UPPER_FORMATTER)?.uppercase(Locale.US) ?: ""
                    Text(
                        text = dayNumLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = if (isCenter) pillFg else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    if (monthLabel.isNotBlank()) {
                        Text(
                            text = if (row.dayCount > 1) "$monthLabel · ${row.dayCount}d" else monthLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            fontWeight = FontWeight.Bold,
                            color = if (isCenter) pillFg.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
