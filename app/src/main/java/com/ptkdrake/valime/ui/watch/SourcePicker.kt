package com.ptkdrake.valime.ui.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ptkdrake.valime.R
import com.ptkdrake.valime.data.model.Category
import com.ptkdrake.valime.data.settings.SettingsStore
import com.ptkdrake.valime.data.settings.SourceFilterLanguage
import com.ptkdrake.valime.ui.adaptive.LocalAppDeviceProfile
import com.ptkdrake.valime.ui.adaptive.focusFill
import com.ptkdrake.valime.ui.adaptive.rememberFocusFill
import com.ptkdrake.valime.ui.dialogs.MidnightChoiceRow
import com.ptkdrake.valime.ui.dialogs.MidnightFocusCopy
import com.ptkdrake.valime.ui.dialogs.MidnightFocusFill
import com.ptkdrake.valime.ui.dialogs.MidnightInlineNotice
import com.ptkdrake.valime.ui.dialogs.MidnightRestFill
import com.ptkdrake.valime.ui.dialogs.MidnightRowRadius
import com.ptkdrake.valime.ui.dialogs.MidnightSelectedFill
import com.ptkdrake.valime.ui.theme.Midnight
import java.util.Locale

/**
 * The source picker the player panel and the phone's sheet under the video both draw.
 *
 * They used to be two pickers describing the same servers differently, and both listed a server
 * once per audio track, so thirty servers came out as sixty near-identical rows. Here a server is
 * one row and its audio tracks are the choices on it; a torrent's releases hang under the Torrent
 * row; and one line of chips narrows the list by name, audio, kind and language.
 */

/** Everything the picker's filters hold, kept across rotation and the sheet closing. */
@Stable
internal class SourcePickerState(
    kind: SourceKindFilter,
    audio: Category?,
    language: String?,
    query: String,
    searching: Boolean,
) {
    var kind by mutableStateOf(kind)
    var audio by mutableStateOf(audio)
    var language by mutableStateOf(language)
    var query by mutableStateOf(query)
    var searching by mutableStateOf(searching)

    /** Whether every torrent release shows, or only the few that matter. */
    var releasesExpanded by mutableStateOf(false)

    val narrowed: Boolean
        get() = kind != SourceKindFilter.ALL || audio != null || language != null || query.isNotBlank()

    fun clear() {
        kind = SourceKindFilter.ALL
        audio = null
        language = null
        query = ""
        searching = false
    }
}

@Composable
internal fun rememberSourcePickerState(): SourcePickerState {
    var kind by rememberSaveable { mutableStateOf(SourceKindFilter.ALL) }
    var audio by rememberSaveable { mutableStateOf<Category?>(null) }
    var language by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    val state = remember { SourcePickerState(kind, audio, language, query, searching) }
    // Mirrored back into the saveable slots so a rotation restores what the viewer had set.
    kind = state.kind
    audio = state.audio
    language = state.language
    query = state.query
    searching = state.searching
    return state
}

/**
 * One source: a streaming server and the audio tracks it offers, or one torrent release. Both are
 * the same kind of row, told apart by their icon.
 */
internal data class SourceGroup(
    val key: String,
    val variants: List<PlayerSourceOption>,
) {
    val lead: PlayerSourceOption get() = variants.firstOrNull { it.selected } ?: variants.first()
    val selected: Boolean get() = variants.any { it.selected }
    val torrent: Boolean get() = variants.any { it.torrent }
    val release: Boolean get() = variants.any { it.release }
}

/**
 * The rows the filters leave, playing source first. A server stays when any one of its tracks
 * matches. Once the torrent's releases are known each is a row of its own, in place of the bare
 * Torrent server row, which only stands in for them until the search has answered.
 */
internal fun groupSourceOptions(
    options: List<PlayerSourceOption>,
    kind: SourceKindFilter,
    audio: Category?,
    language: String?,
    query: String,
): List<SourceGroup> {
    val releasesKnown = options.any { it.release }
    val servers = options.filterNot { it.release }.groupBy { it.group }.mapNotNull { (key, variants) ->
        if (releasesKnown && variants.any { it.torrent }) return@mapNotNull null
        val matching = variants.any {
            it.matches(kind, audio, query) && (language == null || language in it.languages)
        }
        if (matching) SourceGroup(key, variants) else null
    }
    val releases = options.filter { it.release }
        .filter { it.matches(kind, audio, query) && (language == null || it.languages.isEmpty() || language in it.languages) }
        .map { SourceGroup(it.id, listOf(it)) }
    return (servers + releases).sortedByDescending { it.selected }
}

/** A language as this interface would name it: "Tiếng Tây Ban Nha", not "Spanish". */
@Composable
internal fun localizedSourceLanguage(label: String): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
    val code = SourceFilterLanguage.fromLabel(label)?.storedValue ?: return label
    val name = Locale.forLanguageTag(code).getDisplayLanguage(locale)
    return if (name.isBlank() || name.equals(code, ignoreCase = true)) label
    else name.replaceFirstChar { it.titlecase(locale) }
}

