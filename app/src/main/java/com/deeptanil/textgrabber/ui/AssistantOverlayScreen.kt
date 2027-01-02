package com.deeptanil.textgrabber.ui

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deeptanil.textgrabber.assistant.DetectedEntity
import com.deeptanil.textgrabber.assistant.DetectedQrCode
import com.deeptanil.textgrabber.assistant.EntityDetector
import com.deeptanil.textgrabber.assistant.ExtractedTextBlock
import com.deeptanil.textgrabber.assistant.OverlayUiState
import com.deeptanil.textgrabber.assistant.ScreenTranslator
import com.deeptanil.textgrabber.assistant.SelectionGranularity
import com.deeptanil.textgrabber.ui.icons.AppIcons
import com.deeptanil.textgrabber.ui.theme.GoogleBrandColors
import com.deeptanil.textgrabber.ui.theme.LocalMonoPalette
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Composable
fun AssistantOverlayScreen(
    state: OverlayUiState,
    onToggleSelectMode: () -> Unit,
    onToggleGranularity: () -> Unit,
    onToggleBlock: (Int) -> Unit,
    onSelectBlocks: (Set<Int>) -> Unit,
    onClearSelection: () -> Unit,
    onSelectQrCode: (DetectedQrCode) -> Unit,
    onCopySelected: () -> Unit,
    onShareSelected: () -> Unit,
    onOpenEntity: (DetectedEntity) -> Unit,
    onQrAction: (DetectedQrCode, Boolean) -> Unit,
    onCopyAll: () -> Unit,
    onSearch: () -> Unit,
    onToggleTranslate: () -> Unit,
    onSelectTranslateSource: (String?) -> Unit,
    onSelectTranslateTarget: (String) -> Unit,
    onAskGemini: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val currentSelectedIds by rememberUpdatedState(state.selectedIds)
    var lastDragHapticMs by remember { mutableLongStateOf(0L) }
    val sheetEntrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        sheetEntrance.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    val isDark = LocalMonoPalette.current.bg.luminance() < 0.5f
    val sheetBg = if (isDark) Color(0xFF1E1F22) else Color(0xFFFFFFFF)
    val sheetFg = if (isDark) Color(0xFFE3E3E3) else Color(0xFF1F1F1F)
    val sheetMuted = if (isDark) Color(0xFFC4C7C5) else Color(0xFF5F6368)
    val pillBg = if (isDark) Color(0xFF28292D) else Color(0xFFF8F9FA)
    val pillBorder = if (isDark) Color(0xFF444746) else Color(0xFFDADCE0)
    val selectedTextPreview = remember(state.blocks, state.selectedIds, state.translateMode, state.translatedTexts) {
        state.blocks
            .filter { it.id in state.selectedIds }
            .joinToString(" ") { block ->
                if (state.translateMode) state.translatedTexts[block.id] ?: block.text else block.text
            }
            .trim()
    }

    val detectedEntity = remember(selectedTextPreview) {
        EntityDetector.detect(selectedTextPreview)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
    ) {
        val viewportWidth = maxWidth
        val viewportHeight = maxHeight

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .width(viewportWidth)
                    .height(viewportHeight)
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
                    qrCodes = state.qrCodes,
                    selectedQrCode = state.selectedQrCode,
                    selectedIds = state.selectedIds,
                    selectTextMode = state.selectTextMode,
                    showTextBoxes = !(state.translateMode && state.translatedTexts.isNotEmpty()),
                    onToggleBlock = { id ->
                        if (state.hapticFeedbackEnabled) {
                            performSelectionHaptic(context)
                        }
                        onToggleBlock(id)
                    },
                    onSelectBlocks = { newIds, newlyAddedCount ->
                        val now = System.currentTimeMillis()
                        if (state.hapticFeedbackEnabled &&
                            newlyAddedCount > 0 &&
                            now - lastDragHapticMs >= 90L
                        ) {
                            lastDragHapticMs = now
                            performSelectionHaptic(context)
                        }
                        onSelectBlocks(newIds)
                    },
                    onSelectQrCode = { qr ->
                        if (state.hapticFeedbackEnabled) {
                            performSelectionHaptic(context)
                        }
                        onSelectQrCode(qr)
                    },
                    onTapEmpty = {
                        if (state.selectedIds.isNotEmpty() || state.selectedQrCode != null) {
                            onClearSelection()
                        }
                    }
                )

                if (state.translateMode && state.translatedTexts.isNotEmpty()) {
                    InPlaceTranslationOverlay(
                        screenshot = state.screenshot,
                        blocks = state.blocks,
                        translatedTexts = state.translatedTexts,
                        selectedIds = state.selectedIds,
                        granularity = state.granularity,
                        sheetBg = sheetBg,
                        sheetFg = sheetFg,
                        onToggleBlock = { id ->
                            if (state.hapticFeedbackEnabled) {
                                performSelectionHaptic(context)
                            }
                            onToggleBlock(id)
                        }
                    )
                }

                if (state.isScanning) {
                    ScreenScanShimmer(modifier = Modifier.fillMaxSize())
                }
            }

            // Extra scroll space so the bottom of the screenshot can scroll above the Assistant sheet
            Spacer(modifier = Modifier.height(240.dp))
        }

        // Top Translate Language Pill (Google Lens / Circle-to-Search style)
        AnimatedVisibility(
            visible = state.translateMode,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
        ) {
            TranslateLanguagePill(
                sourceCode = state.translateSourceCode,
                sourceLabel = state.translateSourceLabel,
                targetCode = state.translateTargetCode,
                isTranslating = state.isTranslating,
                errorText = state.translateError,
                pillBg = sheetBg,
                pillFg = sheetFg,
                pillMuted = sheetMuted,
                pillBorder = pillBorder,
                onSelectSource = onSelectTranslateSource,
                onSelectTarget = onSelectTranslateTarget,
                onClose = onToggleTranslate
            )
        }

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

        // Bottom Dock: Floating QR / Copy Bar + Classic Assistant Bottom Sheet + 4-color Glow Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            AnimatedVisibility(
                visible = state.selectedQrCode != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                state.selectedQrCode?.let { qr ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = sheetBg,
                        tonalElevation = 8.dp,
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.dp, GoogleBrandColors.Green.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = qr.displayValue,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium,
                                color = sheetFg
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            if (qr.isUrl) {
                                OutlinedButton(
                                    onClick = { onQrAction(qr, true) },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, pillBorder),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Link,
                                        contentDescription = null,
                                        tint = GoogleBrandColors.Green,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Open", style = MaterialTheme.typography.labelSmall, color = sheetFg)
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Button(
                                onClick = { onQrAction(qr, false) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoogleBrandColors.Green,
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
                            IconButton(
                                onClick = onClearSelection,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.Close,
                                    contentDescription = "Clear selection",
                                    tint = sheetMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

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

            // Classic Assistant Bottom Sheet (28dp top corners + expressive spring entrance + 4-color glow)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = (1f - sheetEntrance.value) * 160f
                        alpha = sheetEntrance.value.coerceIn(0f, 1f)
                    }
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = sheetBg,
                tonalElevation = 12.dp,
                shadowElevation = 16.dp
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AssistantAmbientGlow(
                        isDark = isDark,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(72.dp)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 16.dp)
                        ) {
                            val statusText = when {
                                state.isSecureScreen && state.blocks.isEmpty() ->
                                    "Protected screen. Screenshot unavailable."
                                state.isScanning && state.blocks.isEmpty() ->
                                    "Scanning screen text..."
                                state.blocks.isEmpty() ->
                                    "No text detected on screen"
                                state.selectTextMode ->
                                    "Tap or drag text to select"
                                else ->
                                    "Screen text ready"
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AssistantDotsIcon(
                                        tint = sheetFg,
                                        isScanning = state.isScanning,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = sheetFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .background(pillBg, RoundedCornerShape(10.dp))
                                            .border(1.dp, pillBorder, RoundedCornerShape(10.dp))
                                            .clickable(onClick = onToggleGranularity)
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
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
                                            color = sheetMuted
                                        )
                                    }

                                    IconButton(
                                        onClick = onDismiss,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.Close,
                                            contentDescription = "Close",
                                            tint = sheetMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val chipShape = RoundedCornerShape(24.dp)

                                FilterChip(
                                    selected = state.selectTextMode,
                                    onClick = onToggleSelectMode,
                                    shape = chipShape,
                                    label = { Text("Select", fontWeight = FontWeight.Medium) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = AppIcons.TextLines,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = state.selectTextMode,
                                        borderColor = pillBorder,
                                        selectedBorderColor = GoogleBrandColors.Blue.copy(alpha = 0.65f)
                                    ),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = pillBg,
                                        labelColor = sheetFg,
                                        iconColor = GoogleBrandColors.Green,
                                        selectedContainerColor = GoogleBrandColors.Blue.copy(
                                            alpha = if (isDark) 0.22f else 0.12f
                                        ),
                                        selectedLabelColor = if (isDark) Color(0xFFA8C7FA) else GoogleBrandColors.Blue,
                                        selectedLeadingIconColor = if (isDark) Color(0xFFA8C7FA) else GoogleBrandColors.Blue
                                    )
                                )

                                AssistChip(
                                    onClick = onCopyAll,
                                    enabled = state.blocks.isNotEmpty(),
                                    shape = chipShape,
                                    label = { Text("Copy all") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = AppIcons.SelectAll,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    border = AssistChipDefaults.assistChipBorder(
                                        enabled = state.blocks.isNotEmpty(),
                                        borderColor = pillBorder
                                    ),
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = pillBg,
                                        labelColor = sheetFg,
                                        leadingIconContentColor = sheetMuted
                                    )
                                )

                                AssistChip(
                                    onClick = onSearch,
                                    enabled = state.blocks.isNotEmpty(),
                                    shape = chipShape,
                                    label = { Text("Search") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = AppIcons.Search,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    border = AssistChipDefaults.assistChipBorder(
                                        enabled = state.blocks.isNotEmpty(),
                                        borderColor = pillBorder
                                    ),
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = pillBg,
                                        labelColor = sheetFg,
                                        leadingIconContentColor = GoogleBrandColors.Green
                                    )
                                )

                                FilterChip(
                                    selected = state.translateMode,
                                    onClick = onToggleTranslate,
                                    enabled = state.blocks.isNotEmpty(),
                                    shape = chipShape,
                                    label = { Text("Translate", fontWeight = FontWeight.Medium) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = AppIcons.Link,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = state.blocks.isNotEmpty(),
                                        selected = state.translateMode,
                                        borderColor = pillBorder,
                                        selectedBorderColor = GoogleBrandColors.Yellow.copy(alpha = 0.7f)
                                    ),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = pillBg,
                                        labelColor = sheetFg,
                                        iconColor = GoogleBrandColors.Yellow,
                                        selectedContainerColor = GoogleBrandColors.Yellow.copy(
                                            alpha = if (isDark) 0.22f else 0.14f
                                        ),
                                        selectedLabelColor = sheetFg,
                                        selectedLeadingIconColor = GoogleBrandColors.Yellow
                                    )
                                )

                                AssistChip(
                                    onClick = onAskGemini,
                                    shape = chipShape,
                                    label = { Text("Ask Gemini") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = AppIcons.Sparkle,
                                            contentDescription = null,
                                            tint = GoogleBrandColors.Blue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    border = AssistChipDefaults.assistChipBorder(
                                        enabled = true,
                                        borderColor = GoogleBrandColors.Blue.copy(alpha = 0.45f)
                                    ),
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = GoogleBrandColors.Blue.copy(
                                            alpha = if (isDark) 0.14f else 0.08f
                                        ),
                                        labelColor = sheetFg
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
}

@Composable
private fun TextSelectionCanvas(
    screenshot: Bitmap?,
    blocks: List<ExtractedTextBlock>,
    qrCodes: List<DetectedQrCode>,
    selectedQrCode: DetectedQrCode?,
    selectedIds: Set<Int>,
    selectTextMode: Boolean,
    showTextBoxes: Boolean,
    onToggleBlock: (Int) -> Unit,
    onSelectBlocks: (Set<Int>, Int) -> Unit,
    onSelectQrCode: (DetectedQrCode) -> Unit,
    onTapEmpty: () -> Unit
) {
    val currentSelectedIds by rememberUpdatedState(selectedIds)
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember { mutableStateOf<Offset?>(null) }
    var preDragSelectedIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var lastDragHits by remember { mutableStateOf<Set<Int>>(emptySet()) }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(blocks, qrCodes, selectTextMode, screenshot) {
                detectTapGestures { tapOffset ->
                    val scaleX = if (screenshot != null && screenshot.width > 0) {
                        size.width.toFloat() / screenshot.width.toFloat()
                    } else 1f
                    val scaleY = if (screenshot != null && screenshot.height > 0) {
                        size.height.toFloat() / screenshot.height.toFloat()
                    } else 1f

                    val hitQr = qrCodes.firstOrNull { qr ->
                        qr.bounds?.toComposeRect(scaleX, scaleY)?.inflate(8f)?.contains(tapOffset) == true
                    }
                    if (hitQr != null) {
                        onSelectQrCode(hitQr)
                        return@detectTapGestures
                    }

                    if (!selectTextMode) {
                        onTapEmpty()
                        return@detectTapGestures
                    }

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
                detectDragGesturesAfterLongPress(
                    onDragStart = { start ->
                        dragStart = start
                        dragCurrent = start
                        preDragSelectedIds = currentSelectedIds
                        lastDragHits = emptySet()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (dragAmount.getDistance() < 1.5f) {
                            return@detectDragGesturesAfterLongPress
                        }
                        dragCurrent = change.position
                        val start = dragStart ?: return@detectDragGesturesAfterLongPress
                        val end = dragCurrent ?: return@detectDragGesturesAfterLongPress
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

                        if (hits != lastDragHits) {
                            val newlySelectedCount = hits.count { it !in lastDragHits && it !in preDragSelectedIds }
                            lastDragHits = hits
                            onSelectBlocks(preDragSelectedIds + hits, newlySelectedCount)
                        }
                    },
                    onDragEnd = {
                        dragStart = null
                        dragCurrent = null
                        preDragSelectedIds = emptySet()
                        lastDragHits = emptySet()
                    },
                    onDragCancel = {
                        dragStart = null
                        dragCurrent = null
                        preDragSelectedIds = emptySet()
                        lastDragHits = emptySet()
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
        for (qr in qrCodes) {
            val qrBounds = qr.bounds ?: continue
            val rect = qrBounds.toComposeRect(scaleX, scaleY)
            val isQrSelected = selectedQrCode?.rawValue == qr.rawValue
            drawRoundRect(
                color = GoogleBrandColors.Green.copy(alpha = if (isQrSelected) 0.34f else 0.16f),
                topLeft = rect.topLeft,
                size = rect.size,
                cornerRadius = corner
            )
            drawRoundRect(
                color = GoogleBrandColors.Green,
                topLeft = rect.topLeft,
                size = rect.size,
                cornerRadius = corner,
                style = Stroke(width = if (isQrSelected) 2.5.dp.toPx() else 1.8.dp.toPx())
            )
        }

        if (showTextBoxes) {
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

private fun performSelectionHaptic(context: Context) {
    runCatching {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
        } else {
            vibrator.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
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
private fun InPlaceTranslationOverlay(
    screenshot: Bitmap?,
    blocks: List<ExtractedTextBlock>,
    translatedTexts: Map<Int, String>,
    selectedIds: Set<Int>,
    granularity: SelectionGranularity,
    sheetBg: Color,
    sheetFg: Color,
    onToggleBlock: (Int) -> Unit
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val padPx = with(density) { 4.dp.toPx() }
        val hPadPx = with(density) { 10.dp.toPx() }.toInt()
        val vPadPx = with(density) { 4.dp.toPx() }.toInt()
        val scaleX = if (screenshot != null && screenshot.width > 0) {
            widthPx / screenshot.width.toFloat()
        } else 1f
        val scaleY = if (screenshot != null && screenshot.height > 0) {
            heightPx / screenshot.height.toFloat()
        } else 1f

        for (block in blocks) {
            val translated = translatedTexts[block.id] ?: continue
            val rect = block.bounds.toComposeRect(scaleX, scaleY)
            val boxW = with(density) { rect.width.toDp() }.coerceAtLeast(28.dp)
            val boxH = with(density) { rect.height.toDp() }.coerceAtLeast(18.dp)
            val isSelected = block.id in selectedIds
            val isHeading = granularity != SelectionGranularity.PARAGRAPH && boxH > 32.dp
            val weight = if (isHeading) FontWeight.SemiBold else FontWeight.Normal

            // Pick a natural starting font size based on paragraph vs line, then shrink until it fits
            val lineCountGuess = if (granularity == SelectionGranularity.PARAGRAPH) {
                max(1, block.text.count { it == '\n' } + 1)
            } else {
                1
            }
            val startSp = if (granularity == SelectionGranularity.PARAGRAPH) {
                (boxH.value / lineCountGuess.toFloat() * 0.62f).coerceIn(10f, 16f)
            } else {
                (boxH.value * 0.62f).coerceIn(10f, 19f)
            }

            // Do not expand horizontally into an adjacent column if another block sits immediately to the right
            val hasRightNeighbor = blocks.any { other ->
                other !== block &&
                    other.bounds.left >= block.bounds.right - 12 &&
                    other.bounds.left <= block.bounds.right + 80 &&
                    min(other.bounds.bottom, block.bounds.bottom) > max(other.bounds.top, block.bounds.top)
            }
            val maxAllowedWidthPx = if (hasRightNeighbor) {
                rect.width.toInt().coerceAtLeast(60)
            } else {
                (widthPx - padPx * 2f).toInt().coerceAtLeast(60)
            }
            val minWidthPx = rect.width.toInt().coerceAtLeast(with(density) { 28.dp.toPx() }.toInt())
            val availableWidthPx = maxAllowedWidthPx.coerceAtLeast(minWidthPx)
            val boxHeightPx = rect.height.toInt().coerceAtLeast(with(density) { 18.dp.toPx() }.toInt())

            var chosenSp = startSp
            var needsWiderBox = false

            // First try fitting inside original box width + height by stepping font size down to 7.sp
            for (candidate in generateSequence(startSp) { it - 0.8f }.takeWhile { it >= 7.0f }) {
                val style = TextStyle(
                    fontSize = candidate.sp,
                    lineHeight = (candidate * 1.08f).sp,
                    fontWeight = weight
                )
                val measured = textMeasurer.measure(
                    text = translated,
                    style = style,
                    constraints = Constraints(maxWidth = (minWidthPx - hPadPx).coerceAtLeast(20))
                )
                if (measured.size.height <= (boxHeightPx - vPadPx).coerceAtLeast(12) && !measured.hasVisualOverflow) {
                    chosenSp = candidate
                    needsWiderBox = false
                    break
                }
                chosenSp = candidate
                needsWiderBox = !hasRightNeighbor
            }

            // If still cramped at minimum font size, compute needed width up to screen width and let height wrap naturally
            val finalWidthDp = if (needsWiderBox) {
                val style = TextStyle(
                    fontSize = chosenSp.sp,
                    lineHeight = (chosenSp * 1.18f).sp,
                    fontWeight = weight
                )
                val singleLineMeasure = textMeasurer.measure(
                    text = translated,
                    style = style,
                    constraints = Constraints(maxWidth = (availableWidthPx - hPadPx).coerceAtLeast(40))
                )
                val desiredPx = (singleLineMeasure.size.width + hPadPx + 4).coerceIn(minWidthPx, availableWidthPx)
                with(density) { desiredPx.toDp() }
            } else {
                boxW
            }

            val finalWidthPx = with(density) { finalWidthDp.toPx() }
            val clampedLeftPx = rect.left.coerceIn(padPx, (widthPx - finalWidthPx - padPx).coerceAtLeast(padPx))
            val clampedTopPx = rect.top.coerceAtLeast(padPx)

            Box(
                modifier = Modifier
                    .offset { IntOffset(clampedLeftPx.toInt(), clampedTopPx.toInt()) }
                    .widthIn(min = finalWidthDp, max = maxWidth - 8.dp)
                    .heightIn(min = boxH)
                    .background(
                        color = if (isSelected) {
                            GoogleBrandColors.Blue.copy(alpha = 0.90f)
                        } else {
                            sheetBg.copy(alpha = 0.96f)
                        },
                        shape = RoundedCornerShape(4.dp)
                    )
                    .border(
                        width = if (isSelected) 1.5.dp else 0.6.dp,
                        color = if (isSelected) GoogleBrandColors.Blue else GoogleBrandColors.Yellow.copy(alpha = 0.50f),
                        shape = RoundedCornerShape(4.dp)
                    )
                    .clickable { onToggleBlock(block.id) }
                    .padding(horizontal = 3.dp, vertical = 1.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = translated,
                    color = if (isSelected) Color.White else sheetFg,
                    fontSize = chosenSp.sp,
                    lineHeight = (chosenSp * 1.08f).sp,
                    fontWeight = weight,
                    softWrap = true
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TranslateLanguagePill(
    sourceCode: String?,
    sourceLabel: String,
    targetCode: String,
    isTranslating: Boolean,
    errorText: String?,
    pillBg: Color,
    pillFg: Color,
    pillMuted: Color,
    pillBorder: Color,
    onSelectSource: (String?) -> Unit,
    onSelectTarget: (String) -> Unit,
    onClose: () -> Unit
) {
    // null = closed, "source" = picking source, "target" = picking target
    var activePicker by remember { mutableStateOf<String?>(null) }
    val targetLabel = ScreenTranslator.labelForCode(targetCode)
    val sourceDisplay = if (sourceCode == null) {
        if (sourceLabel == "Auto") "Auto" else "Auto ($sourceLabel)"
    } else {
        ScreenTranslator.labelForCode(sourceCode)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = pillBg,
            tonalElevation = 10.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, pillBorder)
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isTranslating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = GoogleBrandColors.Blue
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Translating...",
                        style = MaterialTheme.typography.labelLarge,
                        color = pillFg
                    )
                } else {
                    val srcActive = activePicker == "source"
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (srcActive) GoogleBrandColors.Blue.copy(alpha = 0.16f) else Color.Transparent,
                        modifier = Modifier.clickable {
                            activePicker = if (srcActive) null else "source"
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = sourceDisplay,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = if (srcActive) GoogleBrandColors.Blue else pillFg,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = AppIcons.ChevronDown,
                                contentDescription = "Select source language",
                                tint = if (srcActive) GoogleBrandColors.Blue else pillMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = AppIcons.ArrowRight,
                        contentDescription = null,
                        tint = pillMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))

                    val tgtActive = activePicker == "target"
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (tgtActive) GoogleBrandColors.Blue.copy(alpha = 0.16f) else GoogleBrandColors.Blue.copy(alpha = 0.10f),
                        modifier = Modifier.clickable {
                            activePicker = if (tgtActive) null else "target"
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = targetLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = GoogleBrandColors.Blue,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = AppIcons.ChevronDown,
                                contentDescription = "Select target language",
                                tint = GoogleBrandColors.Blue,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = "Close translate",
                        tint = pillMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (errorText != null && activePicker == null) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = pillBg,
                border = BorderStroke(1.dp, GoogleBrandColors.Red.copy(alpha = 0.5f))
            ) {
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.labelSmall,
                    color = GoogleBrandColors.Red,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = activePicker != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            val isSource = activePicker == "source"
            var langQuery by remember(activePicker) { mutableStateOf("") }
            val filteredLangs = remember(langQuery) {
                val q = langQuery.trim().lowercase()
                if (q.isEmpty()) ScreenTranslator.targetLanguages
                else ScreenTranslator.targetLanguages.filter {
                    it.label.lowercase().contains(q) || it.code.lowercase().contains(q)
                }
            }

            Surface(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth(0.92f),
                shape = RoundedCornerShape(22.dp),
                color = pillBg,
                tonalElevation = 12.dp,
                shadowElevation = 12.dp,
                border = BorderStroke(1.dp, pillBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = if (isSource) "Translate from" else "Translate to",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = pillMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = langQuery,
                        onValueChange = { langQuery = it },
                        placeholder = { Text("Search 100+ languages...", color = pillMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoogleBrandColors.Blue,
                            unfocusedBorderColor = pillBorder,
                            focusedTextColor = pillFg,
                            unfocusedTextColor = pillFg
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isSource && langQuery.isBlank()) {
                                val autoSelected = sourceCode == null
                                LanguageOptionChip(
                                    label = "Auto",
                                    selected = autoSelected,
                                    pillFg = pillFg,
                                    pillBorder = pillBorder,
                                    onClick = {
                                        activePicker = null
                                        onSelectSource(null)
                                    }
                                )
                            }
                            filteredLangs.forEach { option ->
                                val selected = if (isSource) sourceCode == option.code else targetCode == option.code
                                LanguageOptionChip(
                                    label = option.label,
                                    selected = selected,
                                    pillFg = pillFg,
                                    pillBorder = pillBorder,
                                    onClick = {
                                        activePicker = null
                                        if (isSource) onSelectSource(option.code) else onSelectTarget(option.code)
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

@Composable
private fun LanguageOptionChip(
    label: String,
    selected: Boolean,
    pillFg: Color,
    pillBorder: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) GoogleBrandColors.Blue else Color.Transparent,
        border = BorderStroke(1.dp, if (selected) GoogleBrandColors.Blue else pillBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) Color.White else pillFg,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun ScreenScanShimmer(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "scan_shimmer")
    val progress by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_progress"
    )

    Canvas(modifier = modifier) {
        val band = size.height * 0.28f
        val yCenter = size.height * progress
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    GoogleBrandColors.Blue.copy(alpha = 0.16f),
                    GoogleBrandColors.Green.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                startY = yCenter - band,
                endY = yCenter + band
            ),
            size = size
        )
    }
}

@Composable
private fun AssistantDotsIcon(
    tint: Color,
    isScanning: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "dots_bounce")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dots_phase"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val amp = if (isScanning) h * 0.10f else 0f
        val dy1 = sin(phase) * amp
        val dy2 = sin(phase + 0.9f) * amp
        val dy3 = sin(phase + 1.8f) * amp
        val dy4 = sin(phase + 2.7f) * amp

        drawCircle(
            color = if (isScanning) GoogleBrandColors.Blue else tint,
            radius = w * 0.23f,
            center = Offset(w * 0.30f, h * 0.38f + dy1)
        )
        drawCircle(
            color = if (isScanning) GoogleBrandColors.Red else tint,
            radius = w * 0.12f,
            center = Offset(w * 0.68f, h * 0.56f + dy2)
        )
        drawCircle(
            color = if (isScanning) GoogleBrandColors.Yellow else tint,
            radius = w * 0.14f,
            center = Offset(w * 0.68f, h * 0.84f + dy3)
        )
        drawCircle(
            color = if (isScanning) GoogleBrandColors.Green else tint,
            radius = w * 0.06f,
            center = Offset(w * 0.86f, h * 0.34f + dy4)
        )
    }
}

@Composable
private fun AssistantAmbientGlow(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ambient_glow")
    val shift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient_shift"
    )

    val maxAlpha = if (isDark) 0.34f else 0.20f
    val colors = listOf(
        GoogleBrandColors.Blue.copy(alpha = maxAlpha),
        GoogleBrandColors.Red.copy(alpha = maxAlpha),
        GoogleBrandColors.Yellow.copy(alpha = maxAlpha),
        GoogleBrandColors.Green.copy(alpha = maxAlpha),
        GoogleBrandColors.Blue.copy(alpha = maxAlpha)
    )

    Canvas(modifier = modifier) {
        val offset = size.width * shift * 0.45f
        drawRect(
            brush = Brush.horizontalGradient(
                colors = colors,
                startX = -offset,
                endX = size.width * 1.45f - offset
            ),
            size = size
        )
        // Vertical fade to transparent at the top of the glow band
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    if (isDark) Color(0xFF1E1F22) else Color(0xFFFFFFFF),
                    Color.Transparent
                ),
                startY = 0f,
                endY = size.height
            ),
            size = size
        )
    }
}

@Composable
private fun GoogleGlowBar() {
    val infiniteTransition = rememberInfiniteTransition(label = "glow")
    val shift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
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
        val offset = size.width * shift * 0.45f
        drawRect(
            brush = Brush.horizontalGradient(
                colors = colors,
                startX = -offset,
                endX = size.width * 1.45f - offset
            ),
            size = Size(size.width, size.height)
        )
    }
}
