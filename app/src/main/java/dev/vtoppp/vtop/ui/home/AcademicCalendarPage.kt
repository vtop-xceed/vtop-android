@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package dev.vtoppp.vtop.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vtoppp.vtop.R
import dev.vtoppp.vtop.data.CalendarAgenda
import dev.vtoppp.vtop.data.CalendarDayEvent
import dev.vtoppp.vtop.data.ExamScheduleEntry
import dev.vtoppp.vtop.data.ExamScheduleParser
import dev.vtoppp.vtop.data.UpcomingItem
import dev.vtoppp.vtop.data.UserDatabase
import dev.vtoppp.vtop.ui.theme.AppDimens
import dev.vtoppp.vtop.ui.theme.AppDivider
import dev.vtoppp.vtop.ui.theme.AppModalBottomSheet
import dev.vtoppp.vtop.ui.theme.AppPageHeader
import dev.vtoppp.vtop.ui.theme.AppSectionLabel
import dev.vtoppp.vtop.ui.theme.AttendanceGreen
import dev.vtoppp.vtop.ui.theme.LocalBlurEnabled
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.absoluteValue

private val WHITESPACE_REGEX = Regex("\\s+")
private val TIME_RANGE_SPLIT_REGEX = Regex("""\s*[-–—]\s*""")
private val MONTH_DAY_FORMATTER = DateTimeFormatter.ofPattern("MMM d", Locale.US)
private val DAY_ONLY_FORMATTER = DateTimeFormatter.ofPattern("EEE", Locale.US)
private val DAY_MONTH_FORMATTER = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
private val MONTH_SHORT_UPPER_FORMATTER = DateTimeFormatter.ofPattern("MMM", Locale.US)
private val MONTH_YEAR_FORMATTER = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)

