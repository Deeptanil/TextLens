package com.deeptanil.textgrabber.assistant

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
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

    private const val TIMEOUT_MS = 12_000
    private val concurrencyLimit = Semaphore(6)

    val targetLanguages: List<TranslateLangOption> = listOf(
        // Popular languages first
        TranslateLangOption("en", "English"),
        TranslateLangOption("hi", "Hindi"),
        TranslateLangOption("es", "Spanish"),
        TranslateLangOption("fr", "French"),
        TranslateLangOption("de", "German"),
        TranslateLangOption("ja", "Japanese"),
        TranslateLangOption("ko", "Korean"),
        TranslateLangOption("zh-CN", "Chinese (Simplified)"),
        TranslateLangOption("zh-TW", "Chinese (Traditional)"),
        TranslateLangOption("ar", "Arabic"),
        TranslateLangOption("pt", "Portuguese"),
        TranslateLangOption("ru", "Russian"),
        TranslateLangOption("it", "Italian"),
        // Full A-Z catalog
        TranslateLangOption("af", "Afrikaans"),
        TranslateLangOption("sq", "Albanian"),
        TranslateLangOption("am", "Amharic"),
        TranslateLangOption("hy", "Armenian"),
        TranslateLangOption("as", "Assamese"),
        TranslateLangOption("az", "Azerbaijani"),
        TranslateLangOption("eu", "Basque"),
        TranslateLangOption("be", "Belarusian"),
        TranslateLangOption("bn", "Bengali"),
        TranslateLangOption("bs", "Bosnian"),
        TranslateLangOption("bg", "Bulgarian"),
        TranslateLangOption("ca", "Catalan"),
        TranslateLangOption("ceb", "Cebuano"),
        TranslateLangOption("ny", "Chichewa"),
        TranslateLangOption("co", "Corsican"),
        TranslateLangOption("hr", "Croatian"),
        TranslateLangOption("cs", "Czech"),
        TranslateLangOption("da", "Danish"),
        TranslateLangOption("dv", "Dhivehi"),
        TranslateLangOption("doi", "Dogri"),
        TranslateLangOption("nl", "Dutch"),
        TranslateLangOption("eo", "Esperanto"),
        TranslateLangOption("et", "Estonian"),
        TranslateLangOption("tl", "Filipino"),
        TranslateLangOption("fi", "Finnish"),
        TranslateLangOption("fy", "Frisian"),
        TranslateLangOption("gl", "Galician"),
        TranslateLangOption("ka", "Georgian"),
        TranslateLangOption("el", "Greek"),
        TranslateLangOption("gu", "Gujarati"),
        TranslateLangOption("ht", "Haitian Creole"),
        TranslateLangOption("ha", "Hausa"),
        TranslateLangOption("haw", "Hawaiian"),
        TranslateLangOption("iw", "Hebrew"),
        TranslateLangOption("hmn", "Hmong"),
        TranslateLangOption("hu", "Hungarian"),
        TranslateLangOption("is", "Icelandic"),
        TranslateLangOption("ig", "Igbo"),
        TranslateLangOption("id", "Indonesian"),
        TranslateLangOption("ga", "Irish"),
        TranslateLangOption("jv", "Javanese"),
        TranslateLangOption("kn", "Kannada"),
        TranslateLangOption("kk", "Kazakh"),
        TranslateLangOption("km", "Khmer"),
        TranslateLangOption("rw", "Kinyarwanda"),
        TranslateLangOption("kok", "Konkani"),
        TranslateLangOption("ku", "Kurdish"),
        TranslateLangOption("ky", "Kyrgyz"),
        TranslateLangOption("lo", "Lao"),
        TranslateLangOption("la", "Latin"),
        TranslateLangOption("lv", "Latvian"),
        TranslateLangOption("lt", "Lithuanian"),
        TranslateLangOption("lb", "Luxembourgish"),
        TranslateLangOption("mk", "Macedonian"),
        TranslateLangOption("mai", "Maithili"),
        TranslateLangOption("mg", "Malagasy"),
        TranslateLangOption("ms", "Malay"),
        TranslateLangOption("ml", "Malayalam"),
        TranslateLangOption("mt", "Maltese"),
        TranslateLangOption("mi", "Maori"),
        TranslateLangOption("mr", "Marathi"),
        TranslateLangOption("mn", "Mongolian"),
        TranslateLangOption("my", "Myanmar (Burmese)"),
        TranslateLangOption("ne", "Nepali"),
        TranslateLangOption("no", "Norwegian"),
        TranslateLangOption("or", "Odia (Oriya)"),
        TranslateLangOption("ps", "Pashto"),
        TranslateLangOption("fa", "Persian"),
        TranslateLangOption("pl", "Polish"),
        TranslateLangOption("pa", "Punjabi"),
        TranslateLangOption("ro", "Romanian"),
        TranslateLangOption("sm", "Samoan"),
        TranslateLangOption("sa", "Sanskrit"),
        TranslateLangOption("gd", "Scots Gaelic"),
        TranslateLangOption("sr", "Serbian"),
        TranslateLangOption("st", "Sesotho"),
        TranslateLangOption("sn", "Shona"),
        TranslateLangOption("sd", "Sindhi"),
        TranslateLangOption("si", "Sinhala"),
        TranslateLangOption("sk", "Slovak"),
        TranslateLangOption("sl", "Slovenian"),
        TranslateLangOption("so", "Somali"),
        TranslateLangOption("su", "Sundanese"),
        TranslateLangOption("sw", "Swahili"),
        TranslateLangOption("sv", "Swedish"),
        TranslateLangOption("tg", "Tajik"),
        TranslateLangOption("ta", "Tamil"),
        TranslateLangOption("tt", "Tatar"),
        TranslateLangOption("te", "Telugu"),
        TranslateLangOption("th", "Thai"),
        TranslateLangOption("tr", "Turkish"),
        TranslateLangOption("tk", "Turkmen"),
        TranslateLangOption("uk", "Ukrainian"),
        TranslateLangOption("ur", "Urdu"),
        TranslateLangOption("ug", "Uyghur"),
        TranslateLangOption("uz", "Uzbek"),
        TranslateLangOption("vi", "Vietnamese"),
        TranslateLangOption("cy", "Welsh"),
        TranslateLangOption("xh", "Xhosa"),
        TranslateLangOption("yi", "Yiddish"),
        TranslateLangOption("yo", "Yoruba"),
        TranslateLangOption("zu", "Zulu")
    )

    fun labelForCode(code: String?): String {
        if (code.isNullOrBlank() || code == "auto" || code == "und") return "Auto"
        return targetLanguages.firstOrNull { it.code.equals(code, ignoreCase = true) }?.label
            ?: Locale.forLanguageTag(code).displayLanguage
                .replaceFirstChar { it.uppercase() }
                .ifBlank { code.uppercase() }
    }

    suspend fun translateBlocks(
        blocks: List<ExtractedTextBlock>,
        sourceCode: String?,
        targetCode: String
    ): Result<ScreenTranslationResult> = withContext(Dispatchers.IO) {
        if (blocks.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("No text on screen to translate"))
        }

        val srcParam = sourceCode?.takeIf { it.isNotBlank() } ?: "auto"
        var detectedSource: String? = if (srcParam != "auto") srcParam else null
        val translatedMap = mutableMapOf<Int, String>()
        var firstFailure: Throwable? = null

        coroutineScope {
            val jobs = blocks.map { block ->
                async {
                    concurrencyLimit.withPermit {
                        runCatching {
                            translateSingle(block.text, srcParam, targetCode)
                        }
                    }.let { block.id to it }
                }
            }

            for ((blockId, res) in jobs.awaitAll()) {
                res.onSuccess { (translatedText, detected) ->
                    translatedMap[blockId] = translatedText
                    if (detectedSource == null && !detected.isNullOrBlank()) {
                        detectedSource = detected
                    }
                }.onFailure { err ->
                    if (firstFailure == null) firstFailure = err
                }
            }
        }

        if (translatedMap.isEmpty() && firstFailure != null) {
            return@withContext Result.failure(firstFailure!!)
        }

        val finalSource = detectedSource ?: "auto"
        Result.success(
            ScreenTranslationResult(
                detectedSourceCode = finalSource,
                detectedSourceLabel = labelForCode(finalSource),
                translatedByBlockId = translatedMap
            )
        )
    }

    private fun translateSingle(
        text: String,
        sourceCode: String,
        targetCode: String
    ): Pair<String, String?> {
        val encodedText = URLEncoder.encode(text, "UTF-8")
        val urlStr =
            "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$sourceCode&tl=$targetCode&dt=t&q=$encodedText"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("User-Agent", "Mozilla/5.0")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Translate HTTP $code")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = JSONArray(body)
            val sentences = root.optJSONArray(0)
            val sb = StringBuilder()
            if (sentences != null) {
                for (i in 0 until sentences.length()) {
                    val item = sentences.optJSONArray(i) ?: continue
                    val piece = item.optString(0, "")
                    sb.append(piece)
                }
            }
            val detected = root.optString(2, "").takeIf { it.isNotBlank() }
            val translatedText = sb.toString().ifBlank { text }
            return translatedText to detected
        } finally {
            conn.disconnect()
        }
    }
}
