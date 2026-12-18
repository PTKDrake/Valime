package com.ptkdrake.valime.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Replay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.ptkdrake.valime.data.AppGraph
import com.ptkdrake.valime.data.auth.AccountService
import com.ptkdrake.valime.data.library.HistoryEntry
import com.ptkdrake.valime.data.library.LibraryStore
import com.ptkdrake.valime.errors.ValimeError
import com.ptkdrake.valime.errors.toFailure
import com.ptkdrake.valime.ui.dialogs.MidnightDialogFooter
import com.ptkdrake.valime.ui.dialogs.MidnightDialogHost
import com.ptkdrake.valime.ui.dialogs.MidnightSectionLabel
import com.ptkdrake.valime.ui.dialogs.MidnightSettingRow
import com.ptkdrake.valime.ui.dialogs.midnightInitialFocus
import com.ptkdrake.valime.ui.dialogs.MidnightInlineNotice
import com.ptkdrake.valime.ui.dialogs.MidnightMediaHeader
import com.ptkdrake.valime.ui.dialogs.MidnightNoticeTone
import com.ptkdrake.valime.ui.dialogs.MidnightStatusRow
import kotlinx.coroutines.launch
import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.ptkdrake.valime.R

internal data class ListDestination(
    val status: String,
    val label: String,
    val icon: ImageVector,
    /** What the status means, for the one menu with the room to say it. */
    val hint: String,
    @StringRes val labelRes: Int,
    @StringRes val hintRes: Int,
)

/** Shared with [AnimeListActionsDialog] so every long-press menu offers the same destinations. */
internal val listDestinations = listOf(
    ListDestination("CURRENT", "Watching", Icons.Filled.PlayArrow, "Working through it now", R.string.shell_status_watching, R.string.shell_status_watching_hint),
    ListDestination("REPEATING", "Rewatching", Icons.Filled.Replay, "Seen it; going again", R.string.shell_status_rewatching, R.string.shell_status_rewatching_hint),
    ListDestination("PLANNING", "Plan to watch", Icons.Filled.BookmarkBorder, "Saved for later", R.string.shell_status_plan_to_watch, R.string.shell_status_plan_to_watch_hint),
    ListDestination("PAUSED", "Paused", Icons.Filled.PauseCircleOutline, "On hold for now", R.string.shell_status_paused, R.string.shell_status_paused_hint),
    ListDestination("COMPLETED", "Completed", Icons.Filled.CheckCircleOutline, "Finished every episode", R.string.shell_status_completed, R.string.shell_status_completed_hint),
    ListDestination("DROPPED", "Dropped", Icons.Filled.RemoveCircleOutline, "Given up on", R.string.shell_status_dropped, R.string.shell_status_dropped_hint),
)

/**
 * Long-press menu shared by Home and My List Continue Watching cards.
 *
 * Local removal deliberately leaves the remote list untouched. Moving to a non-watching status
 * updates the active account first, then removes the local row so a failed network call never
 * makes the UI claim that AniList or MAL was changed.
 *
 * The destinations are the same status list My List uses (§44), so the two workflows cannot drift
 * into two different-looking answers to the same question.
 */
@Composable
fun ContinueWatchingActionsDialog(
    entry: HistoryEntry,
    onDismiss: () -> Unit,
    onOpenDetails: () -> Unit,
) {
    val service = remember { AccountService.active }
    val remoteStatuses by LibraryStore.remoteStatuses.collectAsState()
    val currentStatus = remoteStatuses[entry.anilistId]
    val scope = rememberCoroutineScope()
    var busyStatus by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val res = LocalResources.current

    fun moveTo(status: String) {
        if (busyStatus != null || status == currentStatus) return
        busyStatus = status
        errorMessage = null
        scope.launch {
            runCatching { AppGraph.repository.updateAnimeListStatus(entry.anilistId, status) }
                .onSuccess {
                    LibraryStore.updateRemoteStatus(entry.anilistId, status)
                    if (status != "CURRENT" && status != "REPEATING") {
                        LibraryStore.removeHistory(entry.anilistId, dismissRemoteSeed = true)
                    }
                    LibraryStore.refreshRemoteLibrary(force = true)
                    onDismiss()
                }
                .onFailure { error ->
                    errorMessage = error.toFailure(
                        ValimeError.ACCOUNT_LIST_UPDATE_FAILED,
                        service?.label ?: res.getString(R.string.shell_your_list_fallback),
                        attributes = mapOf(
                            "from" to "continue_watching",
                            "service" to (service?.name ?: "none"),
                            "anilistId" to entry.anilistId,
                            "status" to status,
                        ),
                    ).withCode()
                    busyStatus = null
                }
        }
    }

    MidnightDialogHost(
        onDismiss = onDismiss,
        canDismiss = busyStatus == null,
        header = { showClose ->
            MidnightMediaHeader(
                kicker = stringResource(R.string.shell_continue_watching),
                title = entry.title,
                metadata = stringResource(R.string.shell_episode_n, entry.episodeNumber.toEpisodeLabel()),
                artworkUrl = entry.cover,
                onDismiss = onDismiss.takeIf { showClose && busyStatus == null },
            )
        },
        footer = {
            MidnightDialogFooter(
                quietText = stringResource(R.string.shell_close),
                onQuiet = onDismiss,
                enabled = busyStatus == null,
            )
        },
    ) {
        // Laid out as a Settings page: each action a row that says what it does, the list moves a
        // labelled section of their own. Details and Remove used to be two words in the footer,
        // beside a Close of the same weight, under a paragraph about signing in.
        MidnightSectionLabel(stringResource(R.string.shell_this_title))
        MidnightSettingRow(
            title = stringResource(R.string.shell_details),
            description = stringResource(R.string.shell_details_description),
            enabled = busyStatus == null,
            // The remote starts at the top, not on whichever list status happens to be current.
            modifier = Modifier.midnightInitialFocus(),
            onClick = {
                onOpenDetails()
                onDismiss()
            },
        )
        MidnightSettingRow(
            title = stringResource(R.string.shell_remove_from_continue_watching),
            description = service?.let { stringResource(R.string.shell_only_from_this_row_service, it.label) }
                ?: stringResource(R.string.shell_only_from_this_row),
            danger = true,
            enabled = busyStatus == null,
            onClick = {
                LibraryStore.removeHistory(entry.anilistId, dismissRemoteSeed = true)
                onDismiss()
            },
        )
        if (service == null) {
            MidnightSectionLabel(stringResource(R.string.shell_your_list))
            MidnightInlineNotice(stringResource(R.string.shell_sign_in_to_move_lists))
            return@MidnightDialogHost
        }
        MidnightSectionLabel(stringResource(R.string.shell_move_on_service, service.label))
        listDestinations.forEach { destination ->
            MidnightStatusRow(
                label = stringResource(destination.labelRes),
                subtitle = stringResource(destination.hintRes),
                selected = destination.status == currentStatus,
                busy = destination.status == busyStatus,
                enabled = busyStatus == null,
                destructive = destination.status == "DROPPED",
                icon = destination.icon,
                claimInitialFocus = false,
                onSelect = { moveTo(destination.status) },
            )
        }
        errorMessage?.let { message ->
            MidnightInlineNotice(message, tone = MidnightNoticeTone.ERROR)
        }
    }
}

/** Episode numbers are stored as doubles for the half-episode recaps; 12.0 should read as 12. */
private fun Double.toEpisodeLabel(): String =
    if (this % 1.0 == 0.0) toInt().toString() else toString()
