package com.deeptanil.textgrabber.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deeptanil.textgrabber.ArrowPathText
import com.deeptanil.textgrabber.assistant.TextExtractor
import com.deeptanil.textgrabber.data.OcrScript
import com.deeptanil.textgrabber.ui.icons.AppIcons
import com.deeptanil.textgrabber.ui.theme.LocalMonoPalette

data class SetupStatus(
    val isDefaultAssistant: Boolean,
    val notificationsGranted: Boolean,
    val canInstallPackages: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val instantCaptureGranted: Boolean = false,
    val usageAccessGranted: Boolean = false
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupScreen(
    status: SetupStatus,
    ocrScript: OcrScript,
    onSelectOcrScript: (OcrScript) -> Unit,
    onOpenAssistantSettings: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenAppInfo: () -> Unit,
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

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Quick setup",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.8).sp
                ),
                color = mono.fg
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Zero AccessibilityService. Zero Root. Enable only what you need.",
                style = MaterialTheme.typography.bodySmall,
                color = mono.muted
            )

            Spacer(modifier = Modifier.height(20.dp))
            SetupGroupLabel("RECOMMENDED")
            HorizontalDivider(color = mono.border)

            CompactSetupRow(
                title = "Unrestricted Battery",
                subtitle = "Prevents Samsung/Xiaomi from delaying Quick Tile launches.",
                actionLabel = if (status.ignoringBatteryOptimizations) "READY" else "ALLOW",
                isDone = status.ignoringBatteryOptimizations,
                onAction = onOpenBatterySettings
            )

            HorizontalDivider(color = mono.border)

            CompactSetupRow(
                title = "Instant Capture (ADB)",
                subtitle = "Skips Android's screen capture confirmation dialog.",
                actionLabel = if (status.instantCaptureGranted) "ACTIVE" else "COPY ADB",
                isDone = status.instantCaptureGranted,
                actionEnabled = !status.instantCaptureGranted,
                onAction = onCopyAdbCommand
            )

            HorizontalDivider(color = mono.border)

            // Usage Access with Restricted Settings guidance
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = "Usage Access (Recent Apps)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = mono.fg
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Sorts the app picker by recent apps and powers Grab Last App.",
                            style = MaterialTheme.typography.bodySmall,
                            color = mono.muted
                        )
                    }
                    SetupActionButton(
                        label = if (status.usageAccessGranted) "READY" else "ALLOW",
                        isDone = status.usageAccessGranted,
                        enabled = true,
                        onClick = onOpenUsageAccess
                    )
                }

                if (!status.usageAccessGranted) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ArrowPathText(
                            text = "Blocked by Restricted Settings? Open App Info -> 3-dot menu -> Allow restricted settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = mono.muted,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp)
                        )
                        OutlinedButton(
                            onClick = onOpenAppInfo,
                            shape = sharp,
                            border = BorderStroke(1.dp, mono.border),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text(
                                text = "APP INFO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 0.7.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = mono.fg
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = mono.border)

            Spacer(modifier = Modifier.height(18.dp))
            SetupGroupLabel("OPTIONAL")
            HorizontalDivider(color = mono.border)

            CompactSetupRow(
                title = "Update Notifications",
                subtitle = "Alerts when a new APK finishes downloading in background.",
                actionLabel = if (status.notificationsGranted) "READY" else "ALLOW",
                isDone = status.notificationsGranted,
                actionEnabled = !status.notificationsGranted,
                onAction = onRequestNotifications
            )

            HorizontalDivider(color = mono.border)

            CompactSetupRow(
                title = "Install App Updates",
                subtitle = "Allows installing cached updates directly from TextLens.",
                actionLabel = if (status.canInstallPackages) "READY" else "ALLOW",
                isDone = status.canInstallPackages,
                actionEnabled = !status.canInstallPackages,
                onAction = onOpenInstallPermission
            )

            HorizontalDivider(color = mono.border)

            CompactSetupRow(
                title = "Default Digital Assistant",
                subtitle = "Use 1-gesture capture, or keep Gemini and use Quick Tile / Widget.",
                actionLabel = if (status.isDefaultAssistant) "ACTIVE" else "SET",
                isDone = status.isDefaultAssistant,
                onAction = onOpenAssistantSettings
            )

            HorizontalDivider(color = mono.border)

            // Compact OCR Script Selector
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp)
            ) {
                Text(
                    text = "OCR Language Script",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = mono.fg
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (ocrScript == OcrScript.AUTO) {
                        "Auto-detected: ${TextExtractor.describeAutoDetectedScript()}"
                    } else {
                        ocrScript.description
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = mono.muted
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OcrScript.entries.forEach { script ->
                        val selected = script == ocrScript
                        OutlinedButton(
                            onClick = { onSelectOcrScript(script) },
                            shape = sharp,
                            border = BorderStroke(1.dp, if (selected) mono.fg else mono.border),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) mono.fg else mono.bg,
                                contentColor = if (selected) mono.bg else mono.fg
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text(
                                text = script.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 0.6.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = mono.border)

            Spacer(modifier = Modifier.height(22.dp))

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
                    text = "CONTINUE TO DASHBOARD",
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
        }
    }
}

@Composable
private fun SetupGroupLabel(label: String) {
    val mono = LocalMonoPalette.current
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 1.4.sp,
            fontWeight = FontWeight.SemiBold
        ),
        color = mono.muted,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun CompactSetupRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    isDone: Boolean,
    actionEnabled: Boolean = true,
    onAction: () -> Unit
) {
    val mono = LocalMonoPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = mono.fg
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = mono.muted
            )
        }
        SetupActionButton(
            label = actionLabel,
            isDone = isDone,
            enabled = actionEnabled,
            onClick = onAction
        )
    }
}

@Composable
private fun SetupActionButton(
    label: String,
    isDone: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val mono = LocalMonoPalette.current
    val sharp = RoundedCornerShape(4.dp)

    if (isDone) {
        OutlinedButton(
            enabled = enabled,
            onClick = onClick,
            shape = sharp,
            border = BorderStroke(1.dp, mono.border),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            modifier = Modifier.height(32.dp)
        ) {
            Icon(
                imageVector = AppIcons.Check,
                contentDescription = null,
                tint = mono.fg,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.7.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = mono.fg
            )
        }
    } else {
        Button(
            enabled = enabled,
            onClick = onClick,
            shape = sharp,
            colors = ButtonDefaults.buttonColors(
                containerColor = mono.fg,
                contentColor = mono.bg
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            modifier = Modifier.height(32.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.7.sp,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}
