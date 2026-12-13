package dev.vtoppp.vtop

import android.app.KeyguardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import android.Manifest
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.vtoppp.vtop.data.AppLog
import dev.vtoppp.vtop.data.AutoCaptchaClient
import dev.vtoppp.vtop.data.AutoUpdater
import dev.vtoppp.vtop.data.UsagePing
import dev.vtoppp.vtop.data.CredentialVault
import dev.vtoppp.vtop.data.PinVault
import dev.vtoppp.vtop.data.SessionCache
import dev.vtoppp.vtop.data.SessionKeepAliveManager
import dev.vtoppp.vtop.data.SessionStore
import dev.vtoppp.vtop.data.VtopError
import dev.vtoppp.vtop.data.UserDatabase
import dev.vtoppp.vtop.data.WarmState
import dev.vtoppp.vtop.data.pillOf
import dev.vtoppp.vtop.ui.home.AutoUpdateDialog
import dev.vtoppp.vtop.ui.home.HomeScreen
import dev.vtoppp.vtop.ui.home.HomeViewModel
import dev.vtoppp.vtop.ui.login.AppLockScreen
import dev.vtoppp.vtop.ui.login.LoginScreen
import dev.vtoppp.vtop.ui.login.LoginUiState
import dev.vtoppp.vtop.ui.login.LoginViewModel
import dev.vtoppp.vtop.ui.login.PinSetupScreen
import dev.vtoppp.vtop.ui.theme.AppDimens
import dev.vtoppp.vtop.ui.theme.AppPalette
import dev.vtoppp.vtop.ui.theme.Motion
import dev.vtoppp.vtop.ui.theme.ThemePreferences
import dev.vtoppp.vtop.ui.theme.VtopTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** FragmentActivity so BiometricPrompt works while the UI stays Compose. */
class MainActivity : FragmentActivity() {

    private val autoCaptcha by lazy { AutoCaptchaClient() }
    private val vault by lazy { CredentialVault(this) }

    /** T8: encrypted, credential-free session snapshot store. */
    private val sessionStore by lazy { SessionStore(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // ponytail: style bars correctly on the first frame from the saved pref;
        // the LaunchedEffect in setContent only re-applies on runtime theme changes
        val initialDark = when (ThemePreferences.getThemeMode(this)) {
            dev.vtoppp.vtop.ui.theme.ThemeMode.SYSTEM ->
                (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
            dev.vtoppp.vtop.ui.theme.ThemeMode.LIGHT -> false
            else -> true
        }
        val initialBarStyle = if (initialDark) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            )
        }
        enableEdgeToEdge(statusBarStyle = initialBarStyle, navigationBarStyle = initialBarStyle)
        AppLog.init(this)
        SessionCache.init(this)
        UserDatabase.init(this)
        AppLog.d("app: onCreate")
        setContent {
            var currentPalette by remember {
                mutableStateOf(ThemePreferences.getPalette(this))
            }
            var themeMode by remember {
                mutableStateOf(ThemePreferences.getThemeMode(this))
            }
            var blurEnabled by remember {
                mutableStateOf(ThemePreferences.getBlurEnabled(this))
            }
            var lockEnabled by remember {
                mutableStateOf(ThemePreferences.getLockEnabled(this))
            }
            val pinVault = remember { PinVault(this) }
            var pinSetup by remember { mutableStateOf(false) }
            val isDark = when (themeMode) {
                dev.vtoppp.vtop.ui.theme.ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                dev.vtoppp.vtop.ui.theme.ThemeMode.LIGHT -> false
                else -> true
            }
            val barStyle = if (isDark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                )
            }
            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
            }

            VtopTheme(palette = currentPalette, themeMode = themeMode, blurEnabled = blurEnabled) {
                Root(
                    vault = vault,
                    autoCaptcha = autoCaptcha,
                    sessionStore = sessionStore,
                    currentPalette = currentPalette,
                    onPaletteChange = { newPalette ->
                        currentPalette = newPalette
                        ThemePreferences.setPalette(this, newPalette)
                    },
                    themeMode = themeMode,
                    onThemeModeChange = { mode ->
                        themeMode = mode
                        ThemePreferences.setThemeMode(this, mode)
                    },
                    blurEnabled = blurEnabled,
                    onBlurEnabledChange = { enabled ->
                        blurEnabled = enabled
                        ThemePreferences.setBlurEnabled(this, enabled)
                    },
                    lockEnabled = lockEnabled,
                    onLockEnabledChange = { enabled ->
                        lockEnabled = enabled
                        ThemePreferences.setLockEnabled(this, enabled)
                        if (enabled && !pinVault.hasPin() && !canUseBiometrics(this)) {
                            // No fingerprint and no PIN: the lock needs a PIN
                            // to be a lock.
                            pinSetup = true
                        }
                        if (!enabled) pinVault.clearPin()
                    },
                    pinVault = pinVault,
                    pinSetup = pinSetup,
                    onPinSetupChange = { pinSetup = it },
                )
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CODE_NOTIF) {
            val granted = grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED
            AppLog.d("permission: POST_NOTIFICATIONS granted = $granted")
        }
    }

    companion object {
        const val REQUEST_CODE_NOTIF = 1001
    }
}

