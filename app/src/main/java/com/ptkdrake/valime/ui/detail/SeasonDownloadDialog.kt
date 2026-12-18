package com.ptkdrake.valime.ui.detail

import android.text.format.Formatter
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ptkdrake.valime.data.model.EpisodeItem
import com.ptkdrake.valime.data.model.Category
import com.ptkdrake.valime.data.model.SourceVariant
import com.ptkdrake.valime.data.ProviderCatalog
import com.ptkdrake.valime.data.settings.DEFAULT_PREFERRED_PROVIDER
import com.ptkdrake.valime.data.settings.DownloadDestination
import com.ptkdrake.valime.data.settings.DownloadQuality
import com.ptkdrake.valime.data.settings.SettingsStore
import com.ptkdrake.valime.playback.BatchQualityCheck
import com.ptkdrake.valime.playback.DownloadLocations
import com.ptkdrake.valime.playback.DownloadStorage
import com.ptkdrake.valime.playback.HardSubDownloads
import com.ptkdrake.valime.ui.adaptive.LocalAppDeviceProfile
import com.ptkdrake.valime.ui.dialogs.MidnightDialogFooter
import com.ptkdrake.valime.ui.dialogs.MidnightChoicePicker
import com.ptkdrake.valime.ui.dialogs.MidnightSettingRow
import com.ptkdrake.valime.ui.dialogs.MidnightDialogHost
import com.ptkdrake.valime.ui.dialogs.MidnightHelper
import com.ptkdrake.valime.ui.dialogs.MidnightInlineNotice
import com.ptkdrake.valime.ui.dialogs.MidnightMediaHeader
import com.ptkdrake.valime.ui.dialogs.MidnightNoticeTone
import com.ptkdrake.valime.ui.dialogs.MidnightPrimaryButton
import com.ptkdrake.valime.ui.dialogs.MidnightSelectionRow
import com.ptkdrake.valime.ui.dialogs.MidnightSectionLabel
import com.ptkdrake.valime.ui.dialogs.MidnightSettingSwitchRow
import com.ptkdrake.valime.ui.dialogs.MidnightStorageStrip
import com.ptkdrake.valime.ui.dialogs.MidnightUnderlineSelector
import com.ptkdrake.valime.ui.watch.DownloadSpaceVolume
import com.ptkdrake.valime.ui.watch.LIBRARY_CACHE_VOLUME_LABEL
import com.ptkdrake.valime.ui.watch.downloadSpacePlan
import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ptkdrake.valime.R

/**
 * Which subtitle shape a batch asks its server for.
 *
 * [choice] is what the viewer picked, and it is deliberately allowed to go stale: changing the
 * server or the audio changes what is on offer, and a soft sub carried over to a hard-sub-only
 * server would be a request nothing can answer. Falling back to the server's own first published
 * shape is what the queue did implicitly before there was anything to pick.
 */
internal fun effectiveDownloadVariant(
    choice: SourceVariant?,
    options: List<SourceVariant>,
    category: Category,
    /** "Hard subs only" outranks [choice]: a server's hard sub is asked for whenever it has one. */
    hardSubsOnly: Boolean = false,
): SourceVariant = SourceVariant.HARD_SUB.takeIf {
    HardSubDownloads.appliesTo(hardSubsOnly, category) && it in options
}
    ?: choice?.takeIf { it in options }
    ?: options.firstOrNull()
    ?: SourceVariant.defaultFor(category)

/**
 * "Download these episodes" for the detail page's episode list.
 *
 * Deliberately scoped to what the list is currently showing rather than to the season as a whole.
 * This app models One Piece as one season of over a thousand episodes, so a literal "download the
 * season" is a single tap worth hundreds of gigabytes and hours of provider requests — nothing a
 * viewer can supervise, and nothing most devices can hold. The range picker already chunks a long
 * runner into hundreds, and a filtered list is an even smaller deliberate selection; taking the
 * scope from the screen keeps "all" bounded by construction and keeps it meaning what it looks
 * like it means.
 *
 * A batch has no resolved stream to describe and no per-download destination override — where the
 * selected episodes land is whatever the viewer set in Settings, which the dialog states rather
 * than asks.
 */