/**
 * One scrolling line of chips: name search, audio, kind, then language. A spinner closes the line
 * while servers are still being asked what they carry, so a short language list reads as "still
 * looking" rather than as all there is.
 */
@Composable
internal fun SourcePickerFilters(
    state: SourcePickerState,
    options: List<PlayerSourceOption>,
    checking: Boolean,
    modifier: Modifier = Modifier,
) {
    val preferred by SettingsStore.preferredSourceLanguages.collectAsState()
    val hasTorrent = options.any { it.torrent }
    val hasStream = options.any { !it.torrent }
    val hasDub = options.any { it.category == Category.DUB }
    val languages = remember(options, preferred) {
        visibleSourceLanguages(
            options.flatMap { it.languages }.distinct().sorted(),
            preferred.mapTo(linkedSetOf()) { it.label },
        )
    }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .focusGroup()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PickerChip(
                label = stringResource(R.string.source_filter_name),
                selected = state.searching || state.query.isNotBlank(),
                icon = true,
                onClick = {
                    if (state.searching) state.query = ""
                    state.searching = !state.searching
                },
            )
            if (hasDub) {
                PickerChip(stringResource(R.string.source_filter_sub), state.audio == Category.SUB) {
                    state.audio = if (state.audio == Category.SUB) null else Category.SUB
                }
                PickerChip(stringResource(R.string.source_filter_dub), state.audio == Category.DUB) {
                    state.audio = if (state.audio == Category.DUB) null else Category.DUB
                }
            }
            if (hasTorrent && hasStream) {
                ChipDivider()
                PickerChip(stringResource(R.string.source_filter_stream), state.kind == SourceKindFilter.STREAM) {
                    state.kind = if (state.kind == SourceKindFilter.STREAM) SourceKindFilter.ALL else SourceKindFilter.STREAM
                }
                PickerChip(stringResource(R.string.source_filter_torrent), state.kind == SourceKindFilter.TORRENT) {
                    state.kind = if (state.kind == SourceKindFilter.TORRENT) SourceKindFilter.ALL else SourceKindFilter.TORRENT
                }
            }
            if (languages.size > 1) {
                ChipDivider()
                languages.forEach { language ->
                    PickerChip(localizedSourceLanguage(language), state.language == language) {
                        state.language = if (state.language == language) null else language
                    }
                }
            }
            if (checking) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(horizontal = 6.dp).size(14.dp),
                    strokeWidth = 1.5.dp,
                    color = Midnight.Text3,
                )
            }
        }
        if (state.searching) SourceSearchField(state)
    }
}

@Composable
private fun ChipDivider() {
    Box(
        Modifier
            .padding(horizontal = 2.dp)
            .width(1.dp)
            .heightIn(min = 18.dp)
            .background(Color.White.copy(alpha = 0.16f)),
    )
}

@Composable
private fun PickerChip(label: String, selected: Boolean, icon: Boolean = false, onClick: () -> Unit) {
    val focus = rememberFocusFill()
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        leadingIcon = if (icon) {
            { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(16.dp)) }
        } else {
            null
        },
        colors = focus.chipColors(FilterChipDefaults.filterChipColors()),
        modifier = Modifier.focusFill(focus, RoundedCornerShape(8.dp)),
    )
}

