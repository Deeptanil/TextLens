package com.deeptanil.textgrabber.capture

import android.app.Activity
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.deeptanil.textgrabber.data.ThemePreference
import com.deeptanil.textgrabber.data.UserPreferencesRepository
import com.deeptanil.textgrabber.ui.icons.AppIcons
import com.deeptanil.textgrabber.ui.theme.LocalMonoPalette
import com.deeptanil.textgrabber.ui.theme.TextGrabberTheme
import com.deeptanil.textgrabber.ui.theme.resolveDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class LaunchableApp(
    val label: String,
    val packageName: String,
    val lastTimeUsedMs: Long = 0L
)

class ScreenCaptureActivity : ComponentActivity() {

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
            }
            ContextCompat.startForegroundService(this, serviceIntent)
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val captureTarget = intent.getStringExtra(EXTRA_CAPTURE_TARGET) ?: TARGET_FULL_SCREEN
        val instantGranted = hasInstantCapturePermission()

        // Without ADB PROJECT_MEDIA (on any Android version) or from Quick Settings Tile,
        // launch Android's standard MediaProjection capture flow directly.
        if (captureTarget == TARGET_FULL_SCREEN || !instantGranted) {
            launchMediaProjection(captureTarget)
            return
        }

        if (captureTarget == TARGET_LAST_APP && hasUsageStatsPermission()) {
            lifecycleScope.launch {
                val latest = withContext(Dispatchers.IO) {
                    val launcherPkg = resolveDefaultLauncherPackage()
                    queryLaunchableApps(useRecentOrder = true)
                        .firstOrNull { it.lastTimeUsedMs > 0L && it.packageName != launcherPkg }
                }
                if (latest != null) {
                    launchAppAndCapture(latest.packageName)
                    return@launch
                }
            }
        }

        val prefsRepo = UserPreferencesRepository(applicationContext)
        setContent {
            var themePref by remember { mutableStateOf(ThemePreference.SYSTEM) }
            var apps by remember { mutableStateOf<List<LaunchableApp>>(emptyList()) }
            var usageAccessGranted by remember { mutableStateOf(hasUsageStatsPermission()) }
            val scope = rememberCoroutineScope()

            val reloadApps: () -> Unit = {
                usageAccessGranted = hasUsageStatsPermission()
                scope.launch {
                    apps = withContext(Dispatchers.IO) { queryLaunchableApps(usageAccessGranted) }
                }
            }

            LaunchedEffect(Unit) {
                themePref = prefsRepo.getSettings().themePreference
                reloadApps()
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        reloadApps()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            TextGrabberTheme(darkTheme = resolveDarkTheme(themePref)) {
                PickTargetAppSheet(
                    apps = apps,
                    usageAccessGranted = usageAccessGranted,
                    onOpenUsageAccess = {
                        runCatching {
                            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        }
                    },
                    onPickApp = { app -> launchAppAndCapture(app.packageName) },
                    onSwitchManually = { switchManuallyAndCapture() },
                    onDismiss = { finish() }
                )
            }
        }
    }

    private fun launchMediaProjection(captureTarget: String) {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val captureIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val config = if (captureTarget == TARGET_FULL_SCREEN) {
                MediaProjectionConfig.createConfigForDefaultDisplay()
            } else {
                MediaProjectionConfig.createConfigForUserChoice()
            }
            manager.createScreenCaptureIntent(config)
        } else {
            manager.createScreenCaptureIntent()
        }
        projectionLauncher.launch(captureIntent)
    }

    private fun launchAppAndCapture(targetPackage: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(targetPackage)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        if (launchIntent != null) {
            runCatching { startActivity(launchIntent) }
        }
        lifecycleScope.launch {
            delay(1100L)
            launchMediaProjection(TARGET_FULL_SCREEN)
        }
    }

    private fun switchManuallyAndCapture() {
        moveTaskToBack(true)
        lifecycleScope.launch {
            delay(5000L)
            launchMediaProjection(TARGET_FULL_SCREEN)
        }
    }

    private fun hasInstantCapturePermission(): Boolean {
        return checkAppOp("android:project_media")
    }

    private fun hasUsageStatsPermission(): Boolean {
        return checkAppOp(AppOpsManager.OPSTR_GET_USAGE_STATS)
    }

    private fun checkAppOp(op: String): Boolean {
        return runCatching {
            val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val uid = Process.myUid()
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(op, uid, packageName)
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(op, uid, packageName)
            }
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    private fun queryLaunchableApps(useRecentOrder: Boolean): List<LaunchableApp> {
        val lastUsedByPkg = if (useRecentOrder) {
            runCatching {
                val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
                val now = System.currentTimeMillis()
                val stats = usm.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    now - 24L * 60L * 60L * 1000L,
                    now
                )
                stats
                    .groupBy { it.packageName }
                    .mapValues { (_, list) -> list.maxOfOrNull { it.lastTimeUsed } ?: 0L }
            }.getOrDefault(emptyMap())
        } else {
            emptyMap()
        }

        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                mainIntent,
                android.content.pm.PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(mainIntent, 0)
        }
        return resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == packageName) return@mapNotNull null
                val label = info.loadLabel(packageManager)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                    ?: pkg
                LaunchableApp(
                    label = label,
                    packageName = pkg,
                    lastTimeUsedMs = lastUsedByPkg[pkg] ?: 0L
                )
            }
            .distinctBy { it.packageName }
            .sortedWith(
                compareByDescending<LaunchableApp> { it.lastTimeUsedMs }
                    .thenBy { it.label.lowercase() }
            )
    }

    private fun resolveDefaultLauncherPackage(): String? {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(
                homeIntent,
                android.content.pm.PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(homeIntent, 0)
        }
        return info?.activityInfo?.packageName
    }

    companion object {
        const val EXTRA_FORCE_CAPTURE = "extra_force_capture"
        const val EXTRA_CAPTURE_TARGET = "extra_capture_target"
        const val TARGET_FULL_SCREEN = "full_screen"
        const val TARGET_PICK_APP = "pick_app"
        const val TARGET_LAST_APP = "last_app"
    }
}

