package com.deeptanil.textgrabber.capture

import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.deeptanil.textgrabber.assistant.DetectedEntity
import com.deeptanil.textgrabber.assistant.OverlayUiState
import com.deeptanil.textgrabber.assistant.SelectionGranularity
import com.deeptanil.textgrabber.assistant.TextExtractor
import com.deeptanil.textgrabber.data.AppSettings
import com.deeptanil.textgrabber.data.UserPreferencesRepository
import com.deeptanil.textgrabber.ui.AssistantOverlayScreen
import com.deeptanil.textgrabber.ui.theme.TextGrabberTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TextOverlayActivity : ComponentActivity() {

    private val uiState = MutableStateFlow(OverlayUiState())
    private var currentSettings = AppSettings()
    private var extractionJob: Job? = null
    private var autoDismissJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val bitmap = CaptureHolder.bitmap
        if (bitmap == null) {
            finish()
            return
        }

        val prefsRepo = UserPreferencesRepository(applicationContext)
        lifecycleScope.launch {
            currentSettings = prefsRepo.getSettings()
            uiState.value = OverlayUiState(
                screenshot = bitmap,
                isSecureScreen = false,
                isScanning = true,
                selectTextMode = currentSettings.autoStartSelectText
            )
            runOcr(bitmap, SelectionGranularity.LINE)
        }

        setContent {
            val state by uiState.collectAsState()
            TextGrabberTheme {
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
                        uiState.update { it.copy(selectedIds = emptySet()) }
                    },
                    onCopySelected = { copySelectedText() },
                    onShareSelected = { shareSelectedText() },
                    onOpenEntity = { openEntity(it) },
                    onCopyAll = { copyAllText() },
                    onSearch = { searchSelectedOrAll() },
                    onAskGemini = { askGemini() },
                    onDismiss = { finish() }
                )
            }
        }
    }

    private fun toggleGranularity() {
        val next = if (uiState.value.granularity == SelectionGranularity.LINE) {
            SelectionGranularity.WORD
        } else {
            SelectionGranularity.LINE
        }
        uiState.update { it.copy(granularity = next, selectedIds = emptySet(), isScanning = true) }
        val bitmap = uiState.value.screenshot ?: return
        runOcr(bitmap, next)
    }

    private fun runOcr(bitmap: Bitmap, granularity: SelectionGranularity) {
        extractionJob?.cancel()
        extractionJob = lifecycleScope.launch {
            val blocks = runCatching {
                withContext(Dispatchers.Default) {
                    TextExtractor.extractFromBitmap(bitmap, granularity)
                }
            }.getOrDefault(emptyList())
            val indexed = blocks.mapIndexed { index, block -> block.copy(id = index) }
            uiState.update { it.copy(blocks = indexed, isScanning = false) }
        }
    }

    private fun getSelectedText(): String {
        val state = uiState.value
        val sep = if (state.granularity == SelectionGranularity.WORD) " " else "\n"
        return state.blocks
            .filter { it.id in state.selectedIds }
            .joinToString(separator = sep) { it.text }
            .trim()
    }

    private fun getAllText(): String {
        val state = uiState.value
        val sep = if (state.granularity == SelectionGranularity.WORD) " " else "\n"
        return state.blocks.joinToString(separator = sep) { it.text }.trim()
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

    private fun askGemini() {
        val geminiPackage = "com.google.android.apps.bard"
        val selected = getSelectedText()
        val launched = if (selected.isNotEmpty()) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, selected)
                setPackage(geminiPackage)
            }
            runCatching { startActivity(sendIntent); true }.getOrDefault(false)
        } else {
            false
        }
        if (!launched) {
            val launchIntent = packageManager.getLaunchIntentForPackage(geminiPackage)
            val openedApp = launchIntent?.let { runCatching { startActivity(it); true }.getOrDefault(false) } ?: false
            if (!openedApp) {
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/"))) }
            }
        }
        finish()
    }

    override fun onDestroy() {
        extractionJob?.cancel()
        autoDismissJob?.cancel()
        CaptureHolder.clear()
        super.onDestroy()
    }
}
