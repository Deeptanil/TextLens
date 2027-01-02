package com.deeptanil.textgrabber.assistant

import android.app.assist.AssistStructure
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.os.LocaleList
import android.view.View
import com.deeptanil.textgrabber.data.ExtractionMode
import com.deeptanil.textgrabber.data.OcrScript
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class SelectionGranularity {
    PARAGRAPH,
    LINE,
    WORD
}

data class DetectedQrCode(
    val rawValue: String,
    val displayValue: String,
    val isUrl: Boolean,
    val bounds: Rect?
)

data class ExtractedTextBlock(
    val id: Int,
    val text: String,
    val bounds: Rect,
    val source: Source
) {
    enum class Source {
        ASSIST_STRUCTURE,
        MLKIT_OCR
    }
}

object TextExtractor {

    private const val MAX_OCR_DIMENSION = 2160

    private val latinRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    private val devanagariRecognizer by lazy {
        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }
    private val chineseRecognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }
    private val japaneseRecognizer by lazy {
        TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
    }
    private val koreanRecognizer by lazy {
        TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
    }
    private val barcodeScanner by lazy {
        BarcodeScanning.getClient()
    }

    fun resolveAutoScript(): OcrScript {
        val locales = LocaleList.getDefault()
        for (i in 0 until locales.size()) {
            val script = mapLocaleToScript(locales[i])
            if (script != OcrScript.LATIN) return script
        }
        return mapLocaleToScript(Locale.getDefault())
    }

    fun describeAutoDetectedScript(): String {
        val detected = resolveAutoScript()
        val langName = Locale.getDefault().displayLanguage.ifBlank { "English" }
        return "$langName (${detected.label})"
    }

    private fun mapLocaleToScript(locale: Locale?): OcrScript {
        if (locale == null) return OcrScript.LATIN
        val lang = locale.language.lowercase(Locale.ROOT)
        val script = locale.script.lowercase(Locale.ROOT)
        return when {
            lang in setOf("hi", "mr", "ne", "sa", "kok", "mai", "bho") || script == "deva" ->
                OcrScript.DEVANAGARI
            lang == "zh" || script in setOf("hans", "hant") ->
                OcrScript.CHINESE
            lang == "ja" || script == "jpan" ->
                OcrScript.JAPANESE
            lang == "ko" || script == "kore" ->
                OcrScript.KOREAN
            else -> OcrScript.LATIN
        }
    }

    private fun recognizerFor(script: OcrScript): TextRecognizer {
        val effective = if (script == OcrScript.AUTO) resolveAutoScript() else script
        return when (effective) {
            OcrScript.DEVANAGARI -> devanagariRecognizer
            OcrScript.CHINESE -> chineseRecognizer
            OcrScript.JAPANESE -> japaneseRecognizer
            OcrScript.KOREAN -> koreanRecognizer
            OcrScript.AUTO, OcrScript.LATIN -> latinRecognizer
        }
    }

    fun extractFromAssistStructure(structure: AssistStructure?): List<ExtractedTextBlock> {
        if (structure == null) return emptyList()
        val blocks = mutableListOf<ExtractedTextBlock>()
        var nextId = 0

        for (i in 0 until structure.windowNodeCount) {
            val windowNode = structure.getWindowNodeAt(i)
            val root = windowNode.rootViewNode ?: continue
            traverseNode(
                node = root,
                parentLeft = windowNode.left,
                parentTop = windowNode.top,
                out = blocks,
                nextId = { nextId++ }
            )
        }
        return blocks
    }

    private fun traverseNode(
        node: AssistStructure.ViewNode,
        parentLeft: Int,
        parentTop: Int,
        out: MutableList<ExtractedTextBlock>,
        nextId: () -> Int
    ) {
        if (node.visibility != View.VISIBLE) return

        val left = parentLeft + node.left
        val top = parentTop + node.top
        val right = left + node.width
        val bottom = top + node.height

        if (node.width > 0 && node.height > 0) {
            val rawText = node.text?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }

            if (rawText != null && node.childCount == 0) {
                out.add(
                    ExtractedTextBlock(
                        id = nextId(),
                        text = rawText,
                        bounds = Rect(left, top, right, bottom),
                        source = ExtractedTextBlock.Source.ASSIST_STRUCTURE
                    )
                )
            }
        }

        val childOffsetLeft = left - node.scrollX
        val childOffsetTop = top - node.scrollY
        for (i in 0 until node.childCount) {
            val child = node.getChildAt(i) ?: continue
            traverseNode(child, childOffsetLeft, childOffsetTop, out, nextId)
        }
    }

    suspend fun extractFromBitmap(
        bitmap: Bitmap,
        granularity: SelectionGranularity = SelectionGranularity.LINE,
        ocrScript: OcrScript = OcrScript.AUTO
    ): List<ExtractedTextBlock> {
        val maxDim = max(bitmap.width, bitmap.height)
        val scale = if (maxDim > MAX_OCR_DIMENSION) {
            MAX_OCR_DIMENSION.toFloat() / maxDim.toFloat()
        } else {
            1f
        }

        val scaledBitmap = if (scale < 1f) {
            val targetW = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        } else {
            bitmap
        }

        val ocrBitmap = enhanceContrastForOcr(scaledBitmap)

        return try {
            val image = InputImage.fromBitmap(ocrBitmap, 0)
            val invScale = 1f / scale
            if (ocrScript == OcrScript.AUTO) {
                extractAutoMultiScript(image, granularity, invScale)
            } else {
                val visionText = runCatching {
                    recognizerFor(ocrScript).process(image).await()
                }.getOrElse {
                    latinRecognizer.process(image).await()
                }
                mapVisionTextToBlocks(visionText, granularity, invScale, startId = 10_000)
            }
        } finally {
            if (ocrBitmap !== scaledBitmap && ocrBitmap !== bitmap && !ocrBitmap.isRecycled) {
                ocrBitmap.recycle()
            }
            if (scaledBitmap !== bitmap && !scaledBitmap.isRecycled) {
                scaledBitmap.recycle()
            }
        }
    }

    private suspend fun extractAutoMultiScript(
        image: InputImage,
        granularity: SelectionGranularity,
        invScale: Float
    ): List<ExtractedTextBlock> = coroutineScope {
        val scripts = listOf(
            OcrScript.DEVANAGARI,
            OcrScript.CHINESE,
            OcrScript.JAPANESE,
            OcrScript.KOREAN,
            OcrScript.LATIN
        )
        val results = scripts.map { script ->
            async {
                val vision = runCatching { recognizerFor(script).process(image).await() }.getOrNull()
                script to vision
            }
        }.awaitAll()

        val merged = mutableListOf<ExtractedTextBlock>()
        var nextId = 10_000

        // Only accept non-Latin blocks when the block has genuine script density (>=2 chars and >=25% of letters),
        // preventing accidental single-character CJK/Hangul misreads on Devanagari or Latin glyphs.
        for ((script, vision) in results) {
            if (vision == null || script == OcrScript.LATIN) continue
            val rawBlocks = mapVisionTextToBlocks(vision, granularity, invScale, startId = nextId)
            for (block in rawBlocks) {
                if (hasStrongTargetScript(block.text, script) &&
                    merged.none { blocksOverlap(it.bounds, block.bounds) }
                ) {
                    merged.add(block.copy(id = nextId++))
                }
            }
        }

        // Add non-overlapping Latin/general blocks from latinRecognizer
        val latinVision = results.firstOrNull { it.first == OcrScript.LATIN }?.second
        if (latinVision != null) {
            val latinBlocks = mapVisionTextToBlocks(latinVision, granularity, invScale, startId = nextId)
            for (block in latinBlocks) {
                if (merged.none { blocksOverlap(it.bounds, block.bounds) }) {
                    merged.add(block.copy(id = nextId++))
                }
            }
        }

        merged
    }

    private fun hasStrongTargetScript(text: String, script: OcrScript): Boolean {
        val letters = text.count { it.isLetter() }.coerceAtLeast(1)
        val scriptCount = when (script) {
            OcrScript.DEVANAGARI -> text.count { it in '\u0900'..'\u097F' }
            OcrScript.CHINESE -> text.count { it in '\u4E00'..'\u9FFF' }
            OcrScript.JAPANESE -> text.count { it in '\u3040'..'\u30FF' || it in '\u4E00'..'\u9FFF' }
            OcrScript.KOREAN -> text.count { it in '\uAC00'..'\uD7AF' || it in '\u1100'..'\u11FF' }
            OcrScript.AUTO, OcrScript.LATIN -> return true
        }
        return scriptCount >= 2 && (scriptCount.toFloat() / letters.toFloat()) >= 0.25f
    }

    private fun blocksOverlap(a: Rect, b: Rect): Boolean {
        val interLeft = max(a.left, b.left)
        val interTop = max(a.top, b.top)
        val interRight = min(a.right, b.right)
        val interBottom = min(a.bottom, b.bottom)
        if (interRight <= interLeft || interBottom <= interTop) return false

        val interArea = (interRight - interLeft).toFloat() * (interBottom - interTop).toFloat()
        val aArea = (a.width().toFloat() * a.height().toFloat()).coerceAtLeast(1f)
        val bArea = (b.width().toFloat() * b.height().toFloat()).coerceAtLeast(1f)
        val minArea = min(aArea, bArea)
        val unionArea = (aArea + bArea - interArea).coerceAtLeast(1f)
        // Reject if either IoU > 0.30 OR the smaller box is >= 45% contained inside the larger box
        return (interArea / unionArea) > 0.30f || (interArea / minArea) > 0.45f
    }

    private fun mapVisionTextToBlocks(
        visionText: Text,
        granularity: SelectionGranularity,
        invScale: Float,
        startId: Int
    ): List<ExtractedTextBlock> {
        val blocks = mutableListOf<ExtractedTextBlock>()
        var nextId = startId

        for (textBlock in visionText.textBlocks) {
            if (granularity == SelectionGranularity.PARAGRAPH) {
                val rect = textBlock.boundingBox ?: continue
                val text = textBlock.text.trim()
                if (text.isNotEmpty() && rect.width() > 0 && rect.height() > 0) {
                    blocks.add(
                        ExtractedTextBlock(
                            id = nextId++,
                            text = text,
                            bounds = scaleRect(rect, invScale),
                            source = ExtractedTextBlock.Source.MLKIT_OCR
                        )
                    )
                }
                continue
            }
            for (line in textBlock.lines) {
                if (granularity == SelectionGranularity.WORD && line.elements.isNotEmpty()) {
                    for (element in line.elements) {
                        val rect = element.boundingBox ?: continue
                        val text = element.text.trim()
                        if (text.isNotEmpty() && rect.width() > 0 && rect.height() > 0) {
                            blocks.add(
                                ExtractedTextBlock(
                                    id = nextId++,
                                    text = text,
                                    bounds = scaleRect(rect, invScale),
                                    source = ExtractedTextBlock.Source.MLKIT_OCR
                                )
                            )
                        }
                    }
                } else {
                    val rect = line.boundingBox ?: continue
                    val text = line.text.trim()
                    if (text.isNotEmpty() && rect.width() > 0 && rect.height() > 0) {
                        blocks.add(
                            ExtractedTextBlock(
                                id = nextId++,
                                text = text,
                                bounds = scaleRect(rect, invScale),
                                source = ExtractedTextBlock.Source.MLKIT_OCR
                            )
                        )
                    }
                }
            }
        }
        return blocks
    }

    private fun enhanceContrastForOcr(source: Bitmap): Bitmap {
        return runCatching {
            val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val contrast = 1.22f
            val translate = (-0.5f * contrast + 0.5f) * 255f
            val cm = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(cm)
            }
            canvas.drawBitmap(source, 0f, 0f, paint)
            out
        }.getOrDefault(source)
    }

    suspend fun extractQrCodes(bitmap: Bitmap): List<DetectedQrCode> {
        return runCatching {
            val image = InputImage.fromBitmap(bitmap, 0)
            val barcodes = barcodeScanner.process(image).await()
            barcodes.mapNotNull { barcode ->
                val raw = barcode.rawValue?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val display = barcode.displayValue?.trim()?.takeIf { it.isNotEmpty() } ?: raw
                val isUrl = barcode.valueType == Barcode.TYPE_URL ||
                    raw.startsWith("http://", ignoreCase = true) ||
                    raw.startsWith("https://", ignoreCase = true)
                DetectedQrCode(
                    rawValue = raw,
                    displayValue = display,
                    isUrl = isUrl,
                    bounds = barcode.boundingBox
                )
            }.distinctBy { it.rawValue }
        }.getOrDefault(emptyList())
    }

    private fun scaleRect(rect: Rect, invScale: Float): Rect {
        if (invScale == 1f) return Rect(rect)
        return Rect(
            (rect.left * invScale).roundToInt(),
            (rect.top * invScale).roundToInt(),
            (rect.right * invScale).roundToInt(),
            (rect.bottom * invScale).roundToInt()
        )
    }

    fun mergeBlocks(
        ocrBlocks: List<ExtractedTextBlock>,
        assistBlocks: List<ExtractedTextBlock>,
        mode: ExtractionMode
    ): List<ExtractedTextBlock> {
        val raw = when (mode) {
            ExtractionMode.OCR_ONLY -> ocrBlocks.ifEmpty { assistBlocks }
            ExtractionMode.ASSIST_ONLY -> assistBlocks.ifEmpty { ocrBlocks }
            ExtractionMode.MERGE -> {
                if (ocrBlocks.isEmpty()) {
                    assistBlocks
                } else if (assistBlocks.isEmpty()) {
                    ocrBlocks
                } else {
                    val combined = ocrBlocks.toMutableList()
                    for (assist in assistBlocks) {
                        val overlapsOcr = ocrBlocks.any { ocr ->
                            val iou = intersectionOverUnion(ocr.bounds, assist.bounds)
                            iou > 0.45f || (
                                iou > 0.15f &&
                                    ocr.text.contains(assist.text, ignoreCase = true)
                                )
                        }
                        if (!overlapsOcr) {
                            combined.add(assist)
                        }
                    }
                    combined
                }
            }
        }

        return sortInReadingOrder(raw).mapIndexed { index, block ->
            block.copy(id = index)
        }
    }

    private fun sortInReadingOrder(blocks: List<ExtractedTextBlock>): List<ExtractedTextBlock> {
        if (blocks.size <= 1) return blocks
        return blocks.sortedWith { a, b ->
            val aCy = a.bounds.centerY()
            val bCy = b.bounds.centerY()
            val rowThreshold = min(a.bounds.height(), b.bounds.height()).coerceAtLeast(16) / 2
            if (kotlin.math.abs(aCy - bCy) <= rowThreshold) {
                a.bounds.left.compareTo(b.bounds.left)
            } else {
                a.bounds.top.compareTo(b.bounds.top)
            }
        }
    }

    private fun intersectionOverUnion(a: Rect, b: Rect): Float {
        val interLeft = max(a.left, b.left)
        val interTop = max(a.top, b.top)
        val interRight = min(a.right, b.right)
        val interBottom = min(a.bottom, b.bottom)
        if (interRight <= interLeft || interBottom <= interTop) return 0f

        val interArea = (interRight - interLeft).toFloat() * (interBottom - interTop).toFloat()
        val aArea = a.width().toFloat() * a.height().toFloat()
        val bArea = b.width().toFloat() * b.height().toFloat()
        val unionArea = aArea + bArea - interArea
        return if (unionArea <= 0f) 0f else interArea / unionArea
    }
}
