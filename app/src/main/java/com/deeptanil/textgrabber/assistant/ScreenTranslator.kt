package com.deeptanil.textgrabber.assistant

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await
import java.util.Locale

data class TranslateLangOption(
    val code: String,
    val label: String
)

data class ScreenTranslationResult(
    val detectedSourceCode: String,
    val detectedSourceLabel: String,
    val translatedByBlockId: Map<Int, String>
)

object ScreenTranslator {

    private val languageIdentifier by lazy {
        LanguageIdentification.getClient()
    }

    val targetLanguages: List<TranslateLangOption> = listOf(
        TranslateLangOption(TranslateLanguage.ENGLISH, "English"),
        TranslateLangOption(TranslateLanguage.HINDI, "Hindi"),
        TranslateLangOption(TranslateLanguage.SPANISH, "Spanish"),
        TranslateLangOption(TranslateLanguage.FRENCH, "French"),
        TranslateLangOption(TranslateLanguage.GERMAN, "German"),
        TranslateLangOption(TranslateLanguage.JAPANESE, "Japanese"),
        TranslateLangOption(TranslateLanguage.KOREAN, "Korean"),
        TranslateLangOption(TranslateLanguage.CHINESE, "Chinese"),
        TranslateLangOption(TranslateLanguage.ARABIC, "Arabic"),
        TranslateLangOption(TranslateLanguage.PORTUGUESE, "Portuguese"),
        TranslateLangOption(TranslateLanguage.RUSSIAN, "Russian"),
        TranslateLangOption(TranslateLanguage.ITALIAN, "Italian")
    )

    fun labelForCode(code: String?): String {
        if (code.isNullOrBlank() || code == "und") return "Auto"
        return targetLanguages.firstOrNull { it.code == code }?.label
            ?: Locale(code).displayLanguage.replaceFirstChar { it.uppercase() }.ifBlank { code.uppercase() }
    }

    suspend fun detectLanguageCode(blocks: List<ExtractedTextBlock>): String? {
        val sample = blocks.take(12).joinToString(" ") { it.text }.trim()
        if (sample.isBlank()) return null

        val rawTag = runCatching {
            languageIdentifier.identifyLanguage(sample).await()
        }.getOrNull() ?: return null

        if (rawTag == "und") return null
        return TranslateLanguage.fromLanguageTag(rawTag)
    }

    suspend fun translateBlocks(
        blocks: List<ExtractedTextBlock>,
        sourceCode: String?,
        targetCode: String
    ): Result<ScreenTranslationResult> {
        if (blocks.isEmpty()) {
            return Result.failure(IllegalStateException("No text on screen to translate"))
        }

        val resolvedSource = sourceCode?.let { TranslateLanguage.fromLanguageTag(it) }
            ?: detectLanguageCode(blocks)
            ?: return Result.failure(IllegalStateException("Could not detect source language"))

        if (resolvedSource == targetCode) {
            return Result.success(
                ScreenTranslationResult(
                    detectedSourceCode = resolvedSource,
                    detectedSourceLabel = labelForCode(resolvedSource),
                    translatedByBlockId = blocks.associate { it.id to it.text }
                )
            )
        }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(resolvedSource)
            .setTargetLanguage(targetCode)
            .build()
        val translator = Translation.getClient(options)

        return try {
            val conditions = DownloadConditions.Builder().build()
            translator.downloadModelIfNeeded(conditions).await()

            val translated = mutableMapOf<Int, String>()
            for (block in blocks) {
                val out = runCatching { translator.translate(block.text).await() }
                    .getOrDefault(block.text)
                translated[block.id] = out
            }
            Result.success(
                ScreenTranslationResult(
                    detectedSourceCode = resolvedSource,
                    detectedSourceLabel = labelForCode(resolvedSource),
                    translatedByBlockId = translated
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { translator.close() }
        }
    }
}
