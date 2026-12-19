package com.ptkdrake.valime.ui.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ptkdrake.valime.R
import com.ptkdrake.valime.data.model.Category
import com.ptkdrake.valime.ui.dialogs.MidnightChoiceRow
import com.ptkdrake.valime.ui.dialogs.MidnightHelper
import com.ptkdrake.valime.ui.dialogs.MidnightInlineNotice
import com.ptkdrake.valime.ui.dialogs.MidnightSectionLabel

/**
 * What a source looks like to the player, without dragging the watch screen's own model in here.
 *
 * [detail] carries whatever distinguishes one entry from the next — the audio variant, or a note
 * that this server does not have the episode — because a bare list of server names is not enough to
 * choose between them.
 */
data class PlayerSourceOption(
    val id: String,
    val label: String,
    val detail: String?,
    val selected: Boolean,
    val enabled: Boolean,
    val onSelect: () -> Unit,
    /** Served from a torrent swarm rather than a streaming server; the Stream/Torrent filter reads it. */
    val torrent: Boolean = false,
    /** Sub or dub, for the audio filter; null when it carries both or nobody knows. */
    val category: Category? = null,
    /** One torrent release, listed under the Torrent server rather than as a server of its own. */
    val release: Boolean = false,
    /** Entries sharing a group are one server's audio tracks, drawn as a single row. */
    val group: String = id,
    /** The track's name on its server row: "Phụ đề", "Lồng tiếng", "Softsub". */
    val variantLabel: String? = null,
    /** What the server offers apart from its audio — languages, speed, downloads — for the row's second line. */
    val traits: String? = null,
    /** Languages the language filter may match this entry on. */
    val languages: Set<String> = emptySet(),
    /** Tried for this episode and did not answer: still offered, drawn faded. */
    val faded: Boolean = false,
)

/** The Stream/Torrent filter. */
internal enum class SourceKindFilter { ALL, STREAM, TORRENT }

internal fun PlayerSourceOption.matches(kind: SourceKindFilter, audio: Category?, query: String): Boolean {
    if (kind == SourceKindFilter.STREAM && torrent) return false
    if (kind == SourceKindFilter.TORRENT && !torrent) return false
    if (audio != null && category != null && category != audio) return false
    val needle = query.trim()
    return needle.isEmpty() || label.contains(needle, ignoreCase = true) ||
        detail?.contains(needle, ignoreCase = true) == true
}

/**
 * Switching server without leaving the picture.
 *
 * The source list already exists on the watch screen, below the player — which meant that changing
 * a server mid-episode required backing out of fullscreen, finding the row, and going back in. That
 * is the one moment it is most likely to be wanted: a stream that has stalled or refused is exactly
 * when a viewer wants a different one, and the player is where they are standing when they find out.
 */
@Composable
internal fun PlayerSourcesSheet(
    onDismiss: () -> Unit,
    sources: List<PlayerSourceOption>,
    isLoading: Boolean = false,
    fullscreen: Boolean = false,
    playingCategory: Category? = sources.firstOrNull { it.selected && !it.release }?.category,
) {
    val state = rememberSourcePickerState()
    PlayerOptionsSheet(
        title = stringResource(R.string.watch_b_sources),
        paneTitle = stringResource(R.string.watch_b_video_sources),
        closeDescription = stringResource(R.string.watch_b_close_sources),
        onDismiss = onDismiss,
        fullscreen = fullscreen,
        // Pinned, so the filters stay in reach while forty servers scroll under them.
        pinned = if (sources.size > 4) {
            { SourcePickerFilters(state, sources, checking = isLoading, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)) }
        } else {
            null
        },
    ) {
        if (sources.isEmpty()) {
            MidnightInlineNotice(
                if (isLoading) {
                    stringResource(R.string.watch_b_looking_for_servers)
                } else {
                    stringResource(R.string.watch_b_no_other_server)
                },
            )
            return@PlayerOptionsSheet
        }
        SourcePickerRows(sources, state, playingCategory, onPicked = onDismiss)
        if (isLoading) MidnightHelper(stringResource(R.string.watch_b_still_checking_servers))
    }
}

/**
 * How a player's own control row opens the server picker, which the screen above it owns.
 *
 * A composition local rather than a parameter, and deliberately so: [EmbedWebView] already takes
 * thirty-five arguments, and adding a thirty-sixth pushed the method Compose generates for it past
 * what ART's verifier will accept — the class was rejected outright at class-load with a
 * `VerifyError` naming a register, and the embed player took the whole app down with it on the
 * first episode that resolved to an embed. Nothing about the feature needs a parameter: there is
 * exactly one picker on screen and every player inside it wants the same one.
 */
val LocalPlayerSourcePicker = androidx.compose.runtime.compositionLocalOf<(() -> Unit)?> { null }

/** The episode's download control as the player's own row draws it. */
class PlayerDownloadAction(val downloaded: Boolean, val onClick: () -> Unit)

/**
 * How a television player's control row offers the episode's download, which the screen above it
 * owns — a local for the same reason as [LocalPlayerSourcePicker]. On television the Watch route
 * *is* the player, so the summary under it that holds the download button on a phone is never on
 * screen; without this the row is the only way in and TV had no download at all. Null while the
 * episode has nothing to download.
 */
val LocalPlayerDownload = androidx.compose.runtime.compositionLocalOf<PlayerDownloadAction?> { null }
