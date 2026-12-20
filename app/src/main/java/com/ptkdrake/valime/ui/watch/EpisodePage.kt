package com.ptkdrake.valime.ui.watch

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ptkdrake.valime.R
import com.ptkdrake.valime.data.library.LibraryStore
import com.ptkdrake.valime.data.settings.SettingsStore
import com.ptkdrake.valime.diagnostics.DiagnosticsLog
import com.ptkdrake.valime.ui.adaptive.LocalAppDeviceProfile
import com.ptkdrake.valime.ui.components.EpisodeArtwork
import com.ptkdrake.valime.ui.components.episodeArtworkImage
import com.ptkdrake.valime.ui.components.formatPlaybackPosition
import com.ptkdrake.valime.ui.detail.isMovieFormat
import com.ptkdrake.valime.ui.nav.ValimeLink

/**
 * The phone's page for one episode, shown before anything plays: what the episode is, and every
 * source it can play from. Picking a source, or Play for the one already chosen, opens the player
 * fullscreen; leaving the player comes back here.
 */
@Composable
internal fun MobileEpisodePage(
    data: WatchData,
    sourceOptions: List<PlayerSourceOption>,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onSelectEpisode: (Int) -> Unit,
    /** Title, score, synopsis, the series row and its save and download buttons. */
    summary: @Composable () -> Unit,
    /** Notices and download status that belong under the sources. */
    footer: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val pad = LocalAppDeviceProfile.current.pagePadding
    val isMovie = isMovieFormat(data.seriesFormat)
    val blurEpisodeImages by SettingsStore.blurEpisodeImages.collectAsState()
    val history by LibraryStore.history.collectAsState()
    val historyEntry = history.firstOrNull { it.anilistId == data.anilistId }
    val resumeMs = episodeResumePosition(
        entryEpisode = historyEntry?.episodeNumber,
        positionMs = historyEntry?.positionMs ?: 0L,
        durationMs = historyEntry?.durationMs ?: 0L,
        episode = data.current.number,
    )
    val pickerState = rememberSourcePickerState()
    var episodesOpen by rememberSaveable(data.anilistId) { mutableStateOf(false) }
    // A row plays what it names. The row already chosen has nothing to switch, so it only opens.
    val pageOptions = remember(sourceOptions, onPlay) {
        sourceOptions.map { option ->
            option.copy(
                onSelect = {
                    if (!option.selected) option.onSelect()
                    onPlay()
                },
            )
        }
    }
    val chosen = sourceOptions.firstOrNull { it.selected && it.release }
        ?: sourceOptions.firstOrNull { it.selected }
    val playingCategory = sourceOptions.firstOrNull { it.selected && !it.release }?.category
    val shareTitle = if (isMovie) {
        data.seriesTitle
    } else {
        "${data.seriesTitle} · " + stringResource(R.string.watch_a_episode_n, data.current.displayNumber)
    }
    val shareChooser = stringResource(R.string.watch_a_share_episode)

    Box(modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                EpisodeHero(
                    image = episodeArtworkImage(data.current.image, data.artworkUrl),
                    blurred = blurEpisodeImages && !isMovie,
                    onBack = onBack,
                    onShare = {
                        shareEpisodeLink(context, ValimeLink.Watch(data.anilistId, data.current.number), shareTitle, shareChooser)
                    },
                )
            }
            item { summary() }
            item {
                PlayButton(
                    label = when {
                        data.chosenStream == null && data.isResolving -> stringResource(R.string.watch_a_finding_source)
                        data.chosenStream == null -> stringResource(R.string.watch_a_no_playable_source)
                        resumeMs != null -> stringResource(R.string.shell_resume_at, formatPlaybackPosition(resumeMs))
                        else -> stringResource(R.string.watch_a_play)
                    },
                    busy = data.chosenStream == null && data.isResolving,
                    enabled = data.chosenStream != null,
                    sourceLabel = chosen?.let { option ->
                        listOfNotNull(option.label, option.variantLabel.takeIf { !option.release }).joinToString(" · ")
                    },
                    onClick = onPlay,
                    modifier = Modifier.padding(horizontal = pad, vertical = 8.dp),
                )
            }
            if (!isMovie && data.episodes.size > 1) {
                item {
                    EpisodeStepRow(
                        hasPrevious = data.currentIndex > 0,
                        hasNext = data.currentIndex < data.episodes.lastIndex,
                        onPrevious = { onSelectEpisode(data.currentIndex - 1) },
                        onNext = { onSelectEpisode(data.currentIndex + 1) },
                        onAll = { episodesOpen = true },
                        modifier = Modifier.padding(horizontal = pad, vertical = 4.dp),
                    )
                }
            }
            item {
                Column(Modifier.padding(start = pad, end = pad, top = 18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.watch_b_sources),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (data.isLoadingMoreSources) {
                            CircularProgressIndicator(
                                modifier = Modifier.padding(start = 10.dp).size(14.dp),
                                strokeWidth = 1.5.dp,
                            )
                        }
                    }
                    if (sourceOptions.size > 4) {
                        SourcePickerFilters(
                            state = pickerState,
                            options = sourceOptions,
                            checking = false,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                        )
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = pad, vertical = 6.dp)) {
                    if (pageOptions.isEmpty()) {
                        Text(
                            text = if (data.isResolving || data.isLoadingMoreSources) {
                                stringResource(R.string.watch_b_looking_for_servers)
                            } else {
                                stringResource(R.string.watch_a_no_playable_source)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    } else {
                        SourcePickerRows(pageOptions, pickerState, playingCategory, onPicked = {})
                    }
                }
            }
            item { footer() }
            item { Spacer(Modifier.navigationBarsPadding().height(28.dp)) }
        }
        if (episodesOpen) {
            PlayerPanelTheme {
                InPlayerEpisodeDrawer(
                    episodes = data.episodes,
                    currentIndex = data.currentIndex,
                    artworkUrl = data.artworkUrl,
                    historyEntry = historyEntry,
                    onSelectEpisode = { index ->
                        episodesOpen = false
                        onSelectEpisode(index)
                    },
                    onDismiss = { episodesOpen = false },
                )
            }
        }
    }
}