@Composable
internal fun SeasonDownloadDialog(
    seriesTitle: String,
    /** What "all" covers, e.g. "Season 2 · episodes 1–100" — shown so the scope is never implicit. */
    scopeLabel: String,
    artworkUrl: String?,
    episodes: List<EpisodeItem>,
    selectedEpisodeIds: Set<String>,
    skipFillers: Boolean,
    alreadyHeldCount: Int,
    category: Category,
    onCategoryChange: (Category) -> Unit,
    preferredProvider: String,
    onProviderChange: (String) -> Unit,
    /** The subtitle shape to ask that server for; only ever offered when it publishes more than one. */
    variant: SourceVariant,
    variantOptions: List<SourceVariant>,
    onVariantChange: (SourceVariant) -> Unit,
    /** Only servers with the subtitles burned in; remembered in Settings. See [HardSubDownloads]. */
    hardSubsOnly: Boolean,
    onHardSubsOnlyChange: (Boolean) -> Unit,
    quality: DownloadQuality,
    onQualityChange: (DownloadQuality) -> Unit,
    /** What the chosen server really offers for a sample episode; null when there is nothing to check. */
    qualityCheck: BatchQualityCheck?,
    /** Makes another server the batch's first choice — the check's suggestion. */
    onUseProvider: (String) -> Unit,
    /** Whether each episode may move to another server when its own would exceed [quality]. */
    matchQuality: Boolean,
    onMatchQualityChange: (Boolean) -> Unit,
    onEpisodeSelected: (EpisodeItem, Boolean) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onSkipFillersChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    var serverPickerVisible by remember { mutableStateOf(false) }
    val hideAdult by SettingsStore.hideAdultContent.collectAsState()
    val disabledProviders by SettingsStore.disabledProviders.collectAsState()
    val hardSubFilter = HardSubDownloads.appliesTo(hardSubsOnly, category)
    val servers = remember(hideAdult, disabledProviders, hardSubFilter) {
        listOf(DEFAULT_PREFERRED_PROVIDER) + ProviderCatalog.enabledProviders(
            ProviderCatalog.selectableProviders(hideAdult), disabledProviders,
        ).filter(ProviderCatalog::supportsOfflineDownload)
            // A soft-sub-only server as first choice would be turned away on every episode.
            .filter { !hardSubFilter || HardSubDownloads.mayOffer(it) }
    }
    val autoLabel = stringResource(R.string.browse_dl_auto)
    val serverLabel: (String) -> String = {
        if (it == DEFAULT_PREFERRED_PROVIDER) autoLabel else ProviderCatalog.label(it)
    }
    if (serverPickerVisible) {
        MidnightChoicePicker(
            kicker = stringResource(R.string.browse_dl_kicker),
            title = stringResource(R.string.browse_dl_first_choice_server),
            options = servers,
            selected = preferredProvider,
            label = serverLabel,
            onSelect = onProviderChange,
            onDismiss = { serverPickerVisible = false },
            explanation = stringResource(R.string.browse_dl_first_choice_explanation),
        )
        return
    }
    val context = LocalContext.current
    val res = LocalResources.current
    val device = LocalAppDeviceProfile.current
    val downloadDestination by SettingsStore.downloadDestination.collectAsState()
    // Measured on the volume the episodes are actually going to, which is not the one the app runs
    // from. This dialog used to stat `filesDir` and call the answer the free space: a phone with
    // 4.5 GB internal and a far larger memory card selected was told a 27-episode season was "4 GB
    // short" and had the button disabled, while the same season at a lower resolution squeezed past
    // the internal figure and then downloaded to the card exactly as asked.
    val saveLocation = remember(context) { DownloadLocations.current(context) }
    val libraryFreeBytes = remember(context) { DownloadStorage.freeBytes(context) }
    val deviceFreeBytes = remember(saveLocation) {
        DownloadLocations.freeBytes(context, saveLocation)
    }
    val deviceSharesLibraryVolume = remember(saveLocation) {
        DownloadLocations.sharesVolume(context, saveLocation, context.filesDir)
    }
    val locationLabel = remember(saveLocation) { DownloadLocations.label(context, saveLocation) }
    val volumeLabel = remember(saveLocation) { DownloadLocations.volumeLabel(context, saveLocation) }
    // Recomputed per chosen resolution: the estimate, and therefore the warning, depends on it.
    val perEpisodeBytes = remember(quality) { DownloadStorage.estimatedEpisodeBytes(quality.maxHeight) }
    val selected = selectedDownloadEpisodes(episodes, selectedEpisodeIds, skipFillers)
    val count = selected.size
    val fillerCount = episodes.count(EpisodeItem::filler)
    val selectableCount = episodes.size - if (skipFillers) fillerCount else 0
    val allSelected = selectableCount > 0 && count == selectableCount
    val estimatedBytes = perEpisodeBytes * count
    val space = downloadSpacePlan(
        episodeCount = count,
        perEpisodeBytes = perEpisodeBytes,
        keepsLibraryCopy = downloadDestination.includesApp,
        savesToDevice = downloadDestination.includesDevice,
        libraryFreeBytes = libraryFreeBytes,
        deviceFreeBytes = deviceFreeBytes,
        deviceVolumeLabel = volumeLabel,
        deviceSharesLibraryVolume = deviceSharesLibraryVolume,
        headroomBytes = DownloadStorage.HEADROOM_BYTES,
    )
    val wontFit = space.wontFit
    val tight = space.tight
    /** Null when one volume holds everything, so the gauge has no second disk to distinguish it from. */
    val gaugeVolume = space.volumeLabel

    MidnightDialogHost(
        onDismiss = onDismiss,
        header = { showClose ->
            MidnightMediaHeader(
                kicker = stringResource(R.string.browse_dl_kicker),
                title = seriesTitle,
                metadata = scopeLabel,
                artworkUrl = artworkUrl,
                onDismiss = onDismiss.takeIf { showClose },
            )
        },
        footer = {
            MidnightPrimaryButton(
                text = when {
                    wontFit -> stringResource(R.string.browse_dl_not_enough_space)
                    tight -> stringResource(R.string.browse_dl_download_anyway)
                    else -> pluralStringResource(R.plurals.browse_dl_download_count, count, count)
                },
                enabled = count > 0 && !wontFit,
                onClick = onConfirm,
                modifier = Modifier.padding(top = 16.dp),
            )
            MidnightDialogFooter(quietText = stringResource(R.string.browse_cancel), onQuiet = onDismiss)
        },
    ) {
        MidnightSectionLabel(stringResource(R.string.browse_dl_audio))
        MidnightUnderlineSelector(
            options = listOf(Category.SUB, Category.DUB),
            selected = category,
            onSelect = onCategoryChange,
            tabLabel = { if (it == Category.DUB) res.getString(R.string.browse_detail_dub) else res.getString(R.string.browse_dl_sub) },
        )
        MidnightSettingRow(
            title = stringResource(R.string.browse_dl_first_choice_server),
            value = serverLabel(preferredProvider),
            onClick = { serverPickerVisible = true },
        )
        MidnightHelper(stringResource(R.string.browse_dl_server_helper))

        // Dub has no subtitles to burn in, so the switch would be a control that does nothing.
        if (category == Category.SUB) {
            MidnightSettingSwitchRow(
                title = stringResource(R.string.browse_dl_hard_subs_only),
                description = stringResource(R.string.browse_dl_hard_subs_only_desc),
                checked = hardSubsOnly,
                onCheckedChange = onHardSubsOnlyChange,
            )
        }

        // Only bonk and twin publish both today, and a single-shape server has nothing to ask. A
        // selector showing one option would be a control that cannot be wrong and cannot be used.
        // With "Hard subs only" on there is nothing left to choose either.
        if (variantOptions.size > 1 && !hardSubFilter) {
            MidnightSectionLabel(stringResource(R.string.browse_dl_subtitles))
            MidnightUnderlineSelector(
                options = variantOptions,
                selected = variant,
                onSelect = onVariantChange,
                tabLabel = { it.label },
            )
            MidnightHelper(
                stringResource(R.string.browse_dl_variant_helper),
            )
        }

        if (episodes.isEmpty()) {
            MidnightInlineNotice(
                stringResource(R.string.browse_dl_all_already_saved),
                tone = MidnightNoticeTone.SUCCESS,
            )
            return@MidnightDialogHost
        }

        MidnightSectionLabel(stringResource(R.string.browse_dl_quality))
        MidnightUnderlineSelector(
            options = DownloadQuality.entries,
            selected = quality,
            onSelect = onQualityChange,
            tabLabel = { if (it == DownloadQuality.BEST) res.getString(R.string.browse_dl_best) else it.label },
        )
        MidnightHelper(stringResource(R.string.browse_dl_quality_helper))
        // Most servers publish one rendition, and a ceiling can do nothing with one: asking such a
        // server for 480p downloads its 1080p. Said here, before the download, because afterwards
        // it reads as the setting being ignored.
        when (qualityCheck) {
            null, BatchQualityCheck.Unknown -> Unit
            BatchQualityCheck.Checking -> MidnightSettingRow(
                title = stringResource(R.string.browse_dl_checking_server),
                busy = true,
            )
            is BatchQualityCheck.Fits -> MidnightHelper(
                stringResource(R.string.browse_dl_fits, serverLabel(qualityCheck.provider), qualityCheck.height),
            )
            is BatchQualityCheck.Misses -> {
                val ladder = qualityCheck.offered.joinToString(" / ") { "${it}p" }
                MidnightInlineNotice(
                    if (qualityCheck.offered.size == 1) {
                        stringResource(
                            R.string.browse_dl_misses_single,
                            serverLabel(qualityCheck.provider),
                            ladder,
                            qualityCheck.episodeLabel,
                        )
                    } else {
                        stringResource(
                            R.string.browse_dl_misses_many,
                            serverLabel(qualityCheck.provider),
                            ladder,
                            qualityCheck.episodeLabel,
                            quality.label,
                            qualityCheck.delivered,
                        )
                    },
                    tone = MidnightNoticeTone.WARNING,
                )
                val alternative = qualityCheck.alternative
                when {
                    alternative != null -> MidnightSettingRow(
                        title = stringResource(R.string.browse_dl_use_instead, serverLabel(alternative.provider)),
                        description = stringResource(R.string.browse_dl_has_for_episode, alternative.height, qualityCheck.episodeLabel),
                        value = stringResource(R.string.browse_dl_switch),
                        onClick = { onUseProvider(alternative.provider) },
                    )
                    qualityCheck.searching -> MidnightSettingRow(
                        title = stringResource(R.string.browse_dl_looking_for_server, quality.label),
                        busy = true,
                    )
                    else -> MidnightHelper(
                        stringResource(R.string.browse_dl_no_other_server, quality.label),
                    )
                }
            }
        }
        if (quality != DownloadQuality.BEST) {
            MidnightSettingSwitchRow(
                title = stringResource(R.string.browse_dl_switch_per_episode),
                description = stringResource(R.string.browse_dl_switch_per_episode_desc, quality.label),
                checked = matchQuality,
                onCheckedChange = onMatchQualityChange,
            )
        }

        MidnightSectionLabel(stringResource(R.string.browse_dl_choose_episodes))
        MidnightSettingSwitchRow(
            title = stringResource(R.string.browse_dl_skip_filler),
            description = if (fillerCount == 0) {
                stringResource(R.string.browse_dl_no_filler)
            } else {
                pluralStringResource(R.plurals.browse_dl_marked_filler, fillerCount, fillerCount)
            },
            checked = skipFillers,
            enabled = fillerCount > 0,
            onCheckedChange = onSkipFillersChange,
        )
        MidnightSelectionRow(
            title = if (selectableCount == 1) {
                stringResource(R.string.browse_dl_select_the_episode)
            } else {
                pluralStringResource(R.plurals.browse_dl_select_all_available, selectableCount, selectableCount)
            },
            subtitle = if (allSelected) stringResource(R.string.browse_dl_clear_selection) else stringResource(R.string.browse_dl_include_every),
            selected = allSelected,
            onSelectedChange = onSelectAll,
            claimInitialFocus = false,
        )
        episodes.forEach { episode ->
            val skipped = skipFillers && episode.filler
            val subtitle = listOfNotNull(
                episode.distinctTitle,
                when {
                    skipped -> stringResource(R.string.browse_dl_filler_skipped)
                    episode.filler -> stringResource(R.string.browse_tv_filler)
                    else -> null
                },
            ).joinToString(" · ").takeIf(String::isNotEmpty)
            MidnightSelectionRow(
                title = stringResource(R.string.browse_episode_label, episode.displayNumber),
                subtitle = subtitle,
                selected = !skipped && episode.pipeId in selectedEpisodeIds,
                enabled = !skipped,
                onSelectedChange = { checked -> onEpisodeSelected(episode, checked) },
                trailing = Formatter.formatShortFileSize(context, perEpisodeBytes),
                claimInitialFocus = false,
            )
        }
        if (count == 0) {
            MidnightInlineNotice(
                stringResource(R.string.browse_dl_choose_at_least_one),
                tone = MidnightNoticeTone.WARNING,
            )
        }
        // Otherwise a season half in the library reads as a wrong count rather than as the skip
        // it is, and the viewer goes looking for the missing episodes.
        if (alreadyHeldCount > 0) {
            MidnightHelper(
                pluralStringResource(R.plurals.browse_dl_already_saved_skipped, alreadyHeldCount, alreadyHeldCount),
            )
        } else {
            MidnightHelper(stringResource(R.string.browse_dl_fetched_one_at_a_time))
        }

        MidnightSectionLabel(stringResource(R.string.browse_dl_storage))
        MidnightStorageStrip(
            sizeLabel = stringResource(R.string.browse_dl_size_estimate, Formatter.formatShortFileSize(context, estimatedBytes)),
            noteLabel = pluralStringResource(R.plurals.browse_episodes_count, count, count),
            freeLabel = when {
                space.freeBytes <= 0L -> stringResource(R.string.browse_dl_free_unreadable)
                // Named whenever a second volume is in play, so a figure that does not match the
                // one the viewer has in mind is at least attributable to a disk.
                gaugeVolume != null ->
                    stringResource(R.string.browse_dl_free_on, Formatter.formatShortFileSize(context, space.freeBytes), gaugeVolume)
                else -> stringResource(R.string.browse_dl_free, Formatter.formatShortFileSize(context, space.freeBytes))
            },
            afterLabel = when {
                wontFit -> stringResource(
                    R.string.browse_dl_short,
                    Formatter.formatShortFileSize(context, space.neededBytes - space.freeBytes),
                )
                space.freeBytes > 0L -> stringResource(
                    R.string.browse_dl_after,
                    Formatter.formatShortFileSize(context, (space.freeBytes - space.neededBytes).coerceAtLeast(0L)),
                )
                else -> ""
            },
            fillFraction = if (space.freeBytes > 0L) {
                space.neededBytes.toFloat() / space.freeBytes
            } else {
                0f
            },
            blocked = wontFit,
        )
        // A stick has a few GB total, so the count is a genuinely useful number there; on a
        // phone with 200 GB free it would just be noise.
        if (device.isTv && space.freeBytes > 0L && !wontFit) {
            MidnightHelper(
                (space.freeBytes / perEpisodeBytes.coerceAtLeast(1L)).toInt().let { room ->
                    pluralStringResource(R.plurals.browse_dl_room_for_about, room, room)
                },
            )
        }
        when {
            wontFit -> MidnightInlineNotice(
                when (space.volume) {
                    DownloadSpaceVolume.ONLY ->
                        stringResource(R.string.browse_dl_not_enough_room)
                    DownloadSpaceVolume.SAVE_LOCATION ->
                        stringResource(R.string.browse_dl_not_enough_room_on, volumeLabel)
                    // Otherwise a download bound for a card is refused over the phone's storage
                    // with nothing on screen to say why the phone has anything to do with it.
                    DownloadSpaceVolume.LIBRARY_CACHE ->
                        stringResource(R.string.browse_dl_not_enough_room_cache, LIBRARY_CACHE_VOLUME_LABEL, locationLabel)
                },
                tone = MidnightNoticeTone.ERROR,
            )
            tight -> MidnightInlineNotice(
                if (gaugeVolume != null) {
                    stringResource(R.string.browse_dl_volume_nearly_full, gaugeVolume.replaceFirstChar(Char::uppercase))
                } else {
                    stringResource(R.string.browse_dl_storage_nearly_full)
                },
                tone = MidnightNoticeTone.WARNING,
            )
        }
        // A batch follows the destination preference like any other download — the export runs per
        // episode once its download finishes, which needs no resolved stream up front. Still worth
        // stating: this dialog has no destination control of its own, so the setting decides, and
        // the difference is a viewer finding Downloads/Valime full or empty an hour later.
        MidnightInlineNotice(
            when (downloadDestination) {
                DownloadDestination.APP_ONLY -> stringResource(R.string.browse_dl_dest_app)
                DownloadDestination.DEVICE_ONLY -> stringResource(R.string.browse_dl_dest_device, locationLabel)
                DownloadDestination.BOTH ->
                    stringResource(R.string.browse_dl_dest_both, locationLabel)
            },
        )
    }
}

