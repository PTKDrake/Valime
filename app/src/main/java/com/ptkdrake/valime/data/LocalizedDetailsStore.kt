package com.ptkdrake.valime.data

import android.content.Context
import com.ptkdrake.valime.diagnostics.DiagnosticsLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** A show's synopsis and trailer (a YouTube video id) in one interface language. */
data class LocalizedDetails(val overview: String?, val trailerKey: String?)

/**
 * TMDB's Vietnamese and Spanish synopses and trailers per AniList entry, season by season.
 *
 * Two layers: `assets/tmdb-details.json`, built by `scripts/tmdb_titles_build.py` and shipped with
 * the app, and what the detail page has since fetched afresh, kept in a file of its own and winning
 * over the bundle — so a translation added on TMDB after the build, or a show newer than it, is
 * shown from then on. Several megabytes, so read once in the background after startup.
 */
object LocalizedDetailsStore {
    val LANGUAGES = setOf("vi", "es")
    private const val ASSET = "tmdb-details.json"
    private const val FILE_NAME = "tmdb_details_v1.json"
    private const val SAVE_DELAY_MS = 3_000L

    @Serializable
    private data class Detail(val o: Map<String, String> = emptyMap(), val t: Map<String, String> = emptyMap())

    @Serializable
    private data class Bundle(val details: List<Detail> = emptyList(), val ids: Map<Int, Int> = emptyMap())

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fetched = ConcurrentHashMap<Int, Detail>()
    @Volatile private var context: Context? = null
    @Volatile private var bundle: Bundle? = null
    @Volatile private var pendingSave: Job? = null

    fun init(context: Context) {
        this.context = context.applicationContext
    }

    val isLoaded: Boolean get() = bundle != null

    suspend fun load() {
        if (bundle != null) return
        mutex.withLock {
            if (bundle != null) return
            val source = context ?: return
            withContext(Dispatchers.IO) {
                runCatching {
                    File(source.filesDir, FILE_NAME).takeIf { it.isFile }
                        ?.let { json.decodeFromString<Map<Int, Detail>>(it.readText()) }
                        ?.let { stored -> stored.forEach { (id, detail) -> fetched.putIfAbsent(id, detail) } }
                }.onFailure { DiagnosticsLog.throwable("Fetched synopses unreadable; starting empty", it) }
                bundle = runCatching {
                    source.assets.open(ASSET).bufferedReader().use { json.decodeFromString<Bundle>(it.readText()) }
                }.onFailure { DiagnosticsLog.throwable("Bundled synopses unreadable", it) }
                    .getOrDefault(Bundle())
            }
        }
    }

    private fun detailFor(anilistId: Int): Detail? =
        fetched[anilistId] ?: bundle?.let { loaded -> loaded.ids[anilistId]?.let(loaded.details::getOrNull) }

    /** Whether anything is known for [anilistId] — including "TMDB has nothing", once fetched. */
    fun covers(anilistId: Int): Boolean = fetched.containsKey(anilistId) || bundle?.ids?.containsKey(anilistId) == true

    fun peek(anilistId: Int, language: String): LocalizedDetails? {
        val detail = detailFor(anilistId) ?: return null
        val overview = detail.o[language]
        val trailer = detail.t[language]
        return if (overview == null && trailer == null) null else LocalizedDetails(overview, trailer)
    }

    /** A fresh answer for [anilistId], by language; an empty map records that TMDB has none. */
    fun put(anilistId: Int, byLanguage: Map<String, LocalizedDetails>) {
        fetched[anilistId] = Detail(
            o = byLanguage.mapNotNull { (language, d) -> d.overview?.let { language to it } }.toMap(),
            t = byLanguage.mapNotNull { (language, d) -> d.trailerKey?.let { language to it } }.toMap(),
        )
        scheduleSave()
    }

    @Synchronized
    private fun scheduleSave() {
        val target = context?.let { File(it.filesDir, FILE_NAME) } ?: return
        if (pendingSave?.isActive == true) return
        pendingSave = scope.launch {
            delay(SAVE_DELAY_MS)
            runCatching {
                val temp = File(target.parentFile, "${target.name}.tmp")
                temp.writeText(json.encodeToString(HashMap(fetched)))
                if (!temp.renameTo(target)) {
                    target.delete()
                    temp.renameTo(target)
                }
            }.onFailure { DiagnosticsLog.throwable("Fetched synopses not saved", it) }
        }
    }
}
