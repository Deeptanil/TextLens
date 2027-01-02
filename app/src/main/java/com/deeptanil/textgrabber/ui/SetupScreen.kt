package com.deeptanil.textgrabber.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deeptanil.textgrabber.ui.icons.AppIcons
import com.deeptanil.textgrabber.ui.theme.LocalMonoPalette

data class SetupStatus(
    val isDefaultAssistant: Boolean,
    val notificationsGranted: Boolean,
    val canInstallPackages: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val instantCaptureGranted: Boolean = false
)

@Composable
fun SetupScreen(
    status: SetupStatus,
    onOpenAssistantSettings: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onCopyAdbCommand: () -> Unit,
    onComplete: () -> Unit
) {
    val mono = LocalMonoPalette.current
    val sharp = RoundedCornerShape(4.dp)

    Scaffold(containerColor = mono.bg) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Text(
                text = "TEXTLENS / SETUP",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = mono.muted
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Configure access",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.8).sp
                ),
                color = mono.fg
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Zero AccessibilityService. Zero Root. Runs only when you trigger the system Assistant gesture.",
                style = MaterialTheme.typography.bodySmall,
                color = mono.muted
            )

            Spacer(modifier = Modifier.height(22.dp))
            HorizontalDivider(color = mono.border)

            SetupStepItem(
                index = "01",
                icon = AppIcons.Assistant,
                title = "Default Digital Assistant",
                badge = if (status.isDefaultAssistant) "READY" else "REQUIRED",
                isDone = status.isDefaultAssistant,
                description = "Allows TextLens to read screen text and screenshots when you hold Power or swipe from a bottom corner.",
                actionLabel = if (status.isDefaultAssistant) "CHANGE" else "SET DEFAULT",
                onAction = onOpenAssistantSettings
            )

            HorizontalDivider(color = mono.border)

            SetupStepItem(
                index = "02",
                icon = AppIcons.Notification,
                title = "Update Notifications",
                badge = if (status.notificationsGranted) "READY" else "OPTIONAL",
                isDone = status.notificationsGranted,
                description = "Notifies you when a new GitHub release is downloading and when the cached APK is ready to install.",
                actionLabel = if (status.notificationsGranted) "GRANTED" else "ALLOW",
                actionEnabled = !status.notificationsGranted,
                onAction = onRequestNotifications
            )

            HorizontalDivider(color = mono.border)

            SetupStepItem(
                index = "03",
                icon = AppIcons.Download,
                title = "Install App Updates",
                badge = if (status.canInstallPackages) "READY" else "OPTIONAL",
                isDone = status.canInstallPackages,
                description = "Permits installing cached signed APK updates directly from TextLens without manual file browsing.",
                actionLabel = if (status.canInstallPackages) "ALLOWED" else "ENABLE",
                actionEnabled = !status.canInstallPackages,
                onAction = onOpenInstallPermission
            )

            HorizontalDivider(color = mono.border)

            SetupStepItem(
                index = "04",
                icon = AppIcons.Battery,
                title = "Unrestricted Battery",
                badge = if (status.ignoringBatteryOptimizations) "READY" else "RECOMMENDED",
                isDone = status.ignoringBatteryOptimizations,
                description = "Prevents Samsung/Xiaomi OEMs from killing the Assistant session service before it opens.",
                actionLabel = if (status.ignoringBatteryOptimizations) "UNRESTRICTED" else "CONFIGURE",
                onAction = onOpenBatterySettings
            )

            HorizontalDivider(color = mono.border)

            SetupStepItem(
                index = "05",
                icon = AppIcons.Shield,
                title = "Instant Capture (ADB)",
                badge = if (status.instantCaptureGranted) "READY" else "OPTIONAL",
                isDone = status.instantCaptureGranted,
                description = "Optional one-time ADB command to skip Android's screen-capture prompt when using the Quick Settings tile while keeping Gemini as your assistant.",
                actionLabel = if (status.instantCaptureGranted) "ACTIVE" else "COPY ADB COMMAND",
                actionEnabled = !status.instantCaptureGranted,
                onAction = onCopyAdbCommand
            )

            HorizontalDivider(color = mono.border)

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onComplete,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = sharp,
                colors = ButtonDefaults.buttonColors(
                    containerColor = mono.fg,
                    contentColor = mono.bg
                )
            ) {
                Text(
                    text = if (status.isDefaultAssistant) "CONTINUE TO DASHBOARD" else "CONTINUE ANYWAY",
                    style = MaterialTheme.typography.labelLarge.copy(
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = AppIcons.ArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (!status.isDefaultAssistant) {
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(
                    onClick = onComplete,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = "Skip for now",
                        style = MaterialTheme.typography.labelMedium,
                        color = mono.muted
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupStepItem(
    index: String,
    icon: ImageVector,
    title: String,
    badge: String,
    isDone: Boolean,
    description: String,
    actionLabel: String,
    actionEnabled: Boolean = true,
    onAction: () -> Unit
) {
    val mono = LocalMonoPalette.current
    val sharp = RoundedCornerShape(4.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = index,
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = mono.muted
                )
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = mono.fg,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = mono.fg
                )
            }

            Surface(
                shape = sharp,
                color = if (isDone) mono.fg else mono.surface,
                border = if (isDone) null else BorderStroke(1.dp, mono.border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isDone) {
                        Icon(
                            imageVector = AppIcons.Check,
                            contentDescription = null,
                            tint = mono.bg,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = if (isDone) mono.bg else mono.muted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = mono.muted
        )

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onAction,
            enabled = actionEnabled,
            shape = sharp,
            border = BorderStroke(1.dp, if (actionEnabled) mono.fg else mono.border),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = Modifier.height(34.dp)
        ) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (actionEnabled) mono.fg else mono.muted
            )
        }
    }
}
