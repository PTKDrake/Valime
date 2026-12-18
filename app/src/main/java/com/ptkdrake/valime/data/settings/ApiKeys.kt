package com.ptkdrake.valime.data.settings

import android.content.Context
import com.ptkdrake.valime.BuildConfig
import com.ptkdrake.valime.data.auth.SecureTokenStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The third-party API keys the app can use, set by the viewer in Settings › App or baked into the
 * build.
 *
 * Both services are free but per-user: TMDB (episode stills, backdrops, translated titles) and
 * OpenSubtitles (subtitle search). A build made without them used to have those features
 * permanently off; now anyone can paste their own key. A key entered here wins over the build's,
 * is kept encrypted with the Android Keystore like the sign-in tokens, and is read at every
 * request, so changing it takes effect without a restart. Clearing it falls back to the build's.
 */
object ApiKeys {
    private var tmdbStore: SecureTokenStore? = null
    private var openSubtitlesStore: SecureTokenStore? = null

    private val _tmdbUserToken = MutableStateFlow("")
    /** The TMDB read token the viewer entered, blank when they have not. */
    val tmdbUserToken: StateFlow<String> = _tmdbUserToken.asStateFlow()

    private val _openSubtitlesUserKey = MutableStateFlow("")
    /** The OpenSubtitles API key the viewer entered, blank when they have not. */
    val openSubtitlesUserKey: StateFlow<String> = _openSubtitlesUserKey.asStateFlow()

    fun init(context: Context) {
        val app = context.applicationContext
        tmdbStore = SecureTokenStore(app, SecureTokenStore.KEY_TMDB_READ_TOKEN).also {
            _tmdbUserToken.value = it.load().orEmpty()
        }
        openSubtitlesStore = SecureTokenStore(app, SecureTokenStore.KEY_OPEN_SUBTITLES_API_KEY).also {
            _openSubtitlesUserKey.value = it.load().orEmpty()
        }
    }

    val tmdbReadToken: String get() = _tmdbUserToken.value.ifBlank { BuildConfig.TMDB_READ_TOKEN }
    val openSubtitlesApiKey: String get() = _openSubtitlesUserKey.value.ifBlank { BuildConfig.OPEN_SUBTITLES_API_KEY }

    val buildHasTmdbToken: Boolean get() = BuildConfig.TMDB_READ_TOKEN.isNotBlank()
    val buildHasOpenSubtitlesKey: Boolean get() = BuildConfig.OPEN_SUBTITLES_API_KEY.isNotBlank()

    fun setTmdbToken(value: String) = store(value, tmdbStore, _tmdbUserToken)

    fun setOpenSubtitlesKey(value: String) = store(value, openSubtitlesStore, _openSubtitlesUserKey)

    private fun store(value: String, store: SecureTokenStore?, state: MutableStateFlow<String>) {
        val clean = value.trim()
        if (clean.isEmpty()) store?.clear() else store?.save(clean)
        state.value = clean
    }
}

/** The last characters of a key, enough to tell two apart without showing it. */
fun maskedKey(key: String): String = if (key.length <= 4) "••••" else "••••" + key.takeLast(4)
