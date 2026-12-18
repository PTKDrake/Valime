package com.ptkdrake.valime.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.ptkdrake.valime.data.AppGraph
import com.ptkdrake.valime.data.auth.AccountService
import com.ptkdrake.valime.data.library.LibraryStore
import com.ptkdrake.valime.diagnostics.DiagnosticsLog
import com.ptkdrake.valime.errors.ValimeError
import com.ptkdrake.valime.errors.toFailure
import com.ptkdrake.valime.ui.dialogs.MidnightDialogFooter
import com.ptkdrake.valime.ui.dialogs.MidnightDialogHost
import com.ptkdrake.valime.ui.dialogs.MidnightHelper
import com.ptkdrake.valime.ui.dialogs.MidnightInlineNotice
import com.ptkdrake.valime.ui.dialogs.MidnightMediaHeader
import com.ptkdrake.valime.ui.dialogs.MidnightNoticeTone
import com.ptkdrake.valime.ui.dialogs.MidnightStatusRow
import kotlinx.coroutines.launch
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.ptkdrake.valime.R

internal data class AnimeListStatusOption(
    val status: String,
    val label: String,
    @StringRes val labelRes: Int,
)

/** The five standard destinations shown by both AniList and MyAnimeList. */
internal val animeListStatusOptions = listOf(
    AnimeListStatusOption("CURRENT", "Watching", R.string.shell_status_watching),
    AnimeListStatusOption("PLANNING", "Plan to Watch", R.string.shell_status_plan_to_watch_title),
    AnimeListStatusOption("COMPLETED", "Completed", R.string.shell_status_completed),
    AnimeListStatusOption("PAUSED", "On-Hold", R.string.shell_status_on_hold),
    AnimeListStatusOption("DROPPED", "Dropped", R.string.shell_status_dropped),
)

/**
 * Player-facing list picker shared by phone, tablet, and TV.
 *
 * AniList and MAL both use the canonical status keys above inside the app. The repository maps
 * them to the active service's API vocabulary and verifies MAL's returned status before this
 * dialog updates local UI state.
 *
 * Presentation is the shared status list (design/midnight-anime/design.md §14, §44): neutral rows
 * with one violet rail on the stored value, rather than a grid of coloured cards that gave every
 * status its own accent and made the current one no louder than the rest.
 */
@Composable
fun AnimeListStatusDialog(
    anilistId: Int,
    title: String,
    episodeLabel: String?,
    onDismiss: () -> Unit,
    artworkUrl: String? = null,
    onStatusUpdated: (String) -> Unit = {},
) {
    val service = AccountService.active
    val remoteStatuses by LibraryStore.remoteStatuses.collectAsState()
    val currentStatus = remoteStatuses[anilistId]
    val scope = rememberCoroutineScope()
    var busyStatus by remember(anilistId) { mutableStateOf<String?>(null) }
    var errorMessage by remember(anilistId) { mutableStateOf<String?>(null) }

    fun selectStatus(status: String) {
        if (service == null || busyStatus != null || status == currentStatus) return
        busyStatus = status
        errorMessage = null
        DiagnosticsLog.event(
            "Player list status requested service=${service.label} id=$anilistId status=$status",
        )
        scope.launch {
            runCatching { AppGraph.repository.updateAnimeListStatus(anilistId, status) }
                .onSuccess {
                    LibraryStore.updateRemoteStatus(anilistId, status)
                    if (status != "CURRENT" && status != "REPEATING") {
                        LibraryStore.removeHistory(anilistId, dismissRemoteSeed = true)
                    }
                    LibraryStore.refreshRemoteLibrary(force = true)
                    DiagnosticsLog.event(
                        "Player list status confirmed service=${service.label} id=$anilistId status=$status",
                    )
                    onStatusUpdated(status)
                    onDismiss()
                }
                .onFailure { error ->
                    errorMessage = error.toFailure(
                        ValimeError.ACCOUNT_LIST_UPDATE_FAILED,
                        service.label,
                        attributes = mapOf(
                            "from" to "player",
                            "service" to service.name,
                            "anilistId" to anilistId,
                            "status" to status,
                        ),
                    ).withCode()
                    busyStatus = null
                }
        }
    }

    MidnightDialogHost(
        onDismiss = onDismiss,
        // A status change is a network call; dismissing mid-flight would leave the viewer unsure
        // whether it landed.
        canDismiss = busyStatus == null,
        header = { showClose ->
            MidnightMediaHeader(
                kicker = stringResource(R.string.shell_my_list_kicker),
                title = title,
                metadata = episodeLabel,
                artworkUrl = artworkUrl,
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
        if (service == null) {
            MidnightInlineNotice(
                stringResource(R.string.shell_sign_in_to_keep_list),
            )
            return@MidnightDialogHost
        }
        MidnightHelper(stringResource(R.string.shell_syncing_with_service, service.label))
        // Nothing stored yet means no row to open the cursor on, and a dialog with the cursor
        // nowhere is one a remote cannot move inside; the first option stands in.
        val cursorStatus = currentStatus ?: animeListStatusOptions.first().status
        animeListStatusOptions.forEach { option ->
            MidnightStatusRow(
                label = stringResource(option.labelRes),
                selected = option.status == currentStatus,
                busy = option.status == busyStatus,
                // The current status stays enabled so the D-pad cursor can start on it (§31);
                // choosing it again is a no-op rather than a wasted network call.
                enabled = busyStatus == null,
                destructive = option.status == "DROPPED",
                claimInitialFocus = option.status == cursorStatus,
                icon = listDestinations.firstOrNull { it.status == option.status }?.icon,
                onSelect = { selectStatus(option.status) },
            )
        }
        errorMessage?.let { message ->
            MidnightInlineNotice(message, tone = MidnightNoticeTone.ERROR)
        }
    }
}