/** Boot phase: straight into the cached app (saved profile) or the login gate. */
enum class BootPhase { Auto, Login }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Root(
    vault: CredentialVault,
    autoCaptcha: AutoCaptchaClient,
    sessionStore: SessionStore,
    currentPalette: AppPalette,
    onPaletteChange: (AppPalette) -> Unit,
    themeMode: dev.vtoppp.vtop.ui.theme.ThemeMode,
    onThemeModeChange: (dev.vtoppp.vtop.ui.theme.ThemeMode) -> Unit,
    blurEnabled: Boolean,
    onBlurEnabledChange: (Boolean) -> Unit,
    lockEnabled: Boolean,
    onLockEnabledChange: (Boolean) -> Unit,
    pinVault: PinVault,
    pinSetup: Boolean,
    onPinSetupChange: (Boolean) -> Unit,
) {
    val activity = LocalContext.current
    val scope = rememberCoroutineScope()

    val loginVm: LoginViewModel = viewModel(factory = LoginVmFactory(vault, autoCaptcha, sessionStore))
    // Offline entry: a fresh seeded snapshot carries the id the Room/SQLite
    // caches are keyed under, so the cached dashboard can open without net.
    val cachedOfflineId = remember {
        sessionStore.lastAuthorizedId
            ?: vault.username?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
            ?: if (vault.state == dev.vtoppp.vtop.data.VaultState.TemporarilyLocked) UserDatabase.getLastKnownRegNo() else null
    }
    var authorizedId by rememberSaveable { mutableStateOf(cachedOfflineId) }
    var phase by rememberSaveable {
        mutableStateOf(if (vault.hasCredentials || cachedOfflineId != null) BootPhase.Auto else BootPhase.Login)
    }

    // App Lock: if saved credentials exist, user must unlock using fingerprint scan or lockscreen PIN
    var isUnlocked by rememberSaveable { mutableStateOf(!vault.hasCredentials || !ThemePreferences.getLockEnabled(activity)) }
    LaunchedEffect(vault.hasCredentials, lockEnabled) {
        if (!vault.hasCredentials || !lockEnabled) isUnlocked = true
    }
    var isBackgrounded by remember { mutableStateOf(false) }
    var backgroundedAt by remember { mutableStateOf(0L) }

    val loginState by loginVm.state.collectAsStateWithLifecycle()
    val warm by loginVm.warm.collectAsStateWithLifecycle()
    // fix: the warm give-up must be visible to composition even when no
    // NEW LoginUiState arrives (a stale Failure already occupies _state).
    val warmGaveUp by loginVm.warmGaveUp.collectAsStateWithLifecycle()

    var vaultBanner by remember { mutableStateOf<String?>(null) }

    fun requestNotificationPermission() {
        val act = activity as? android.app.Activity ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            androidx.core.app.ActivityCompat.requestPermissions(
                act,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                MainActivity.REQUEST_CODE_NOTIF,
            )
        }
    }

    LaunchedEffect(authorizedId, phase, loginState) {
        if (authorizedId != null && phase != BootPhase.Login && loginVm.hasLiveSession()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !SessionKeepAliveManager.hasNotificationPermission(activity)
            ) {
                requestNotificationPermission()
            }
            SessionKeepAliveManager.start(activity, loginVm.currentClient)
        }
    }

    // Self-update gate: silent startup ping (opt-out remembered), then the
    // popup drives download with a loading animation and the final Update tap.
    val updater = remember { AutoUpdater(activity.applicationContext) }
    var autoUpdateEnabled by remember { mutableStateOf(updater.autoCheckEnabled) }
    LaunchedEffect(Unit) { updater.autoCheck() }
    LaunchedEffect(Unit) { UsagePing.ping(activity.applicationContext) }

    val lockEnabledNow by androidx.compose.runtime.rememberUpdatedState(lockEnabled)

    // Once user signs in with user ID and password, securely save credentials and grant access
    LaunchedEffect(Unit) {
        loginVm.state.collect { s ->
                if (s is LoginUiState.Success) {
                    UserDatabase.activateUser(s.authorizedId)
                    authorizedId = s.authorizedId
                    // First sign-in on a device with the app lock on: the
                    // fingerprint is the lock, so a PIN is only asked for when
                    // the device has no fingerprint to offer.
                    if (lockEnabledNow && !pinVault.hasPin() && !canUseBiometrics(activity)) {
                        onPinSetupChange(true)
                    }
                loginVm.consumePendingRemember()?.let { (user, pass) ->
                    if (user.isNotBlank() && pass.isNotBlank()) {
                        vault.saveCredentials(user, pass)
                        isUnlocked = true
                        phase = BootPhase.Auto
                        AppLog.d("vault: saved credentials; app lock enabled")
                    }
                }
            }
        }
    }

    // Lifecycle observer: gate warm loop and re-lock app when returning from background
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    loginVm.setForeground(true)
                    // If returning after being away in background, lock the app (respect disabled lock toggle)
                    if (vault.hasCredentials && lockEnabledNow && isBackgrounded && System.currentTimeMillis() - backgroundedAt > 2000L) {
                        isUnlocked = false
                    }
                    isBackgrounded = false
                }
                Lifecycle.Event.ON_STOP -> {
                    loginVm.setForeground(false)
                    if (vault.hasCredentials) {
                        isBackgrounded = true
                        backgroundedAt = System.currentTimeMillis()
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        val cm = activity.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) {
                loginVm.onNetworkAvailable()
            }
        }
        try {
            cm?.registerDefaultNetworkCallback(callback)
        } catch (e: Exception) {
            AppLog.d("network-callback: register failed (${e.javaClass.simpleName})")
        }
        onDispose {
            try {
                cm?.unregisterNetworkCallback(callback)
            } catch (e: Exception) {
                AppLog.d("network-callback: unregister failed (${e.javaClass.simpleName})")
            }
        }
    }

    // Auto sign-in effects (only run when unlocked and in Auto phase).
    if (phase == BootPhase.Auto && isUnlocked) {
        val autoPass = remember { mutableStateOf<String?>(null) }
        LaunchedEffect(Unit) {
            val user = vault.username
            val pass = vault.password
            if (user != null && pass != null) {
                autoPass.value = pass
                if (!loginVm.hasLiveSession()) {
                    loginVm.submit(user, pass, false)
                }
            } else if (authorizedId == null) {
                vaultBanner = vault.stateNotice
                phase = BootPhase.Login
            }
        }
        // Recover on network ready
        LaunchedEffect(warm, loginState) {
            val w = warm
            if (w is WarmState.CaptchaReady && !loginVm.hasLiveSession()) {
                val user = vault.username
                val pass = autoPass.value
                if (user != null && pass != null &&
                    (loginState as? LoginUiState.Failure)?.error is VtopError.Network
                ) {
                    loginVm.submit(user, pass, false)
                }
            }
        }
        var autoNetworkFailures by rememberSaveable { mutableStateOf(0) }
        LaunchedEffect(loginState, warmGaveUp) {
            val s = loginState
            if (s is LoginUiState.Failure && !loginVm.hasLiveSession()) {
                if (s.error is VtopError.CredentialsRejected) {
                    UserDatabase.activateUser(null)
                    authorizedId = null
                    vaultBanner = s.error.message
                    phase = BootPhase.Login
                } else if (authorizedId == null) {
                    if (s.error is VtopError.Network || s.error is VtopError.Unknown) {
                        // Offline: open the app against the cache instead of the login wall;
                        // the bridge keeps retrying in the background and flips the pill.
                        val offlineId = cachedOfflineId
                        if (offlineId != null) {
                            AppLog.d("offline: opening cached app with seeded identity")
                            UserDatabase.activateUser(offlineId)
                            authorizedId = offlineId
                            phase = BootPhase.Auto
                            return@LaunchedEffect
                        }
                        autoNetworkFailures++
                        if (autoNetworkFailures >= 2 || warmGaveUp) phase = BootPhase.Login
                    } else {
                        phase = BootPhase.Login
                    }
                }
            }
        }
    }

    val branch = when {
        // The PIN screen owns the enrolment when it was asked for.
        pinSetup -> "pin"
        vault.hasCredentials && !isUnlocked -> "lock"
        phase == BootPhase.Auto && authorizedId == null -> "auto"
        phase != BootPhase.Login && (phase == BootPhase.Auto || (authorizedId != null && loginVm.hasLiveSession())) -> "home"
        else -> "login"
    }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
    ) { _ ->
        val rootSpatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
        val rootEnter = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        val rootExit = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        AnimatedContent(
            targetState = branch,
            transitionSpec = {
                (scaleIn(rootSpatial, initialScale = 0.96f) + fadeIn(rootEnter)) togetherWith
                    (scaleOut(rootSpatial, targetScale = 1.02f) + fadeOut(rootExit)) using
                    SizeTransform(clip = false)
            },
            label = "rootBranch",
        ) { target ->
        when (target) {
            // PIN setup: the one-off flow that gives the pad a key.
            "pin" -> {
                PinSetupScreen(
                    onDone = {
                        isUnlocked = true
                        vaultBanner = null
                        onPinSetupChange(false)
                        if (phase != BootPhase.Auto) phase = BootPhase.Auto
                    },
                    onCancel = {
                        // A lock with neither a fingerprint nor a PIN is not a
                        // lock, so it goes back off with the PIN.
                        if (!canUseBiometrics(activity)) onLockEnabledChange(false)
                        onPinSetupChange(false)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // App Lock screen: shown when user has saved credentials but app is locked
            "lock" -> {
                AppLockScreen(
                    pinSet = pinVault.hasPin(),
                    biometricAvailable = canUseBiometrics(activity),
                    banner = vaultBanner,
                    onUnlocked = {
                        isUnlocked = true
                        vaultBanner = null
                        if (phase != BootPhase.Auto) phase = BootPhase.Auto
                    },
                    onForgotPin = {
                        val fa = activity as? FragmentActivity ?: return@AppLockScreen
                        scope.launch {
                            val res = fa.promptDeviceAuth(
                                title = "Reset app PIN",
                                subtitle = "Verify with your screen lock to reset the PIN",
                            )
                            when (res) {
                                DeviceAuthResult.Success -> {
                                    pinVault.clearPin()
                                    vaultBanner = null
                                    // Without a PIN the fingerprint is the
                                    // lock; without one either, the PIN is
                                    // asked for again.
                                    if (!canUseBiometrics(activity)) onPinSetupChange(true)
                                }
                                DeviceAuthResult.Cancelled -> {}
                                is DeviceAuthResult.Failed -> vaultBanner = res.error
                                // No device credential: the PIN cannot be
                                // recovered, so the account leaves this
                                // device instead of unlocking silently.
                                DeviceAuthResult.NotAvailable -> {
                                    val currId = authorizedId
                                    pinVault.clearPin()
                                    vault.clear()
                                    sessionStore.clear()
                                    SessionCache.clear()
                                    UserDatabase.purgeDatabase(currId)
                                    authorizedId = null
                                    isUnlocked = true
                                    phase = BootPhase.Login
                                }
                            }
                        }
                    },
                    onDeviceAuth = {
                        val fa = activity as? FragmentActivity ?: return@AppLockScreen
                        scope.launch {
                            val res = fa.promptDeviceAuth(
                                title = "Unlock VTOP",
                                subtitle = "Use your fingerprint to access",
                            )
                            when (res) {
                                DeviceAuthResult.Success -> {
                                    isUnlocked = true
                                    vaultBanner = null
                                    if (phase != BootPhase.Auto) phase = BootPhase.Auto
                                }
                                DeviceAuthResult.Cancelled -> {}
                                is DeviceAuthResult.Failed -> vaultBanner = res.error
                                DeviceAuthResult.NotAvailable ->
                                    if (pinVault.hasPin()) {
                                        // The PIN still opens it.
                                        vaultBanner = "No biometric or screen lock set on this device"
                                    } else {
                                        // Nothing can open this lock, so the
                                        // account leaves the device rather
                                        // than staying stuck behind it.
                                        val currId = authorizedId
                                        pinVault.clearPin()
                                        vault.clear()
                                        sessionStore.clear()
                                        SessionCache.clear()
                                        UserDatabase.purgeDatabase(currId)
                                        authorizedId = null
                                        isUnlocked = true
                                        phase = BootPhase.Login
                                    }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            "auto" -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Card(
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = androidx.compose.material3.CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 2.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(AppDimens.SheetHorizontal),
                        ) {
                            @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                            LoadingIndicator(
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(Modifier.height(AppDimens.CardPadding))
                            Text(
                                "Checking your VTOP session…",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            "home" -> {
                val id = authorizedId ?: vault.username ?: ""
                val homeVm: HomeViewModel = viewModel(
                    factory = HomeVmFactory(loginVm.currentClient, id),
                    key = id,
                )
                LaunchedEffect(loginState) {
                    if (loginState is LoginUiState.Success) {
                        homeVm.onSessionReady()
                    }
                }
                val state by homeVm.state.collectAsStateWithLifecycle()
                val lastSectionTitle by homeVm.lastSectionTitle.collectAsStateWithLifecycle()
                val staleNotice by homeVm.staleNotice.collectAsStateWithLifecycle()
                val marksNotice by homeVm.marksNotice.collectAsStateWithLifecycle()
                val isRebuilding by homeVm.isRebuilding.collectAsStateWithLifecycle()
                val rebuildStep by homeVm.rebuildStep.collectAsStateWithLifecycle()
                val rebuildProgress by homeVm.rebuildProgress.collectAsStateWithLifecycle()
                val rebuildLogs by homeVm.rebuildLogs.collectAsStateWithLifecycle()
                val loadingAttendanceKeys by homeVm.loadingAttendanceKeys.collectAsStateWithLifecycle()
                Box(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    HomeScreen(
                        state = state,
                        lastSectionTitle = lastSectionTitle,
                        onOpen = { homeVm.open(it) },
                        onBackToMenu = { homeVm.backToMenu() },
                        onRetry = { homeVm.retry() },
                        pill = pillOf(warm, loginVm.hasLiveSession()),
                        staleNotice = staleNotice,
                        onStaleNoticeShown = { homeVm.consumeStaleNotice() },
                        onCheckUpdate = { updater.check(force = true) },
                        themeMode = themeMode,
                        onThemeModeChange = onThemeModeChange,
                        blurEnabled = blurEnabled,
                        onBlurEnabledChange = onBlurEnabledChange,
                        lockEnabled = lockEnabled,
                        onLockEnabledChange = onLockEnabledChange,
                        pinSet = pinVault.hasPin(),
                        onAddPin = { onPinSetupChange(true) },
                        autoUpdateEnabled = autoUpdateEnabled,
                        onAutoUpdateEnabledChange = { enabled ->
                            autoUpdateEnabled = enabled
                            updater.autoCheckEnabled = enabled
                        },
                        onBridgeRetry = { loginVm.rebridge() },
                        onRefresh = { homeVm.refreshOverview(force = true) },
                        marksNotice = marksNotice,
                        onMarksNoticeShown = { homeVm.consumeMarksNotice() },
                        isRebuilding = isRebuilding,
                        rebuildStep = rebuildStep,
                        rebuildProgress = rebuildProgress,
                        rebuildLogs = rebuildLogs,
                        onPurgeAndRebuild = { homeVm.purgeAndRebuild() },
                        onEnsureOverview = { homeVm.refreshOverview(force = false) },
                        onRefreshOverview = { homeVm.refreshOverview(force = true) },
                        onEnsureAttendance = { homeVm.refreshAttendance(it, force = false) },
                        onRefreshAttendance = { homeVm.refreshAttendance(it, force = true) },
                        onLoadCourseAttendanceDetails = { homeVm.loadAttendanceDetails(it) },
                        loadingAttendanceCourseKeys = loadingAttendanceKeys,
                        onEnsureTimetable = { homeVm.refreshTimetable(it, force = false) },
                        onRefreshTimetable = { homeVm.refreshTimetable(it, force = true) },
                        onEnsureCalendar = {
                            homeVm.refreshCalendar(force = false)
                            homeVm.refreshExamSchedule(force = false)
                        },
                        onRefreshCalendar = {
                            homeVm.refreshCalendar(force = true)
                            homeVm.refreshExamSchedule(force = true)
                        },
                        onEnsureMarks = { homeVm.refreshMarksAndGrades(it, force = false) },
                        onRefreshMarks = { homeVm.refreshMarksAndGrades(it, force = true) },
                        onSignOut = {
                            SessionKeepAliveManager.stop(activity)
                            val currId = authorizedId
                            vault.clear()
                            sessionStore.clear()
                            SessionCache.clear()
                            UserDatabase.purgeDatabase(currId)
                            authorizedId = null
                            loginVm.reset()
                            isUnlocked = true
                            phase = BootPhase.Login
                            vaultBanner = null
                        },
                        currentPalette = currentPalette,
                        onPaletteChange = onPaletteChange,
                        onKeepAliveToggle = { enabled ->
                            SessionKeepAliveManager.setEnabled(activity, enabled, loginVm.currentClient)
                        },
                        onRequestNotificationPermission = {
                            requestNotificationPermission()
                        },
                    )
                    AutoUpdateDialog(updater)
                }
            }
            else -> {
                val state by loginVm.state.collectAsStateWithLifecycle()
                var errorDismissed by remember { mutableStateOf(false) }

                AnimatedVisibility(
                    visible = vaultBanner != null,
                    enter = Motion.BannerEnter,
                    exit = Motion.BannerExit,
                ) {
                    vaultBanner?.let { notice ->
                        Text(
                            notice,
                            modifier = Modifier
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LoginScreen(
                        state = if (errorDismissed) LoginUiState.Idle else state,
                        warm = warm,
                        haveSavedCredentials = vault.hasCredentials,
                        savedUsername = vault.username,
                        onUnlockSaved = {
                            val fa = activity as? FragmentActivity ?: return@LoginScreen
                            if (loginVm.state.value is LoginUiState.Loading) return@LoginScreen
                            scope.launch {
                                val res = fa.promptDeviceAuth(
                                    title = "Unlock VTOP",
                                    subtitle = "Use fingerprint or lockscreen PIN to access",
                                )
                                if (res is DeviceAuthResult.Success || res is DeviceAuthResult.NotAvailable) {
                                    isUnlocked = true
                                    vaultBanner = null
                                    val user = vault.username
                                    val pass = vault.password
                                    if (user != null && pass != null) loginVm.submit(user, pass, false)
                                }
                            }
                        },
                        onForgetSaved = {
                            val currId = authorizedId
                            vault.clear()
                            sessionStore.clear()
                            SessionCache.clear()
                            UserDatabase.purgeDatabase(currId)
                            authorizedId = null
                            vaultBanner = null
                            isUnlocked = true
                            phase = BootPhase.Login
                        },
                        onSubmit = { user, pass, remember ->
                            errorDismissed = false
                            loginVm.submit(user, pass, remember)
                        },
                        onErrorRetry = {
                            errorDismissed = false
                            loginVm.retry()
                        },
                        onErrorEdit = {
                            errorDismissed = true
                        },
                    )
                }
            }
        }
        }
    }
}

/** True when the device can run a strong biometric prompt. */
private fun canUseBiometrics(context: android.content.Context): Boolean {
    val bm = androidx.biometric.BiometricManager.from(context)
    return bm.canAuthenticate(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
        androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS
}

// ---------------------------------------------------------------- device auth (fingerprint / lockscreen PIN)

sealed interface DeviceAuthResult {
    data object Success : DeviceAuthResult
    data object Cancelled : DeviceAuthResult
    data class Failed(val error: String) : DeviceAuthResult
    data object NotAvailable : DeviceAuthResult
}

private suspend fun FragmentActivity.promptDeviceAuth(
    title: String,
    subtitle: String,
): DeviceAuthResult = suspendCancellableCoroutine { cont ->
    val bm = BiometricManager.from(this)
    val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL
    val canAuth = bm.canAuthenticate(authenticators)
    val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    val isSecure = km?.isDeviceSecure == true

    if (canAuth != BiometricManager.BIOMETRIC_SUCCESS && !isSecure) {
        cont.resume(DeviceAuthResult.NotAvailable)
        return@suspendCancellableCoroutine
    }

    val prompt = BiometricPrompt(
        this,
        ContextCompat.getMainExecutor(this),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                if (cont.isActive) cont.resume(DeviceAuthResult.Success)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (cont.isActive) {
                    if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                    ) {
                        cont.resume(DeviceAuthResult.Cancelled)
                    } else {
                        cont.resume(DeviceAuthResult.Failed("Auth error $errorCode: $errString"))
                    }
                }
            }
        },
    )
    cont.invokeOnCancellation { prompt.cancelAuthentication() }

    val info = BiometricPrompt.PromptInfo.Builder().setTitle(title).setSubtitle(subtitle).setAllowedAuthenticators(authenticators).build()

    try {
        prompt.authenticate(info)
    } catch (e: Exception) {
        AppLog.d("biometric prompt failed: ${e.message}")
        if (cont.isActive) cont.resume(DeviceAuthResult.Failed(e.message ?: "Authentication failed"))
    }
}