@Composable
private fun SourceSearchField(state: SourcePickerState) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val shape = RoundedCornerShape(MidnightRowRadius)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp)
            .clip(shape)
            .background(MidnightRestFill, shape)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = Midnight.Text3, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f).padding(vertical = 11.dp)) {
            if (state.query.isEmpty()) {
                Text(
                    stringResource(R.string.source_filter_search),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Midnight.Text3,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = state.query,
                onValueChange = { state.query = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Midnight.Text),
                cursorBrush = SolidColor(Midnight.Text),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Search,
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        if (state.query.isNotEmpty()) {
            val clear = stringResource(R.string.source_filter_clear_search)
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { state.query = "" }
                    .semantics { contentDescription = clear },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Close, contentDescription = null, tint = Midnight.Text2, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/**
 * The list itself, for a scrolling column the caller owns. [onPicked] runs after any choice, so
 * the panel holding it can step out of the way of the episode the viewer just asked for.
 */
@Composable
internal fun SourcePickerRows(
    options: List<PlayerSourceOption>,
    state: SourcePickerState,
    /** The audio a tap on a row's name should land on when nothing narrows it. */
    playingCategory: Category?,
    onPicked: () -> Unit,
) {
    val groups = remember(options, state.kind, state.audio, state.language, state.query) {
        groupSourceOptions(options, state.kind, state.audio, state.language, state.query)
    }
    if (groups.isEmpty()) {
        MidnightInlineNotice(stringResource(R.string.source_filter_empty))
        if (state.narrowed) {
            PickerChip(stringResource(R.string.source_filter_reset), selected = false) { state.clear() }
        }
        return
    }
    // A dozen releases would bury every server, so the best three show — and the one playing —
    // until the viewer asks for the rest. A search shows every match.
    val releaseRows = groups.filter { it.release }
    val showAll = state.releasesExpanded || state.query.isNotBlank() || releaseRows.size <= RELEASES_SHOWN + 1
    val hidden = if (showAll) emptySet() else releaseRows.filterNot { it.selected }.drop(RELEASES_SHOWN).map { it.key }.toSet()
    val lastShownRelease = releaseRows.lastOrNull { it.key !in hidden }
    groups.forEach { group ->
        if (group.key in hidden) return@forEach
        SourceGroupRow(group, preferredAudio = state.audio ?: playingCategory, onPicked = onPicked)
        if (hidden.isNotEmpty() && group === lastShownRelease) {
            MoreReleasesRow(hidden.size) { state.releasesExpanded = true }
        }
    }
}

private const val RELEASES_SHOWN = 3

/** The torrent mark's colour: a muted green, so the two kinds read apart without shouting. */
private val TorrentTint = Color(0xFF7FC8A0)

@Composable
private fun MoreReleasesRow(hidden: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(MidnightRowRadius)
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(shape)
            .background(if (focused) MidnightFocusFill else Color.Transparent, shape)
            .border(1.dp, Midnight.Text.copy(alpha = 0.14f), shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = androidx.compose.ui.res.pluralStringResource(R.plurals.source_more_releases, hidden, hidden),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.W600,
            color = if (focused) MidnightFocusCopy else Midnight.Text2,
        )
    }
}

@Composable
private fun SourceGroupRow(group: SourceGroup, preferredAudio: Category?, onPicked: () -> Unit) {
    val device = LocalAppDeviceProfile.current
    val lead = group.lead
    val selected = group.variants.any { it.selected }
    val enabled = group.variants.any { it.enabled }
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(MidnightRowRadius)
    val fill = when {
        focused -> MidnightFocusFill
        selected -> MidnightSelectedFill
        else -> MidnightRestFill
    }
    val copy = when {
        focused -> MidnightFocusCopy
        selected -> Midnight.Text
        enabled -> Midnight.Text2
        else -> Midnight.Text3
    }
    val support = if (focused) MidnightFocusCopy.copy(alpha = 0.66f) else Midnight.Text3
    // A tap on the name plays the track the viewer most likely means: the one playing, the one
    // the audio filter asks for, the audio already on screen, then whatever this server has.
    val pick = group.variants.firstOrNull { it.selected }
        ?: group.variants.firstOrNull { it.enabled && preferredAudio != null && it.category == preferredAudio }
        ?: group.variants.firstOrNull { it.enabled }
    val traits = (pick ?: lead).traits ?: lead.detail
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .alpha(if (lead.faded && !selected) 0.55f else 1f)
            .clip(shape)
            .background(fill, shape)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .semantics { this.selected = selected }
            .clickable(enabled = pick != null, role = Role.RadioButton) {
                if (pick != null && !pick.selected) pick.onSelect()
                onPicked()
            },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = if (device.isTv) 56.dp else 52.dp)
                .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 9.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            // Name and tracks share the top line; the traits get the full width under both, so a
            // narrow side panel no longer squeezes them into a two-line ellipsis.
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Stream or torrent at a glance: the rows are otherwise alike on purpose.
                Icon(
                    imageVector = if (group.torrent) Icons.Outlined.Hub else Icons.Outlined.Cloud,
                    contentDescription = stringResource(
                        if (group.torrent) R.string.source_filter_torrent else R.string.source_filter_stream,
                    ),
                    tint = if (group.torrent) TorrentTint.copy(alpha = if (enabled) 1f else 0.5f) else support,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = lead.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected || focused) FontWeight.W700 else FontWeight.W600,
                    color = copy,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (enabled) {
                    Spacer(Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        group.variants.forEach { variant ->
                            TrackPill(
                                label = variant.variantLabel ?: variant.label,
                                chosen = variant.selected,
                                enabled = variant.enabled,
                                onClick = {
                                    if (!variant.selected) variant.onSelect()
                                    onPicked()
                                },
                            )
                        }
                    }
                }
            }
            val second = if (!enabled) lead.detail else traits
            if (!second.isNullOrBlank()) {
                Text(
                    text = second,
                    style = MaterialTheme.typography.labelSmall,
                    color = support,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

/** One audio track on a server row: filled when it is the one playing. */
@Composable
private fun TrackPill(label: String, chosen: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    var focused by remember { mutableStateOf(false) }
    val filled = chosen || focused
    Box(
        Modifier
            .alpha(if (enabled) 1f else 0.38f)
            .heightIn(min = 28.dp)
            .clip(shape)
            .then(
                if (filled) Modifier.background(if (focused) MidnightFocusFill else Midnight.Text, shape)
                else Modifier.border(1.dp, Midnight.Text.copy(alpha = 0.26f), shape),
            )
            .onFocusChanged { focused = it.isFocused }
            .semantics { selected = chosen }
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (chosen) FontWeight.W700 else FontWeight.W600,
            color = when {
                focused -> MidnightFocusCopy
                chosen -> PlayerPanelSurface
                else -> Midnight.Text2
            },
            maxLines = 1,
        )
    }
}