/**
 * What the dialog says "all" covers.
 *
 * Kept out of the composable so the wording is checkable without a UI test, and because getting it
 * wrong is the one way this feature can mislead: "all" over a filtered list and "all" over a
 * hundred-episode block are very different downloads.
 */
internal fun seasonDownloadScopeLabel(
    seasonLabel: String?,
    blockLabel: String?,
    filterQuery: String,
    shownCount: Int,
    /** The app-language wording; null keeps the English the tests pin. */
    res: Resources? = null,
): String {
    val trimmed = filterQuery.trim()
    val episodesText = res?.getQuantityString(R.plurals.browse_episodes_count, shownCount, shownCount)
        ?: "$shownCount episodes"
    if (trimmed.isNotEmpty()) {
        return res?.getString(R.string.browse_dl_scope_matching, trimmed, episodesText)
            ?: "Matching “$trimmed” · $shownCount episodes"
    }
    val extent = blockLabel?.let { res?.getString(R.string.browse_dl_scope_block, it) ?: "episodes $it" } ?: episodesText
    return listOfNotNull(seasonLabel, extent).joinToString(" · ")
}

/** Applies explicit picks and the filler rule without changing the list's episode order. */
internal fun selectedDownloadEpisodes(
    episodes: List<EpisodeItem>,
    selectedEpisodeIds: Set<String>,
    skipFillers: Boolean,
): List<EpisodeItem> = episodes.filter { episode ->
    episode.pipeId in selectedEpisodeIds && (!skipFillers || !episode.filler)
}
