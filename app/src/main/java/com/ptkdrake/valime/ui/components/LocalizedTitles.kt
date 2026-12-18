package com.ptkdrake.valime.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.core.os.ConfigurationCompat
import com.ptkdrake.valime.data.AppGraph
import com.ptkdrake.valime.data.TitleTranslationStore
import com.ptkdrake.valime.data.model.Media
import com.ptkdrake.valime.data.settings.DisplayTitles
import com.ptkdrake.valime.data.settings.SettingsStore
import com.ptkdrake.valime.data.settings.displayTitles
import com.ptkdrake.valime.data.settings.isSequelEntry
import kotlinx.coroutines.delay

/**
 * How long a show's title is held back while its translation is looked up, before AniList's own is
 * shown instead. Held rather than shown and swapped: a name that changes under the viewer's eye
 * reads as a glitch, a name that arrives a moment late does not.
 */
private const val TITLE_HOLD_MS = 2_500L

/**
 * The translations [media]'s title should be drawn from: what is already known at once, null while
 * a first lookup is under way (draw nothing yet), and an empty map once there is nothing to wait
 * for — English, no TMDB key, no translation, or the hold ran out.
 */
@Composable
private fun rememberTranslations(media: Media, wanted: Boolean, needsMoreThanBundled: Boolean = false): Map<String, String>? {
    val known = remember(media.id) { TitleTranslationStore.peek(media.id) }
    // The bundle answers the interface languages; extra-title languages beyond it need a lookup.
    val complete = known != null && (!needsMoreThanBundled || TitleTranslationStore.fresh(media.id) != null)
    val needsLookup = wanted && !complete && AppGraph.isReady && AppGraph.tmdb.isConfigured
    val looked by produceState(known, media.id, needsLookup) {
        if (needsLookup) value = AppGraph.repository.titleTranslations(media)
    }
    var expired by remember(media.id) { mutableStateOf(false) }
    if (needsLookup && looked == null) {
        LaunchedEffect(media.id) {
            delay(TITLE_HOLD_MS)
            expired = true
        }
    }
    return when {
        !needsLookup -> known.orEmpty()
        looked != null -> looked
        expired -> emptyMap()
        else -> null
    }
}

/**
 * [media]'s title for a card or rail: in the interface's language where TMDB has it, AniList's
 * otherwise — and an empty string while a show seen for the first time is being looked up, so the
 * card never shows one name and then another. Nothing is looked up in English.
 */
@Composable
fun rememberMainTitle(media: Media): String {
    val language = ConfigurationCompat.getLocales(LocalResources.current.configuration)[0]?.language.orEmpty()
    val english = language.equals("en", ignoreCase = true)
    val translations = rememberTranslations(media, wanted = !english) ?: return ""
    return remember(media.id, media.title, translations, language) {
        if (english || translations.isEmpty()) {
            media.title.preferred
        } else {
            displayTitles(media.title, media.isSequelEntry, translations, language, emptySet()).main
        }
    }
}

/**
 * [info]'s names as this page should show them: the main title in the interface's language where
 * TMDB has one, and the extra languages the viewer picked in Settings. Empty while a first lookup
 * is under way, for the same reason as [rememberMainTitle].
 */
@Composable
fun rememberDisplayTitles(info: Media): DisplayTitles {
    val language = ConfigurationCompat.getLocales(LocalResources.current.configuration)[0]?.language.orEmpty()
    val extras by SettingsStore.extraTitleLanguages.collectAsState()
    val wantsTranslations = !language.equals("en", ignoreCase = true) || extras.any { it.needsTranslations }
    // Each detail visit asks TMDB once for the latest copy and stores it for next time.
    LaunchedEffect(info.id) { if (AppGraph.isReady) AppGraph.repository.refreshLocalization(info) }
    val beyondBundle = extras.any { it.needsTranslations && it.storedValue !in TitleTranslationStore.BUNDLED_LANGUAGES }
    val translations = rememberTranslations(info, wantsTranslations, beyondBundle) ?: return DisplayTitles("", emptyList())
    return remember(info.id, info.title, translations, language, extras) {
        displayTitles(info.title, info.isSequelEntry, translations, language, extras)
    }
}
