package com.ptkdrake.valime.ui.watch

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ptkdrake.valime.R

/**
 * The embed player's touch controls: the shared [PlayerControlsScaffold] with settings and
 * fullscreen as its trailing icons. Drawn over the WebView when the injected JS reaches its `<video>`;
 * the touch-swallowing layer beneath keeps the provider's own chrome from ever appearing.
 */
@Composable
internal fun EmbedTouchControls(
    seriesTitle: String = "",
    episodeTitle: String = "",
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPrevious: () -> Unit,
    onRewind: () -> Unit,
    onPlayPause: () -> Unit,
    onForward: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onCaptions: () -> Unit,
    onSettings: () -> Unit,
    playbackSpeed: Float = 1f,
    markers: List<PlayerSeekMarker> = emptyList(),
    onAddToList: (() -> Unit)? = null,
    onEpisodes: (() -> Unit)? = null,
    isFullscreen: Boolean = false,
    onFullscreen: (() -> Unit)? = null,
    onLock: (() -> Unit)? = null,
    onInteract: () -> Unit = {},
    onSeekAnchorChanged: (androidx.compose.ui.unit.Dp) -> Unit = {},
    fillerSkip: PlayerFillerSkip? = null,
    modifier: Modifier = Modifier,
) {
    PlayerControlsScaffold(
        seriesTitle = seriesTitle,
        episodeTitle = episodeTitle,
        showBack = isFullscreen,
        fillerSkip = fillerSkip,
        isPlaying = isPlaying,
        positionMs = positionMs,
        durationMs = durationMs,
        hasPrevious = hasPrevious,
        hasNext = hasNext,
        onPrevious = onPrevious,
        onRewind = onRewind,
        onPlayPause = onPlayPause,
        onForward = onForward,
        onNext = onNext,
        onSeek = onSeek,
        onInteract = onInteract,
        playbackSpeed = playbackSpeed,
        markers = markers,
        onSeekAnchorChanged = onSeekAnchorChanged,
        modifier = modifier,
        topRightIcons = {
            onAddToList?.let { openList ->
                PlayerControlIconButton(
                    stringResource(R.string.watch_b_add_to_my_list),
                    Icons.AutoMirrored.Filled.PlaylistAdd,
                    onClick = {
                        openList()
                        onInteract()
                    },
                )
            }
        },
        bottomLeftIcons = {
            onLock?.let { lock -> PlayerLockButton(onLock = lock) }
        },
    ) {
        onEpisodes?.let { openEpisodes ->
            PlayerControlIconButton(
                stringResource(R.string.watch_b_episode_list),
                Icons.AutoMirrored.Filled.ViewList,
                onClick = {
                    openEpisodes()
                    onInteract()
                },
            )
        }
        PlayerControlIconButton(
            stringResource(R.string.watch_b_captions),
            Icons.Default.ClosedCaption,
            onClick = {
                onCaptions()
                onInteract()
            },
        )
        PlayerControlIconButton(
            stringResource(R.string.watch_b_settings),
            Icons.Default.Settings,
            onClick = {
                onSettings()
                onInteract()
            },
        )
        onFullscreen?.let { toggle ->
            PlayerControlIconButton(
                if (isFullscreen) stringResource(R.string.watch_b_exit_fullscreen) else stringResource(R.string.watch_b_fullscreen),
                if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                onClick = {
                    toggle()
                    onInteract()
                },
            )
        }
    }
}
