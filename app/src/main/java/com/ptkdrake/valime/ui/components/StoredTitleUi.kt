package com.ptkdrake.valime.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import androidx.core.os.ConfigurationCompat
import com.ptkdrake.valime.data.StoredTitles

/**
 * The name a saved row (history, My List) shows for [anilistId]: the interface-language title the
 * detail page leads with where one is known, [stored] otherwise. Never waits on a lookup — the row
 * already has a name to draw.
 */
@Composable
fun rememberStoredTitle(anilistId: Int, stored: String): String {
    val language = ConfigurationCompat.getLocales(LocalResources.current.configuration)[0]?.language.orEmpty()
    return remember(anilistId, stored, language) { StoredTitles.main(anilistId, stored, language) }
}
