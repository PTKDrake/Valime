package com.ptkdrake.valime.ui.components

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalResources
import com.ptkdrake.valime.R

/**
 * AniList's genres as the interface language writes them.
 *
 * AniList has a fixed set of genres and sends them in English. They stay English everywhere they
 * are data — filter state, search queries, keys — and are translated only where they are drawn, so
 * a genre AniList adds later simply shows as AniList names it until it is added here.
 */
@StringRes
private fun genreRes(genre: String): Int? = when (genre.trim().lowercase()) {
    "action" -> R.string.genre_action
    "adventure" -> R.string.genre_adventure
    "comedy" -> R.string.genre_comedy
    "drama" -> R.string.genre_drama
    "ecchi" -> R.string.genre_ecchi
    "fantasy" -> R.string.genre_fantasy
    "hentai" -> R.string.genre_hentai
    "horror" -> R.string.genre_horror
    "mahou shoujo" -> R.string.genre_mahou_shoujo
    "mecha" -> R.string.genre_mecha
    "music" -> R.string.genre_music
    "mystery" -> R.string.genre_mystery
    "psychological" -> R.string.genre_psychological
    "romance" -> R.string.genre_romance
    "sci-fi" -> R.string.genre_sci_fi
    "slice of life" -> R.string.genre_slice_of_life
    "sports" -> R.string.genre_sports
    "supernatural" -> R.string.genre_supernatural
    "thriller" -> R.string.genre_thriller
    else -> null
}

internal fun genreLabel(genre: String, res: Resources): String =
    genreRes(genre)?.let(res::getString) ?: genre

@Composable
@ReadOnlyComposable
internal fun genreLabel(genre: String): String = genreLabel(genre, LocalResources.current)
