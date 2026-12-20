package com.ptkdrake.valime.ui.watch


import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalResources
import com.ptkdrake.valime.R
import android.view.inputmethod.EditorInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ptkdrake.valime.data.AppGraph
import com.ptkdrake.valime.data.auth.OpenSubtitlesAuthManager
import com.ptkdrake.valime.data.remote.OpenSubtitleSearchResult
import com.ptkdrake.valime.data.settings.SettingsStore
import com.ptkdrake.valime.errors.ValimeError
import com.ptkdrake.valime.errors.toFailure
import com.ptkdrake.valime.playback.AttachedSubtitle
import com.ptkdrake.valime.playback.downloadOpenSubtitle
import com.ptkdrake.valime.ui.adaptive.LocalAppDeviceProfile
import com.ptkdrake.valime.ui.adaptive.TvNativeTextField
import com.ptkdrake.valime.ui.adaptive.TvTextInputType
import com.ptkdrake.valime.ui.adaptive.focusFill
import com.ptkdrake.valime.ui.adaptive.rememberFocusFill
import java.util.Locale
import kotlinx.coroutines.launch
import com.ptkdrake.valime.util.cached

/** In-player OpenSubtitles browser shared by touch and TV native playback. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun OpenSubtitlesPanel(
    initialQuery: String,
    initialEpisode: String,
    onDismiss: () -> Unit,
    onAttach: (AttachedSubtitle) -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val client = AppGraph.openSubtitles
    val device = LocalAppDeviceProfile.current
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val closeFocus = remember { FocusRequester() }
    val resultsFocus = remember { FocusRequester() }
    val res = LocalResources.current
    val accountLoggedIn by OpenSubtitlesAuthManager.loggedIn.collectAsState()
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var season by remember { mutableStateOf("") }
    var episode by remember(initialEpisode) { mutableStateOf(openSubtitlesEpisodeField(initialEpisode)) }
    // Seeded from the saved choice and only falling back to the device when there is none, so a
    // viewer whose phone is not in the language they read sets it once instead of every episode.
    val savedLanguages by SettingsStore.subtitleSearchLanguages.collectAsState()
    var languages by remember(savedLanguages) {
        mutableStateOf(
            savedLanguages.ifBlank { defaultOpenSubtitlesLanguages(Locale.getDefault().language) },
        )
    }
    var results by remember { mutableStateOf<List<OpenSubtitleSearchResult>>(emptyList()) }
    var busyMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var hasSearched by remember { mutableStateOf(false) }
    var automaticSearchStarted by remember(initialQuery, initialEpisode) { mutableStateOf(false) }

    suspend fun searchCurrentEpisode() {
        if (busyMessage != null) return
        // Remembered on use rather than on every keystroke: a half-typed code is not a preference,
        // and searching with it is the moment it becomes one.
        SettingsStore.setSubtitleSearchLanguages(languages)
        busyMessage = episode.takeIf(String::isNotBlank)?.let { res.getString(R.string.watch_a_os_searching_ep, query, it) }
            ?: res.getString(R.string.watch_a_os_searching, query)
        errorMessage = null
        runCatching {
            OpenSubtitlesAuthManager.withSession {
                client.search(
                    query = query,
                    languages = languages,
                    seasonNumber = season.toIntOrNull(),
                    episodeNumber = episode.toIntOrNull(),
                )
            }
        }.onSuccess {
            results = it
            hasSearched = true
        }.onFailure { error ->
            // The sign-in check throws from inside withSession, so a search made without one keeps
            // SUB-07 and its "Open settings" rather than reading as a search that came back empty.
            errorMessage = error.toFailure(
                ValimeError.SUBTITLE_SEARCH_FAILED,
                attributes = mapOf("languages" to languages, "hasEpisode" to episode.isNotBlank()),
            ).withCode()
        }
        busyMessage = null
        // A remote has nowhere obvious to go once results replace the empty-state text, and the
        // first result is what the search was for. One frame's grace so the rows exist to take it.
        if (device.isTv && results.isNotEmpty()) {
            kotlinx.coroutines.delay(64)
            runCatching { resultsFocus.requestFocus() }
        }
    }

    var downloadingId by remember { mutableStateOf<Long?>(null) }
    fun download(result: OpenSubtitleSearchResult) {
        if (busyMessage != null) return
        scope.launch {
            busyMessage = res.getString(R.string.watch_a_os_downloading)
            downloadingId = result.fileId
            errorMessage = null
            runCatching {
                OpenSubtitlesAuthManager.withSession {
                    downloadOpenSubtitle(context, client, result)
                }
            }.onSuccess(onAttach)
                .onFailure { error ->
                    errorMessage = error
                        .toFailure(ValimeError.SUBTITLE_DOWNLOAD_FAILED)
                        .withCode()
                }
            busyMessage = null
            downloadingId = null
        }
    }

    LaunchedEffect(Unit) {
        if (!device.isTv) return@LaunchedEffect
        kotlinx.coroutines.delay(64)
        runCatching { closeFocus.requestFocus() }
    }
    LaunchedEffect(accountLoggedIn) {
        if (!accountLoggedIn || automaticSearchStarted) return@LaunchedEffect
        while (busyMessage != null) kotlinx.coroutines.delay(16)
        automaticSearchStarted = true
        searchCurrentEpisode()
    }

    if (!device.isTv) {
        PhoneOpenSubtitles(
            blockedMessage = when {
                !client.isConfigured -> stringResource(R.string.watch_a_os_not_configured)
                !accountLoggedIn -> stringResource(R.string.watch_a_os_sign_in)
                else -> null
            },
            query = query,
            onQueryChange = { query = it },
            season = season,
            onSeasonChange = { season = it.filter(Char::isDigit).take(3) },
            episode = episode,
            onEpisodeChange = { episode = it.filter(Char::isDigit).take(4) },
            languages = languages,
            onLanguagesChange = { languages = it },
            results = results,
            searching = busyMessage != null && downloadingId == null,
            downloadingId = downloadingId,
            errorMessage = errorMessage,
            emptyMessage = when {
                results.isNotEmpty() || busyMessage != null || errorMessage != null -> null
                !hasSearched -> null
                episode.isNotBlank() -> stringResource(R.string.watch_a_os_no_results_ep, query, episode)
                else -> stringResource(R.string.watch_a_os_no_results, query)
            },
            onSearch = {
                if (query.isNotBlank() && languages.isNotBlank()) scope.launch { searchCurrentEpisode() }
            },
            onPick = ::download,
            onDismiss = onDismiss,
        )
        return
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .fillMaxHeight(0.94f)
                .widthIn(max = 620.dp)
                .fillMaxWidth(0.94f)
                .background(Color(0xFF1B1B1F), RoundedCornerShape(20.dp))
                .focusProperties { exit = { FocusRequester.Cancel } }
                .focusGroup()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(20.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "OpenSubtitles",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                )
                val controlFocus1 = rememberFocusFill()
                IconButton(
                    colors = controlFocus1.iconButtonColors(IconButtonDefaults.iconButtonColors()),
                    onClick = onDismiss,
                    modifier = Modifier
                        .focusRequester(closeFocus)
                        .focusFill(controlFocus1, RoundedCornerShape(24.dp)),
                ) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.watch_a_os_close), tint = controlFocus1.content(Color.White))
                }
            }
            Text(
                stringResource(R.string.watch_a_os_intro),
                color = Color.White.copy(alpha = 0.68f),
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(16.dp))

            if (!client.isConfigured) {
                Text(
                    stringResource(R.string.watch_a_os_not_configured),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
                return@Column
            }

            if (!accountLoggedIn) {
                Text(
                    stringResource(R.string.watch_a_os_sign_in),
                    color = Color.White.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                return@Column
            }

            if (device.isTv) {
                    // A Compose text field cannot be typed into on a television: the D-pad never
                    // hands it an input connection a TV IME will attach to, which is why picking a
                    // different subtitle language here was impossible. TvNativeTextField is the
                    // real EditText the rest of the app already uses for TV entry.
                    TvNativeTextField(
                        value = query,
                        onValueChange = { query = it },
                        hint = stringResource(R.string.watch_a_os_title_hint),
                        imeAction = EditorInfo.IME_ACTION_SEARCH,
                        onImeAction = { scope.launch { searchCurrentEpisode() } },
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TvNativeTextField(
                            value = season,
                            onValueChange = { season = it.filter(Char::isDigit).take(3) },
                            hint = stringResource(R.string.watch_a_season),
                            inputType = TvTextInputType.NUMBER,
                            modifier = Modifier.weight(0.25f),
                        )
                        TvNativeTextField(
                            value = episode,
                            onValueChange = { episode = it.filter(Char::isDigit).take(4) },
                            hint = stringResource(R.string.watch_a_episode),
                            inputType = TvTextInputType.NUMBER,
                            modifier = Modifier.weight(0.25f),
                        )
                        TvNativeTextField(
                            value = languages,
                            onValueChange = { languages = it },
                            hint = stringResource(R.string.watch_a_os_languages_hint),
                            modifier = Modifier.weight(0.5f),
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(stringResource(R.string.watch_a_os_title_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = season,
                            onValueChange = { season = it.filter(Char::isDigit).take(3) },
                            label = { Text(stringResource(R.string.watch_a_season)) },
                            singleLine = true,
                            modifier = Modifier.weight(0.25f),
                        )
                        OutlinedTextField(
                            value = episode,
                            onValueChange = { episode = it.filter(Char::isDigit).take(4) },
                            label = { Text(stringResource(R.string.watch_a_episode)) },
                            singleLine = true,
                            modifier = Modifier.weight(0.25f),
                        )
                        OutlinedTextField(
                            value = languages,
                            onValueChange = { languages = it },
                            label = { Text(stringResource(R.string.watch_a_os_languages)) },
                            supportingText = { Text(stringResource(R.string.watch_a_os_codes)) },
                            singleLine = true,
                            modifier = Modifier.weight(0.5f),
                        )
                    }
                }
                // Deliberately not disabled while a search runs. A disabled Button stops being
                // focusable, so pressing Search dropped the remote's focus on the spot and the
                // player underneath claimed it — the reported "you can't interact with that window
                // anymore". It stays focusable and the guard lives in searchCurrentEpisode.
                val controlFocus2 = rememberFocusFill()
                Button(
                    colors = controlFocus2.buttonColors(ButtonDefaults.buttonColors()),
                    onClick = {
                        if (query.isNotBlank() && languages.isNotBlank()) {
                            scope.launch { searchCurrentEpisode() }
                        }
                    },
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .focusFill(controlFocus2, RoundedCornerShape(20.dp)),
                ) {
                    Text(if (busyMessage == null) stringResource(R.string.watch_a_search) else stringResource(R.string.watch_a_searching))
                }

                if (results.isEmpty() && busyMessage == null && errorMessage == null) {
                    Text(
                        if (hasSearched) {
                            episode.takeIf(String::isNotBlank)?.let { stringResource(R.string.watch_a_os_no_results_ep, query, it) }
                                ?: stringResource(R.string.watch_a_os_no_results, query)
                        } else {
                            episode.takeIf(String::isNotBlank)?.let { stringResource(R.string.watch_a_os_auto_ep, initialQuery, it) }
                                ?: stringResource(R.string.watch_a_os_auto, initialQuery)
                        },
                        color = Color.White.copy(alpha = 0.62f),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                }
            results.take(MAX_VISIBLE_RESULTS).forEachIndexed { index, result ->
                    SubtitleResultRow(
                        result = result,
                        // Rows keep their click for the same reason the Search button keeps its
                        // enabled state: going un-clickable mid-download drops the remote's focus.
                        onClick = { download(result) },
                        modifier = if (index == 0) Modifier.focusRequester(resultsFocus) else Modifier,
                    )
            }

            busyMessage?.let { message ->
                Row(
                    Modifier.padding(top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator()
                    Text(message, color = Color.White)
                }
            }
            errorMessage?.let { message ->
                Text(
                    message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun SubtitleResultRow(
    result: OpenSubtitleSearchResult,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val trustedLabel = stringResource(R.string.watch_a_os_badge_trusted)
    val machineLabel = stringResource(R.string.watch_a_os_badge_machine)
    val badges = buildList {
        if (result.trusted) add(trustedLabel)
        if (result.hearingImpaired) add("CC")
        if (result.aiTranslated) add("AI")
        if (result.machineTranslated) add(machineLabel)
    }.joinToString(" · ")
    val fillFocus1 = rememberFocusFill()
    Column(
        modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .focusFill(fillFocus1, RoundedCornerShape(12.dp))
            .background(fillFocus1.background(Color.White.copy(alpha = 0.07f)), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Text(
            result.releaseName,
            color = fillFocus1.content(Color.White),
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            buildString {
                append(result.language.uppercase())
                append(" · ")
                append(pluralStringResource(R.plurals.watch_a_os_downloads, result.downloads, result.downloads))
                if (badges.isNotBlank()) append(" · $badges")
            },
            color = fillFocus1.content(Color.White.copy(alpha = 0.65f)),
            style = MaterialTheme.typography.bodySmall,
        )
        if (result.fileName.isNotBlank() && result.fileName != result.releaseName) {
            Text(
                result.fileName,
                color = fillFocus1.content(Color.White.copy(alpha = 0.48f)),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

private const val MAX_VISIBLE_RESULTS = 20

/**
 * The phone's subtitle search: results first, like a list of tracks, with the query folded into
 * one bar and the languages as chips. Picking a row downloads it and turns it on.
 */