/**
 * Where Play should pick up for [episode], or null to start it from the top: nothing saved, a few
 * seconds in, or close enough to the end that resuming would only show the credits.
 */
internal fun episodeResumePosition(entryEpisode: Double?, positionMs: Long, durationMs: Long, episode: Double): Long? {
    if (entryEpisode != episode || positionMs < RESUME_MIN_MS) return null
    if (durationMs > 0 && positionMs > durationMs - RESUME_END_MARGIN_MS) return null
    return positionMs
}

private const val RESUME_MIN_MS = 15_000L
private const val RESUME_END_MARGIN_MS = 60_000L

@Composable
private fun EpisodeHero(image: String?, blurred: Boolean, onBack: () -> Unit, onShare: () -> Unit) {
    val canvas = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
        EpisodeArtwork(image = image, blurred = blurred, modifier = Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.45f),
                        0.3f to Color.Transparent,
                        0.62f to Color.Transparent,
                        1f to canvas,
                    ),
                ),
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeroIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back), onBack)
            Spacer(Modifier.weight(1f))
            HeroIconButton(Icons.Default.Share, stringResource(R.string.watch_a_share_episode), onShare)
        }
    }
}

@Composable
private fun HeroIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(44.dp)
            .background(Color.Black.copy(alpha = 0.38f), CircleShape),
    ) {
        Icon(icon, contentDescription = description, tint = Color.White)
    }
}

@Composable
private fun PlayButton(
    label: String,
    busy: Boolean,
    enabled: Boolean,
    sourceLabel: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(),
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        if (enabled && sourceLabel != null) {
            Text(
                text = sourceLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun EpisodeStepRow(
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StepButton(Icons.Default.SkipPrevious, stringResource(R.string.watch_b_previous_episode), hasPrevious, onPrevious, Modifier.weight(1f))
        StepButton(Icons.AutoMirrored.Filled.ViewList, stringResource(R.string.watch_a_all_episodes), true, onAll, Modifier.weight(1f))
        StepButton(Icons.Default.SkipNext, stringResource(R.string.watch_b_next_episode), hasNext, onNext, Modifier.weight(1f))
    }
}

@Composable
private fun StepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        modifier = modifier.heightIn(min = 44.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

private fun shareEpisodeLink(context: Context, link: ValimeLink, title: String, chooserTitle: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, link.toUrl())
        putExtra(Intent.EXTRA_TITLE, title)
    }
    runCatching { context.startActivity(Intent.createChooser(send, chooserTitle)) }
        .onFailure { DiagnosticsLog.throwable("Episode share link failed", it) }
}
