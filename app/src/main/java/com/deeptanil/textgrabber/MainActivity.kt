package com.deeptanil.textgrabber

import android.Manifest
import android.app.AppOpsManager
import android.app.StatusBarManager
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.deeptanil.textgrabber.capture.ScreenCaptureActivity
import com.deeptanil.textgrabber.capture.ScreenshotGrabber
import com.deeptanil.textgrabber.capture.TextGrabTileService
import com.deeptanil.textgrabber.capture.TextLensWidgetProvider
import com.deeptanil.textgrabber.data.AppSettings
import com.deeptanil.textgrabber.data.TileCaptureMode
import com.deeptanil.textgrabber.data.UserPreferencesRepository
import com.deeptanil.textgrabber.ui.MonochromePermissionDialog
import com.deeptanil.textgrabber.ui.PermissionDialogRequest
import com.deeptanil.textgrabber.ui.SetupScreen
import com.deeptanil.textgrabber.ui.SetupStatus
import com.deeptanil.textgrabber.ui.icons.AppIcons
import com.deeptanil.textgrabber.ui.theme.LocalMonoPalette
import com.deeptanil.textgrabber.ui.theme.TextGrabberTheme
import com.deeptanil.textgrabber.updater.AppUpdater
import com.deeptanil.textgrabber.updater.DownloadState
import com.deeptanil.textgrabber.updater.SemVer
import com.deeptanil.textgrabber.updater.UpdateCheckOutcome
import com.deeptanil.textgrabber.updater.UpdateNotifier
import com.deeptanil.textgrabber.updater.UpdateResult
import com.deeptanil.textgrabber.updater.UpdateScheduler
import com.deeptanil.textgrabber.util.AppLogger
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var prefsRepo: UserPreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        prefsRepo = UserPreferencesRepository(applicationContext)

        handleInstallIntent(intent)

        setContent {
            TextGrabberTheme {
                TextLensRoot(prefsRepo = prefsRepo)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleInstallIntent(intent)
    }

    private fun handleInstallIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(UpdateNotifier.EXTRA_INSTALL_APK, false) == true) {
            kotlinx.coroutines.MainScope().launch {
                val settings = prefsRepo.getSettings()
                val file = AppUpdater.getCachedApkFile(this@MainActivity, settings.cachedApkFileName)
                if (file != null) {
                    AppUpdater.launchApkInstall(this@MainActivity, file)
                }
            }
        }
    }
}

@Composable
private fun TextLensRoot(prefsRepo: UserPreferencesRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by prefsRepo.settingsFlow.collectAsState(initial = null)
    var showSetupManually by remember { mutableStateOf(false) }
    var permissionDialog by remember { mutableStateOf<PermissionDialogRequest?>(null) }

    var setupStatus by remember { mutableStateOf(readSetupStatus(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                setupStatus = readSetupStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        setupStatus = readSetupStatus(context)
        scope.launch { prefsRepo.setUpdateNotificationsEnabled(granted) }
    }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch { prefsRepo.setTileMode(TileCaptureMode.SCREENSHOT) }
        }
    }

    LaunchedEffect(Unit) {
        UpdateScheduler.triggerIfDue(context.applicationContext)
    }

    val currentSettings = settings ?: return

    val showSetup = !currentSettings.onboardingCompleted || showSetupManually
    if (showSetup) {
        SetupScreen(
            status = setupStatus,
            onOpenAssistantSettings = { openAssistantSettings(context) },
            onRequestNotifications = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    openAppNotificationSettings(context)
                }
            },
            onOpenInstallPermission = { openInstallUnknownAppsSettings(context) },
            onOpenBatterySettings = { openBatteryOptimizationSettings(context) },
            onCopyAdbCommand = { copyAdbInstantCaptureCommand(context) },
            onComplete = {
                showSetupManually = false
                scope.launch { prefsRepo.setOnboardingCompleted(true) }
            }
        )
    } else {
        MainDashboardScreen(
            settings = currentSettings,
            status = setupStatus,
            prefsRepo = prefsRepo,
            onOpenSetup = { showSetupManually = true },
            onRequestPermissionDialog = { permissionDialog = it },
            onRequestNotificationPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onRequestMediaPermission = {
                mediaPermissionLauncher.launch(ScreenshotGrabber.requiredPermission())
            }
        )
    }

    permissionDialog?.let { req ->
        MonochromePermissionDialog(
            request = req,
            onDismiss = { permissionDialog = null }
        )
    }
}