@Composable
private fun PhoneOpenSubtitles(
    blockedMessage: String?,
    query: String,
    onQueryChange: (String) -> Unit,
    season: String,
    onSeasonChange: (String) -> Unit,
    episode: String,
    onEpisodeChange: (String) -> Unit,
    languages: String,
    onLanguagesChange: (String) -> Unit,
    results: List<OpenSubtitleSearchResult>,
    searching: Boolean,
    downloadingId: Long?,
    errorMessage: String?,
    emptyMessage: String?,
    onSearch: () -> Unit,
    onPick: (OpenSubtitleSearchResult) -> Unit,
    onDismiss: () -> Unit,
) {
    var editingLanguages by remember { mutableStateOf(false) }
    var languageFilter by remember(results) { mutableStateOf<String?>(null) }
    val resultLanguages = remember(results) {
        results.groupingBy { it.language.lowercase() }.eachCount().toList().sortedByDescending { it.second }
    }
    val shown = remember(results, languageFilter) {
        results.filter { languageFilter == null || it.language.equals(languageFilter, ignoreCase = true) }
    }
    val panelColor = Color(0xFF17171B)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = Color.White.copy(alpha = 0.8f),
        unfocusedLabelColor = Color.White.copy(alpha = 0.55f),
        unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
        cursorColor = Color.White,
    )
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(interactionSource = null, indication = null, onClick = onDismiss),
    ) {
        val wide = maxWidth > maxHeight
        val panelModifier = if (wide) {
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(minOf(460.dp, maxWidth * 0.62f))
                .background(panelColor, RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp))
        } else {
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .background(panelColor, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
        }
        Column(
            panelModifier
                .clickable(interactionSource = null, indication = null, onClick = {})
                .imePadding()
                .padding(top = 8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "OpenSubtitles",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.watch_a_os_close), tint = Color.White)
                }
            }
            if (blockedMessage != null) {
                Text(
                    blockedMessage,
                    color = Color.White.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(20.dp),
                )
                return@Column
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(stringResource(R.string.watch_a_os_title_hint), maxLines = 1) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.6f)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = season,
                    onValueChange = onSeasonChange,
                    label = { Text(stringResource(R.string.watch_a_os_season_short), maxLines = 1) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.width(62.dp),
                )
                OutlinedTextField(
                    value = episode,
                    onValueChange = onEpisodeChange,
                    label = { Text(stringResource(R.string.watch_a_os_episode_short), maxLines = 1) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.width(70.dp),
                )
            }
            if (editingLanguages) {
                OutlinedTextField(
                    value = languages,
                    onValueChange = onLanguagesChange,
                    label = { Text(stringResource(R.string.watch_a_os_languages)) },
                    supportingText = { Text(stringResource(R.string.watch_a_os_codes)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        editingLanguages = false
                        onSearch()
                    }),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            val chipColors = FilterChipDefaults.filterChipColors(
                labelColor = Color.White.copy(alpha = 0.8f),
                iconColor = Color.White.copy(alpha = 0.8f),
                selectedContainerColor = Color.White,
                selectedLabelColor = Color.Black,
            )
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                item {
                    FilterChip(
                        selected = editingLanguages,
                        onClick = { editingLanguages = !editingLanguages },
                        label = { Text(languages.uppercase().replace(",", ", ").ifBlank { "—" }) },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.watch_a_os_languages), modifier = Modifier.size(16.dp)) },
                        colors = chipColors,
                    )
                }
                if (resultLanguages.size > 1) {
                    item {
                        FilterChip(
                            selected = languageFilter == null,
                            onClick = { languageFilter = null },
                            label = { Text(stringResource(R.string.watch_a_os_all_count, results.size)) },
                            colors = chipColors,
                        )
                    }
                    items(resultLanguages, key = { it.first }) { (code, count) ->
                        FilterChip(
                            selected = languageFilter == code,
                            onClick = { languageFilter = if (languageFilter == code) null else code },
                            label = { Text("${languageDisplayName(code)} · $count") },
                            colors = chipColors,
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(3.dp).padding(horizontal = 16.dp)) {
                if (searching) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            errorMessage?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            emptyMessage?.let {
                Text(
                    it,
                    color = Color.White.copy(alpha = 0.62f),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
            }
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 24.dp),
            ) {
                items(shown, key = { it.fileId }) { result ->
                    PhoneSubtitleRow(
                        result = result,
                        downloading = downloadingId == result.fileId,
                        enabled = downloadingId == null,
                        onClick = { onPick(result) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneSubtitleRow(
    result: OpenSubtitleSearchResult,
    downloading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val trustedLabel = stringResource(R.string.watch_a_os_badge_trusted)
    val machineLabel = stringResource(R.string.watch_a_os_badge_machine)
    val details = buildList {
        add(pluralStringResource(R.plurals.watch_a_os_downloads, result.downloads, result.downloads))
        if (result.trusted) add(trustedLabel)
        if (result.hearingImpaired) add("CC")
        if (result.aiTranslated) add("AI")
        if (result.machineTranslated) add(machineLabel)
    }.joinToString(" · ")
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                result.language.uppercase().take(5),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                result.releaseName.ifBlank { result.fileName },
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                details,
                color = Color.White.copy(alpha = 0.55f),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            if (downloading) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
            } else {
                Icon(Icons.Default.Download, contentDescription = null, tint = Color.White.copy(alpha = if (enabled) 0.7f else 0.3f))
            }
        }
    }
}

private fun languageDisplayName(code: String): String {
    val locale = Locale.forLanguageTag(code.replace('_', '-'))
    val name = locale.getDisplayLanguage(Locale.getDefault())
    return name.takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }
        ?.replaceFirstChar { it.titlecase(Locale.getDefault()) }
        ?: code.uppercase()
}

internal fun openSubtitlesEpisodeField(value: String): String = value.trim()
    .toDoubleOrNull()
    ?.takeIf { it >= 1.0 && it % 1.0 == 0.0 && it <= 9_999.0 }
    ?.toInt()
    ?.toString()
    .orEmpty()

internal fun defaultOpenSubtitlesLanguages(systemLanguage: String): String = systemLanguage
    .trim()
    .lowercase()
    .takeIf { it.matches(Regex.cached("[a-z]{2,3}")) }
    ?.let { if (it == "en") "en" else "$it,en" }
    ?: "en"
