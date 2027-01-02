package com.deeptanil.textgrabber.capture

import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.deeptanil.textgrabber.assistant.DetectedEntity
import com.deeptanil.textgrabber.assistant.DetectedQrCode
import com.deeptanil.textgrabber.assistant.GeminiShareHelper
import com.deeptanil.textgrabber.assistant.OverlayUiState
import com.deeptanil.textgrabber.assistant.ScreenTranslator
import com.deeptanil.textgrabber.assistant.SelectionGranularity
import com.deeptanil.textgrabber.assistant.TextExtractor
import com.deeptanil.textgrabber.data.AppSettings
import com.deeptanil.textgrabber.data.UserPreferencesRepository
import com.deeptanil.textgrabber.ui.AssistantOverlayScreen
import com.deeptanil.textgrabber.ui.theme.TextGrabberTheme
import com.deeptanil.textgrabber.ui.theme.resolveDarkTheme
import com.deeptanil.textgrabber.updater.UpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TextOverlayActivity : ComponentActivity() {

    private lateinit var prefsRepo: UserPreferencesRepository
    private val uiState = MutableStateFlow(OverlayUiState())
    private var currentSettings = AppSettings()
    private var sourceMediaUri: Uri? = null
    private var extractionJob: Job? = null
    private var autoDismissJob: Job? = null

    private val deleteLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) {
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        prefsRepo = UserPreferencesRepository(applicationContext)
        lifecycleScope.launch {
            currentSettings = prefsRepo.getSettings()
            val (bitmap, mediaUri) = resolveBitmapAndUri(intent)
            if (bitmap == null) {
                finish()
                return@launch
            }
            sourceMediaUri = mediaUri
            uiState.value = OverlayUiState(
                screenshot = bitmap,
                isSecureScreen = false,
                isScanning = true,
                selectTextMode = true,
                granularity = currentSettings.selectionGranularity,
                hapticFeedbackEnabled = currentSettings.hapticFeedbackEnabled,
                translateTargetCode = currentSettings.translateTargetCode
            )
            runOcr(bitmap, currentSettings.selectionGranularity)
        }

        setContent {
            val state by uiState.collectAsState()
            TextGrabberTheme(darkTheme = resolveDarkTheme(currentSettings.themePreference)) {
                AssistantOverlayScreen(
                    state = state,
                    onToggleSelectMode = {
                        uiState.update { it.copy(selectTextMode = !it.selectTextMode) }
                    },
                    onToggleGranularity = { toggleGranularity() },
                    onToggleBlock = { blockId ->
                        uiState.update { current ->
                            val updated = if (blockId in current.selectedIds) {
                                current.selectedIds - blockId
                            } else {
                                current.selectedIds + blockId
                            }
                            current.copy(selectedIds = updated)
                        }
                    },
                    onSelectBlocks = { ids ->
                        if (ids.isNotEmpty()) {
                            uiState.update { current ->
                                current.copy(selectedIds = current.selectedIds + ids)
                            }
                        }
                    },
                    onClearSelection = {
                        uiState.update { it.copy(selectedIds = emptySet(), selectedQrCode = null) }
                    },
                    onSelectQrCode = { qr ->
                        uiState.update { it.copy(selectedQrCode = qr, selectedIds = emptySet()) }
                    },
                    onCopySelected = { copySelectedText() },
                    onShareSelected = { shareSelectedText() },
                    onOpenEntity = { openEntity(it) },
                    onQrAction = { qr, openUrl -> handleQrCode(qr, openUrl) },
                    onCopyAll = { copyAllText() },
                    onSearch = { searchSelectedOrAll() },
                    onToggleTranslate = { toggleTranslateMode() },
                    onSelectTranslateSource = { sourceCode -> setTranslateSource(sourceCode) },
                    onSelectTranslateTarget = { targetCode -> setTranslateTarget(targetCode) },
                    onAskGemini = { askGemini() },
                    onDismiss = { finishAndMaybeDelete() }
                )
            }
        }
    }

    private suspend fun resolveBitmapAndUri(intent: Intent?): Pair<Bitmap?, Uri?> {
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("image/") == true) {
            val sharedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            if (sharedUri != null) {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        contentResolver.openInputStream(sharedUri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }.getOrNull()
                }
                return bmp to sharedUri
            }
        }
        return CaptureHolder.bitmap to CaptureHolder.sourceMediaUri
    }

    private fun toggleGranularity() {
        val next = when (uiState.value.granularity) {
            SelectionGranularity.LINE -> SelectionGranularity.WORD
            SelectionGranularity.WORD -> SelectionGranularity.PARAGRAPH
            SelectionGranularity.PARAGRAPH -> SelectionGranularity.LINE
        }
        uiState.update { it.copy(granularity = next, selectedIds = emptySet(), isScanning = true) }
        lifecycleScope.launch { prefsRepo.setSelectionGranularity(next) }
        val bitmap = uiState.value.screenshot ?: return
        runOcr(bitmap, next)
    }

    private fun runOcr(bitmap: Bitmap, granularity: SelectionGranularity) {
        extractionJob?.cancel()
        extractionJob = lifecycleScope.launch {
            val blocks = runCatching {
                withContext(Dispatchers.Default) {
                    TextExtractor.extractFromBitmap(bitmap, granularity, currentSettings.ocrScript)
                }
            }.getOrDefault(emptyList())
            val qrs = runCatching {
                withContext(Dispatchers.Default) {
                    TextExtractor.extractQrCodes(bitmap)
                }
            }.getOrDefault(emptyList())
            val indexed = blocks.mapIndexed { index, block -> block.copy(id = index) }
            uiState.update { it.copy(blocks = indexed, qrCodes = qrs, isScanning = false) }
        }
    }

    private fun getSelectedText(): String {
        val state = uiState.value
        val sep = if (!currentSettings.preserveLineBreaks) {
            " "
        } else {
            when (state.granularity) {
                SelectionGranularity.WORD -> " "
                SelectionGranularity.LINE -> "\n"
                SelectionGranularity.PARAGRAPH -> "\n\n"
            }
        }
        return state.blocks
            .filter { it.id in state.selectedIds }
            .joinToString(separator = sep) { block ->
                if (state.translateMode) state.translatedTexts[block.id] ?: block.text else block.text
            }
            .trim()
    }

    private fun getAllText(): String {
        val state = uiState.value
        val sep = if (!currentSettings.preserveLineBreaks) {
            " "
        } else {
            when (state.granularity) {
                SelectionGranularity.WORD -> " "
                SelectionGranularity.LINE -> "\n"
                SelectionGranularity.PARAGRAPH -> "\n\n"
            }
        }
        return state.blocks.joinToString(separator = sep) { block ->
            if (state.translateMode) state.translatedTexts[block.id] ?: block.text else block.text
        }.trim()
    }

    private fun copySelectedText() {
        val text = getSelectedText()
        if (text.isNotEmpty()) copyToClipboard(text)
    }

    private fun copyAllText() {
        val text = getAllText()
        if (text.isNotEmpty()) copyToClipboard(text)
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Extracted text", text))
        uiState.update { it.copy(copiedBannerVisible = true) }

        autoDismissJob?.cancel()
        autoDismissJob = lifecycleScope.launch {
            delay(500)
            if (currentSettings.autoDismissAfterCopy) {
                finishAndMaybeDelete()
            } else {
                delay(900)
                uiState.update { it.copy(copiedBannerVisible = false) }
            }
        }
    }

    private fun shareSelectedText() {
        val text = getSelectedText().ifEmpty { getAllText() }
        if (text.isEmpty()) return
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching { startActivity(Intent.createChooser(shareIntent, "Share text")) }
        finish()
    }

    private fun openEntity(entity: DetectedEntity) {
        val intent = when (entity) {
            is DetectedEntity.Url -> Intent(Intent.ACTION_VIEW, Uri.parse(entity.value))
            is DetectedEntity.Email -> Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${entity.value}"))
            is DetectedEntity.Phone -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:${entity.value}"))
        }
        runCatching { startActivity(intent) }
        finish()
    }

    private fun searchSelectedOrAll() {
        val query = getSelectedText().ifEmpty { getAllText() }
        if (query.isEmpty()) return
        val webSearchIntent = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query)
        val launched = runCatching { startActivity(webSearchIntent); true }.getOrDefault(false)
        if (!launched) {
            val browserIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
            )
            runCatching { startActivity(browserIntent) }
        }
        finish()
    }

    private fun toggleTranslateMode() {
        val current = uiState.value
        if (current.translateMode) {
            uiState.update {
                it.copy(
                    translateMode = false,
                    isTranslating = false,
                    translateError = null
                )
            }
            return
        }
        uiState.update { it.copy(translateMode = true, translateError = null) }
        runTranslation(current.translateSourceCode, current.translateTargetCode)
    }

    private fun setTranslateSource(sourceCode: String?) {
        uiState.update { it.copy(translateSourceCode = sourceCode, translateError = null) }
        if (uiState.value.translateMode) {
            runTranslation(sourceCode, uiState.value.translateTargetCode)
        }
    }

    private fun setTranslateTarget(targetCode: String) {
        uiState.update { it.copy(translateTargetCode = targetCode, translateError = null) }
        lifecycleScope.launch { prefsRepo.setTranslateTargetCode(targetCode) }
        if (uiState.value.translateMode) {
            runTranslation(uiState.value.translateSourceCode, targetCode)
        }
    }

    private fun runTranslation(sourceCode: String?, targetCode: String) {
        val blocks = uiState.value.blocks
        if (blocks.isEmpty()) return
        lifecycleScope.launch {
            uiState.update { it.copy(isTranslating = true, translateError = null) }
            val result = withContext(Dispatchers.Default) {
                ScreenTranslator.translateBlocks(blocks, sourceCode = sourceCode, targetCode = targetCode)
            }
            result.onSuccess { res ->
                uiState.update {
                    it.copy(
                        isTranslating = false,
                        translateSourceLabel = res.detectedSourceLabel,
                        translatedTexts = res.translatedByBlockId,
                        translateError = null
                    )
                }
            }.onFailure { err ->
                uiState.update {
                    it.copy(
                        isTranslating = false,
                        translateError = err.message ?: "Translation failed"
                    )
                }
            }
        }
    }

    private fun handleQrCode(qr: DetectedQrCode, openUrl: Boolean) {
        if (openUrl && qr.isUrl) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(qr.rawValue))) }
            finish()
        } else {
            copyToClipboard(qr.rawValue)
        }
    }

    private fun askGemini() {
        val screenshot = uiState.value.screenshot
        val selected = getSelectedText()
        lifecycleScope.launch {
            GeminiShareHelper.askGemini(this@TextOverlayActivity, screenshot, selected)
            finish()
        }
    }

    private fun finishAndMaybeDelete() {
        val uri = sourceMediaUri
        if (uri == null || !currentSettings.deleteScreenshotAfterGrab) {
            finish()
            return
        }
        sourceMediaUri = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val started = runCatching {
                val pi = MediaStore.createDeleteRequest(contentResolver, listOf(uri))
                deleteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                true
            }.getOrDefault(false)
            if (!started) finish()
        } else {
            lifecycleScope.launch(Dispatchers.IO) {
                runCatching { contentResolver.delete(uri, null, null) }
                withContext(Dispatchers.Main) { finish() }
            }
        }
    }

    override fun onDestroy() {
        extractionJob?.cancel()
        autoDismissJob?.cancel()
        CaptureHolder.clear()
        val appCtx = applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            UpdateScheduler.triggerIfDue(appCtx)
        }
        super.onDestroy()
    }
}