@Composable
private fun MainDashboardScreen(
    settings: AppSettings,
    status: SetupStatus,
    prefsRepo: UserPreferencesRepository,
    onOpenSetup: () -> Unit,
    onRequestPermissionDialog: (PermissionDialogRequest) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestMediaPermission: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mono = LocalMonoPalette.current
    val sharp = RoundedCornerShape(4.dp)

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf<String?>(null) }
    var pendingAutoInstallFile by remember { mutableStateOf<File?>(null) }
    val downloadState by AppUpdater.downloadState.collectAsState()

    val dashboardLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(dashboardLifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val pending = pendingAutoInstallFile
                if (pending != null &&
                    pending.exists() &&
                    (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls())
                ) {
                    pendingAutoInstallFile = null
                    AppUpdater.launchApkInstall(context, pending)
                }
            }
        }
        dashboardLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { dashboardLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun triggerInstall(apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            pendingAutoInstallFile = apkFile
            onRequestPermissionDialog(
                PermissionDialogRequest(
                    icon = AppIcons.Download,
                    label = "Install Permission",
                    title = "Allow App Installs",
                    description = "Grant 'Install unknown apps' to TextLens so it can install the cached signed update APK automatically.",
                    confirmLabel = "Open Settings",
                    onConfirm = { openInstallUnknownAppsSettings(context) }
                )
            )
        } else {
            pendingAutoInstallFile = null
            AppUpdater.launchApkInstall(context, apkFile)
        }
    }

    val cachedApkFile = remember(settings.cachedApkFileName, settings.cachedApkVersion) {
        val cachedVer = settings.cachedApkVersion?.let { SemVer.parseOrNull(it) }
        val currentVer = SemVer.parseOrNull(BuildConfig.VERSION_NAME)
        if (cachedVer != null && currentVer != null && cachedVer > currentVer) {
            AppUpdater.getCachedApkFile(context, settings.cachedApkFileName)
        } else {
            null
        }
    }

    val availableUpdate = remember(settings.availableUpdateVersion, settings.availableUpdateUrl, cachedApkFile) {
        if (cachedApkFile != null) return@remember null
        val availStr = settings.availableUpdateVersion ?: return@remember null
        val availUrl = settings.availableUpdateUrl ?: return@remember null
        val availVer = SemVer.parseOrNull(availStr)
        val currentVer = SemVer.parseOrNull(BuildConfig.VERSION_NAME)
        if (availVer != null && currentVer != null && availVer > currentVer) {
            availStr to availUrl
        } else {
            null
        }
    }

    Scaffold(containerColor = mono.bg) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "TEXTLENS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.6.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = mono.muted
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .border(1.dp, mono.border, sharp)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            color = mono.muted
                        )
                    }
                }

                OutlinedButton(
                    onClick = onOpenSetup,
                    shape = sharp,
                    border = BorderStroke(1.dp, mono.border),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Tune,
                        contentDescription = null,
                        tint = mono.fg,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SETUP",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.9.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = mono.fg
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Editorial status heading
            Text(
                text = if (status.isDefaultAssistant) "Assistant active" else "Ready",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.8).sp
                ),
                color = mono.fg
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (status.isDefaultAssistant) {
                    "Active as Digital Assistant. Hold Power or swipe from a bottom corner to grab text."
                } else {
                    "Use Quick Settings Tile, Widget, or Share to grab text while keeping Gemini or Google Assistant."
                },
                style = MaterialTheme.typography.bodySmall,
                color = mono.muted
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (!status.isDefaultAssistant) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { requestAddQuickSettingsTile(context) },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = sharp,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = mono.fg,
                            contentColor = mono.bg
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Text(
                            text = "ADD QUICK TILE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            onRequestPermissionDialog(
                                PermissionDialogRequest(
                                    icon = AppIcons.Assistant,
                                    label = "System Assistant",
                                    title = "Set as Default Digital Assistant",
                                    description = "Or keep Gemini as your assistant and use the Quick Settings tile instead.",
                                    confirmLabel = "Open Settings",
                                    onConfirm = { openAssistantSettings(context) }
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = sharp,
                        border = BorderStroke(1.dp, mono.border),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Text(
                            text = "SET ASSISTANT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = mono.fg
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { requestPinWidget(context) },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = sharp,
                        border = BorderStroke(1.dp, mono.border)
                    ) {
                        Text(
                            text = "ADD WIDGET",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = mono.fg
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            context.startActivity(
                                Intent(context, ScreenCaptureActivity::class.java).apply {
                                    putExtra(ScreenCaptureActivity.EXTRA_FORCE_CAPTURE, true)
                                    putExtra(
                                        ScreenCaptureActivity.EXTRA_CAPTURE_TARGET,
                                        ScreenCaptureActivity.TARGET_PICK_APP
                                    )
                                }
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = sharp,
                        border = BorderStroke(1.dp, mono.border)
                    ) {
                        Text(
                            text = "CAPTURE NOW",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = mono.fg
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { requestAddQuickSettingsTile(context) },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = sharp,
                        border = BorderStroke(1.dp, mono.border)
                    ) {
                        Text(
                            text = "ADD QUICK TILE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = mono.fg
                        )
                    }
                    OutlinedButton(
                        onClick = { requestPinWidget(context) },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = sharp,
                        border = BorderStroke(1.dp, mono.border)
                    ) {
                        Text(
                            text = "ADD WIDGET",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = mono.fg
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            context.startActivity(
                                Intent(context, ScreenCaptureActivity::class.java).apply {
                                    putExtra(ScreenCaptureActivity.EXTRA_FORCE_CAPTURE, true)
                                    putExtra(
                                        ScreenCaptureActivity.EXTRA_CAPTURE_TARGET,
                                        ScreenCaptureActivity.TARGET_PICK_APP
                                    )
                                }
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = sharp,
                        border = BorderStroke(1.dp, mono.border)
                    ) {
                        Text(
                            text = "CAPTURE NOW",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = mono.fg
                        )
                    }
                }
            }

            HorizontalDivider(color = mono.border)

            // QUICK TILE & BEHAVIOR SECTION
            SectionLabel("QUICK TILE & BEHAVIOR")

            Text(
                text = "QUICK TILE MODE",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = mono.muted
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    TileCaptureMode.CAPTURE to "CAPTURE",
                    TileCaptureMode.SCREENSHOT to "SCREENSHOT"
                ).forEach { (mode, label) ->
                    val selected = settings.tileMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .background(if (selected) mono.fg else mono.bg, sharp)
                            .border(1.dp, if (selected) mono.fg else mono.border, sharp)
                            .clickable {
                                if (mode == TileCaptureMode.SCREENSHOT && !ScreenshotGrabber.hasMediaPermission(context)) {
                                    onRequestPermissionDialog(
                                        PermissionDialogRequest(
                                            icon = AppIcons.SelectAll,
                                            label = "Media Access",
                                            title = "Read Latest Screenshot",
                                            description = "Skips the screen-capture prompt by reading your latest screenshot (or Share -> TextLens directly from any screenshot).",
                                            confirmLabel = "Allow",
                                            onConfirm = onRequestMediaPermission
                                        )
                                    )
                                } else {
                                    scope.launch { prefsRepo.setTileMode(mode) }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.9.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (selected) mono.bg else mono.fg
                        )
                    }
                }
            }

            if (settings.tileMode == TileCaptureMode.CAPTURE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = if (status.instantCaptureGranted) {
                                "Instant capture (ADB): Active"
                            } else {
                                "Instant capture (ADB): Optional"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = mono.fg
                        )
                        Text(
                            text = if (status.instantCaptureGranted) {
                                "Quick Tile skips Android's capture dialog"
                            } else {
                                "Run once via ADB to skip Android's capture dialog"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = mono.muted
                        )
                    }
                    if (!status.instantCaptureGranted) {
                        OutlinedButton(
                            onClick = { copyAdbInstantCaptureCommand(context) },
                            shape = sharp,
                            border = BorderStroke(1.dp, mono.border),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text(
                                text = "COPY ADB",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 0.8.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = mono.fg
                            )
                        }
                    }
                }
            } else if (settings.tileMode == TileCaptureMode.SCREENSHOT) {
                if (!status.instantCaptureGranted) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        shape = sharp,
                        color = mono.surface,
                        border = BorderStroke(1.dp, mono.border)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Screenshot mode only reads screenshots taken in the last 30s. For instant 1-tap screen capture without taking a screenshot first, use Capture mode with the 1-time ADB setup.",
                                style = MaterialTheme.typography.bodySmall,
                                color = mono.muted
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { copyAdbInstantCaptureCommand(context) },
                                shape = sharp,
                                border = BorderStroke(1.dp, mono.border),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text(
                                    text = "COPY ADB COMMAND",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 0.8.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = mono.fg
                                )
                            }
                        }
                    }
                }
                MonoSwitchRow(
                    title = "Delete screenshot after grab",
                    subtitle = "Auto-remove the temporary screenshot when done",
                    checked = settings.deleteScreenshotAfterGrab,
                    onCheckedChange = { scope.launch { prefsRepo.setDeleteScreenshotAfterGrab(it) } }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            MonoSwitchRow(
                title = "Auto-dismiss after copy",
                subtitle = "Close the overlay right after copying",
                checked = settings.autoDismissAfterCopy,
                onCheckedChange = { scope.launch { prefsRepo.setAutoDismissAfterCopy(it) } }
            )

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = mono.border)

            // UPDATES SECTION
            SectionLabel("UPDATES")

            MonoSwitchRow(
                title = "Update notifications",
                subtitle = "Notify when downloading and when APK is ready",
                checked = settings.updateNotificationsEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            onRequestPermissionDialog(
                                PermissionDialogRequest(
                                    icon = AppIcons.Notification,
                                    label = "Permission",
                                    title = "Allow Update Notifications",
                                    description = "TextLens sends a notification when a new release downloads and replaces it when the APK is cached and ready to install.",
                                    confirmLabel = "Allow",
                                    onConfirm = onRequestNotificationPermission
                                )
                            )
                            return@MonoSwitchRow
                        }
                    }
                    scope.launch { prefsRepo.setUpdateNotificationsEnabled(enabled) }
                }
            )

            MonoSwitchRow(
                title = "Include pre-releases (-beta)",
                subtitle = "Test beta builds alongside stable releases",
                checked = settings.includePrereleases,
                onCheckedChange = {
                    updateStatusText = null
                    scope.launch { prefsRepo.setIncludePrereleases(it) }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            when (val dl = downloadState) {
                is DownloadState.Downloading -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val pct = dl.progress?.let { "${(it * 100).toInt()}%" } ?: "..."
                            Text(
                                text = "DOWNLOADING v${dl.version} ($pct)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 0.8.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = mono.fg
                            )
                            OutlinedButton(
                                onClick = {
                                    AppUpdater.cancelDownload()
                                    updateStatusText = "Download cancelled"
                                },
                                shape = sharp,
                                border = BorderStroke(1.dp, mono.border),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text(
                                    text = "CANCEL",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 0.8.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = mono.fg
                                )
                            }
                        }
                        if (dl.progress != null) {
                            LinearProgressIndicator(
                                progress = { dl.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp),
                                color = mono.fg,
                                trackColor = mono.border
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp),
                                color = mono.fg,
                                trackColor = mono.border
                            )
                        }
                    }
                }

                is DownloadState.Idle -> {
                    val runCheck = {
                        isCheckingUpdate = true
                        updateStatusText = "Checking GitHub releases..."
                        scope.launch {
                            when (val outcome = AppUpdater.checkForUpdateOnly(context, prefsRepo)) {
                                is UpdateCheckOutcome.UpToDate -> {
                                    updateStatusText = "Up to date (v${BuildConfig.VERSION_NAME})"
                                    isCheckingUpdate = false
                                }
                                is UpdateCheckOutcome.Available -> {
                                    isCheckingUpdate = false
                                    updateStatusText = "Found v${outcome.version}. Downloading..."
                                    when (val res = AppUpdater.downloadUpdate(context, prefsRepo, outcome.version, outcome.downloadUrl, notify = false)) {
                                        is UpdateResult.ReadyToInstall -> {
                                            updateStatusText = "v${res.version} ready to install"
                                            triggerInstall(res.apkFile)
                                        }
                                        is UpdateResult.Cancelled -> {
                                            updateStatusText = "Download cancelled"
                                        }
                                        is UpdateResult.Error -> {
                                            updateStatusText = "Download failed: ${res.message}"
                                        }
                                        is UpdateResult.UpToDate -> Unit
                                    }
                                }
                                is UpdateCheckOutcome.ReadyToInstall -> {
                                    isCheckingUpdate = false
                                    updateStatusText = "v${outcome.version} ready to install"
                                    triggerInstall(outcome.apkFile)
                                }
                                is UpdateCheckOutcome.Error -> {
                                    isCheckingUpdate = false
                                    updateStatusText = "Check failed: ${outcome.message}"
                                }
                            }
                        }
                        Unit
                    }

                    if (cachedApkFile != null && settings.cachedApkVersion != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { triggerInstall(cachedApkFile) },
                                shape = sharp,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = mono.fg,
                                    contentColor = mono.bg
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "INSTALL v${settings.cachedApkVersion}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 0.8.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                            OutlinedButton(
                                enabled = !isCheckingUpdate,
                                onClick = runCheck,
                                shape = sharp,
                                border = BorderStroke(1.dp, mono.border),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(40.dp)
                            ) {
                                if (isCheckingUpdate) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 1.8.dp,
                                        color = mono.fg
                                    )
                                } else {
                                    Icon(
                                        imageVector = AppIcons.Refresh,
                                        contentDescription = "Re-check updates",
                                        tint = mono.fg,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    } else if (availableUpdate != null) {
                        val (availVer, availUrl) = availableUpdate
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                enabled = !isCheckingUpdate,
                                onClick = {
                                    updateStatusText = null
                                    scope.launch {
                                        when (val res = AppUpdater.downloadUpdate(context, prefsRepo, availVer, availUrl, notify = false)) {
                                            is UpdateResult.ReadyToInstall -> {
                                                updateStatusText = "v${res.version} ready to install"
                                                triggerInstall(res.apkFile)
                                            }
                                            is UpdateResult.Cancelled -> {
                                                updateStatusText = "Download cancelled"
                                            }
                                            is UpdateResult.Error -> {
                                                updateStatusText = "Download failed: ${res.message}"
                                            }
                                            is UpdateResult.UpToDate -> Unit
                                        }
                                    }
                                },
                                shape = sharp,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = mono.fg,
                                    contentColor = mono.bg
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "DOWNLOAD v$availVer",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 0.8.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                            OutlinedButton(
                                enabled = !isCheckingUpdate,
                                onClick = runCheck,
                                shape = sharp,
                                border = BorderStroke(1.dp, mono.border),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(40.dp)
                            ) {
                                if (isCheckingUpdate) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 1.8.dp,
                                        color = mono.fg
                                    )
                                } else {
                                    Icon(
                                        imageVector = AppIcons.Refresh,
                                        contentDescription = "Re-check updates",
                                        tint = mono.fg,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        OutlinedButton(
                            enabled = !isCheckingUpdate,
                            onClick = runCheck,
                            shape = sharp,
                            border = BorderStroke(1.dp, mono.border),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(38.dp)
                        ) {
                            if (isCheckingUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 1.8.dp,
                                    color = mono.fg
                                )
                            } else {
                                Icon(
                                    imageVector = AppIcons.Refresh,
                                    contentDescription = null,
                                    tint = mono.fg,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isCheckingUpdate) "CHECKING..." else "CHECK FOR UPDATES",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 0.8.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = mono.fg
                            )
                        }
                    }
                }
            }

            updateStatusText?.let { text ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = mono.muted
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = mono.border)

            // RELIABILITY & DIAGNOSTICS SECTION
            SectionLabel("RELIABILITY & DIAGNOSTICS")

            InfoRow(
                icon = AppIcons.Battery,
                text = "Samsung (One UI): Apps -> TextLens -> Battery -> Unrestricted."
            )
            Spacer(modifier = Modifier.height(6.dp))
            InfoRow(
                icon = AppIcons.Shield,
                text = "Xiaomi / HyperOS: Enable Autostart + Display pop-up windows in background."
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = { openBatteryOptimizationSettings(context) },
                shape = sharp,
                border = BorderStroke(1.dp, mono.border),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
            ) {
                Text(
                    text = "BATTERY SETTINGS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = mono.fg
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { AppLogger.openGitHubIssue(context) },
                    shape = sharp,
                    border = BorderStroke(1.dp, mono.border),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Text(
                        text = "REPORT ISSUE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = mono.fg
                    )
                }

                OutlinedButton(
                    onClick = { AppLogger.shareLogs(context) },
                    shape = sharp,
                    border = BorderStroke(1.dp, mono.border),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Text(
                        text = "SHARE LOGS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = mono.fg
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val mono = LocalMonoPalette.current
    Text(
        text = text,
        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 1.4.sp,
            fontWeight = FontWeight.Medium
        ),
        color = mono.muted
    )
}

@Composable
private fun MonoSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val mono = LocalMonoPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = mono.fg
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = mono.muted
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = mono.bg,
                checkedTrackColor = mono.fg,
                uncheckedThumbColor = mono.muted,
                uncheckedTrackColor = mono.surface,
                uncheckedBorderColor = mono.border
            )
        )
    }
}

