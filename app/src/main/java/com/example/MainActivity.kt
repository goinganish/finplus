package com.example

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.FinanceRepository
import com.example.data.SavingsWinsStore
import com.example.data.model.BudgetCategory
import com.example.data.model.ExpenseEntry
import com.example.data.model.IncomeEntry
import com.example.data.model.InvestmentEntryType
import com.example.data.model.SavingsEntryType
import com.example.data.model.UiState
import com.example.domain.FinanceAnalytics
import com.example.notifications.DailyDigestStore
import com.example.notifications.DailyReportScheduler
import com.example.notifications.FinanceNotificationHelper
import com.example.ui.FinanceViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BudgetPlannerScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SavingsAccountScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.sheets.AddEditCategorySheet
import com.example.ui.sheets.AddEditExpenseSheet
import com.example.ui.sheets.AddEditIncomeSheet
import com.example.ui.sheets.AddSmartRuleSheet
import com.example.ui.sheets.DailyDigestReportSheet
import com.example.ui.sheets.OcrScanReviewSheet
import com.example.ui.sheets.PurchaseAdvisorSheet
import com.example.security.PrivacyPreferences
import com.example.ui.theme.FinPulseTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import com.example.update.AppUpdateManager
import com.example.update.GitHubReleaseInfo
import com.example.update.UpdateCheckState
import com.example.update.UpdateInstallState
import com.example.widget.FinPulseWidgetProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import kotlin.math.roundToInt

data class LaunchAction(
    val openQuickAdd: Boolean = false,
    val presetCategoryId: String? = null,
    val openDailyReport: Boolean = false,
    val openBudgetTab: Boolean = false,
    val nonce: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {

    private val _launchAction = MutableStateFlow<LaunchAction?>(null)
    val launchAction = _launchAction.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyScreenPrivacyFlag(PrivacyPreferences.isScreenPrivacyEnabled(this))
        enableEdgeToEdge()
        FinanceNotificationHelper.ensureChannels(this)
        handleIncomingIntent(intent)

        setContent {
            FinPulseTheme {
                val pendingAction by launchAction.collectAsStateWithLifecycle()
                FinPulseRoot(
                    launchAction = pendingAction,
                    onConsumeLaunchAction = { _launchAction.value = null },
                    onScreenPrivacyChanged = { enabled -> applyScreenPrivacyFlag(enabled) }
                )
            }
        }
    }

    private fun applyScreenPrivacyFlag(enabled: Boolean) {
        if (enabled) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val openQuickAdd = intent.getBooleanExtra(EXTRA_OPEN_QUICK_ADD, false)
        val rawPresetCat = intent.getStringExtra(EXTRA_PRESET_CATEGORY_ID)
        val presetCat = rawPresetCat?.takeIf { SAFE_ID_REGEX.matches(it) }
        val openDailyReport = intent.getBooleanExtra(EXTRA_OPEN_DAILY_REPORT, false)
        val openBudget = intent.getBooleanExtra(EXTRA_OPEN_BUDGET_TAB, false)
        if (openQuickAdd || openDailyReport || openBudget) {
            _launchAction.value = LaunchAction(
                openQuickAdd = openQuickAdd,
                presetCategoryId = presetCat,
                openDailyReport = openDailyReport,
                openBudgetTab = openBudget
            )
            intent.removeExtra(EXTRA_OPEN_QUICK_ADD)
            intent.removeExtra(EXTRA_PRESET_CATEGORY_ID)
            intent.removeExtra(EXTRA_OPEN_DAILY_REPORT)
            intent.removeExtra(EXTRA_OPEN_BUDGET_TAB)
        }
    }

    companion object {
        private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
        const val EXTRA_OPEN_QUICK_ADD = "extra_open_quick_add"
        const val EXTRA_PRESET_CATEGORY_ID = "extra_preset_category_id"
        const val EXTRA_OPEN_DAILY_REPORT = "extra_open_daily_report"
        const val EXTRA_OPEN_BUDGET_TAB = "extra_open_budget_tab"
    }
}

private enum class FinPulseTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    OVERVIEW(R.string.nav_overview, Icons.Rounded.Home, Icons.Outlined.Home),
    SAVINGS(R.string.nav_savings, Icons.Rounded.Savings, Icons.Outlined.Savings),
    BUDGET(R.string.nav_budget, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    REPORTS(R.string.nav_reports, Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Tune, Icons.Outlined.Tune)
}

