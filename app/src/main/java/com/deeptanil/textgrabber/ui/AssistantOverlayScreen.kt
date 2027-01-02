package com.deeptanil.textgrabber.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deeptanil.textgrabber.assistant.DetectedEntity
import com.deeptanil.textgrabber.assistant.DetectedQrCode
import com.deeptanil.textgrabber.assistant.EntityDetector
import com.deeptanil.textgrabber.assistant.ExtractedTextBlock
import com.deeptanil.textgrabber.assistant.OverlayUiState
import com.deeptanil.textgrabber.assistant.SelectionGranularity
import com.deeptanil.textgrabber.ui.icons.AppIcons
import com.deeptanil.textgrabber.ui.theme.GoogleBrandColors
import kotlin.math.max
import kotlin.math.min

@Composable
fun AssistantOverlayScreen(
    state: OverlayUiState,
    onToggleSelectMode: () -> Unit,
    onToggleGranularity: () -> Unit,
    onToggleBlock: (Int) -> Unit,
    onSelectBlocks: (Set<Int>) -> Unit,
    onClearSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onCopySelected: () -> Unit,
    onShareSelected: () -> Unit,
    onOpenEntity: (DetectedEntity) -> Unit,
    onQrAction: (DetectedQrCode) -> Unit,
    onCopyAll: () -> Unit,
    onSearch: () -> Unit,
    onTranslate: () -> Unit,
    onAskGemini: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val selectedTextPreview = remember(state.blocks, state.selectedIds) {
        state.blocks
            .filter { it.id in state.selectedIds }
            .joinToString(" ") { it.text }
            .trim()
    }

    val detectedEntity = remember(selectedTextPreview) {
        EntityDetector.detect(selectedTextPreview)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
    ) {
        state.screenshot?.let { bitmap ->
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Color.Black.copy(alpha = if (state.selectTextMode) 0.16f else 0.28f)
                    )
            )
        }

        TextSelectionCanvas(
            screenshot = state.screenshot,
            blocks = state.blocks,
            selectedIds = state.selectedIds,
            selectTextMode = state.selectTextMode,
            onToggleBlock = { id ->
                if (state.hapticFeedbackEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onToggleBlock(id)
            },
            onSelectBlocks = { ids ->
                if (state.hapticFeedbackEnabled && ids.any { it !in state.selectedIds }) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onSelectBlocks(ids)
            },
            onTapEmpty = {
                if (state.selectedIds.isNotEmpty()) {
                    onClearSelection()
                } else {
                    onDismiss()
                }
            }
        )

        // Copied confirmation pill
        AnimatedVisibility(
            visible = state.copiedBannerVisible,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AppIcons.Check,
                        contentDescription = null,
                        tint = GoogleBrandColors.Green,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Copied to clipboard",
                        color = MaterialTheme.colorScheme.surface,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Bottom Dock: Floating Copy Bar + Classic Assistant Bottom Sheet + 4-color Glow Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            AnimatedVisibility(
                visible = state.selectedIds.isNotEmpty(),
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedTextPreview,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(8.dp))

                        if (detectedEntity != null) {
                            val entityIcon = when (detectedEntity) {
                                is DetectedEntity.Url -> AppIcons.Link
                                is DetectedEntity.Email -> AppIcons.Email
                                is DetectedEntity.Phone -> AppIcons.Phone
                            }
                            OutlinedButton(
                                onClick = { onOpenEntity(detectedEntity) },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(
                                    imageVector = entityIcon,
                                    contentDescription = null,
                                    tint = GoogleBrandColors.Blue,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = detectedEntity.actionLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        Button(
                            onClick = onCopySelected,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoogleBrandColors.Blue,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Copy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy")
                        }

                        if (state.selectedIds.size < state.blocks.size) {
                            IconButton(
                                onClick = onSelectAll,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.SelectAll,
                                    contentDescription = "Select all",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = onShareSelected,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Share,
                                contentDescription = "Share",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = onClearSelection,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Close,
                                contentDescription = "Clear selection",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Classic Assistant Bottom Sheet (28dp top corners)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 12.dp,
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        val statusText = when {
                            state.isSecureScreen && state.blocks.isEmpty() ->
                                "Protected screen. Screenshot unavailable."
                            state.isScanning && state.blocks.isEmpty() ->
                                "Scanning screen text..."
                            state.blocks.isEmpty() ->
                                "No text detected on screen"
                            state.selectTextMode ->
                                "Tap or drag over text to select"
                            else ->
                                "Screen text ready"
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable(onClick = onToggleGranularity)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = when (state.granularity) {
                                            SelectionGranularity.PARAGRAPH -> "PARA"
                                            SelectionGranularity.LINE -> "LINE"
                                            SelectionGranularity.WORD -> "WORD"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            letterSpacing = 0.8.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Close,
                                        contentDescription = "Close",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = state.selectTextMode,
                                onClick = onToggleSelectMode,
                                label = { Text("Select text", fontWeight = FontWeight.Medium) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = AppIcons.TextLines,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoogleBrandColors.Blue.copy(alpha = 0.16f),
                                    selectedLabelColor = GoogleBrandColors.Blue,
                                    selectedLeadingIconColor = GoogleBrandColors.Blue
                                )
                            )

                            AssistChip(
                                onClick = onCopyAll,
                                enabled = state.blocks.isNotEmpty(),
                                label = { Text("Copy all") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = AppIcons.SelectAll,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )

                            AssistChip(
                                onClick = onSearch,
                                enabled = state.blocks.isNotEmpty(),
                                label = { Text("Search") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = AppIcons.Search,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )

                            AssistChip(
                                onClick = onTranslate,
                                enabled = state.blocks.isNotEmpty(),
                                label = { Text("Translate") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = AppIcons.Link,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )

                            state.qrCodes.firstOrNull()?.let { qr ->
                                AssistChip(
                                    onClick = { onQrAction(qr) },
                                    label = {
                                        Text(if (qr.isUrl) "QR: Open" else "QR: Copy")
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (qr.isUrl) AppIcons.Link else AppIcons.Copy,
                                            contentDescription = null,
                                            tint = GoogleBrandColors.Green,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                )
                            }

                            AssistChip(
                                onClick = onAskGemini,
                                label = { Text("Ask Gemini") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = AppIcons.Sparkle,
                                        contentDescription = null,
                                        tint = GoogleBrandColors.Blue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = GoogleBrandColors.Blue.copy(alpha = 0.10f)
                                )
                            )
                        }
                    }

                    GoogleGlowBar()
                }
            }
        }
    }
}

@Composable
private fun TextSelectionCanvas(
    screenshot: Bitmap?,
    blocks: List<ExtractedTextBlock>,
    selectedIds: Set<Int>,
    selectTextMode: Boolean,
    onToggleBlock: (Int) -> Unit,
    onSelectBlocks: (Set<Int>) -> Unit,
    onTapEmpty: () -> Unit
) {
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember { mutableStateOf<Offset?>(null) }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(blocks, selectTextMode, screenshot) {
                detectTapGestures { tapOffset ->
                    if (!selectTextMode) {
                        onTapEmpty()
                        return@detectTapGestures
                    }
                    val scaleX = if (screenshot != null && screenshot.width > 0) {
                        size.width.toFloat() / screenshot.width.toFloat()
                    } else 1f
                    val scaleY = if (screenshot != null && screenshot.height > 0) {
                        size.height.toFloat() / screenshot.height.toFloat()
                    } else 1f

                    val hit = blocks.lastOrNull { block ->
                        val rect = block.bounds.toComposeRect(scaleX, scaleY)
                        rect.inflate(6f).contains(tapOffset)
                    }
                    if (hit != null) {
                        onToggleBlock(hit.id)
                    } else {
                        onTapEmpty()
                    }
                }
            }
            .pointerInput(blocks, selectTextMode, screenshot) {
                if (!selectTextMode) return@pointerInput
                detectDragGestures(
                    onDragStart = { start ->
                        dragStart = start
                        dragCurrent = start
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        dragCurrent = change.position
                        val start = dragStart ?: return@detectDragGestures
                        val end = dragCurrent ?: return@detectDragGestures
                        val dragRect = Rect(
                            left = min(start.x, end.x),
                            top = min(start.y, end.y),
                            right = max(start.x, end.x),
                            bottom = max(start.y, end.y)
                        )
                        val scaleX = if (screenshot != null && screenshot.width > 0) {
                            size.width.toFloat() / screenshot.width.toFloat()
                        } else 1f
                        val scaleY = if (screenshot != null && screenshot.height > 0) {
                            size.height.toFloat() / screenshot.height.toFloat()
                        } else 1f

                        val hits = blocks.filter { block ->
                            block.bounds.toComposeRect(scaleX, scaleY).overlaps(dragRect)
                        }.map { it.id }.toSet()

                        if (hits.isNotEmpty()) {
                            onSelectBlocks(hits)
                        }
                    },
                    onDragEnd = {
                        dragStart = null
                        dragCurrent = null
                    },
                    onDragCancel = {
                        dragStart = null
                        dragCurrent = null
                    }
                )
            }
    ) {
        if (!selectTextMode) return@Canvas

        val scaleX = if (screenshot != null && screenshot.width > 0) {
            size.width / screenshot.width.toFloat()
        } else 1f
        val scaleY = if (screenshot != null && screenshot.height > 0) {
            size.height / screenshot.height.toFloat()
        } else 1f

        val corner = CornerRadius(8.dp.toPx(), 8.dp.toPx())
        for (block in blocks) {
            val rect = block.bounds.toComposeRect(scaleX, scaleY)
            val isSelected = block.id in selectedIds
            drawRoundRect(
                color = if (isSelected) {
                    GoogleBrandColors.Blue.copy(alpha = 0.38f)
                } else {
                    GoogleBrandColors.Blue.copy(alpha = 0.14f)
                },
                topLeft = rect.topLeft,
                size = rect.size,
                cornerRadius = corner
            )
            drawRoundRect(
                color = if (isSelected) {
                    GoogleBrandColors.Blue
                } else {
                    GoogleBrandColors.Blue.copy(alpha = 0.45f)
                },
                topLeft = rect.topLeft,
                size = rect.size,
                cornerRadius = corner,
                style = Stroke(width = if (isSelected) 2.dp.toPx() else 1.dp.toPx())
            )
        }

        val start = dragStart
        val end = dragCurrent
        if (start != null && end != null) {
            val dragRect = Rect(
                left = min(start.x, end.x),
                top = min(start.y, end.y),
                right = max(start.x, end.x),
                bottom = max(start.y, end.y)
            )
            drawRoundRect(
                color = GoogleBrandColors.Blue.copy(alpha = 0.18f),
                topLeft = dragRect.topLeft,
                size = dragRect.size,
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            drawRoundRect(
                color = GoogleBrandColors.Blue.copy(alpha = 0.7f),
                topLeft = dragRect.topLeft,
                size = dragRect.size,
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}

private fun android.graphics.Rect.toComposeRect(scaleX: Float, scaleY: Float): Rect =
    Rect(
        left = left * scaleX,
        top = top * scaleY,
        right = right * scaleX,
        bottom = bottom * scaleY
    )

@Composable
private fun GoogleGlowBar() {
    val infiniteTransition = rememberInfiniteTransition(label = "glow")
    val shift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_shift"
    )

    val colors = listOf(
        GoogleBrandColors.Blue,
        GoogleBrandColors.Red,
        GoogleBrandColors.Yellow,
        GoogleBrandColors.Green,
        GoogleBrandColors.Blue
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(5.dp)
    ) {
        val offset = size.width * shift * 0.5f
        drawRect(
            brush = Brush.horizontalGradient(
                colors = colors,
                startX = -offset,
                endX = size.width * 1.5f - offset
            ),
            size = Size(size.width, size.height)
        )
    }
}
