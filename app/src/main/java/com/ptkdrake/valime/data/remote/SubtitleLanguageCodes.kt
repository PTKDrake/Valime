package com.ptkdrake.valime.data.remote

import java.util.Locale

/**
 * Works out which language a subtitle track is in, from whatever a provider happens to say.
 *
 * Providers name their tracks every way there is: two-letter codes (`vi`), three-letter ones
 * (`vie`, and the bibliographic `fre`/`ger`/`chi`), English names ("Vietnamese"), native ones
 * ("Tiếng Việt", "Español") and names with a qualifier ("Portuguese (Brazil)", "English [CC]").
 * Each provider used to keep its own short table of the handful it had seen, so a track in any
 * other language came through as `und`: the player listed it as "Unknown" and the preferred
 * subtitle language could never pick it. The tables here are built from the ISO 639 list the
 * platform already carries, so every language is recognised the same way everywhere.
 *
 * Everything returns a two-letter ISO 639-1 code, which is what Media3 compares preferences against.
 */
internal object SubtitleLanguageCodes {
    /** ISO 639-2/B codes, which `Locale` does not know, and the legacy codes older JDKs return. */
    private val EXTRA_CODES = mapOf(
        "fre" to "fr", "ger" to "de", "chi" to "zh", "may" to "ms", "dut" to "nl", "cze" to "cs",
        "gre" to "el", "per" to "fa", "rum" to "ro", "slo" to "sk", "wel" to "cy", "arm" to "hy",
        "baq" to "eu", "bur" to "my", "geo" to "ka", "ice" to "is", "mac" to "mk", "mao" to "mi",
        "alb" to "sq", "tib" to "bo", "iw" to "he", "in" to "id", "ji" to "yi", "fil" to "tl",
        // Android's ICU lists Filipino as `fil` rather than the ISO 639-1 `tl`, so neither form is
        // guaranteed to come out of the platform's own table.
        "tgl" to "tl", "tl" to "tl",
    )

    /** Names providers use that are not the ISO display name in English or in the language itself. */
    private val EXTRA_NAMES = mapOf(
        "castilian" to "es", "latino" to "es", "latin american spanish" to "es", "brazilian" to "pt",
        "farsi" to "fa", "filipino" to "tl", "mandarin" to "zh", "cantonese" to "zh",
        "simplified chinese" to "zh", "traditional chinese" to "zh", "bahasa indonesia" to "id",
        "indonesia" to "id", "bahasa melayu" to "ms", "bahasa malaysia" to "ms", "tieng viet" to "vi",
        "português" to "pt", "brasileiro" to "pt",
    )

    private fun canonical(code: String): String = EXTRA_CODES[code] ?: code

    private val byCode: Map<String, String> by lazy {
        buildMap {
            Locale.getISOLanguages().forEach { raw ->
                val code = canonical(raw)
                put(code, code)
                put(raw, code)
                runCatching { Locale(raw).isO3Language }.getOrNull()
                    ?.takeIf { it.length == 3 }
                    ?.let { put(it, code) }
            }
            putAll(EXTRA_CODES)
        }
    }

    private val byName: Map<String, String> by lazy {
        buildMap {
            Locale.getISOLanguages().forEach { raw ->
                val code = canonical(raw)
                val locale = Locale(raw)
                listOf(locale.getDisplayLanguage(Locale.ENGLISH), locale.getDisplayLanguage(locale))
                    .map { it.trim().lowercase() }
                    // A name the platform has no data for comes back as the code itself.
                    .filter { it.length > 3 && it != raw }
                    .forEach { putIfAbsent(it, code) }
            }
            putAll(EXTRA_NAMES)
        }
    }

    private val CODE_SHAPE = Regex("""[a-z]{2,3}(?:[-_][a-z0-9]{2,8})*""")
    private val QUALIFIER = Regex("""[(\[].*?[)\]]""")
    private val WORDS = Regex("""[^\p{L}]+""")

    /** The two-letter code for a language code in any of its usual forms (`vi`, `vie`, `pt-BR`). */
    fun fromCode(raw: String?): String? {
        val value = raw?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        if (!CODE_SHAPE.matches(value)) return null
        return byCode[value.substringBefore('-').substringBefore('_')]
    }

    /** The two-letter code for a track label, or null when it names no language. */
    fun fromLabel(label: String?): String? {
        val text = label?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        byName[text]?.let { return it }
        // A bare code as the whole label: "vi", "VIE", "pt-BR". Not inside a longer label, where
        // two letters are as likely to be a word as a language.
        fromCode(text)?.let { return it }
        val unqualified = text.replace(QUALIFIER, " ").split('-', '–', '|', ',', '/').first().trim()
        byName[unqualified]?.let { return it }
        val words = text.split(WORDS).filter(String::isNotEmpty)
        words.forEachIndexed { index, word ->
            words.getOrNull(index + 1)?.let { next -> byName["$word $next"]?.let { return it } }
            byName[word]?.let { return it }
        }
        return null
    }

    /** The best code for a track from its declared code and its label; `und` when neither says. */
    fun resolve(label: String?, code: String? = null): String = fromCode(code) ?: fromLabel(label) ?: "und"

    /** The language's English name, for a track that came with only a code. */
    fun englishName(code: String): String =
        Locale(code).getDisplayLanguage(Locale.ENGLISH).ifBlank { code.uppercase() }
}
