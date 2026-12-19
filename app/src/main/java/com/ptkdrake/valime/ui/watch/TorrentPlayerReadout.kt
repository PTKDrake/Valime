package com.ptkdrake.valime.ui.watch

import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ptkdrake.valime.R
import com.ptkdrake.valime.data.model.StreamItem
import com.ptkdrake.valime.data.torrent.TorrentReleases
import com.ptkdrake.valime.playback.torrent.TorrentEngine

/**
 * What a torrent is waiting on, under the buffering spinner.
 *
 * A stalled server and a torrent still finding its swarm look identical without it, and only one of
 * them is worth waiting for. "Finding peers…" until anyone answers, then the peer count and the rate
 * the episode is arriving at, so a viewer can see a slow swarm for what it is and pick another
 * release instead of guessing.
 */
@Composable
internal fun TorrentBufferingReadout(modifier: Modifier = Modifier) {
    val stats by TorrentEngine.stats.collectAsState()
    val context = LocalContext.current
    val current = stats
    val text = if (current == null || !current.hasMetadata || current.peers == 0) {
        stringResource(R.string.watch_torrent_finding_peers)
    } else {
        stringResource(
            R.string.watch_torrent_status,
            current.peers,
            Formatter.formatShortFileSize(context, current.downloadBytesPerSecond),
        )
    }
    Text(
        text = text,
        color = Color.White,
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        modifier = modifier
            .semantics { liveRegion = LiveRegionMode.Polite }
            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** A release's row title in the sources panel: its group and resolution, else its file name. */
internal fun torrentReleaseTitle(stream: StreamItem): String {
    val release = TorrentReleases.forUrl(stream.url) ?: return stream.label
    return listOfNotNull(
        release.parsed.group,
        release.parsed.resolution?.let { if (it >= 2160) "4K" else "${it}p" },
        // Two releases from one group are usually two sources or two encodes; say which.
        RELEASE_SOURCE.find(release.title)?.groupValues?.get(1)?.uppercase()?.let { SOURCE_NAMES[it] ?: it },
        when (release.parsed.codec) {
            com.ptkdrake.valime.data.torrent.VideoCodec.HEVC -> "HEVC"
            com.ptkdrake.valime.data.torrent.VideoCodec.AV1 -> "AV1"
            else -> null
        },
        if (release.seaDex != null) "SeaDex" else null,
    ).joinToString(" · ").ifEmpty { release.title.take(48) }
}

/** The line under it: how many seeds and how big, the two things that decide whether it will play. */
internal fun torrentReleaseDetail(context: Context, stream: StreamItem): String? {
    val release = TorrentReleases.forUrl(stream.url) ?: return null
    val res = context.resources
    val seeds = release.seeders?.let { res.getQuantityString(R.plurals.watch_torrent_seeds, it, it) }
        ?: res.getString(R.string.watch_torrent_seeds_unknown)
    return listOfNotNull(
        seeds,
        release.sizeBytes?.let { Formatter.formatShortFileSize(context, it) },
    ).joinToString(" · ")
}

/** A torrent release as a row of the sources panel. */
internal fun torrentReleaseOption(
    context: Context,
    stream: StreamItem,
    selected: Boolean,
    onSelect: () -> Unit,
): PlayerSourceOption = PlayerSourceOption(
    id = stream.url,
    label = torrentReleaseTitle(stream),
    detail = torrentReleaseDetail(context, stream),
    selected = selected,
    enabled = true,
    onSelect = onSelect,
    torrent = true,
    category = if (TorrentReleases.forUrl(stream.url)?.parsed?.dualAudio == true) null else com.ptkdrake.valime.data.model.Category.SUB,
    release = true,
    variantLabel = context.getString(
        if (TorrentReleases.forUrl(stream.url)?.parsed?.dualAudio == true) R.string.source_variant_dual else R.string.source_filter_sub,
    ),
)

/**
 * Lets a picker outside the player switch torrent releases in place: publishes which release is
 * playing, and swaps to one a picker asked for, keeping the position.
 */
@Composable
internal fun TorrentReleaseSwitchEffect(
    activeUrl: String,
    streams: List<StreamItem>,
    onSwitch: (StreamItem) -> Unit,
) {
    val currentStreams by androidx.compose.runtime.rememberUpdatedState(streams)
    val currentActive by androidx.compose.runtime.rememberUpdatedState(activeUrl)
    val currentSwitch by androidx.compose.runtime.rememberUpdatedState(onSwitch)
    androidx.compose.runtime.DisposableEffect(activeUrl) {
        TorrentReleases.playingUrl.value = activeUrl.takeIf(com.ptkdrake.valime.playback.torrent.TorrentUris::isTorrent)
        onDispose { if (TorrentReleases.playingUrl.value == activeUrl) TorrentReleases.playingUrl.value = null }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        TorrentReleases.switchRequests.collect { url ->
            if (url == currentActive) return@collect
            currentStreams.firstOrNull { it.url == url }?.let(currentSwitch)
        }
    }
}

private val RELEASE_SOURCE = Regex("""(?i)(?<![a-z0-9])(CR|NF|AMZN|DSNP|HIDI|ADN|B-?Global|BD|BDRip|BluRay|Baha)(?![a-z0-9])""")
private val SOURCE_NAMES = mapOf("BDRIP" to "BD", "BLURAY" to "BD", "BGLOBAL" to "B-Global", "B-GLOBAL" to "B-Global", "BAHA" to "Baha")
