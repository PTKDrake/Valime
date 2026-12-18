package com.ptkdrake.valime.data

import com.ptkdrake.valime.data.settings.MenuLanguage
import com.ptkdrake.valime.data.settings.ExtraTitleLanguage
import android.content.Context
import com.ptkdrake.valime.diagnostics.DiagnosticsLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Every show's TMDB title translations the app has looked up, held in memory and in one small file,
 * so a card can be drawn in the interface's language on its very first frame instead of showing
 * AniList's English title and swapping a moment later.
 *
 * Read at startup like [DubIndex] — the first grid pass asks it for every card — and written back a
 * few seconds after lookups stop. A show TMDB has no translation for is kept too, as an empty map,
 * so it is not asked about again until it goes stale.
 */
object TitleTranslationStore {
    @Serializable
    private data class Entry(val at: Long, val titles: Map<String, String>)

    /** `assets/tmdb-titles.json`, built by `scripts/tmdb_titles_build.py`: series names, AniList ids into them. */
    @Serializable
    private data class Bundle(val series: List<Map<String, String>> = emptyList(), val ids: Map<Int, Int> = emptyMap())

    @Volatile private var bundle = Bundle()

    private const val FILE_NAME = "tmdb_titles_v1.json"
    private const val BUNDLE_ASSET = "tmdb-titles.json"
    private const val STALE_AFTER_MS = 30L * 24 * 60 * 60 * 1000
    private const val SAVE_DELAY_MS = 3_000L

    private val KEPT_LANGUAGES: Set<String> =
        ExtraTitleLanguage.entries.map { it.storedValue }.toSet() + MenuLanguage.entries.mapNotNull { it.localeTag }

    private val json = Json { ignoreUnknownKeys = true }
    private val entries = ConcurrentHashMap<Int, Entry>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var file: File? = null
    @Volatile private var pendingSave: Job? = null

    fun load(context: Context) {
        runCatching {
            context.assets.open(BUNDLE_ASSET).bufferedReader().use { json.decodeFromString<Bundle>(it.readText()) }
        }.onSuccess { bundle = it }
            .onFailure { DiagnosticsLog.throwable("Bundled title translations unreadable", it) }
        val target = File(context.filesDir, FILE_NAME)
        file = target
        if (!target.isFile) return
        runCatching {
            json.decodeFromString<Map<Int, Entry>>(target.readText())
        }.onSuccess { entries.putAll(it) }
            .onFailure { DiagnosticsLog.throwable("Title translations unreadable; starting empty", it) }
    }

    /**
     * What is known for [anilistId]: a lookup made on this device, stale or not, else the names
     * bundled with the app (English, Vietnamese, Spanish); null when neither has it.
     */
    fun peek(anilistId: Int): Map<String, String>? = entries[anilistId]?.titles ?: bundled(anilistId)

    /** The bundled names alone — enough for the interface languages, not for every extra one. */
    fun bundled(anilistId: Int): Map<String, String>? = bundle.ids[anilistId]?.let(bundle.series::getOrNull)

    /** Languages the bundle carries; anything else needs a lookup. */
    val BUNDLED_LANGUAGES = setOf("en", "vi", "es")

    /** Known and recent enough not to be asked again. */
    fun fresh(anilistId: Int, now: Long = System.currentTimeMillis()): Map<String, String>? =
        entries[anilistId]?.takeIf { now - it.at < STALE_AFTER_MS }?.titles

    fun put(anilistId: Int, titles: Map<String, String>) {
        // Only the languages something can show: the interface's and the extra-title choices.
        entries[anilistId] = Entry(System.currentTimeMillis(), titles.filterKeys { it in KEPT_LANGUAGES })
        scheduleSave()
    }

    @Synchronized
    private fun scheduleSave() {
        val target = file ?: return
        // At most one write every few seconds while a prefetch is filling it, rather than a write
        // that keeps being pushed back for as long as lookups keep landing.
        if (pendingSave?.isActive == true) return
        pendingSave = scope.launch {
            delay(SAVE_DELAY_MS)
            runCatching {
                val temp = File(target.parentFile, "${target.name}.tmp")
                temp.writeText(json.encodeToString(HashMap(entries)))
                if (!temp.renameTo(target)) {
                    target.delete()
                    temp.renameTo(target)
                }
            }.onFailure { DiagnosticsLog.throwable("Title translations not saved", it) }
        }
    }
}