@Composable
internal fun CategoryPill(category: String) {
    val (pillBg, pillFg) = categoryColors(category)
    Surface(shape = MaterialTheme.shapes.small, color = pillBg) {
        Text(
            text = CalendarAgenda.humanCategory(category),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = pillFg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

/** One place decides every category colour: tile fills, dots, pills and legend. */
@Composable
private fun categoryColors(category: String): Pair<Color, Color> = when (category.uppercase()) {
    "HOLIDAY", "NO_CLASS" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    "EXAM" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    "REMOTE" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    "INFO" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
}

internal fun monthDay(iso: String): String =
    runCatching {
        LocalDate.parse(iso).format(MONTH_DAY_FORMATTER)
    }.getOrDefault(iso)

internal fun dayMonth(iso: String): String =
    runCatching {
        LocalDate.parse(iso).format(DAY_MONTH_FORMATTER)
    }.getOrDefault(iso)

internal fun rangeLabel(startIso: String, endIso: String): String {
    val s = runCatching { LocalDate.parse(startIso) }.getOrNull() ?: return startIso
    if (startIso == endIso) return monthDay(startIso)
    val e = runCatching { LocalDate.parse(endIso) }.getOrNull()
        ?: return monthDay(endIso)
    return if (s.month == e.month) {
        s.format(MONTH_DAY_FORMATTER) + " - ${e.dayOfMonth}"
    } else {
        monthDay(startIso) + " - " + monthDay(endIso)
    }
}

internal fun compactCountdownLabel(daysUntil: Long, isToday: Boolean = false, isMultiDay: Boolean = false): String =
    when {
        isToday && isMultiDay -> "Ongoing"
        isToday || daysUntil == 0L -> "Today"
        daysUntil == 1L -> "Tomorrow"
        daysUntil > 1L -> "~in $daysUntil days"
        else -> "Upcoming"
    }

internal fun formatCompactExamRange(examTime: String): String {
    val clean = examTime.trim().replace(WHITESPACE_REGEX, " ")
    if (clean.isEmpty()) return ""
    val parts = clean.split(TIME_RANGE_SPLIT_REGEX).filter { it.isNotBlank() }
    if (parts.size != 2) return clean
    val start = parts[0].trim()
    val end = parts[1].trim()
    val startMeridiem = start.takeLast(2).uppercase(Locale.US).takeIf { it == "AM" || it == "PM" }
    val endMeridiem = end.takeLast(2).uppercase(Locale.US).takeIf { it == "AM" || it == "PM" }
    val compactStart = if (startMeridiem != null && startMeridiem == endMeridiem) {
        start.dropLast(2).trim()
    } else {
        start
    }
    return "$compactStart–$end"
}

/** "AUGUST 2026" or "AUG 2026" -> the first day of that month. */
internal fun parseMonthKey(monthKey: String): LocalDate? {
    val parts = monthKey.trim().split(WHITESPACE_REGEX)
    val month = when (parts.firstOrNull()?.uppercase(Locale.US)) {
        "JANUARY", "JAN" -> 1; "FEBRUARY", "FEB" -> 2; "MARCH", "MAR" -> 3
        "APRIL", "APR" -> 4; "MAY" -> 5; "JUNE", "JUN" -> 6
        "JULY", "JUL" -> 7; "AUGUST", "AUG" -> 8; "SEPTEMBER", "SEP" -> 9
        "OCTOBER", "OCT" -> 10; "NOVEMBER", "NOV" -> 11; "DECEMBER", "DEC" -> 12
        else -> null
    }
    val year = parts.getOrNull(1)?.toIntOrNull()
    return if (month != null && year != null) LocalDate.of(year, month, 1) else null
}

/**
 * Upcoming carousel matching the home screen's [AttendanceSection] card deck physics.
 * Automatically focuses the next closest exam and displays its venue & seat when allotted.
 */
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppDimens.ScreenHorizontal, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Upcoming",
                style = MaterialTheme.typography.titleLargeEmphasized,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onOpenUpcoming() }
                    .padding(end = 4.dp, top = 2.dp, bottom = 2.dp),
            )

            Spacer(Modifier.weight(1f))

            Surface(
                onClick = onOpenUpcoming,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "↗",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (upcomingItems.isEmpty()) {
            Surface(
                onClick = onOpenUpcoming,
                shape = MaterialTheme.shapes.largeIncreased,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppDimens.ScreenHorizontal)
                    .height(96.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = AppDimens.CardPadding, vertical = AppDimens.CompactPadding),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "No upcoming exams or events",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Pull down to sync latest schedule when online",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = 40.dp),
                beyondViewportPageCount = 1,
                pageSpacing = (-6).dp,
                flingBehavior = PagerDefaults.flingBehavior(
                    pagerState,
                    snapAnimationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(128.dp),
            ) { pageIndex ->
                val item = upcomingItems[pageIndex]
                val isOngoing = (item as? UpcomingItem.Exam)?.isOngoing == true
                val isHighlightedNext = when (item) {
                    is UpcomingItem.Exam -> item.isNextClosest
                    is UpcomingItem.CalendarEvent -> item.isNextExamFallback
                }
                val isHoliday = item is UpcomingItem.CalendarEvent &&
                    (item.row.category.equals("HOLIDAY", true) || item.row.category.equals("NO_CLASS", true))

                val pageOffset = ((pagerState.currentPage - pageIndex) +
                    pagerState.currentPageOffsetFraction).absoluteValue
                val isCenter = pageOffset < 0.5f

                val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
                val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Dp>()
                val scale by animateFloatAsState(
                    targetValue = (1f - (pageOffset * 0.08f)).coerceIn(0.92f, 1f),
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    label = "upcomingCardScale",
                )
                val alpha by animateFloatAsState(
                    targetValue = (1f - (pageOffset * 0.60f)).coerceIn(0.40f, 1f),
                    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "upcomingCardAlpha",
                )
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
                val blurRadius = (8.dp * pageOffset).coerceIn(0.dp, 8.dp)
                val pivotX = when {
                    pageIndex < pagerState.currentPage -> 0.95f
                    pageIndex > pagerState.currentPage -> 0.05f
                    else -> 0.5f
                }

                Card(
                    onClick = {
                        when (item) {
                            is UpcomingItem.Exam -> onOpenUpcoming()
                            is UpcomingItem.CalendarEvent -> onOpenCalendarDay(item.row.startIso)
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(1f - pageOffset)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                            transformOrigin = TransformOrigin(pivotX, 0.5f)
                        }
                        .then(if (blurRadius > 0.dp && LocalBlurEnabled.current) Modifier.blur(radius = blurRadius) else Modifier),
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
    val parsedDate = runCatching { LocalDate.parse(item.isoDate) }.getOrNull()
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
            .fillMaxSize()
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
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = AttendanceGreen.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, AttendanceGreen.copy(alpha = 0.6f)),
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
                    item.isNextClosest -> {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        ) {
                            Text(
                                text = countdownLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1,
                            )
                        }
                    }
                    else -> {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                        ) {
                            Text(
                                text = countdownLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1,
                            )
                        }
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

        // Right Block: Date -> highlighted Reporting Time pill -> Venue / Venue TBA
        ExamRightScheduleBadge(
            dateShort = dateShort,
            reportingTime = entry.reportingTime,
            venue = entry.venue,
            seatNo = entry.seatNo,
            seatLocation = entry.seatLocation,
            examSession = entry.examSession,
            emphasize = isCenter && (item.isNextClosest || item.isOngoing),
            modifier = Modifier
                .width(102.dp)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun ExamRightScheduleBadge(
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
    val boxBg = when {
        hasVenue && emphasize -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        hasVenue -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
    }
    val boxFg = MaterialTheme.colorScheme.onSurface
    val seatSummary = buildString {
        if (seatNo.isNotBlank()) append("Seat $seatNo")
        if (seatLocation.isNotBlank()) {
            if (isNotEmpty()) append(" · ")
            append(seatLocation)
        }
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = boxBg,
        border = BorderStroke(
            1.dp,
            if (hasVenue && emphasize) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (hasVenue) 0.35f else 0.22f),
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = dateShort ?: examSession.ifBlank { "SOON" },
                style = MaterialTheme.typography.titleSmall,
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
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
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
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    color = if (emphasize) MaterialTheme.colorScheme.primary else boxFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                if (seatSummary.isNotBlank()) {
                    Text(
                        text = seatSummary,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text(
                    text = "Venue TBA",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                )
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
    val startParsed = runCatching { LocalDate.parse(row.startIso) }.getOrNull()
    val endParsed = runCatching { LocalDate.parse(row.endIso) }.getOrNull()
    val dayOnly = startParsed?.format(DAY_ONLY_FORMATTER).orEmpty()
    val dateLabel = if (row.dayCount > 1) rangeLabel(row.startIso, row.endIso) else monthDay(row.startIso)
    val (pillBg, pillFg) = categoryColors(row.category)

    Row(
        modifier = Modifier
            .fillMaxSize()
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
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = daysLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            maxLines = 1,
                        )
                    }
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
                .width(92.dp)
                .fillMaxHeight(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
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

/** Most severe category wins when a day carries more than one event. */
internal fun dayEvent(events: List<CalendarDayEvent>): CalendarDayEvent? =
    events.minWithOrNull(
        compareBy { row ->
            when (row.eventCategory.uppercase()) {
                "EXAM" -> 0
                "HOLIDAY", "NO_CLASS" -> 1
                "REMOTE" -> 2
                "INFO" -> 3
                else -> 4
            }
        },
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AcademicCalendarPage(
    events: List<CalendarDayEvent>,
    exams: List<ExamScheduleEntry> = emptyList(),
    semesterName: String? = null,
    now: LocalDateTime = LocalDateTime.now(),
    onOpenUpcoming: () -> Unit = {},
    onRefresh: () -> Unit = {},
) {
    val isSyncing by UserDatabase.isSyncingFlow.collectAsStateWithLifecycle()
    val todayIso = remember(now) { now.toLocalDate().toString() }
    val scope = rememberCoroutineScope()

    val months = remember(events) {
        events.map { it.monthYear }.distinct()
            .filter { it.isNotBlank() }
            .sortedBy { parseMonthKey(it) }
    }
    val eventsByDate = remember(events) {
        events.groupBy { it.date }
            .mapNotNull { (date, day) -> dayEvent(day)?.let { date to it } }
            .toMap()
    }
    val currentMonthKey = remember(todayIso) {
        MONTH_YEAR_FORMATTER.format(now.toLocalDate()).uppercase(Locale.US)
    }
    val resolvedSemesterName = semesterName?.takeIf { it.isNotBlank() }
        ?: remember(events) {
            UserDatabase.calendarSemesterIdFlow.value?.let { UserDatabase.semesterName(it) }
        }
        ?: "Latest semester"

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { months.size })
    var scrolledKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(months, currentMonthKey) {
        if (months.isEmpty()) return@LaunchedEffect
        val exactIdx = months.indexOfFirst { it.equals(currentMonthKey, ignoreCase = true) }
        val targetStateKey = if (exactIdx >= 0) "exact|$currentMonthKey|${months.size}" else "near|${months.firstOrNull()}|${months.lastOrNull()}"
        if (scrolledKey == targetStateKey) return@LaunchedEffect
        val targetIdx = if (exactIdx >= 0) {
            exactIdx
        } else {
            val todayFirst = now.toLocalDate().withDayOfMonth(1)
            months.indexOfFirst { parseMonthKey(it)?.isBefore(todayFirst) == false }
                .takeIf { it >= 0 }
                ?: months.lastIndex
        }
        if (pagerState.currentPage != targetIdx) pagerState.scrollToPage(targetIdx)
        scrolledKey = targetStateKey
    }

    var sheetDate by remember { mutableStateOf<String?>(null) }

    PullToRefreshBox(
        state = rememberPullToRefreshState(),
        isRefreshing = isSyncing,
        onRefresh = onRefresh,
        indicator = {},
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SyncingBar(visible = isSyncing)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(top = AppDimens.ScreenTop, bottom = AppDimens.FloatingNavClearance),
            ) {
                Column(modifier = Modifier.padding(horizontal = AppDimens.ScreenHorizontal)) {
                    AppPageHeader(
                        title = "Academic Calendar",
                        subtitle = resolvedSemesterName,
                    )

                    Spacer(Modifier.height(AppDimens.ItemGap))

                    if (months.isEmpty()) {
                        Text(
                            text = "No calendar records cached yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = months.getOrNull(pagerState.settledPage) ?: "",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            androidx.compose.material3.IconButton(
                                onClick = {
                                    scope.launch {
                                        pagerState.animateScrollToPage((pagerState.settledPage - 1).coerceAtLeast(0))
                                    }
                                },
                                shapes = androidx.compose.material3.IconButtonDefaults.shapes(),
                            ) {
                                androidx.compose.material3.Icon(
                                    painter = painterResource(R.drawable.ic_chevron_right),
                                    contentDescription = "Previous month",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.rotate(180f),
                                )
                            }
                            androidx.compose.material3.IconButton(
                                onClick = {
                                    scope.launch {
                                        pagerState.animateScrollToPage((pagerState.settledPage + 1).coerceAtMost(months.size - 1))
                                    }
                                },
                                shapes = androidx.compose.material3.IconButtonDefaults.shapes(),
                            ) {
                                androidx.compose.material3.Icon(
                                    painter = painterResource(R.drawable.ic_chevron_right),
                                    contentDescription = "Next month",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Spacer(Modifier.height(AppDimens.CompactGap))

                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 1,
                            modifier = Modifier.fillMaxWidth(),
                        ) { page ->
                            MonthCalendarCard(
                                eventsByDate = eventsByDate,
                                monthKey = months[page],
                                todayIso = todayIso,
                                onDayClick = { iso -> sheetDate = iso },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(AppDimens.SectionGap))
                UpcomingCarouselSection(
                    events = events,
                    exams = exams,
                    now = now,
                    onOpenCalendarDay = { iso -> sheetDate = iso },
                    onOpenUpcoming = onOpenUpcoming,
                )
            }
        }
    }

    val openDate = sheetDate
    if (openDate != null) {
        val dayEvents = events.filter { it.date == openDate }
        AppModalBottomSheet(onDismissRequest = { sheetDate = null }) {
            Text(
                text = rangeLabel(openDate, openDate),
                style = MaterialTheme.typography.titleLargeEmphasized,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(AppDimens.ItemGap))
            dayEvents.forEach { e ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryPill(category = e.eventCategory)
                    Spacer(Modifier.width(AppDimens.ItemGap))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = e.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (e.subtitle.isNotBlank()) {
                            Text(
                                text = e.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            if (dayEvents.none { it.subtitle.isNotBlank() }) {
                Text(
                    text = "No note for this day.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

/**
 * Full-screen Upcoming & Exams modal page matching [AttendancePage] and [TimetableDetailsPage]:
 * supports pull-to-refresh and back navigation back to [AcademicCalendarPage].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UpcomingExamsPage(
    events: List<CalendarDayEvent>,
    exams: List<ExamScheduleEntry>,
    semesterName: String?,
    now: LocalDateTime = LocalDateTime.now(),
    onBack: () -> Unit,
    onRefresh: () -> Unit = {},
) {
    val isSyncing by UserDatabase.isSyncingFlow.collectAsStateWithLifecycle()
    val (upcomingItems, _) = remember(events, exams, now) {
        CalendarAgenda.buildUpcomingItems(events, exams, now)
    }
    val nextExamKey = remember(upcomingItems) {
        (upcomingItems.firstOrNull { it is UpcomingItem.Exam && it.isNextClosest } as? UpcomingItem.Exam)?.key
    }
    val lastUpdatedMs = remember(exams) {
        val examTs = exams.maxOfOrNull { it.updatedAtMs } ?: 0L
        if (examTs > 0L) examTs else UserDatabase.loadCalendarUpdatedAtMs()
    }
    val sortedExams = remember(exams) {
        exams.sortedWith(
            compareBy<ExamScheduleEntry>(
                { if (it.examDate.isBlank()) "9999-12-31" else it.examDate },
                { ExamScheduleParser.parseTimeRange(it.examTime, it.reportingTime).first ?: java.time.LocalTime.MAX },
                { it.courseCode },
            ),
        )
    }
    val calEvents = remember(upcomingItems) {
        upcomingItems.filterIsInstance<UpcomingItem.CalendarEvent>()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SyncingBar(visible = isSyncing)
        PullToRefreshBox(
            state = rememberPullToRefreshState(),
            isRefreshing = isSyncing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
            indicator = {},
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppDimens.ScreenHorizontal)
                    .padding(top = AppDimens.ScreenTop, bottom = AppDimens.ScreenBottom),
            ) {
                AppPageHeader(
                    title = "Upcoming & Exams",
                    subtitle = semesterName?.takeIf { it.isNotBlank() },
                    onBack = onBack,
                    trailing = {
                        Text(
                            text = formatLastRefreshTimestamp(lastUpdatedMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.85f),
                            maxLines = 1,
                            textAlign = TextAlign.End,
                        )
                    },
                )

                Spacer(Modifier.height(AppDimens.ItemGap))

                if (sortedExams.isEmpty() && calEvents.isEmpty()) {
                    Text(
                        text = "Nothing upcoming cached yet — pull down to sync.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    return@Column
                }

                AppSectionLabel("Exams")
                Spacer(Modifier.height(4.dp))
                if (sortedExams.isEmpty()) {
                    Surface(
                        shape = MaterialTheme.shapes.largeIncreased,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "No exam schedule or venue published on VTOP yet — pull down to refresh.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(AppDimens.CardPadding),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(AppDimens.CompactGap)) {
                        sortedExams.forEach { e ->
                            val examKey = "exam|${e.semesterSubId}|${e.examType}|${e.courseCode}|${e.slot}|${e.examDate.ifBlank { "9999-12-31" }}|${e.examTime}"
                            val isNext = examKey == nextExamKey
                            val parsedDate = runCatching { LocalDate.parse(e.examDate) }.getOrNull()
                            val dayShort = parsedDate?.format(DAY_ONLY_FORMATTER)
                            val dateShort = parsedDate?.let {
                                "${it.dayOfMonth} ${it.format(MONTH_SHORT_UPPER_FORMATTER).uppercase(Locale.US)}"
                            }
                            val daysUntil = parsedDate?.let {
                                java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(), it)
                            } ?: -1L

                            Surface(
                                shape = MaterialTheme.shapes.largeIncreased,
                                color = if (isNext) MaterialTheme.colorScheme.surfaceContainerHighest
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    width = if (isNext) 1.5.dp else 1.dp,
                                    color = if (isNext) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(AppDimens.CompactPadding),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = e.courseCode,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            if (isNext && daysUntil >= 0L) {
                                                Surface(
                                                    shape = MaterialTheme.shapes.small,
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                ) {
                                                    Text(
                                                        text = compactCountdownLabel(daysUntil),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                            if (e.examType.isNotBlank()) {
                                                Surface(
                                                    shape = MaterialTheme.shapes.small,
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                ) {
                                                    Text(
                                                        text = e.examType,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                            if (e.slot.isNotBlank()) {
                                                Text(
                                                    text = e.slot,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.outline,
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = e.courseTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val scheduleDetails = listOfNotNull(
                                            dayShort,
                                            e.examTime.takeIf { it.isNotBlank() }?.let(::formatCompactExamRange)
                                                ?: e.examSession.takeIf { it.isNotBlank() },
                                        ).joinToString(" · ")
                                        if (scheduleDetails.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = scheduleDetails,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(AppDimens.CompactGap))
                                    ExamRightScheduleBadge(
                                        dateShort = dateShort,
                                        reportingTime = e.reportingTime,
                                        venue = e.venue,
                                        seatNo = e.seatNo,
                                        seatLocation = e.seatLocation,
                                        examSession = e.examSession,
                                        emphasize = isNext,
                                        modifier = Modifier
                                            .width(102.dp)
                                            .height(98.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (calEvents.isNotEmpty()) {
                    Spacer(Modifier.height(AppDimens.SectionGap))
                    AppSectionLabel("Calendar Milestones")
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        shape = MaterialTheme.shapes.largeIncreased,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = AppDimens.CompactPadding, vertical = 4.dp)) {
                            calEvents.forEachIndexed { idx, item ->
                                val row = item.row
                                val resolvedTitle = CalendarAgenda.displayTitle(row)
                                val extraSub = row.subtitle.trim().takeIf {
                                    it.isNotEmpty() &&
                                        !it.equals(resolvedTitle, ignoreCase = true) &&
                                        !resolvedTitle.equals("Sunday", ignoreCase = true)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CategoryPill(category = row.category)
                                    Spacer(Modifier.width(AppDimens.CompactPadding))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = resolvedTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        val dateDesc = if (row.dayCount > 1) rangeLabel(row.startIso, row.endIso) else dayMonth(row.startIso)
                                        Text(
                                            text = listOfNotNull(
                                                compactCountdownLabel(item.daysUntil, row.isToday, row.dayCount > 1),
                                                dateDesc,
                                                extraSub,
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (idx < calEvents.lastIndex) AppDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Month grid on a rolling six-week window: the card keeps one height for every
 * month, and the spillover days from the neighbouring months fill the fifth-row
 * gap instead of leaving a blank band.
 */
@Composable
internal fun MonthCalendarCard(
    eventsByDate: Map<String, CalendarDayEvent>,
    monthKey: String,
    todayIso: String,
    onDayClick: (String) -> Unit,
) {
    val first = remember(monthKey) { parseMonthKey(monthKey) } ?: return
    val today = remember(todayIso) { runCatching { LocalDate.parse(todayIso) }.getOrNull() }
    // Sunday-first grid (VTOP's own column order): Sunday must land in column 0,
    // so the offset is dayOfWeek % 7, not dayOfWeek - 1.
    val windowStart = remember(first) { first.minusDays((first.dayOfWeek.value % 7).toLong()) }

    Surface(
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(AppDimens.CompactPadding)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach { d ->
                    Text(
                        text = d,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.outline,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            for (r in 0 until 6) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (c in 0 until 7) {
                        val date = windowStart.plusDays((r * 7 + c).toLong())
                        DayCell(
                            date = date,
                            inMonth = date.month == first.month && date.year == first.year,
                            event = eventsByDate[date.toString()],
                            isToday = date == today,
                            onClick = { onDayClick(date.toString()) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            CalendarLegend()
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    event: CalendarDayEvent?,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val category = event?.eventCategory?.uppercase().orEmpty()
    val fill = when (category) {
        "HOLIDAY" -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.38f)
        "EXAM" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)
        "REMOTE" -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.38f)
        "INSTRUCTIONAL", "INFO" -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
        else -> Color.Transparent
    }
    val numberColor = when {
        !inMonth && event == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
        category == "NO_CLASS" -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    val description = buildString {
        append(date.format(MONTH_DAY_FORMATTER))
        append(", ")
        append(
            when (category) {
                "HOLIDAY" -> "holiday"
                "EXAM" -> "exam"
                "REMOTE" -> "remote class"
                "NO_CLASS" -> "no class"
                "INFO" -> "event"
                "INSTRUCTIONAL" -> "class day"
                else -> "no entry"
            },
        )
    }
    val dayShape = MaterialTheme.shapes.medium

    Box(
        modifier = modifier
            .height(40.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(dayShape)
                .background(fill)
                .then(
                    if (isToday) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, dayShape)
                    } else {
                        Modifier
                    },
                )
                .clickable(enabled = event != null, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Medium,
                color = numberColor,
            )
            // A noted day that is neither class, holiday nor exam: badge it
            if (category == "INFO") {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface),
                )
            }
        }
    }
}

@Composable
private fun CalendarLegend() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppDimens.ItemGap),
    ) {
        LegendTile(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.38f), "Holiday")
        LegendTile(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f), "Exam")
        LegendTile(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.38f), "Remote")
        LegendTile(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f), "Class")
        LegendEvent(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f), "Event")
    }
}

@Composable
private fun LegendTile(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .background(color),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LegendEvent(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .background(color),
            contentAlignment = Alignment.TopEnd,
        ) {
            Box(
                modifier = Modifier
                    .padding(1.dp)
                    .size(3.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface),
            )
        }
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
