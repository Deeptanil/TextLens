package com.deeptanil.textgrabber.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.deeptanil.textgrabber.ui.theme.LocalMonoPalette

data class PermissionDialogRequest(
    val icon: ImageVector,
    val label: String,
    val title: String,
    val description: String,
    val confirmLabel: String,
    val onConfirm: () -> Unit
)

@Composable
fun MonochromePermissionDialog(
    request: PermissionDialogRequest,
    onDismiss: () -> Unit
) {
    val mono = LocalMonoPalette.current
    val sharp = RoundedCornerShape(4.dp)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = sharp,
            color = mono.bg,
            border = BorderStroke(1.dp, mono.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = request.icon,
                        contentDescription = null,
                        tint = mono.fg,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = request.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = mono.muted
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = request.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = mono.fg
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = request.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = mono.muted
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = sharp,
                        border = BorderStroke(1.dp, mono.border),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Text(
                            text = "CANCEL",
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp),
                            color = mono.fg
                        )
                    }

                    Button(
                        onClick = {
                            onDismiss()
                            request.onConfirm()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = sharp,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = mono.fg,
                            contentColor = mono.bg
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Text(
                            text = request.confirmLabel.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }
        }
    }
}