@Composable
private fun PickTargetAppSheet(
    apps: List<LaunchableApp>,
    usageAccessGranted: Boolean,
    onOpenUsageAccess: () -> Unit,
    onPickApp: (LaunchableApp) -> Unit,
    onSwitchManually: () -> Unit,
    onDismiss: () -> Unit
) {
    val mono = LocalMonoPalette.current
    val sharp = RoundedCornerShape(4.dp)
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 24.dp)
                .clickable(enabled = false) {},
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            color = mono.bg,
            border = BorderStroke(1.dp, mono.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "PICK SCREEN TO CAPTURE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = mono.muted
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (usageAccessGranted) "Recent apps first" else "Choose an app or switch manually",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = mono.fg
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = AppIcons.Close,
                            contentDescription = "Close",
                            tint = mono.muted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onSwitchManually,
                    shape = sharp,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = mono.fg,
                        contentColor = mono.bg
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                ) {
                    Text(
                        text = "CAPTURE IN 5S (SWITCH TO RECENT APP)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }

                if (!usageAccessGranted) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenUsageAccess,
                        shape = sharp,
                        border = BorderStroke(1.dp, mono.border),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                    ) {
                        Text(
                            text = "SORT BY RECENT APPS (USAGE ACCESS)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.7.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = mono.muted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter apps...", color = mono.muted) },
                    singleLine = true,
                    shape = sharp,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = mono.fg,
                        unfocusedBorderColor = mono.border,
                        focusedTextColor = mono.fg,
                        unfocusedTextColor = mono.fg
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 280.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPickApp(app) }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = mono.fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            if (app.lastTimeUsedMs > 0L) {
                                Text(
                                    text = "RECENT",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        letterSpacing = 0.6.sp
                                    ),
                                    color = mono.muted
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Icon(
                                imageVector = AppIcons.ArrowRight,
                                contentDescription = null,
                                tint = mono.muted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        HorizontalDivider(color = mono.border)
                    }
                }
            }
        }
    }
}
