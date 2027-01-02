package com.deeptanil.textgrabber.assistant

import android.app.assist.AssistStructure
import android.graphics.Bitmap
import android.graphics.Rect
import android.view.View
import com.deeptanil.textgrabber.data.ExtractionMode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class SelectionGranularity {
    PARAGRAPH,
    LINE,
    WORD
}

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

    private const val MAX_OCR_DIMENSION = 1440

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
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
        granularity: SelectionGranularity = SelectionGranularity.LINE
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

        return try {
            val image = InputImage.fromBitmap(scaledBitmap, 0)
            val visionText = recognizer.process(image).await()
            val invScale = 1f / scale
            val blocks = mutableListOf<ExtractedTextBlock>()
            var nextId = 10_000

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
            blocks
        } finally {
            if (scaledBitmap !== bitmap && !scaledBitmap.isRecycled) {
                scaledBitmap.recycle()
            }
        }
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
