package com.deeptanil.textgrabber.assistant

import android.app.SearchManager
import android.app.assist.AssistContent
import android.app.assist.AssistStructure
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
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
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class OverlayUiState(
    val screenshot: Bitmap? = null,
    val isSecureScreen: Boolean = false,
    val isScanning: Boolean = true,
    val blocks: List<ExtractedTextBlock> = emptyList(),
    val qrCodes: List<DetectedQrCode> = emptyList(),
    val selectedQrCode: DetectedQrCode? = null,
    val selectTextMode: Boolean = true,
    val granularity: SelectionGranularity = SelectionGranularity.PARAGRAPH,
    val selectedIds: Set<Int> = emptySet(),
    val hapticFeedbackEnabled: Boolean = true,
    val copiedBannerVisible: Boolean = false,
    val translateMode: Boolean = false,
    val isTranslating: Boolean = false,
    val translateSourceCode: String? = null,
    val translateSourceLabel: String = "Auto",
    val translateTargetCode: String = "en",
    val translatedTexts: Map<Int, String> = emptyMap(),
    val translateError: String? = null
)

class AssistantSession(context: Context) :
    VoiceInteractionSession(context),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    private val store = ViewModelStore()
    override val viewModelStore: ViewModelStore get() = store

    private val savedStateController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefsRepo = UserPreferencesRepository(context.applicationContext)

    private val uiState = MutableStateFlow(OverlayUiState())
    private var currentSettings = AppSettings()
    private var assistBlocks: List<ExtractedTextBlock> = emptyList()
    private var ocrBlocks: List<ExtractedTextBlock> = emptyList()
    private var extractionJob: Job? = null
    private var autoDismissJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onCreateContentView(): View {
        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnLifecycleDestroyed(this@AssistantSession))
            attachTreeOwners(this)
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
                        onOpenEntity = { entity -> openEntity(entity) },
                        onQrAction = { qr, openUrl -> handleQrCode(qr, openUrl) },
                        onCopyAll = { copyAllText() },
                        onSearch = { searchSelectedOrAll() },
                        onToggleTranslate = { toggleTranslateMode() },
                        onSelectTranslateSource = { sourceCode -> setTranslateSource(sourceCode) },
                        onSelectTranslateTarget = { targetCode -> setTranslateTarget(targetCode) },
                        onAskGemini = { askGemini() },
                        onDismiss = { finish() }
                    )
                }
            }
        }
        window?.window?.decorView?.let { attachTreeOwners(it) }
        return composeView
    }

    private fun attachTreeOwners(view: View) {
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeViewModelStoreOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        window?.window?.decorView?.let { attachTreeOwners(it) }

        assistBlocks = emptyList()
        ocrBlocks = emptyList()
        extractionJob?.cancel()
        autoDismissJob?.cancel()

        sessionScope.launch {
            currentSettings = prefsRepo.getSettings()
            uiState.value = OverlayUiState(
                selectTextMode = true,
                granularity = currentSettings.selectionGranularity,
                hapticFeedbackEnabled = currentSettings.hapticFeedbackEnabled,
                translateTargetCode = currentSettings.translateTargetCode,
                isScanning = true
            )
        }

        if (lifecycleRegistry.currentState != Lifecycle.State.RESUMED) {
            if (!lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            }
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    override fun onHandleAssist(state: AssistState) {
        processAssistStructure(state.assistStructure)
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onHandleAssist(
        data: Bundle?,
        structure: AssistStructure?,
        content: AssistContent?
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            processAssistStructure(structure)
        }
    }

    private fun processAssistStructure(structure: AssistStructure?) {
        sessionScope.launch {
            val extracted = withContext(Dispatchers.Default) {
                TextExtractor.extractFromAssistStructure(structure)
            }
            assistBlocks = extracted
            recomputeMergedBlocks(stillScanning = uiState.value.isScanning && uiState.value.screenshot == null)
        }
    }

    override fun onHandleScreenshot(screenshot: Bitmap?) {
        if (screenshot == null) {
            uiState.update {
                it.copy(
                    screenshot = null,
                    isSecureScreen = true,
                    isScanning = false
                )
            }
            recomputeMergedBlocks(stillScanning = false)
            return
        }

        uiState.update {
            it.copy(
                screenshot = screenshot,
                isSecureScreen = false,
                isScanning = true
            )
        }

        runOcr(screenshot, uiState.value.granularity)
    }

    private fun toggleGranularity() {
        val next = when (uiState.value.granularity) {
            SelectionGranularity.LINE -> SelectionGranularity.WORD
            SelectionGranularity.WORD -> SelectionGranularity.PARAGRAPH
            SelectionGranularity.PARAGRAPH -> SelectionGranularity.LINE
        }
        uiState.update { it.copy(granularity = next, selectedIds = emptySet(), isScanning = true) }
        sessionScope.launch { prefsRepo.setSelectionGranularity(next) }
        val screenshot = uiState.value.screenshot
        if (screenshot != null) {
            runOcr(screenshot, next)
        } else {
            recomputeMergedBlocks(stillScanning = false)
        }
    }

    private fun runOcr(screenshot: Bitmap, granularity: SelectionGranularity) {
        extractionJob?.cancel()
        extractionJob = sessionScope.launch {
            val extracted = runCatching {
                withContext(Dispatchers.Default) {
                    TextExtractor.extractFromBitmap(screenshot, granularity, currentSettings.ocrScript)
                }
            }.getOrDefault(emptyList())
            val qrs = runCatching {
                withContext(Dispatchers.Default) {
                    TextExtractor.extractQrCodes(screenshot)
                }
            }.getOrDefault(emptyList())
            ocrBlocks = extracted
            uiState.update { it.copy(qrCodes = qrs) }
            recomputeMergedBlocks(stillScanning = false)
        }
    }

    private fun recomputeMergedBlocks(stillScanning: Boolean) {
        val merged = TextExtractor.mergeBlocks(
            ocrBlocks = ocrBlocks,
            assistBlocks = assistBlocks,
            mode = com.deeptanil.textgrabber.data.ExtractionMode.MERGE
        )
        uiState.update {
            it.copy(
                blocks = merged,
                isScanning = stillScanning
            )
        }
    }

    private fun getSelectedText(): String {
        val state = uiState.value
        val separator = if (!currentSettings.preserveLineBreaks) {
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
            .joinToString(separator = separator) { block ->
                if (state.translateMode) state.translatedTexts[block.id] ?: block.text else block.text
            }
            .trim()
    }

    private fun getAllText(): String {
        val state = uiState.value
        val separator = if (!currentSettings.preserveLineBreaks) {
            " "
        } else {
            when (state.granularity) {
                SelectionGranularity.WORD -> " "
                SelectionGranularity.LINE -> "\n"
                SelectionGranularity.PARAGRAPH -> "\n\n"
            }
        }
        return state.blocks
            .joinToString(separator = separator) { block ->
                if (state.translateMode) state.translatedTexts[block.id] ?: block.text else block.text
            }
            .trim()
    }

    private fun copySelectedText() {
        val text = getSelectedText()
        if (text.isNotEmpty()) {
            copyToClipboard(text)
        }
    }

    private fun copyAllText() {
        val text = getAllText()
        if (text.isNotEmpty()) {
            copyToClipboard(text)
        }
    }

    private fun copyToClipboard(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Extracted text", text))
        uiState.update { it.copy(copiedBannerVisible = true) }

        autoDismissJob?.cancel()
        autoDismissJob = sessionScope.launch {
            delay(500)
            if (currentSettings.autoDismissAfterCopy) {
                finish()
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
        val chooser = Intent.createChooser(shareIntent, "Share text").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
        finish()
    }

    private fun openEntity(entity: DetectedEntity) {
        val intent = when (entity) {
            is DetectedEntity.Url -> Intent(Intent.ACTION_VIEW, Uri.parse(entity.value))
            is DetectedEntity.Email -> Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${entity.value}"))
            is DetectedEntity.Phone -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:${entity.value}"))
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
        finish()
    }

    private fun searchSelectedOrAll() {
        val query = getSelectedText().ifEmpty { getAllText() }
        if (query.isEmpty()) return

        val webSearchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra(SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            context.startActivity(webSearchIntent)
            true
        }.getOrDefault(false)

        if (!launched) {
            val browserIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(browserIntent) }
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
        sessionScope.launch { prefsRepo.setTranslateTargetCode(targetCode) }
        if (uiState.value.translateMode) {
            runTranslation(uiState.value.translateSourceCode, targetCode)
        }
    }

    private fun runTranslation(sourceCode: String?, targetCode: String) {
        val blocks = uiState.value.blocks
        if (blocks.isEmpty()) return
        sessionScope.launch {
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
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(qr.rawValue))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            finish()
        } else {
            copyToClipboard(qr.rawValue)
        }
    }

    private fun askGemini() {
        val screenshot = uiState.value.screenshot
        val selected = getSelectedText()
        sessionScope.launch {
            GeminiShareHelper.askGemini(context, screenshot, selected)
            finish()
        }
    }

    override fun onHide() {
        super.onHide()
        extractionJob?.cancel()
        autoDismissJob?.cancel()
        assistBlocks = emptyList()
        ocrBlocks = emptyList()
        uiState.value = OverlayUiState()

        sessionScope.launch {
            UpdateScheduler.triggerIfDue(context.applicationContext)
        }

        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        }
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.CREATED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        sessionScope.cancel()
        store.clear()
    }
}
