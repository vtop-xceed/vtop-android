package dev.vtoppp.vtop.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.vtoppp.vtop.data.AttendanceParser
import dev.vtoppp.vtop.data.DaySchedule
import dev.vtoppp.vtop.data.PillKind
import dev.vtoppp.vtop.data.PillState
import dev.vtoppp.vtop.data.SessionCache
import dev.vtoppp.vtop.data.TimetableEntry
import dev.vtoppp.vtop.data.TimetableParser
import dev.vtoppp.vtop.data.UserDatabase
import dev.vtoppp.vtop.data.VtopDates
import dev.vtoppp.vtop.data.UserProfile
import dev.vtoppp.vtop.data.sharedLightweightHttpClient
import dev.vtoppp.vtop.ui.theme.AppDimens
import dev.vtoppp.vtop.ui.theme.AppPalette
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

data class SubjectAttendance(
        val courseCode: String,
        val courseTitle: String,
        val percentage: Int,
        val attendedClasses: Int,
        val totalClasses: Int,
        val safeBunks: Int,
        val examTarget: String = "CAT-1",
        val todaySlot: String = "",
        val todayStartTime: String = "",
        val todayEndTime: String = "",
        val isOngoing: Boolean = false,
        val isNext: Boolean = false,
        val isToday: Boolean = false,
        val todayStatus: String? = null,
)

private class TimedTimetableEntry(
        val entry: TimetableEntry,
        val start: LocalTime?,
        val end: LocalTime?,
)

private val githubPingHttpClient by lazy {
        sharedLightweightHttpClient(connectTimeoutSec = 4, readTimeoutSec = 4)
}

internal fun isModalRoute(route: String?): Boolean =
    route == "attendance" || route == "timetable" || route == "upcoming" || route == "grades"

internal fun tabIndexOfRoute(route: String?): Int = when (route) {
    "timeline" -> 0
    "calendar" -> 1
    "marks" -> 2
    "settings" -> 3
    else -> -1
}

/** Tab the floating bar highlights while a modal (or tab) is on screen. */
internal fun parentTabIndexOfRoute(route: String?): Int = when (route) {
    "attendance", "timetable" -> 0
    "upcoming" -> 1
    "grades" -> 2
    else -> tabIndexOfRoute(route).coerceAtLeast(0)
}