@Composable
private fun FinPulseRoot(
    launchAction: LaunchAction?,
    onConsumeLaunchAction: () -> Unit,
    onScreenPrivacyChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    val keyguardManager = remember(context) {
        context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    }
    val isDeviceSecure = keyguardManager?.isDeviceSecure == true

    var appLockEnabled by remember { mutableStateOf(PrivacyPreferences.isAppLockEnabled(context)) }
    var isAppUnlocked by rememberSaveable { mutableStateOf(!(appLockEnabled && isDeviceSecure)) }

    val unlockLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            isAppUnlocked = true
        }
    }

    @Suppress("DEPRECATION")
    val promptDeviceUnlock: () -> Unit = {
        val intent = keyguardManager?.createConfirmDeviceCredentialIntent(
            "Unlock FinPulse",
            "Verify your screen lock to view your personal financial ledger."
        )
        if (intent != null) {
            unlockLauncher.launch(intent)
        } else {
            isAppUnlocked = true
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, appLockEnabled, isDeviceSecure) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && appLockEnabled && isDeviceSecure) {
                isAppUnlocked = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    when {
        user == null -> {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
        appLockEnabled && isDeviceSecure && !isAppUnlocked -> {
            LaunchedEffect(Unit) {
                promptDeviceUnlock()
            }
            AppLockScreen(onUnlockClick = promptDeviceUnlock)
        }
        else -> {
            key(user.uid) {
                AuthenticatedFinPulseApp(
                    currentUserId = user.uid,
                    userDisplayName = user.displayName,
                    userEmail = user.email,
                    launchAction = launchAction,
                    onConsumeLaunchAction = onConsumeLaunchAction,
                    appLockEnabled = appLockEnabled,
                    isDeviceSecure = isDeviceSecure,
                    onScreenPrivacyChanged = onScreenPrivacyChanged,
                    onAppLockChanged = { enabled ->
                        appLockEnabled = enabled
                        PrivacyPreferences.setAppLockEnabled(context, enabled)
                        if (!enabled) isAppUnlocked = true
                    }
                )
            }
        }
    }
}

@Composable
private fun AppLockScreen(onUnlockClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "FinPulse locked",
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "FinPulse is Locked",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Use your device PIN, pattern, or biometrics to access your private financial ledger.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onUnlockClick,
                    modifier = Modifier.testTag("unlock_app_button")
                ) {
                    Text("Unlock Ledger")
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedFinPulseApp(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?,
    launchAction: LaunchAction?,
    onConsumeLaunchAction: () -> Unit,
    appLockEnabled: Boolean,
    isDeviceSecure: Boolean,
    onScreenPrivacyChanged: (Boolean) -> Unit,
    onAppLockChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FinanceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FinanceViewModel(
                    appContext = app.applicationContext,
                    repository = FinanceRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = userDisplayName
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by rememberSaveable { mutableStateOf(FinPulseTab.OVERVIEW) }
    var savingsVaultSubTab by rememberSaveable { mutableStateOf(0) }
    var showExpenseSheet by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseEntry?>(null) }
    var presetCategoryId by remember { mutableStateOf<String?>(null) }
    var presetExpenseAmountCents by remember { mutableStateOf<Long?>(null) }
    var presetExpenseTitle by remember { mutableStateOf<String?>(null) }

    var showIncomeSheet by remember { mutableStateOf(false) }
    var editingIncome by remember { mutableStateOf<IncomeEntry?>(null) }

    var showCategorySheet by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<BudgetCategory?>(null) }

    var showSmartRuleSheet by remember { mutableStateOf(false) }
    var showDailyReportSheet by remember { mutableStateOf(false) }
    var showPurchaseAdvisorSheet by remember { mutableStateOf(false) }
    var showOcrSheet by remember { mutableStateOf(false) }
    var savingsWins by remember(currentUserId) {
        mutableStateOf(SavingsWinsStore.load(context, currentUserId))
    }

    var screenPrivacyEnabled by remember { mutableStateOf(PrivacyPreferences.isScreenPrivacyEnabled(context)) }
    var autoCheckUpdates by remember { mutableStateOf(AppUpdateManager.isAutoCheckEnabled(context)) }
    var hasGitHubToken by remember { mutableStateOf(AppUpdateManager.getGitHubToken(context).isNotBlank()) }
    var updateCheckState by remember { mutableStateOf<UpdateCheckState>(UpdateCheckState.Idle) }
    var updateInstallState by remember { mutableStateOf<UpdateInstallState>(UpdateInstallState.Idle) }
    var updateDownloadJob by remember { mutableStateOf<Job?>(null) }
    var updatePromptRelease by remember { mutableStateOf<GitHubReleaseInfo?>(null) }

    fun triggerInstallerOrRequestPermission(release: GitHubReleaseInfo, apkPath: String) {
        val apkFile = File(apkPath)
        if (!apkFile.exists()) {
            updateInstallState = UpdateInstallState.Error(
                release = release,
                message = "Downloaded APK was cleared by the system. Tap Retry to download again."
            )
            return
        }
        if (AppUpdateManager.canInstallPackages(context)) {
            updateInstallState = UpdateInstallState.ReadyToInstall(release, apkPath)
            AppUpdateManager.launchApkInstaller(context, apkFile).fold(
                onSuccess = {
                    viewModel.showMessage("Opening Android installer for ${release.releaseTitle}...")
                },
                onFailure = { err ->
                    updateInstallState = UpdateInstallState.Error(
                        release = release,
                        message = err.localizedMessage ?: "Could not launch Android installer."
                    )
                }
            )
        } else {
            updateInstallState = UpdateInstallState.NeedsInstallPermission(release, apkPath)
        }
    }

    val installPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val currentInstall = updateInstallState
        if (currentInstall is UpdateInstallState.NeedsInstallPermission) {
            if (AppUpdateManager.canInstallPackages(context)) {
                triggerInstallerOrRequestPermission(currentInstall.release, currentInstall.apkFilePath)
            } else {
                viewModel.showMessage("Allow 'Install unknown apps' for FinPulse to install updates in-app")
            }
        }
    }

    fun requestInstallPermissionAndContinue(release: GitHubReleaseInfo, apkPath: String) {
        if (AppUpdateManager.canInstallPackages(context)) {
            triggerInstallerOrRequestPermission(release, apkPath)
            return
        }
        val intent = AppUpdateManager.buildInstallPermissionIntent(context)
        if (intent != null) {
            updateInstallState = UpdateInstallState.NeedsInstallPermission(release, apkPath)
            runCatching { installPermissionLauncher.launch(intent) }.onFailure {
                viewModel.showMessage("Open Android Settings -> Apps -> FinPulse -> Install unknown apps")
            }
        } else {
            triggerInstallerOrRequestPermission(release, apkPath)
        }
    }

    fun startInAppUpdateInstall(release: GitHubReleaseInfo) {
        val existingReady = updateInstallState
        if (existingReady is UpdateInstallState.ReadyToInstall &&
            existingReady.release.releaseIdentifier == release.releaseIdentifier &&
            File(existingReady.apkFilePath).exists()
        ) {
            triggerInstallerOrRequestPermission(release, existingReady.apkFilePath)
            return
        }
        updateDownloadJob?.cancel()
        updateInstallState = UpdateInstallState.Downloading(
            release = release,
            downloadedBytes = 0L,
            totalBytes = release.assetSizeBytes
        )
        updateDownloadJob = scope.launch {
            try {
                val result = AppUpdateManager.downloadUpdateApk(
                    context = context,
                    release = release,
                    onProgress = { downloaded, total ->
                        updateInstallState = UpdateInstallState.Downloading(
                            release = release,
                            downloadedBytes = downloaded,
                            totalBytes = total
                        )
                    }
                )
                result.fold(
                    onSuccess = { apkFile ->
                        triggerInstallerOrRequestPermission(release, apkFile.absolutePath)
                    },
                    onFailure = { err ->
                        updateInstallState = UpdateInstallState.Error(
                            release = release,
                            message = err.localizedMessage ?: "Failed to download update."
                        )
                    }
                )
            } catch (_: CancellationException) {
                updateInstallState = UpdateInstallState.Idle
            } finally {
                updateDownloadJob = null
            }
        }
    }

    fun cancelInAppUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        updateInstallState = UpdateInstallState.Idle
        viewModel.showMessage("Update download cancelled")
    }

    DisposableEffect(Unit) {
        onDispose {
            updateDownloadJob?.cancel()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.refreshClock()
                Lifecycle.Event.ON_STOP -> FinPulseWidgetProvider.refreshAllWidgets(context)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Automatic check for new GitHub releases on launch when enabled
    LaunchedEffect(Unit) {
        if (autoCheckUpdates) {
            updateCheckState = UpdateCheckState.Checking
            val result = AppUpdateManager.checkForUpdate(context)
            updateCheckState = result
            if (result is UpdateCheckState.UpdateAvailable &&
                !AppUpdateManager.isReleaseDismissed(context, result.release.releaseIdentifier)
            ) {
                updatePromptRelease = result.release
            }
        }
    }

    var hasNotifPermission by remember {
        mutableStateOf(FinanceNotificationHelper.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            viewModel.showMessage("Budget alerts & 9 PM daily reports enabled")
        }
    }

    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotifPermission = true
        }
    }

    // Return to Overview tab on system Back press from secondary tabs
    BackHandler(enabled = activeTab != FinPulseTab.OVERVIEW) {
        activeTab = FinPulseTab.OVERVIEW
    }

    // Handle snackbars
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    // Dispatch real Android push notifications whenever a budget threshold is crossed
    LaunchedEffect(viewModel) {
        viewModel.budgetAlerts.collect { alert ->
            FinanceNotificationHelper.sendBudgetAlertNotification(
                context = context,
                categoryId = alert.categoryId,
                categoryName = alert.categoryName,
                spentCents = alert.spentCents,
                limitCents = alert.limitCents,
                usagePercent = alert.usagePercent,
                currencySymbol = alert.currencySymbol,
                exceeded = alert.exceeded
            )
        }
    }

    // Present the Nightly Daily Report modal once per evening after the configured time
    val successData = (uiState as? UiState.Success)?.data
    LaunchedEffect(successData != null, successData?.settings?.dailyReportEnabled, successData?.settings?.dailyReportHour, successData?.settings?.dailyReportMinute) {
        if (successData != null &&
            successData.settings.dailyReportEnabled &&
            !DailyDigestStore.hasShownInAppNightlyReportToday(context, currentUserId)
        ) {
            val nowCal = Calendar.getInstance()
            val nowMinutes = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
            val targetMinutes = successData.settings.dailyReportHour.toInt() * 60 +
                successData.settings.dailyReportMinute.toInt()
            if (nowMinutes >= targetMinutes && successData.expenses.isNotEmpty()) {
                DailyDigestStore.markInAppNightlyReportShownToday(context, currentUserId)
                showDailyReportSheet = true
            }
        }
    }

    // Handle deep links from Home Screen Widget or Push Notifications
    LaunchedEffect(launchAction, successData != null) {
        val action = launchAction ?: return@LaunchedEffect
        if (successData == null) return@LaunchedEffect
        when {
            action.openQuickAdd -> {
                editingExpense = null
                presetCategoryId = action.presetCategoryId
                presetExpenseAmountCents = null
                presetExpenseTitle = null
                showExpenseSheet = true
            }
            action.openDailyReport -> {
                showDailyReportSheet = true
            }
            action.openBudgetTab -> {
                activeTab = FinPulseTab.BUDGET
            }
        }
        onConsumeLaunchAction()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        FinPulseTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    floatingActionButton = {
                        if (successData != null && activeTab != FinPulseTab.SETTINGS) {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    editingExpense = null
                                    presetCategoryId = null
                                    presetExpenseAmountCents = null
                                    presetExpenseTitle = null
                                    showExpenseSheet = true
                                },
                                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                text = { Text("Expense") },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("fab_add_expense")
                            )
                        }
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                FinPulseTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { activeTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.titleRes)
                                            )
                                        },
                                        label = { Text(stringResource(tab.titleRes)) },
                                        modifier = Modifier.testTag("nav_bar_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 720.dp)
                        ) {
                            when (val current = uiState) {
                                UiState.Loading -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            CircularProgressIndicator()
                                            Text(
                                                text = "Syncing your ledger...",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                is UiState.Error -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text(
                                                text = "Unable to load ledger",
                                                style = MaterialTheme.typography.headlineSmall
                                            )
                                            Text(
                                                text = current.message,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Button(onClick = {
                                                signOutUser(context, credentialManager, scope)
                                            }) {
                                                Text("Sign Out & Retry")
                                            }
                                        }
                                    }
                                }

                                is UiState.Success -> {
                                    val data = current.data
                                    Crossfade(
                                        targetState = activeTab,
                                        label = "main_tab_crossfade"
                                    ) { tab ->
                                        when (tab) {
                                            FinPulseTab.OVERVIEW -> OverviewScreen(
                                                state = data,
                                                savingsWins = savingsWins,
                                                hasNotificationPermission = hasNotifPermission,
                                                onRequestNotificationPermission = requestNotificationPermission,
                                                onAddExpenseClick = {
                                                    editingExpense = null
                                                    presetCategoryId = null
                                                    presetExpenseAmountCents = null
                                                    presetExpenseTitle = null
                                                    showExpenseSheet = true
                                                },
                                                onAddIncomeClick = {
                                                    editingIncome = null
                                                    showIncomeSheet = true
                                                },
                                                onOpenOcrScanner = { showOcrSheet = true },
                                                onOpenSavingsTab = {
                                                    savingsVaultSubTab = 0
                                                    activeTab = FinPulseTab.SAVINGS
                                                },
                                                onOpenInvestmentsTab = {
                                                    savingsVaultSubTab = 1
                                                    activeTab = FinPulseTab.SAVINGS
                                                },
                                                onOpenPurchaseAdvisor = { showPurchaseAdvisorSheet = true },
                                                onOpenDailyReport = { showDailyReportSheet = true },
                                                onOpenBudgetPlanner = { activeTab = FinPulseTab.BUDGET },
                                                onEditExpense = { exp ->
                                                    editingExpense = exp
                                                    presetCategoryId = null
                                                    presetExpenseAmountCents = null
                                                    presetExpenseTitle = null
                                                    showExpenseSheet = true
                                                }
                                            )

                                            FinPulseTab.SAVINGS -> SavingsAccountScreen(
                                                state = data,
                                                selectedSubTab = savingsVaultSubTab,
                                                onSelectSubTab = { savingsVaultSubTab = it },
                                                onUpdateAutoSaveRule = { enabled, percent ->
                                                    viewModel.updateSettings(
                                                        autoSaveEnabled = enabled,
                                                        autoSavePercent = percent
                                                    )
                                                },
                                                onAddManualEntry = { title, amountCents, entryType ->
                                                    viewModel.saveManualSavingsEntry(
                                                        title = title,
                                                        amountCents = amountCents,
                                                        entryType = entryType
                                                    )
                                                },
                                                onDeleteSavingsEntry = viewModel::deleteSavingsEntry,
                                                onSaveInvestment = viewModel::saveInvestmentEntry,
                                                onDeleteInvestment = viewModel::deleteInvestmentEntry,
                                                onOpenOcrScanner = { showOcrSheet = true }
                                            )

                                            FinPulseTab.BUDGET -> BudgetPlannerScreen(
                                                state = data,
                                                onAddIncome = {
                                                    editingIncome = null
                                                    showIncomeSheet = true
                                                },
                                                onEditIncome = { inc ->
                                                    editingIncome = inc
                                                    showIncomeSheet = true
                                                },
                                                onToggleIncomeActive = viewModel::toggleIncomeActive,
                                                onDeleteIncome = viewModel::deleteIncome,
                                                onAddCategory = {
                                                    editingCategory = null
                                                    showCategorySheet = true
                                                },
                                                onEditCategory = { cat ->
                                                    editingCategory = cat
                                                    showCategorySheet = true
                                                },
                                                onUpdateCategoryAllocation = viewModel::updateCategoryAllocation,
                                                onAutoBalance100 = viewModel::autoBalanceCategoriesTo100,
                                                onAddSmartRule = { showSmartRuleSheet = true },
                                                onToggleSmartRule = viewModel::toggleSmartRule,
                                                onDeleteSmartRule = viewModel::deleteSmartRule
                                            )

                                            FinPulseTab.REPORTS -> ReportsScreen(
                                                state = data,
                                                onSelectMode = viewModel::selectReportMode,
                                                onSelectCustomRange = viewModel::selectCustomDateRange,
                                                onEditExpense = { exp ->
                                                    editingExpense = exp
                                                    presetCategoryId = null
                                                    showExpenseSheet = true
                                                }
                                            )

                                            FinPulseTab.SETTINGS -> SettingsScreen(
                                                state = data,
                                                userEmail = userEmail,
                                                hasNotificationPermission = hasNotifPermission,
                                                screenPrivacyEnabled = screenPrivacyEnabled,
                                                appLockEnabled = appLockEnabled,
                                                isDeviceSecure = isDeviceSecure,
                                                updateCheckState = updateCheckState,
                                                updateInstallState = updateInstallState,
                                                autoCheckUpdates = autoCheckUpdates,
                                                hasGitHubToken = hasGitHubToken,
                                                onToggleScreenPrivacy = { enabled ->
                                                    screenPrivacyEnabled = enabled
                                                    PrivacyPreferences.setScreenPrivacyEnabled(context, enabled)
                                                    onScreenPrivacyChanged(enabled)
                                                    viewModel.showMessage(
                                                        if (enabled) "Screen privacy enabled — balances hidden in Recent Apps"
                                                        else "Screen privacy disabled"
                                                    )
                                                },
                                                onToggleAppLock = { enabled ->
                                                    if (enabled && !isDeviceSecure) {
                                                        viewModel.showMessage("Set a screen lock (PIN/fingerprint) in Android Settings first")
                                                    } else {
                                                        onAppLockChanged(enabled)
                                                        viewModel.showMessage(
                                                            if (enabled) "Device lock required whenever FinPulse opens"
                                                            else "Device lock disabled"
                                                        )
                                                    }
                                                },
                                                onRequestNotificationPermission = requestNotificationPermission,
                                                onUpdateCurrency = { sym ->
                                                    viewModel.updateSettings(currencySymbol = sym)
                                                },
                                                onUpdateAlertThreshold = { pct ->
                                                    viewModel.updateSettings(alertThresholdPercent = pct)
                                                },
                                                onUpdateDailyReport = { enabled, hour, minute ->
                                                    viewModel.updateSettings(
                                                        dailyReportEnabled = enabled,
                                                        dailyReportHour = hour,
                                                        dailyReportMinute = minute
                                                    )
                                                },
                                                onOpenDailyReportPreview = { showDailyReportSheet = true },
                                                onSendTestDailyNotification = {
                                                    FinanceNotificationHelper.sendDailyReportNotification(context)
                                                    viewModel.showMessage("9 PM Daily Report notification sent")
                                                },
                                                onWidgetPinFeedback = viewModel::showMessage,
                                                onSyncWidgetNow = viewModel::forceSyncWidgetNow,
                                                onToggleAutoCheckUpdates = { enabled ->
                                                    autoCheckUpdates = enabled
                                                    AppUpdateManager.setAutoCheckEnabled(context, enabled)
                                                    viewModel.showMessage(
                                                        if (enabled) "Auto-check for GitHub updates enabled"
                                                        else "Auto-check for updates disabled"
                                                    )
                                                },
                                                onManualCheckForUpdate = {
                                                    scope.launch {
                                                        updateCheckState = UpdateCheckState.Checking
                                                        val result = AppUpdateManager.checkForUpdate(context)
                                                        updateCheckState = result
                                                        when (result) {
                                                            is UpdateCheckState.UpdateAvailable -> {
                                                                updatePromptRelease = result.release
                                                            }
                                                            is UpdateCheckState.UpToDate -> {
                                                                viewModel.showMessage("FinPulse is up to date (v${result.currentVersionName})")
                                                            }
                                                            is UpdateCheckState.PrivateRepoRequired -> {
                                                                viewModel.showMessage("Private repo detected — make it public or add a read-only GitHub token")
                                                            }
                                                            is UpdateCheckState.Error -> {
                                                                viewModel.showMessage(result.message)
                                                            }
                                                            else -> Unit
                                                        }
                                                    }
                                                },
                                                onInstallUpdateInApp = { release ->
                                                    startInAppUpdateInstall(release)
                                                },
                                                onCancelUpdateDownload = {
                                                    cancelInAppUpdateDownload()
                                                },
                                                onGrantInstallPermission = { release, apkPath ->
                                                    requestInstallPermissionAndContinue(release, apkPath)
                                                },
                                                onLaunchReadyInstall = { release, apkPath ->
                                                    triggerInstallerOrRequestPermission(release, apkPath)
                                                },
                                                onDownloadUpdateInBrowser = { release ->
                                                    val opened = AppUpdateManager.openDownloadInBrowser(context, release)
                                                    viewModel.showMessage(
                                                        if (opened) "Opening GitHub update download..."
                                                        else "Could not open browser for update link"
                                                    )
                                                },
                                                onOpenReleasesPage = {
                                                    val opened = AppUpdateManager.openReleasesPage(context)
                                                    if (!opened) {
                                                        viewModel.showMessage("Could not open browser for GitHub Releases")
                                                    }
                                                },
                                                onSaveGitHubToken = { newToken ->
                                                    AppUpdateManager.saveGitHubToken(context, newToken)
                                                    hasGitHubToken = newToken.trim().isNotBlank()
                                                    scope.launch {
                                                        if (hasGitHubToken) {
                                                            updateCheckState = UpdateCheckState.Checking
                                                            val result = AppUpdateManager.checkForUpdate(context)
                                                            updateCheckState = result
                                                            if (result is UpdateCheckState.UpdateAvailable) {
                                                                updatePromptRelease = result.release
                                                            } else if (result is UpdateCheckState.UpToDate) {
                                                                viewModel.showMessage("Token saved • FinPulse is up to date")
                                                            } else if (result is UpdateCheckState.Error) {
                                                                viewModel.showMessage(result.message)
                                                            }
                                                        } else {
                                                            updateCheckState = UpdateCheckState.Idle
                                                            viewModel.showMessage("GitHub token cleared")
                                                        }
                                                    }
                                                },
                                                onSignOut = {
                                                    signOutUser(context, credentialManager, scope)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Modal Bottom Sheets ---
    if (showExpenseSheet && successData != null) {
        AddEditExpenseSheet(
            editingExpense = editingExpense,
            presetCategoryId = presetCategoryId,
            initialAmountCents = presetExpenseAmountCents,
            initialTitle = presetExpenseTitle,
            categories = successData.categories,
            categorySummaries = successData.categorySummaries,
            savingsIntelligence = successData.savingsIntelligence,
            monthlyIncomeCents = successData.monthlyPlannedIncomeCents,
            alertThresholdPercent = successData.settings.alertThresholdPercent,
            currencySymbol = successData.currencySymbol,
            autoSaveEnabled = successData.settings.autoSaveEnabled,
            autoSavePercent = successData.settings.autoSavePercent,
            onOpenOcrScan = { showOcrSheet = true },
            suggestCategory = viewModel::suggestCategoryFor,
            onSave = { id, title, cents, category, dateMillis, note, autoCat ->
                viewModel.saveExpense(
                    id = id,
                    title = title,
                    amountCents = cents,
                    category = category,
                    dateEpochMillis = dateMillis,
                    note = note,
                    autoCategorized = autoCat
                )
            },
            onDelete = viewModel::deleteExpense,
            onDismiss = {
                showExpenseSheet = false
                editingExpense = null
                presetCategoryId = null
                presetExpenseAmountCents = null
                presetExpenseTitle = null
            }
        )
    }

    if (showPurchaseAdvisorSheet && successData != null) {
        PurchaseAdvisorSheet(
            categories = successData.categories,
            categorySummaries = successData.categorySummaries,
            savingsIntelligence = successData.savingsIntelligence,
            monthlyIncomeCents = successData.monthlyPlannedIncomeCents,
            alertThresholdPercent = successData.settings.alertThresholdPercent,
            currencySymbol = successData.currencySymbol,
            suggestCategory = viewModel::suggestCategoryFor,
            onSkipAndSave = { amountCents, itemTitle ->
                savingsWins = SavingsWinsStore.recordSkippedPurchase(context, currentUserId, amountCents)
                val savedLabel = FinanceAnalytics.formatCurrency(amountCents, successData.currencySymbol)
                viewModel.showMessage("Smart save! Skipped $itemTitle and kept $savedLabel in savings.")
            },
            onProceedToLogExpense = { amountCents, itemTitle, categoryId ->
                editingExpense = null
                presetExpenseAmountCents = amountCents
                presetExpenseTitle = itemTitle
                presetCategoryId = categoryId
                showExpenseSheet = true
            },
            onDismiss = { showPurchaseAdvisorSheet = false }
        )
    }

    if (showIncomeSheet && successData != null) {
        AddEditIncomeSheet(
            editingIncome = editingIncome,
            currencySymbol = successData.currencySymbol,
            onOpenOcrScan = { showOcrSheet = true },
            onSave = viewModel::saveIncome,
            onDelete = viewModel::deleteIncome,
            onDismiss = {
                showIncomeSheet = false
                editingIncome = null
            }
        )
    }

    if (showOcrSheet && successData != null) {
        OcrScanReviewSheet(
            categories = successData.categories,
            smartRules = successData.smartRules,
            currencySymbol = successData.currencySymbol,
            autoSaveEnabled = successData.settings.autoSaveEnabled,
            autoSavePercent = successData.settings.autoSavePercent,
            onSaveExpense = { title, amountCents, category, dateMillis, note, autoCat ->
                viewModel.saveExpense(
                    id = null,
                    title = title,
                    amountCents = amountCents,
                    category = category,
                    dateEpochMillis = dateMillis,
                    note = note,
                    autoCategorized = autoCat
                )
            },
            onSaveIncome = { title, amountCents, recurring, frequency, dateMillis, note ->
                viewModel.saveIncome(
                    id = null,
                    title = title,
                    amountCents = amountCents,
                    recurring = recurring,
                    frequency = frequency,
                    active = true,
                    dateEpochMillis = dateMillis,
                    note = note
                )
            },
            onSaveSavingsDeposit = { title, amountCents, dateMillis ->
                viewModel.saveManualSavingsEntry(
                    title = title,
                    amountCents = amountCents,
                    entryType = SavingsEntryType.MANUAL_DEPOSIT,
                    dateEpochMillis = dateMillis
                )
            },
            onSaveInvestment = { title, amountCents, assetClass, dateMillis, note, recordAsExpense ->
                viewModel.saveInvestmentEntry(
                    id = null,
                    title = title,
                    assetClass = assetClass,
                    entryType = InvestmentEntryType.ASSET_BUY,
                    amountCents = amountCents,
                    currentValueCents = amountCents,
                    dateEpochMillis = dateMillis,
                    note = note,
                    recordAsExpense = recordAsExpense
                )
            },
            onDismiss = { showOcrSheet = false }
        )
    }

    if (showCategorySheet && successData != null) {
        AddEditCategorySheet(
            editingCategory = editingCategory,
            onSave = viewModel::saveCategory,
            onDelete = viewModel::deleteCategory,
            onDismiss = {
                showCategorySheet = false
                editingCategory = null
            }
        )
    }

    if (showSmartRuleSheet && successData != null) {
        AddSmartRuleSheet(
            categories = successData.categories,
            onSave = { kw, cat -> viewModel.saveSmartRule(null, kw, cat, autoLearned = false, enabled = true) },
            onDismiss = { showSmartRuleSheet = false }
        )
    }

    if (showDailyReportSheet && successData != null) {
        DailyDigestReportSheet(
            digest = successData.dailyDigest,
            currencySymbol = successData.currencySymbol,
            reportTimeLabel = FinanceAnalytics.formatTime12Hour(
                successData.settings.dailyReportHour.toInt(),
                successData.settings.dailyReportMinute.toInt()
            ),
            categories = successData.categories,
            onDismiss = { showDailyReportSheet = false }
        )
    }

    updatePromptRelease?.let { release ->
        val dialogInstallState = updateInstallState
        val isDownloadingThis = dialogInstallState is UpdateInstallState.Downloading &&
            dialogInstallState.release.releaseIdentifier == release.releaseIdentifier
        val needsPermThis = dialogInstallState is UpdateInstallState.NeedsInstallPermission &&
            dialogInstallState.release.releaseIdentifier == release.releaseIdentifier
        val isReadyThis = dialogInstallState is UpdateInstallState.ReadyToInstall &&
            dialogInstallState.release.releaseIdentifier == release.releaseIdentifier
        val errorThis = (dialogInstallState as? UpdateInstallState.Error)
            ?.takeIf { it.release.releaseIdentifier == release.releaseIdentifier }

        AlertDialog(
            onDismissRequest = {
                if (!isDownloadingThis) {
                    updatePromptRelease = null
                }
            },
            title = {
                Text(
                    when {
                        isDownloadingThis -> "Downloading Update"
                        needsPermThis -> "Permission Required"
                        isReadyThis -> "Ready to Install"
                        else -> "Update Available"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${release.releaseTitle} is available on GitHub.",
                        style = MaterialTheme.typography.titleSmall
                    )
                    val metaLine = buildString {
                        append("Published: ${release.publishedAtLabel}")
                        if (release.assetSizeBytes > 0L) {
                            append(" • ${AppUpdateManager.formatBytes(release.assetSizeBytes)}")
                        }
                    }
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    when {
                        isDownloadingThis -> {
                            val st = dialogInstallState as UpdateInstallState.Downloading
                            val progress = st.progress
                            if (progress != null) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dialog_update_progress_bar")
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dialog_update_progress_bar")
                                )
                            }
                            val pctText = progress?.let { "${(it * 100f).roundToInt()}% • " }.orEmpty()
                            val downloadedText = AppUpdateManager.formatBytes(st.downloadedBytes)
                            val totalText = if (st.totalBytes > 0L) " / ${AppUpdateManager.formatBytes(st.totalBytes)}" else ""
                            Text(
                                text = "$pctText$downloadedText$totalText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        needsPermThis -> {
                            Text(
                                text = "The APK is downloaded and verified. Tap Allow & Install, turn on \"Allow from this source\" for FinPulse, and the installer will open automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        isReadyThis -> {
                            Text(
                                text = "The update package has been verified. Tap Install Now to confirm the update in Android's installer.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        errorThis != null -> {
                            Text(
                                text = errorThis.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        else -> {
                            Text(
                                text = "Tap Install Update to download, verify, and install the latest version right inside FinPulse.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                when {
                    isDownloadingThis -> {
                        TextButton(
                            onClick = { cancelInAppUpdateDownload() },
                            modifier = Modifier.testTag("dialog_cancel_download_btn")
                        ) {
                            Text("Cancel")
                        }
                    }
                    needsPermThis -> {
                        val st = dialogInstallState as UpdateInstallState.NeedsInstallPermission
                        Button(
                            onClick = { requestInstallPermissionAndContinue(st.release, st.apkFilePath) },
                            modifier = Modifier.testTag("dialog_grant_install_perm_btn")
                        ) {
                            Text("Allow & Install")
                        }
                    }
                    isReadyThis -> {
                        val st = dialogInstallState as UpdateInstallState.ReadyToInstall
                        Button(
                            onClick = { triggerInstallerOrRequestPermission(st.release, st.apkFilePath) },
                            modifier = Modifier.testTag("dialog_install_ready_btn")
                        ) {
                            Text("Install Now")
                        }
                    }
                    else -> {
                        Button(
                            onClick = { startInAppUpdateInstall(release) },
                            modifier = Modifier.testTag("dialog_download_update_btn")
                        ) {
                            Text(if (errorThis != null) "Retry Install" else "Install Update")
                        }
                    }
                }
            },
            dismissButton = {
                if (!isDownloadingThis) {
                    if (errorThis != null) {
                        TextButton(
                            onClick = {
                                val opened = AppUpdateManager.openDownloadInBrowser(context, release)
                                updatePromptRelease = null
                                viewModel.showMessage(
                                    if (opened) "Opening GitHub update in browser..."
                                    else "Could not open browser for update link"
                                )
                            },
                            modifier = Modifier.testTag("dialog_fallback_browser_btn")
                        ) {
                            Text("Open Browser")
                        }
                    } else {
                        TextButton(
                            onClick = {
                                AppUpdateManager.dismissRelease(context, release.releaseIdentifier)
                                updatePromptRelease = null
                            },
                            modifier = Modifier.testTag("dialog_dismiss_update_btn")
                        ) {
                            Text("Later")
                        }
                    }
                }
            }
        )
    }
}