@Composable
private fun InfoRow(icon: ImageVector, text: String) {
    val mono = LocalMonoPalette.current
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = mono.muted,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(14.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = mono.muted
        )
    }
}

private fun readSetupStatus(context: Context): SetupStatus {
    val roleHeld = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching {
            val rm = context.getSystemService(RoleManager::class.java)
            rm != null && rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT) && rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)
        }.getOrDefault(false)
    } else {
        false
    }
    val assistant = runCatching {
        Settings.Secure.getString(context.contentResolver, "assistant")
    }.getOrNull() ?: ""
    val voiceInteraction = runCatching {
        Settings.Secure.getString(context.contentResolver, "voice_interaction_service")
    }.getOrNull() ?: ""
    val isDefaultAssistant = roleHeld ||
        assistant.contains(context.packageName) ||
        voiceInteraction.contains(context.packageName)

    val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    val canInstallPackages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.packageManager.canRequestPackageInstalls()
    } else {
        true
    }

    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val ignoringBattery = pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
    val instantCapture = hasInstantCapturePermission(context)

    return SetupStatus(
        isDefaultAssistant = isDefaultAssistant,
        notificationsGranted = notificationsGranted,
        canInstallPackages = canInstallPackages,
        ignoringBatteryOptimizations = ignoringBattery,
        instantCaptureGranted = instantCapture
    )
}