private val tabRoutes = listOf("timeline", "calendar", "marks", "settings")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainDashboardScreen(
        authorizedId: String,
        onOpenService: (MenuItem) -> Unit,
        pill: PillState = PillState(PillKind.Ready, "Connected"),
        onCheckUpdate: () -> Unit = {},
        onSignOut: () -> Unit = {},
        onBridgeRetry: () -> Unit = {},
        onRefresh: () -> Unit = {},
        marksNotice: Notice? = null,
        onMarksNoticeShown: () -> Unit = {},
        currentPalette: AppPalette = AppPalette.Material,
        onPaletteChange: (AppPalette) -> Unit = {},
        themeMode: dev.vtoppp.vtop.ui.theme.ThemeMode = dev.vtoppp.vtop.ui.theme.ThemeMode.SYSTEM,
        onThemeModeChange: (dev.vtoppp.vtop.ui.theme.ThemeMode) -> Unit = {},
        blurEnabled: Boolean = true,
        onBlurEnabledChange: (Boolean) -> Unit = {},
        lockEnabled: Boolean = true,
        pinSet: Boolean = false,
        onAddPin: () -> Unit = {},
        onLockEnabledChange: (Boolean) -> Unit = {},
        autoUpdateEnabled: Boolean = true,
        onAutoUpdateEnabledChange: (Boolean) -> Unit = {},
        sections: List<Pair<String, List<MenuItem>>> = emptyList(),
        userProfile: UserProfile? = null,
        onKeepAliveToggle: (Boolean) -> Unit = {},
        onRequestNotificationPermission: () -> Unit = {},
        isRebuilding: Boolean = false,
        rebuildStep: String = "",
        rebuildProgress: Float = 0f,
        rebuildLogs: List<String> = emptyList(),
        onPurgeAndRebuild: () -> Unit = {},
        onEnsureOverview: () -> Unit = {},
        onRefreshOverview: () -> Unit = onRefresh,
        onEnsureAttendance: (String?) -> Unit = {},
        onRefreshAttendance: (String?) -> Unit = { onRefresh() },
        onLoadCourseAttendanceDetails: (dev.vtoppp.vtop.data.AttendanceEntry) -> Unit = {},
        loadingAttendanceCourseKeys: Set<String> = emptySet(),
        onEnsureTimetable: (String?) -> Unit = {},
        onRefreshTimetable: (String?) -> Unit = { onRefresh() },
        onEnsureCalendar: () -> Unit = {},
        onRefreshCalendar: () -> Unit = onRefresh,
        onEnsureMarks: (String?) -> Unit = {},
        onRefreshMarks: (String?) -> Unit = { onRefresh() },
) {
    var githubPingDone by remember { mutableStateOf(false) }
    var githubPingSuccess by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(400)
        val ok = pingGitHubRelease()
        githubPingSuccess = ok
        githubPingDone = true
    }
    val collectedProfile by UserDatabase.profileFlow.collectAsStateWithLifecycle()
    val liveProfile = userProfile ?: collectedProfile
    val liveCalendarEvents by UserDatabase.calendarEventsFlow.collectAsStateWithLifecycle()
    val liveCalendarSemesterName by UserDatabase.calendarSemesterNameFlow.collectAsStateWithLifecycle()
    val liveExamSchedule by UserDatabase.examScheduleFlow.collectAsStateWithLifecycle()

    val storedTimetable by UserDatabase.timetableFlow.collectAsStateWithLifecycle()
    val liveSessions by UserDatabase.attendanceSessionsFlow.collectAsStateWithLifecycle()
    // The highlight has to follow the clock, so the clock is state, not a
    // value captured once when the timetable loads.
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(60_000)
                now = LocalDateTime.now()
            }
        }
    }

    val liveAttendance by UserDatabase.attendanceFlow.collectAsStateWithLifecycle()
    val semesters by UserDatabase.semestersFlow.collectAsStateWithLifecycle()
    val dbRevision by UserDatabase.dbVersionFlow.collectAsStateWithLifecycle()
    val derivedLatestSemesterId =
            remember(semesters) { semesters.maxOfOrNull { it.semesterSubId } }
    val latestSemesterId by
            produceState(
                    initialValue = derivedLatestSemesterId,
                    derivedLatestSemesterId,
                    authorizedId,
                    dbRevision,
            ) {
                value =
                        derivedLatestSemesterId
                                ?: withContext(Dispatchers.IO) {
                                    UserDatabase.getLatestSemesterId(authorizedId)
                                }
            }

    // Home keeps the existing layout and uses the default timetable when it has slots.
    // If it is empty, fall back to the newest other semester with cached timetable data.
    val homeTimetable by
            produceState<List<TimetableEntry>>(
                    initialValue = storedTimetable,
                    storedTimetable,
                    semesters,
                    authorizedId,
                    dbRevision,
            ) {
                value =
                        if (storedTimetable.isNotEmpty()) {
                            storedTimetable
                        } else {
                            withContext(Dispatchers.IO) {
                                val candidateIds =
                                        (semesters.map { it.semesterSubId } +
                                                UserDatabase.getLatestTimetableSemesterId(authorizedId))
                                                .filterNotNull()
                                                .distinct()
                                candidateIds.firstNotNullOfOrNull { semesterId ->
                                    UserDatabase.loadTimetable(
                                            authorizedId,
                                            semesterId,
                                    ).takeIf { it.isNotEmpty() }
                                }.orEmpty()
                            }
                        }
            }

    LaunchedEffect(semesters, latestSemesterId, pill.kind, storedTimetable.isEmpty()) {
        if (pill.kind == PillKind.Ready && storedTimetable.isEmpty()) {
            if (semesters.isEmpty()) {
                val cachedSemesterId =
                        withContext(Dispatchers.IO) {
                                UserDatabase.getLatestTimetableSemesterId(authorizedId)
                        }
                onEnsureTimetable(cachedSemesterId ?: latestSemesterId)
            } else {
                semesters.forEach { onEnsureTimetable(it.semesterSubId) }
            }
        }
    }

    val homeAttendance by
            produceState<List<dev.vtoppp.vtop.data.AttendanceEntry>>(
                    initialValue = liveAttendance,
                    liveAttendance,
                    homeTimetable,
                    semesters,
                    authorizedId,
                    dbRevision,
            ) {
                value =
                        if (liveAttendance.isNotEmpty()) {
                            liveAttendance
                        } else {
                            withContext(Dispatchers.IO) {
                                val candidateIds =
                                        (listOfNotNull(homeTimetable.firstOrNull()?.semesterSubId) +
                                                semesters.map { it.semesterSubId } +
                                                listOfNotNull(UserDatabase.getLatestSemesterId(authorizedId)))
                                                .distinct()
                                candidateIds.firstNotNullOfOrNull { semesterId ->
                                    UserDatabase.loadAttendance(
                                            authorizedId,
                                            semesterId,
                                    ).takeIf { it.isNotEmpty() }
                                }.orEmpty()
                            }
                        }
            }

    LaunchedEffect(semesters, latestSemesterId, pill.kind, liveAttendance.isEmpty()) {
        if (pill.kind == PillKind.Ready) {
            // Keep the active semester fresh on Home; refreshAttendance applies its normal TTL.
            onEnsureAttendance(latestSemesterId)
            if (liveAttendance.isEmpty()) {
                semesters
                        .asSequence()
                        .map { it.semesterSubId }
                        .filter { it != latestSemesterId }
                        .forEach(onEnsureAttendance)
            }
        }
    }

    val scheduleDays =
            remember(homeTimetable, liveSessions, now) {
                UserDatabase.buildScheduleDays(
                        homeTimetable,
                        liveSessions,
                        now.toLocalDate(),
                        now.toLocalTime(),
                )
            }

    // Follow the day that holds the next class, but never mid-swipe.
    val classDayIndex =
            remember(scheduleDays, now) { UserDatabase.nearestClassDayIndex(scheduleDays, now) }
    val horizontalPagerState =
            rememberPagerState(
                    initialPage = classDayIndex,
                    pageCount = { scheduleDays.size },
            )
    LaunchedEffect(classDayIndex) {
        if (scheduleDays.isEmpty()) return@LaunchedEffect
        if (horizontalPagerState.currentPage != classDayIndex &&
                        !horizontalPagerState.isScrollInProgress
        ) {
            horizontalPagerState.scrollToPage(classDayIndex)
        }
    }

    LaunchedEffect(isRebuilding) {
        if (!isRebuilding) onEnsureOverview()
    }

    var attendanceSemesterId by rememberSaveable { mutableStateOf<String?>(null) }
    var timetableSemesterId by rememberSaveable { mutableStateOf<String?>(null) }

    val historicalAttendance by
            produceState<List<dev.vtoppp.vtop.data.AttendanceEntry>>(
                    initialValue = emptyList(),
                    attendanceSemesterId,
                    latestSemesterId,
                    authorizedId,
                    dbRevision,
            ) {
                val selected = attendanceSemesterId
                value =
                        if (selected != null && selected != latestSemesterId) {
                            withContext(Dispatchers.IO) {
                                UserDatabase.loadAttendance(authorizedId, selected)
                            }
                        } else {
                            emptyList()
                        }
            }
    val pageAttendance =
            if (attendanceSemesterId == null || attendanceSemesterId == latestSemesterId) {
                liveAttendance
            } else {
                historicalAttendance
            }

    val historicalTimetable by
            produceState<List<TimetableEntry>>(
                    initialValue = emptyList(),
                    timetableSemesterId,
                    latestSemesterId,
                    authorizedId,
                    dbRevision,
            ) {
                val selected = timetableSemesterId
                value =
                        if (selected != null && selected != latestSemesterId) {
                            withContext(Dispatchers.IO) {
                                UserDatabase.loadTimetable(authorizedId, selected)
                            }
                        } else {
                            emptyList()
                        }
            }
    val pageTimetable =
            if (timetableSemesterId == null || timetableSemesterId == latestSemesterId) {
                storedTimetable
            } else {
                historicalTimetable
            }

    // Static attendance/timetable/session indexing memoized independently of the 60s clock tick.
    val (baseSubjects, baseByCode) =
            remember(homeAttendance) {
                val list =
                        homeAttendance.map { entry ->
                            // ponytail: calculate safe bunks to maintain 75% attendance threshold
                            val safeBunks =
                                    ((entry.attendedClasses - 0.75 * entry.totalClasses) / 0.75)
                                            .toInt()
                                            .coerceAtLeast(0)
                            SubjectAttendance(
                                    courseCode = entry.courseCode,
                                    courseTitle = entry.courseTitle,
                                    percentage = entry.attendancePercentage.toInt(),
                                    attendedClasses = entry.attendedClasses,
                                    totalClasses = entry.totalClasses,
                                    safeBunks = safeBunks,
                                    examTarget = "CAT-1",
                            )
                        }
                val byCode = HashMap<String, SubjectAttendance>(list.size * 2)
                for (subject in list) {
                    byCode.putIfAbsent(subject.courseCode.trim().uppercase(), subject)
                }
                list to byCode
            }

    val timetableByDay =
            remember(homeTimetable) {
                homeTimetable
                        .groupBy { it.dayOfWeek }
                        .mapValues { (_, items) ->
                            items
                                    .map {
                                        TimedTimetableEntry(
                                                entry = it,
                                                start = VtopDates.parseTime(it.startTime),
                                                end = VtopDates.parseTime(it.endTime),
                                        )
                                    }
                                    .sortedBy { it.start?.toSecondOfDay() ?: Int.MAX_VALUE }
                        }
            }

    val sessionStatusIndex =
            remember(liveSessions) {
                HashMap<Pair<String, String>, String>(liveSessions.size * 2).apply {
                    for (s in liveSessions) {
                        putIfAbsent(s.courseCode.trim().uppercase() to s.date, s.status)
                    }
                }
            }

    val (attendanceSubjects, attendanceFocusIndex) =
            remember(baseSubjects, baseByCode, timetableByDay, sessionStatusIndex, now) {
                val todayDate = now.toLocalDate()
                val todayDayOfWeek = todayDate.dayOfWeek.value // 1 = Monday .. 7 = Sunday
                val todayTime = now.toLocalTime()
                val todayClasses = timetableByDay[todayDayOfWeek].orEmpty()

                val runningClass =
                        todayClasses
                                .firstOrNull { c ->
                                    c.start != null &&
                                            c.end != null &&
                                            !todayTime.isBefore(c.start) &&
                                            todayTime.isBefore(c.end)
                                }
                                ?.entry

                val nextClass =
                        if (runningClass == null) {
                            todayClasses
                                    .firstOrNull { c ->
                                        c.start != null && todayTime.isBefore(c.start)
                                    }
                                    ?.entry
                        } else null

                val mostRecentClass =
                        if (runningClass == null && nextClass == null) {
                            todayClasses
                                    .lastOrNull { c ->
                                        c.end != null && !todayTime.isBefore(c.end)
                                    }
                                    ?.entry
                        } else null

                val runningCode = runningClass?.courseCode?.trim()?.uppercase()
                val nextCode = nextClass?.courseCode?.trim()?.uppercase()
                val todaySubjects = ArrayList<SubjectAttendance>(todayClasses.size)
                val seenCodes = HashSet<String>(todayClasses.size * 2)
                val dateIso = todayDate.toString()

                for (timed in todayClasses) {
                    val classEntry = timed.entry
                    val codeClean = classEntry.courseCode.trim().uppercase()
                    if (!seenCodes.add(codeClean)) continue
                    val base = baseByCode[codeClean] ?: continue
                    val isRunning = codeClean == runningCode
                    val isNextUp = codeClean == nextCode
                    val activeSlotItem =
                            when {
                                isRunning -> runningClass
                                isNextUp -> nextClass
                                else -> classEntry
                            }
                    todaySubjects.add(
                            base.copy(
                                    todaySlot =
                                            activeSlotItem.activeSlot.ifBlank {
                                                activeSlotItem.slots.firstOrNull().orEmpty()
                                            },
                                    todayStartTime = activeSlotItem.startTime,
                                    todayEndTime = activeSlotItem.endTime,
                                    isOngoing = isRunning,
                                    isNext = isNextUp,
                                    isToday = true,
                                    todayStatus = sessionStatusIndex[codeClean to dateIso],
                            )
                    )
                }

                val nonTodaySubjects =
                        baseSubjects
                                .filter { it.courseCode.trim().uppercase() !in seenCodes }
                                .map { it.copy(isToday = false) }
                val ordered = todaySubjects + nonTodaySubjects

                val focusCode = (runningClass ?: nextClass ?: mostRecentClass)?.courseCode?.trim()
                val focusIdx =
                        if (focusCode != null) {
                            ordered
                                    .indexOfFirst {
                                        it.courseCode.trim().equals(focusCode, ignoreCase = true)
                                    }
                                    .coerceAtLeast(0)
                        } else 0

                ordered to focusIdx
            }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route ?: "timeline"

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val baseFaculties =
            remember(homeAttendance) {
                buildMap {
                    for (entry in homeAttendance) {
                        if (entry.facultyName.isNotBlank()) {
                            put(entry.courseCode, entry.facultyName)
                        }
                    }
                }
            }
    val faculties by
            produceState(
                    initialValue = baseFaculties,
                    baseFaculties,
                    latestSemesterId,
                    authorizedId,
                    storedTimetable.size,
            ) {
                value =
                        withContext(Dispatchers.IO) {
                            val map = baseFaculties.toMutableMap()
                            try {
                                val semId =
                                        latestSemesterId
                                                ?: UserDatabase.getLatestSemesterId(authorizedId)
                                                ?: "BL20262705"
                                listOf(
                                                "processViewTimeTable_$semId",
                                                "processViewTimeTable_BL20262705",
                                                "processViewTimeTable_BL20262701",
                                        )
                                        .distinct()
                                        .forEach { name ->
                                            SessionCache.load(name)?.let { cached ->
                                                TimetableParser.parseFacultyMap(cached.first)
                                                        .forEach { (code, fac) ->
                                                            if (map[code].isNullOrBlank() &&
                                                                            fac.isNotBlank()
                                                            ) {
                                                                map[code] = fac
                                                            }
                                                        }
                                            }
                                        }
                                listOf(
                                                "processViewStudentAttendance_$semId",
                                                "processViewStudentAttendance_BL20262705",
                                                "processViewStudentAttendance_BL20262701",
                                        )
                                        .distinct()
                                        .forEach { name ->
                                            SessionCache.load(name)?.let { cached ->
                                                AttendanceParser.parse(cached.first, authorizedId)
                                                        .forEach { entry ->
                                                            if (map[entry.courseCode].isNullOrBlank() &&
                                                                            entry.facultyName
                                                                                    .isNotBlank()
                                                            ) {
                                                                map[entry.courseCode] =
                                                                        entry.facultyName
                                                            }
                                                        }
                                            }
                                        }
                            } catch (_: Exception) {}
                            map
                        }
            }

    val isSyncing by UserDatabase.isSyncingFlow.collectAsStateWithLifecycle()
    val isProcessing = pill.kind == PillKind.Busy || !githubPingDone || isSyncing

    val scheduleDaysNow by rememberUpdatedState(scheduleDays)
    val pageAttendanceNow by rememberUpdatedState(pageAttendance)
    val pageTimetableNow by rememberUpdatedState(pageTimetable)
    val facultiesNow by rememberUpdatedState(faculties)
    val attendanceSubjectsNow by rememberUpdatedState(attendanceSubjects)
    val attendanceFocusIndexNow by rememberUpdatedState(attendanceFocusIndex)
    val liveProfileNow by rememberUpdatedState(liveProfile)
    val pillNow by rememberUpdatedState(pill)
    val marksNoticeNow by rememberUpdatedState(marksNotice)
    val isProcessingNow by rememberUpdatedState(isProcessing)
    val isRebuildingNow by rememberUpdatedState(isRebuilding)
    val rebuildStepNow by rememberUpdatedState(rebuildStep)
    val rebuildProgressNow by rememberUpdatedState(rebuildProgress)
    val rebuildLogsNow by rememberUpdatedState(rebuildLogs)

    Box(
            modifier =
                    Modifier.fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface)
                            .safeDrawingPadding(), // Directly beneath system top navbar (time ---
            // signal battery)
            ) {
        val enterEffect = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        val exitEffect = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        val spatialFloat = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
        val spatialOffset = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()

        fun navEnterFor(from: String?, to: String?): EnterTransition = when {
            isModalRoute(to) && !isModalRoute(from) ->
                slideInVertically(spatialOffset) { it / 14 } + scaleIn(spatialFloat, initialScale = 0.94f) + fadeIn(enterEffect)
            !isModalRoute(to) && isModalRoute(from) ->
                scaleIn(spatialFloat, initialScale = 0.96f) + fadeIn(enterEffect)
            tabIndexOfRoute(to) >= 0 && tabIndexOfRoute(from) >= 0 -> {
                val dir = if (tabIndexOfRoute(to) > tabIndexOfRoute(from)) 1 else -1
                slideInHorizontally(spatialOffset) { dir * (it / 10) } + fadeIn(enterEffect)
            }
            else -> fadeIn(enterEffect)
        }

        fun navExitFor(from: String?, to: String?): ExitTransition = when {
            isModalRoute(to) && !isModalRoute(from) ->
                scaleOut(spatialFloat, targetScale = 0.96f) + fadeOut(exitEffect)
            !isModalRoute(to) && isModalRoute(from) ->
                slideOutVertically(spatialOffset) { it / 14 } + scaleOut(spatialFloat, targetScale = 0.92f) + fadeOut(exitEffect)
            tabIndexOfRoute(to) >= 0 && tabIndexOfRoute(from) >= 0 -> {
                val dir = if (tabIndexOfRoute(to) > tabIndexOfRoute(from)) 1 else -1
                slideOutHorizontally(spatialOffset) { -dir * (it / 10) } + fadeOut(exitEffect)
            }
            else -> fadeOut(exitEffect)
        }

        // ponytail: NavHost owns predictive back now. While rebuilding, the host is swapped out,
        // so back falls back to the timeline just like the old manual handler committed to tab 0.
        BackHandler(enabled = isRebuilding && currentRoute != "settings") {
            navigateTab("timeline")
        }

        if (isRebuilding && currentRoute != "settings") {
            RebuildingScreen(
                step = rebuildStepNow,
                progress = rebuildProgressNow,
                onViewLogs = { navigateTab("settings") },
            )
        } else {
            key(authorizedId) {
                NavHost(
                    navController = navController,
                    startDestination = "timeline",
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = { navEnterFor(initialState.destination.route, targetState.destination.route) },
                    exitTransition = { navExitFor(initialState.destination.route, targetState.destination.route) },
                    popEnterTransition = { navEnterFor(initialState.destination.route, targetState.destination.route) },
                    popExitTransition = { navExitFor(initialState.destination.route, targetState.destination.route) },
                ) {
                    composable("timeline") {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    // Squiggly loading line only appears when processing networks
                                    // or in transitions
                                    SyncingBar(visible = isProcessingNow)

                                    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                                            state =
                                                    androidx.compose.material3.pulltorefresh
                                                            .rememberPullToRefreshState(),
                                            isRefreshing = isSyncing,
                                            onRefresh = onRefreshOverview,
                                            indicator = {},
                                    ) {
                                        LazyColumn(
                                                state = listState,
                                                modifier = Modifier.fillMaxSize(),
                                                contentPadding =
                                                        PaddingValues(
                                                                top = AppDimens.ScreenTop,
                                                                bottom = AppDimens.FloatingNavClearance,
                                                        ),
                                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                        ) {
                                            // Header: Greeting on Left + Organic Question Card on
                                            // Right
                                            item {
                                                Row(
                                                        modifier =
                                                                Modifier.fillMaxWidth()
                                                                        .padding(
                                                                                start = AppDimens.ScreenHorizontal,
                                                                                end = AppDimens.ScreenHorizontal,
                                                                                top = 6.dp,
                                                                                bottom = 4.dp
                                                                        ),
                                                        horizontalArrangement =
                                                                Arrangement.SpaceBetween,
                                                        verticalAlignment =
                                                                Alignment.CenterVertically,
                                                ) {
                                                    GreetingCard(
                                                            greeting = SessionGreeting.greeting,
                                                            typography =
                                                                    GreetingFontStyles[
                                                                            SessionGreeting
                                                                                    .fontIndex
                                                                                    .coerceIn(
                                                                                            GreetingFontStyles
                                                                                                    .indices
                                                                                    )],
                                                            parsedName =
                                                                    remember(
                                                                            liveProfileNow?.name,
                                                                            authorizedId
                                                                    ) {
                                                                        parseDisplayName(
                                                                                liveProfileNow?.name,
                                                                                authorizedId
                                                                        )
                                                                    },
                                                            pill = pillNow,
                                                            githubPingDone = githubPingDone,
                                                            githubPingSuccess = githubPingSuccess,
                                                            onBridgeRetry = onBridgeRetry,
                                                            onGithubPing = {
                                                                scope.launch {
                                                                    githubPingDone = false
                                                                    val ok = pingGitHubRelease()
                                                                    githubPingSuccess = ok
                                                                    githubPingDone = true
                                                                }
                                                            },
                                                            modifier = Modifier.weight(0.65f),
                                                    )

                                                    Spacer(Modifier.width(AppDimens.ItemGap))

                                                    // Right: Poll with question text above the
                                                    // shape (35% width)
                                                    OrganicQuestionCard(
                                                            modifier = Modifier.weight(0.35f)
                                                    )
                                                }
                                            }

                                            // Timeline Header: Title with Day & Date directly next
                                            // to it
                                            item {
                                                val currentDay =
                                                        scheduleDaysNow.getOrNull(
                                                                horizontalPagerState.currentPage
                                                        )
                                                                ?: DaySchedule(
                                                                        dayName = "No timetable",
                                                                        dateLabel = "cached",
                                                                        classes = emptyList()
                                                                )
                                                Row(
                                                        modifier =
                                                                Modifier.fillMaxWidth()
                                                                        .padding(
                                                                                horizontal = AppDimens.ScreenHorizontal,
                                                                                vertical = 2.dp
                                                                        ),
                                                        verticalAlignment =
                                                                Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                            text = "Timeline",
                                                            style =
                                                                    MaterialTheme.typography
                                                                            .titleLargeEmphasized,
                                                            fontWeight = FontWeight.Bold,
                                                            color =
                                                                    MaterialTheme.colorScheme
                                                                            .onSurface,
                                                    )
                                                    Spacer(Modifier.width(10.dp))
                                                    val isToday = currentDay.dayName == "Today"
                                                    // "Today · Tue, Nov 15" for near days, plain
                                                    // "Tue, Nov 17" otherwise
                                                    val relativeDay =
                                                            currentDay.dayName == "Today" ||
                                                                    currentDay.dayName ==
                                                                            "Tomorrow" ||
                                                                    currentDay.dayName ==
                                                                            "Yesterday"
                                                    val badgeEffects =
                                                            MaterialTheme.motionScheme
                                                                    .defaultEffectsSpec<Color>()
                                                    val badgeColor by
                                                            animateColorAsState(
                                                                    targetValue =
                                                                            if (isToday)
                                                                                    MaterialTheme
                                                                                            .colorScheme
                                                                                            .primaryContainer
                                                                            else
                                                                                    MaterialTheme
                                                                                            .colorScheme
                                                                                            .surfaceContainerHigh,
                                                                    animationSpec = badgeEffects,
                                                                    label = "dayBadge",
                                                            )
                                                    val badgeContent by
                                                            animateColorAsState(
                                                                    targetValue =
                                                                            if (isToday)
                                                                                    MaterialTheme
                                                                                            .colorScheme
                                                                                            .onPrimaryContainer
                                                                            else
                                                                                    MaterialTheme
                                                                                            .colorScheme
                                                                                            .onSurface,
                                                                    animationSpec = badgeEffects,
                                                                    label = "dayBadgeContent",
                                                            )
                                                    val badgeContentDim by
                                                            animateColorAsState(
                                                                    targetValue =
                                                                            if (isToday)
                                                                                    MaterialTheme
                                                                                            .colorScheme
                                                                                            .onPrimaryContainer
                                                                                            .copy(
                                                                                                    alpha =
                                                                                                            0.85f
                                                                                            )
                                                                            else
                                                                                    MaterialTheme
                                                                                            .colorScheme
                                                                                            .onSurfaceVariant,
                                                                    animationSpec = badgeEffects,
                                                                    label = "dayBadgeDim",
                                                            )
                                                    Surface(
                                                            shape = MaterialTheme.shapes.medium,
                                                            color = badgeColor,
                                                    ) {
                                                        Row(
                                                                verticalAlignment =
                                                                        Alignment.CenterVertically,
                                                                modifier =
                                                                        Modifier.padding(
                                                                                start = 10.dp,
                                                                                end = 4.dp,
                                                                                top = 4.dp,
                                                                                bottom = 4.dp
                                                                        ),
                                                        ) {
                                                            if (relativeDay) {
                                                                Text(
                                                                        text = currentDay.dayName,
                                                                        style =
                                                                                MaterialTheme
                                                                                        .typography
                                                                                        .labelMedium,
                                                                        fontWeight =
                                                                                FontWeight.Bold,
                                                                        color = badgeContent,
                                                                )
                                                                Text(
                                                                        text =
                                                                                " · ${currentDay.dateLabel}",
                                                                        style =
                                                                                MaterialTheme
                                                                                        .typography
                                                                                        .labelMedium,
                                                                        fontWeight =
                                                                                FontWeight.SemiBold,
                                                                        color = badgeContentDim,
                                                                )
                                                            } else {
                                                                Text(
                                                                        text = currentDay.dateLabel,
                                                                        style =
                                                                                MaterialTheme
                                                                                        .typography
                                                                                        .labelMedium,
                                                                        fontWeight =
                                                                                FontWeight.SemiBold,
                                                                        color = badgeContentDim,
                                                                )
                                                            }
                                                            AnimatedVisibility(
                                                                    visible =
                                                                            currentDay.classes
                                                                                    .isNotEmpty(),
                                                                    enter =
                                                                            fadeIn(
                                                                                    MaterialTheme
                                                                                            .motionScheme
                                                                                            .fastEffectsSpec()
                                                                            ) +
                                                                                    scaleIn(
                                                                                            MaterialTheme
                                                                                                    .motionScheme
                                                                                                    .defaultSpatialSpec()
                                                                                    ),
                                                                    exit =
                                                                            fadeOut(
                                                                                    MaterialTheme
                                                                                            .motionScheme
                                                                                            .fastEffectsSpec()
                                                                            ) +
                                                                                    scaleOut(
                                                                                            MaterialTheme
                                                                                                    .motionScheme
                                                                                                    .fastEffectsSpec()
                                                                                    ),
                                                            ) {
                                                                Surface(
                                                                        shape =
                                                                                MaterialTheme.shapes
                                                                                        .small,
                                                                        color =
                                                                                MaterialTheme
                                                                                        .colorScheme
                                                                                        .tertiaryContainer,
                                                                        modifier =
                                                                                Modifier.padding(
                                                                                        start =
                                                                                                AppDimens.ItemGap
                                                                                ),
                                                                ) {
                                                                    Text(
                                                                            text =
                                                                                    "${currentDay.classes.size}",
                                                                            style =
                                                                                    MaterialTheme
                                                                                            .typography
                                                                                            .labelMedium,
                                                                            fontWeight =
                                                                                    FontWeight.Bold,
                                                                            color =
                                                                                    MaterialTheme
                                                                                            .colorScheme
                                                                                            .onTertiaryContainer,
                                                                            modifier =
                                                                                    Modifier.padding(
                                                                                            horizontal =
                                                                                                    AppDimens.CompactGap,
                                                                                            vertical =
                                                                                                    1.dp
                                                                                    ),
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.weight(1f))
                                                    FilledTonalIconButton(
                                                            onClick = { navController.navigate("timetable") { launchSingleTop = true } },
                                                            shapes = IconButtonDefaults.shapes(),
                                                            colors =
                                                                    IconButtonDefaults
                                                                            .filledTonalIconButtonColors(
                                                                                    containerColor =
                                                                                            MaterialTheme
                                                                                                    .colorScheme
                                                                                                    .surfaceContainerHigh,
                                                                                    contentColor =
                                                                                            MaterialTheme
                                                                                                    .colorScheme
                                                                                                    .primary,
                                                                            ),
                                                            modifier = Modifier.size(36.dp),
                                                    ) {
                                                        Text(
                                                                text = "↗",
                                                                style =
                                                                        MaterialTheme.typography
                                                                                .titleMedium
                                                                                .copy(
                                                                                        fontSize =
                                                                                                15.sp
                                                                                ),
                                                                fontWeight = FontWeight.Bold,
                                                        )
                                                    }
                                                }
                                            }

                                            // Carousel: Horizontal swipe between days with layered
                                            // card deck overshadowing neighbors
                                            if (scheduleDaysNow.isNotEmpty()) {
                                                item {
                                                    DayCarouselSchedule(
                                                            days = scheduleDaysNow,
                                                            pagerState = horizontalPagerState,
                                                    )
                                                }
                                            }

                                            // Attendance Section: subject cycle card under the
                                            // Timeline
                                            item {
                                                AttendanceSection(
                                                        subjects = attendanceSubjectsNow,
                                                        initialIndex = attendanceFocusIndexNow,
                                                        onOpenAttendance = {
                                                            navController.navigate("attendance") { launchSingleTop = true }
                                                        },
                                                )
                                            }
                                        }
                                    }
                                }
                    }
                    composable("calendar") {
                                LaunchedEffect(pillNow.kind) { if (pillNow.kind == PillKind.Ready) onEnsureCalendar() }
                                AcademicCalendarPage(
                                        events = liveCalendarEvents,
                                        exams = liveExamSchedule,
                                        semesterName = liveCalendarSemesterName,
                                        now = now,
                                        onOpenUpcoming = { navController.navigate("upcoming") { launchSingleTop = true } },
                                        onRefresh = onRefreshCalendar,
                                )
                    }
                    composable("marks") {
                                LaunchedEffect(pillNow.kind) { if (pillNow.kind == PillKind.Ready) onEnsureMarks(null) }
                                MarksGradesPage(
                                        authorizedId = authorizedId,
                                        onOpenGrades = { navController.navigate("grades") { launchSingleTop = true } },
                                        onRefresh = { semId -> onRefreshMarks(semId) },
                                        marksNotice = marksNoticeNow,
                                        onMarksNoticeShown = onMarksNoticeShown,
                                        onEnsureSemesterMarks = { semId -> onEnsureMarks(semId) },
                                )
                    }
                    composable("settings") {
                                SettingsPage(
                                        authorizedId = authorizedId,
                                        userProfile = userProfile,
                                        currentPalette = currentPalette,
                                        onPaletteChange = onPaletteChange,
                                        themeMode = themeMode,
                                        onThemeModeChange = onThemeModeChange,
                                        blurEnabled = blurEnabled,
                                        onBlurEnabledChange = onBlurEnabledChange,
                                        lockEnabled = lockEnabled,
                                        pinSet = pinSet,
                                        onAddPin = onAddPin,
                                        onLockEnabledChange = onLockEnabledChange,
                                        autoUpdateEnabled = autoUpdateEnabled,
                                        onAutoUpdateEnabledChange = onAutoUpdateEnabledChange,
                                        onCheckUpdate = onCheckUpdate,
                                        onSignOut = onSignOut,
                                        onRefresh = onRefreshOverview,
                                        onKeepAliveToggle = onKeepAliveToggle,
                                        onRequestNotificationPermission =
                                                onRequestNotificationPermission,
                                        isRebuilding = isRebuildingNow,
                                        rebuildStep = rebuildStepNow,
                                        rebuildProgress = rebuildProgressNow,
                                        rebuildLogs = rebuildLogsNow,
                                        onPurgeAndRebuild = onPurgeAndRebuild,
                                )
                    }
                    composable("attendance") {
                                val activeAttSem = attendanceSemesterId ?: latestSemesterId
                                LaunchedEffect(activeAttSem, pillNow.kind) {
                                        if (pillNow.kind == PillKind.Ready) onEnsureAttendance(activeAttSem)
                                }
                                AttendancePage(
                                        entries = pageAttendanceNow,
                                        sessions = liveSessions,
                                        timetable = pageTimetableNow,
                                        faculties = facultiesNow,
                                        onBack = { navController.popBackStack() },
                                        semesterOptions = semesters,
                                        selectedSemesterId = activeAttSem,
                                        onSemesterChange = { attendanceSemesterId = it },
                                        onRefresh = { onRefreshAttendance(activeAttSem) },
                                        onLoadCourseDetails = onLoadCourseAttendanceDetails,
                                        loadingCourseKeys = loadingAttendanceCourseKeys,
                                )
                    }
                    composable("timetable") {
                                val activeTtSem = timetableSemesterId ?: latestSemesterId
                                LaunchedEffect(activeTtSem, pillNow.kind, semesters, dbRevision) {
                                        if (pillNow.kind == PillKind.Ready) {
                                                onEnsureTimetable(activeTtSem)
                                                if (!activeTtSem.isNullOrBlank()) {
                                                        val hasSelectedTimetable =
                                                                withContext(Dispatchers.IO) {
                                                                        UserDatabase.loadTimetable(
                                                                                authorizedId,
                                                                                activeTtSem,
                                                                        ).isNotEmpty()
                                                                }
                                                        if (!hasSelectedTimetable) {
                                                                val fallbackSemesterId =
                                                                        withContext(Dispatchers.IO) {
                                                                                (semesters.map { it.semesterSubId } +
                                                                                        UserDatabase.getLatestTimetableSemesterId(authorizedId))
                                                                                        .filterNotNull()
                                                                                        .distinct()
                                                                                        .firstOrNull { semesterId ->
                                                                                        semesterId != activeTtSem &&
                                                                                                UserDatabase.loadTimetable(
                                                                                                        authorizedId,
                                                                                                        semesterId,
                                                                                                ).isNotEmpty()
                                                                                        }
                                                                        }
                                                                if (fallbackSemesterId != null) {
                                                                        timetableSemesterId = fallbackSemesterId
                                                                }
                                                        }
                                                }
                                        }
                                }
                                TimetableDetailsPage(
                                        timetable = pageTimetableNow,
                                        faculties = facultiesNow,
                                        onBack = { navController.popBackStack() },
                                        semesterOptions = semesters,
                                        selectedSemesterId = activeTtSem,
                                        onSemesterChange = { timetableSemesterId = it },
                                        onRefresh = { onRefreshTimetable(activeTtSem) },
                                )
                    }
                    composable("upcoming") {
                                LaunchedEffect(pillNow.kind) { if (pillNow.kind == PillKind.Ready) onEnsureCalendar() }
                                UpcomingExamsPage(
                                        events = liveCalendarEvents,
                                        exams = liveExamSchedule,
                                        semesterName = liveCalendarSemesterName,
                                        now = now,
                                        onBack = { navController.popBackStack() },
                                        onRefresh = onRefreshCalendar,
                                )
                    }
                    composable("grades") {
                                LaunchedEffect(pillNow.kind) { if (pillNow.kind == PillKind.Ready) onEnsureMarks(null) }
                                GradeHistoryPage(
                                        onBack = { navController.popBackStack() },
                                        onRefresh = { onRefreshMarks(null) },
                                )
                    }
                }
            }
        }

        // Sticky floating bottom navigation bar: hidden on modal subpages (Timetable, Attendance,
        // Grade History)
        // ponytail: sticky bottom container with soft gradient scrim prevents navbar from floating
        // adrift
        val hideBottomBar = isModalRoute(currentRoute)
        AnimatedVisibility(
                visible = !hideBottomBar,
                enter =
                        fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                                slideInVertically(
                                        MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
                                ) { it },
                exit =
                        fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                                slideOutVertically(
                                        MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()
                                ) { it },
                modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                    modifier =
                            Modifier.fillMaxWidth()
                                    .background(
                                            Brush.verticalGradient(
                                                    colors =
                                                            listOf(
                                                                    Color.Transparent,
                                                                    MaterialTheme.colorScheme
                                                                            .surface.copy(
                                                                            alpha = 0.85f
                                                                    ),
                                                                    MaterialTheme.colorScheme
                                                                            .surface,
                                                            ),
                                            ),
                                    )
                                    .padding(bottom = AppDimens.ItemGap, top = AppDimens.CompactGap),
                    contentAlignment = Alignment.Center,
            ) {
                FloatingDashboardNavBar(
                        selectedTab = parentTabIndexOfRoute(currentRoute),
                        onTabSelected = { tab ->
                            navigateTab(tabRoutes[tab])
                            if (tab == 0) {
                                scope.launch { listState.animateScrollToItem(0) }
                            }
                        },
                )
            }
        }
    }
}


/**
 * Organic shape card holding an intriguing campus question. Maintains its 1:1 aspect ratio so the
 * shape is never distorted, covering the question background. Shows only the question in the box;
 * user can tap it to cycle questions and shapes.
 */

// ponytail: fast lightweight ping to GitHub releases API; checks connectivity and updates
internal suspend fun pingGitHubRelease(): Boolean =
        withContext(Dispatchers.IO) {
            if (!UserDatabase.isOnline()) return@withContext false
            runCatching {
                        val request =
                                Request.Builder()
                                        .url(
                                                "https://api.github.com/repos/vtop-xceed/vtop-android/releases/latest"
                                        )
                                        .header("User-Agent", "vtop-android")
                                        .header("Accept", "application/vnd.github+json")
                                        .build()
                        githubPingHttpClient.newCall(request).execute().use { response ->
                            response.isSuccessful || response.code == 404
                        }
                    }
                    .getOrDefault(false)
        }

/**
 * Small fluid pill showing bridge status: every ongoing stage stays expanded with its label; on
 * success or full failure the result label stays visible for 3 seconds, then collapses to a green
 * or red dot. Tapping the dot re-expands the label for 4s.
 */

