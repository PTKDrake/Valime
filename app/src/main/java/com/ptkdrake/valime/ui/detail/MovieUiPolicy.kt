package com.ptkdrake.valime.ui.detail

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ptkdrake.valime.R

internal fun isMovieFormat(format: String?): Boolean = format.equals("MOVIE", ignoreCase = true)

internal fun movieAwareWatchLabel(format: String?, hasResume: Boolean): String = when {
    isMovieFormat(format) && hasResume -> "Continue movie"
    isMovieFormat(format) -> "Watch movie"
    hasResume -> "Continue"
    else -> "Watch"
}

/** [movieAwareWatchLabel] in the app language. */
@Composable
internal fun movieAwareWatchText(format: String?, hasResume: Boolean): String = stringResource(
    when {
        isMovieFormat(format) && hasResume -> R.string.browse_detail_continue_movie
        isMovieFormat(format) -> R.string.browse_detail_watch_movie
        hasResume -> R.string.browse_detail_continue
        else -> R.string.browse_detail_watch
    },
)