private fun hasInstantCapturePermission(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
    val mode = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                "android:project_media",
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                "android:project_media",
                Process.myUid(),
                context.packageName
            )
        }
    }.getOrDefault(AppOpsManager.MODE_ERRORED)
    return mode == AppOpsManager.MODE_ALLOWED
}

private fun copyAdbInstantCaptureCommand(context: Context) {
    val cmd = "adb shell appops set ${context.packageName} PROJECT_MEDIA allow"
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("TextLens ADB command", cmd))
    Toast.makeText(context, "Copied ADB command to clipboard", Toast.LENGTH_SHORT).show()
}

private fun openAssistantSettings(context: Context) {
    runCatching {
        context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
    }
}

private fun openInstallUnknownAppsSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                )
            )
        }
    }
}

private fun openBatteryOptimizationSettings(context: Context) {
    runCatching {
        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }
}

private fun openAppNotificationSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(
                Settings.EXTRA_APP_PACKAGE,
                context.packageName
            )
        )
    }
}

private fun requestAddQuickSettingsTile(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val sbm = context.getSystemService(StatusBarManager::class.java)
        sbm?.requestAddTileService(
            ComponentName(context, TextGrabTileService::class.java),
            "TextLens",
            Icon.createWithResource(context, R.drawable.ic_qs_textlens),
            context.mainExecutor
        ) { resultCode ->
            val msg = when (resultCode) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "Quick Settings tile added"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "Quick Settings tile is already added"
                else -> "Open Quick Settings edit mode to add TextLens"
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    } else {
        Toast.makeText(
            context,
            "Swipe down Quick Settings -> Edit -> drag TextLens tile",
            Toast.LENGTH_LONG
        ).show()
    }
}

private fun requestPinWidget(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val awm = context.getSystemService(AppWidgetManager::class.java)
        val provider = ComponentName(context, TextLensWidgetProvider::class.java)
        if (awm != null && awm.isRequestPinAppWidgetSupported) {
            awm.requestPinAppWidget(provider, null, null)
            return
        }
    }
    Toast.makeText(
        context,
        "Long-press Home Screen -> Widgets -> drag TextLens",
        Toast.LENGTH_LONG
    ).show()
}
