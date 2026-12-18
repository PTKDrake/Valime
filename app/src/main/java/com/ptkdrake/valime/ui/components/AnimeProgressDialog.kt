package com.ptkdrake.valime.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.ptkdrake.valime.data.AnimeListProgress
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
import com.ptkdrake.valime.ui.dialogs.MidnightStepperRow
import com.ptkdrake.valime.ui.rethrowIfCancellation
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ptkdrake.valime.R

/**
 * The number of episodes watched for one title, set by hand on the signed-in AniList or MyAnimeList
 * account — lower as well as higher.
 *
 * Unlike [AnimeScoreDialog] this is a stepper with a Save, not one row per value: a count can run to
 * hundreds, and a stepper that wrote on every nudge would send a dozen writes to reach episode 12.
 * Nothing is sent until Save. "By ten" is there because a remote has no keyboard worth typing on.
 *
 * The count is read live from the account when the sheet opens rather than from the library
 * snapshot, which only keeps counts for Watching. Only offered for a title already on the account.
 */
@Composable
internal fun AnimeProgressDialog(
    anilistId: Int,
    title: String,
    cover: String?,
    service: AccountService,
    onDismiss: () -> Unit,
    kicker: String = stringResource(R.string.shell_episodes_watched),
) {
    val scope = rememberCoroutineScope()
    var loaded by remember(anilistId) { mutableStateOf<AnimeListProgress?>(null) }
    var loading by remember(anilistId) { mutableStateOf(true) }
    var count by remember(anilistId) { mutableStateOf(0) }
    var saving by remember(anilistId) { mutableStateOf(false) }
    var errorMessage by remember(anilistId) { mutableStateOf<String?>(null) }
    val res = LocalResources.current

    LaunchedEffect(anilistId, service) {
        loading = true
        runCatching { AppGraph.repository.animeListProgress(anilistId) }
            .onSuccess { progress ->
                loaded = progress
                count = progress?.progress ?: 0
                if (progress == null) {
                    errorMessage = res.getString(R.string.shell_not_on_service_list, service.label)
                }
            }
            .onFailure { error ->
                error.rethrowIfCancellation()
                errorMessage = error.toFailure(
                    ValimeError.ACCOUNT_PROGRESS_UPDATE_FAILED,
                    service.label,
                    attributes = mapOf("service" to service.name, "anilistId" to anilistId, "stage" to "read"),
                ).withCode()
            }
        loading = false
    }

    val max = loaded?.maxEpisodes
    val ready = !loading && loaded != null
    val busy = loading || saving

    fun nudge(by: Int) {
        val next = (count + by).coerceAtLeast(0)
        count = max?.let { next.coerceAtMost(it) } ?: next
    }

    fun save() {
        val current = loaded ?: return
        if (busy) return
        if (count == current.progress) {
            onDismiss()
            return
        }
        saving = true
        errorMessage = null
        DiagnosticsLog.event(
            "List episode count requested service=${service.label} id=$anilistId " +
                "from=${current.progress} to=$count",
        )
        scope.launch {
            runCatching { AppGraph.repository.setAnimeListProgress(anilistId, count) }
                .onSuccess {
                    // The library's Continue Watching rows follow the account's count on the next
                    // read, forwards only; a lowered count leaves this device's own row alone.
                    LibraryStore.refreshRemoteLibrary(force = true)
                    onDismiss()
                }
                .onFailure { error ->
                    error.rethrowIfCancellation()
                    errorMessage = error.toFailure(
                        ValimeError.ACCOUNT_PROGRESS_UPDATE_FAILED,
                        service.label,
                        attributes = mapOf(
                            "service" to service.name,
                            "anilistId" to anilistId,
                            "progress" to count,
                        ),
                    ).withCode()
                    saving = false
                }
        }
    }

    MidnightDialogHost(
        onDismiss = onDismiss,
        // A network write; closing mid-flight would leave the viewer unsure it landed.
        canDismiss = !saving,
        header = { showClose ->
            MidnightMediaHeader(
                kicker = kicker,
                title = title,
                metadata = when {
                    loading -> stringResource(R.string.shell_reading_service, service.label)
                    loaded == null -> null
                    else -> stringResource(R.string.shell_watched_on_service, loaded?.progress ?: 0, service.label)
                },
                artworkUrl = cover,
                onDismiss = onDismiss.takeIf { showClose && !saving },
            )
        },
        footer = {
            MidnightDialogFooter(
                quietText = stringResource(R.string.shell_cancel),
                onQuiet = onDismiss,
                enabled = !saving,
            )
        },
    ) {
        if (ready) {
            MidnightHelper(stringResource(R.string.shell_set_count_help, service.label))
            MidnightStepperRow(
                label = stringResource(R.string.shell_episodes_watched),
                value = max?.let { "$count / $it" } ?: count.toString(),
                onDecrease = { nudge(-1) },
                onIncrease = { nudge(1) },
                decreaseEnabled = !busy && count > 0,
                increaseEnabled = !busy && (max == null || count < max),
            )
            MidnightStepperRow(
                label = stringResource(R.string.shell_by_ten),
                value = "",
                onDecrease = { nudge(-10) },
                onIncrease = { nudge(10) },
                decreaseLabel = "−10",
                increaseLabel = "+10",
                decreaseEnabled = !busy && count > 0,
                increaseEnabled = !busy && (max == null || count < max),
            )
            // The cursor opens on Save, so a remote that only wanted to look can Back out, and one
            // that nudged the stepper is one Down away from sending it.
            MidnightStatusRow(
                label = if (count == loaded?.progress) stringResource(R.string.shell_no_change) else pluralStringResource(R.plurals.shell_save_n_episodes, count, count),
                subtitle = stringResource(R.string.shell_sent_to_service_list, service.label),
                selected = false,
                busy = saving,
                enabled = !busy,
                claimInitialFocus = true,
                onSelect = ::save,
            )
        }
        errorMessage?.let { message ->
            MidnightInlineNotice(message, tone = MidnightNoticeTone.ERROR)
        }
    }
}
