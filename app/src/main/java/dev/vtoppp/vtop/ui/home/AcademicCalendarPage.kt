@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package dev.vtoppp.vtop.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vtoppp.vtop.R
import dev.vtoppp.vtop.data.CalendarAgenda
import dev.vtoppp.vtop.data.CalendarDayEvent
import dev.vtoppp.vtop.data.VtopDates
import dev.vtoppp.vtop.data.toLocalDateOrNull
import dev.vtoppp.vtop.data.ExamScheduleEntry
import dev.vtoppp.vtop.data.ExamScheduleParser
import dev.vtoppp.vtop.data.UpcomingItem
import dev.vtoppp.vtop.data.UserDatabase
import dev.vtoppp.vtop.ui.theme.AppDimens
import dev.vtoppp.vtop.ui.theme.AppDivider
import dev.vtoppp.vtop.ui.theme.AppChip
import dev.vtoppp.vtop.ui.theme.AppModalBottomSheet
import dev.vtoppp.vtop.ui.theme.AppPageHeader
import dev.vtoppp.vtop.ui.theme.AppSectionLabel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WHITESPACE_REGEX = Regex("\\s+")
private val TIME_RANGE_SPLIT_REGEX = Regex("""\s*[-–—]\s*""")
internal val MONTH_DAY_FORMATTER = DateTimeFormatter.ofPattern("MMM d", Locale.US)
internal val DAY_ONLY_FORMATTER = DateTimeFormatter.ofPattern("EEE", Locale.US)
internal val DAY_MONTH_FORMATTER = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
internal val MONTH_SHORT_UPPER_FORMATTER = DateTimeFormatter.ofPattern("MMM", Locale.US)
internal val MONTH_YEAR_FORMATTER = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)

@Composable
internal fun CategoryPill(category: String, modifier: Modifier = Modifier) {
    val (pillBg, pillFg) = categoryColors(category)
    AppChip(
        text = CalendarAgenda.humanCategory(category),
        containerColor = pillBg,
        contentColor = pillFg,
        modifier = modifier,
        fontSize = null,
        fontWeight = FontWeight.Bold,
        paddingHorizontal = 8.dp,
        paddingVertical = 4.dp,
        maxLines = Int.MAX_VALUE,
    )
}

/** One place decides every category colour: tile fills, dots, pills and legend. */
@Composable
internal fun categoryColors(category: String): Pair<Color, Color> = when (category.uppercase()) {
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
    val s = startIso.toLocalDateOrNull() ?: return startIso
    if (startIso == endIso) return monthDay(startIso)
    val e = endIso.toLocalDateOrNull()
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


/**
 * Upcoming carousel matching the home screen's [AttendanceSection] card deck physics.
 * Automatically focuses the next closest exam and displays its venue & seat when allotted.
 */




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
            .sortedBy { VtopDates.parseMonthKey(it) }
    }
    val eventsByDate = remember(events) {
        events.groupBy { it.date }
            .mapNotNull { (date, day) -> dayEvent(day)?.let { date to it } }
            .toMap()
    }
    val currentMonthKey = remember(todayIso) {
        MONTH_YEAR_FORMATTER.format(now.toLocalDate()).uppercase(Locale.US)
    }
    val calendarSemesterId by UserDatabase.calendarSemesterIdFlow.collectAsStateWithLifecycle()
    val fallbackSemesterName = remember(calendarSemesterId) {
        calendarSemesterId?.let { UserDatabase.semesterName(it) }
    }
    val resolvedSemesterName = semesterName?.takeIf { it.isNotBlank() }
        ?: fallbackSemesterName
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
            months.indexOfFirst { VtopDates.parseMonthKey(it)?.isBefore(todayFirst) == false }
                .takeIf { it >= 0 }
                ?: months.lastIndex
        }
        if (pagerState.currentPage != targetIdx) pagerState.scrollToPage(targetIdx)
        scrolledKey = targetStateKey
    }

    var sheetDate by rememberSaveable { mutableStateOf<String?>(null) }

    AppPageScaffold(isSyncing = isSyncing, onRefresh = onRefresh, syncingBarFirst = false) {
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

    AppPageScaffold(isSyncing = isSyncing, onRefresh = onRefresh) {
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
                        RefreshTimestampText(lastUpdatedMs)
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
                            val parsedDate = e.examDate.toLocalDateOrNull()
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
                                                AppChip(
                                                    text = compactCountdownLabel(daysUntil),
                                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                )
                                            }
                                            if (e.examType.isNotBlank()) {
                                                AppChip(
                                                    text = e.examType,
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    paddingHorizontal = 5.dp,
                                                )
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
                                            .width(112.dp)
                                            .defaultMinSize(minHeight = 96.dp),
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

/**
 * Month grid on a rolling six-week window: the card keeps one height for every
 * month, and the spillover days from the neighbouring months fill the fifth-row
 * gap instead of leaving a blank band.
 */




