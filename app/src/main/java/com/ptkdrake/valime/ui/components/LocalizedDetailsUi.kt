package com.ptkdrake.valime.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.core.os.ConfigurationCompat
import com.ptkdrake.valime.data.AppGraph
import com.ptkdrake.valime.data.LocalizedDetails
import com.ptkdrake.valime.data.LocalizedDetailsStore
import com.ptkdrake.valime.data.model.Media
import com.ptkdrake.valime.data.model.Trailer
import kotlinx.coroutines.delay

/**
 * Where [media]'s synopsis and trailer stand for the interface language: [ready] once it is known
 * whether there is a translation ([details] null when there is none, or in English). Not ready for
 * at most [DETAILS_HOLD_MS], so the English synopsis is never shown and then replaced.
 */
data class DetailsLookup(val ready: Boolean, val details: LocalizedDetails?)

private const val DETAILS_HOLD_MS = 2_500L

@Composable
fun rememberLocalizedDetails(media: Media): DetailsLookup {
    val language = ConfigurationCompat.getLocales(LocalResources.current.configuration)[0]?.language.orEmpty().lowercase()
    if (language !in LocalizedDetailsStore.LANGUAGES || !AppGraph.isReady) return DetailsLookup(true, null)
    val instant = remember(media.id, language) {
        if (LocalizedDetailsStore.isLoaded && LocalizedDetailsStore.covers(media.id)) {
            DetailsLookup(true, LocalizedDetailsStore.peek(media.id, language))
        } else {
            null
        }
    }
    val looked by produceState(instant, media.id, language) {
        if (value == null) value = DetailsLookup(true, AppGraph.repository.localizedDetails(media, language))
    }
    var expired by remember(media.id) { mutableStateOf(false) }
    if (looked == null) {
        LaunchedEffect(media.id) {
            delay(DETAILS_HOLD_MS)
            expired = true
        }
    }
    return looked ?: DetailsLookup(ready = expired, details = null)
}

/** The synopsis to show: the translation, AniList's own when there is none, nothing while waiting. */
fun DetailsLookup.synopsis(original: String?): String? = when {
    !ready -> null
    details?.overview != null -> details.overview
    else -> original
}

/** The trailer to offer: the language's own, AniList's otherwise, none while waiting. */
fun DetailsLookup.trailer(original: Trailer?): Trailer? = when {
    !ready -> null
    details?.trailerKey != null -> Trailer(
        id = details.trailerKey,
        site = "youtube",
        thumbnail = "https://i.ytimg.com/vi/${details.trailerKey}/hqdefault.jpg",
    )
    else -> original
}
