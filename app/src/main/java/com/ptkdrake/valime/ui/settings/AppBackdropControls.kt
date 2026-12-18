package com.ptkdrake.valime.ui.settings

import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.ptkdrake.valime.R
import android.content.ActivityNotFoundException
import android.content.Intent
import android.view.inputmethod.EditorInfo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ptkdrake.valime.data.AnimeBackdropChoice
import com.ptkdrake.valime.data.AppGraph
import com.ptkdrake.valime.data.library.LibraryStore
import com.ptkdrake.valime.data.profiles.PhonePictureUpload
import com.ptkdrake.valime.data.profiles.ProfilePictures
import com.ptkdrake.valime.data.settings.AppBackdropImages
import com.ptkdrake.valime.data.settings.SettingsStore
import com.ptkdrake.valime.diagnostics.DiagnosticsLog
import com.ptkdrake.valime.ui.adaptive.LocalAppDeviceProfile
import com.ptkdrake.valime.ui.adaptive.TvNativeTextField
import com.ptkdrake.valime.ui.adaptive.focusHighlight
import com.ptkdrake.valime.ui.adaptive.rememberTvFocusTarget
import com.ptkdrake.valime.ui.dialogs.MidnightDialogFooter
import com.ptkdrake.valime.ui.dialogs.MidnightDialogHost
import com.ptkdrake.valime.ui.dialogs.MidnightFilledAction
import com.ptkdrake.valime.ui.dialogs.MidnightHelper
import com.ptkdrake.valime.ui.dialogs.MidnightInlineNotice
import com.ptkdrake.valime.ui.dialogs.MidnightMediaHeader
import com.ptkdrake.valime.ui.dialogs.MidnightNoticeTone
import com.ptkdrake.valime.ui.dialogs.MidnightQuietAction
import com.ptkdrake.valime.ui.dialogs.MidnightSectionLabel
import com.ptkdrake.valime.ui.dialogs.MidnightSettingRow
import com.ptkdrake.valime.ui.dialogs.midnightInitialFocus
import com.ptkdrake.valime.ui.profiles.QrCodeImage
import com.ptkdrake.valime.ui.theme.Midnight
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException

/** A title the picker offers: enough to draw its row and to fetch its backdrops. */
private data class BackdropTitle(val id: Int, val title: String, val cover: String?)

/**
 * "Background ▸ From an anime": pick a title, then one of its wide pictures.
 *
 * The title step opens on what the viewer has been watching and what is trending, so a television
 * reaches a background without a single key typed; the search box is there for anything else, and
 * answers from the bundled catalogue as each letter lands — no AniList request per keystroke.
 *
 * Back from the pictures returns to the titles rather than closing, which is where a remote's Back
 * is expected to go.
 */
@Composable
internal fun AnimeBackdropPickerDialog(onDismiss: () -> Unit) {
    var chosen by remember { mutableStateOf<BackdropTitle?>(null) }
    val title = chosen
    if (title == null) {
        BackdropTitleStep(onPick = { chosen = it }, onDismiss = onDismiss)
    } else {
        BackdropImageStep(title = title, onBack = { chosen = null }, onDone = onDismiss)
    }
}

@Composable
private fun BackdropTitleStep(onPick: (BackdropTitle) -> Unit, onDismiss: () -> Unit) {
    val device = LocalAppDeviceProfile.current
    var query by remember { mutableStateOf("") }
    val history by LibraryStore.history.collectAsState()
    val recent = remember(history) {
        history.sortedByDescending { it.updatedAt }
            .distinctBy { it.anilistId }
            .take(RECENT_LIMIT)
            .map { BackdropTitle(it.anilistId, it.title, it.cover) }
    }
    val trending by produceState(emptyList<BackdropTitle>()) {
        value = runCatching { AppGraph.repository.trending(1) }
            .onFailure { DiagnosticsLog.throwable("Background picker trending failed", it) }
            .getOrNull()
            ?.items
            .orEmpty()
            .take(TRENDING_LIMIT)
            .map { BackdropTitle(it.id, it.title.preferred, it.coverImage.best) }
    }
    val suggestions by produceState(emptyList<BackdropTitle>(), query) {
        val typed = query.trim()
        if (typed.isEmpty()) {
            value = emptyList()
            return@produceState
        }
        delay(SEARCH_DEBOUNCE_MS)
        value = runCatching { AppGraph.repository.titleSuggestions(typed) }.getOrDefault(emptyList())
            .map { BackdropTitle(it.id, it.title, null) }
    }
    val fieldFocus = rememberTvFocusTarget()
    val firstRow = remember { FocusRequester() }

    MidnightDialogHost(
        onDismiss = onDismiss,
        header = { showClose ->
            MidnightMediaHeader(
                kicker = stringResource(R.string.settings_misc_appearance),
                title = stringResource(R.string.settings_misc_backdrop_anime_title),
                metadata = null,
                onDismiss = onDismiss.takeIf { showClose },
            )
        },
        footer = { MidnightDialogFooter(quietText = stringResource(R.string.settings_misc_close), onQuiet = onDismiss) },
    ) {
        MidnightHelper(
            stringResource(R.string.settings_misc_backdrop_anime_help),
        )
        Spacer(Modifier.height(10.dp))
        if (device.isTv) {
            TvNativeTextField(
                value = query,
                onValueChange = { query = it },
                hint = stringResource(R.string.settings_misc_search_title),
                imeAction = EditorInfo.IME_ACTION_SEARCH,
                tvFocusTarget = fieldFocus,
                onMoveDown = { runCatching { firstRow.requestFocus() } },
            )
        } else {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.settings_misc_search_title)) },
                singleLine = true,
                shape = RoundedCornerShape(9.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {}),
            )
        }
        Spacer(Modifier.height(8.dp))

        @Composable
        fun rows(titles: List<BackdropTitle>, first: Boolean) {
            titles.forEachIndexed { index, item ->
                val isFirst = first && index == 0
                MidnightSettingRow(
                    title = item.title,
                    onClick = { onPick(item) },
                    modifier = if (isFirst) Modifier.focusRequester(firstRow).midnightInitialFocus() else Modifier,
                    leading = item.cover?.let { cover -> { BackdropTitleCover(cover) } },
                )
            }
        }

        if (query.isNotBlank()) {
            if (suggestions.isEmpty()) {
                MidnightHelper(stringResource(R.string.settings_misc_backdrop_no_match))
            } else {
                rows(suggestions, first = true)
            }
        } else {
            if (recent.isNotEmpty()) {
                MidnightSectionLabel(stringResource(R.string.settings_misc_recently_watched), Modifier.padding(top = 6.dp, bottom = 4.dp))
                rows(recent, first = true)
            }
            if (trending.isNotEmpty()) {
                MidnightSectionLabel(stringResource(R.string.settings_misc_trending), Modifier.padding(top = 10.dp, bottom = 4.dp))
                rows(trending, first = recent.isEmpty())
            }
            if (recent.isEmpty() && trending.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp)
                }
            }
        }
    }
}

@Composable
private fun BackdropTitleCover(url: String) {
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(width = 30.dp, height = 42.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(Midnight.Panel2),
    )
}

@Composable
private fun BackdropImageStep(title: BackdropTitle, onBack: () -> Unit, onDone: () -> Unit) {
    val device = LocalAppDeviceProfile.current
    val current by SettingsStore.appBackdropAnimeUrl.collectAsState()
    val choices by produceState<List<AnimeBackdropChoice>?>(null, title.id) {
        value = runCatching { AppGraph.repository.animeBackdrops(title.id) }
            .onFailure { DiagnosticsLog.throwable("Background picker backdrops failed id=${title.id}", it) }
            .getOrDefault(emptyList())
    }
    val columns = if (device.isTv) 3 else 2

    MidnightDialogHost(
        onDismiss = onBack,
        header = { showClose ->
            MidnightMediaHeader(
                kicker = stringResource(R.string.settings_misc_backdrop_anime_title),
                title = title.title,
                metadata = null,
                onDismiss = onDone.takeIf { showClose },
            )
        },
        footer = { MidnightDialogFooter(quietText = stringResource(R.string.settings_misc_back_to_titles), onQuiet = onBack) },
    ) {
        val list = choices
        when {
            list == null -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.5.dp)
            }
            list.isEmpty() -> {
                MidnightHelper(stringResource(R.string.settings_misc_backdrop_no_pictures))
                // Something to stand on, so Back and OK still mean something on a remote.
                MidnightQuietAction(
                    text = stringResource(R.string.settings_misc_back_to_titles),
                    onClick = onBack,
                    modifier = Modifier.padding(top = 12.dp).midnightInitialFocus(),
                )
            }
            else -> {
                MidnightHelper(stringResource(R.string.settings_misc_backdrop_pictures_help))
                Spacer(Modifier.height(10.dp))
                list.chunked(columns).forEachIndexed { rowIndex, row ->
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEachIndexed { columnIndex, choice ->
                            BackdropTile(
                                choice = choice,
                                selected = choice.url == current,
                                initialFocus = rowIndex == 0 && columnIndex == 0,
                                onPick = {
                                    SettingsStore.setAppBackdropAnime(choice.url, title.title)
                                    onDone()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackdropTile(
    choice: AnimeBackdropChoice,
    selected: Boolean,
    initialFocus: Boolean,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    val tileDescription = stringResource(R.string.settings_misc_backdrop_from, choice.source)
    // The focus ring before the clip, or the clip shaves it off (TV focus convention).
    Box(
        modifier
            .aspectRatio(16f / 9f)
            .midnightInitialFocus(initialFocus)
            .focusHighlight(shape)
            .clip(shape)
            .background(Midnight.Panel2)
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clickable(role = Role.Button, onClick = onPick)
            .semantics { contentDescription = tileDescription },
    ) {
        AsyncImage(
            model = choice.thumbnail,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Text(
            text = if (selected) stringResource(R.string.settings_misc_in_use) else choice.source,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp)
                .background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(5.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/**
 * The phone's photo picker, wired to store the result as the background. Returns the launcher; the
 * picked photo is copied into the app before the setting names it, so it survives the original being
 * deleted from the gallery.
 */
@Composable
internal fun rememberBackdropPhotoPicker(onProblem: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val res = LocalResources.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            when (val result = AppBackdropImages.import(context, uri)) {
                is ProfilePictures.Result.Saved -> SettingsStore.setAppBackdropImage(result.url)
                is ProfilePictures.Result.Rejected -> onProblem(result.message)
            }
        }
    }
    return {
        try {
            launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (e: ActivityNotFoundException) {
            onProblem(res.getString(R.string.settings_misc_no_photo_picker))
        }
    }
}

/**
 * "Background ▸ Your own image" on a television: send a photo from a phone (a QR code, nothing to
 * install), or pick one from the TV's own storage where a file browser exists — many boxes ship
 * none, which is why the phone comes first.
 */
@Composable
internal fun TvBackdropImageDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val res = LocalResources.current
    val scope = rememberCoroutineScope()
    var fromPhone by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val canPickOnTv = remember {
        Intent(Intent.ACTION_GET_CONTENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("image/*")
            .resolveActivity(context.packageManager) != null
    }
    val pickOnTv = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        importing = true
        scope.launch {
            when (val result = AppBackdropImages.import(context, uri)) {
                is ProfilePictures.Result.Saved -> {
                    SettingsStore.setAppBackdropImage(result.url)
                    onDismiss()
                }
                is ProfilePictures.Result.Rejected -> problem = result.message
            }
            importing = false
        }
    }

    if (fromPhone) {
        PhoneBackdropUpload(onBack = { fromPhone = false }, onUsed = onDismiss)
        return
    }

    MidnightDialogHost(
        onDismiss = onDismiss,
        header = { showClose ->
            MidnightMediaHeader(
                kicker = stringResource(R.string.settings_misc_appearance),
                title = stringResource(R.string.settings_misc_own_background),
                metadata = null,
                onDismiss = onDismiss.takeIf { showClose },
            )
        },
        footer = { MidnightDialogFooter(quietText = stringResource(R.string.settings_misc_close), onQuiet = onDismiss) },
    ) {
        MidnightHelper(stringResource(R.string.settings_misc_own_background_help))
        Spacer(Modifier.height(8.dp))
        MidnightSettingRow(
            title = stringResource(R.string.settings_misc_send_photo_from_phone),
            description = stringResource(R.string.settings_misc_send_photo_description),
            onClick = {
                problem = null
                fromPhone = true
            },
            modifier = Modifier.midnightInitialFocus(),
        )
        if (canPickOnTv) {
            MidnightSettingRow(
                title = stringResource(R.string.settings_misc_pick_tv_storage),
                description = stringResource(R.string.settings_misc_pick_tv_storage_description),
                busy = importing,
                onClick = {
                    problem = null
                    try {
                        pickOnTv.launch("image/*")
                    } catch (e: ActivityNotFoundException) {
                        problem = res.getString(R.string.settings_misc_tv_no_file_browser)
                    }
                },
            )
        }
        problem?.let { MidnightInlineNotice(it, tone = MidnightNoticeTone.ERROR) }
    }
}

/** The QR code, what arrives, and the arrived picture to accept before it is used. */
@Composable
private fun PhoneBackdropUpload(onBack: () -> Unit, onUsed: () -> Unit) {
    val context = LocalContext.current
    val upload = remember { PhonePictureUpload(context, AppBackdropImages.phoneUpload) }
    var link by remember { mutableStateOf<String?>(null) }
    var unreachable by remember { mutableStateOf(false) }
    val state by upload.state.collectAsState()
    DisposableEffect(upload) { onDispose { upload.close() } }
    LaunchedEffect(upload) {
        val address = try {
            upload.start()
        } catch (e: IOException) {
            DiagnosticsLog.throwable("Background upload could not listen", e)
            null
        }
        if (address == null) {
            unreachable = true
            return@LaunchedEffect
        }
        link = address
        upload.serve()
    }
    val received = (state as? PhonePictureUpload.State.Received)?.url

    MidnightDialogHost(
        onDismiss = onBack,
        header = { showClose ->
            MidnightMediaHeader(
                kicker = stringResource(R.string.settings_misc_own_background),
                title = if (received != null) {
                    stringResource(R.string.settings_misc_use_this_picture)
                } else {
                    stringResource(R.string.settings_misc_send_photo_from_phone)
                },
                metadata = null,
                onDismiss = onBack.takeIf { showClose },
            )
        },
        footer = { MidnightDialogFooter(quietText = stringResource(R.string.settings_misc_back), onQuiet = onBack) },
    ) {
        if (received != null) {
            AsyncImage(
                model = received,
                contentDescription = stringResource(R.string.settings_misc_picture_phone_sent),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Midnight.Panel2),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                MidnightQuietAction(text = stringResource(R.string.settings_misc_send_different_photo), onClick = upload::reset)
                MidnightFilledAction(
                    text = stringResource(R.string.settings_misc_use_as_background),
                    onClick = {
                        SettingsStore.setAppBackdropImage(received)
                        onUsed()
                    },
                    modifier = Modifier.midnightInitialFocus(),
                )
            }
            return@MidnightDialogHost
        }
        if (unreachable) {
            MidnightInlineNotice(
                stringResource(R.string.settings_misc_tv_not_on_network),
                tone = MidnightNoticeTone.ERROR,
            )
            return@MidnightDialogHost
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(180.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                val address = link
                if (address == null) {
                    CircularProgressIndicator(color = Color.Black)
                } else {
                    QrCodeImage(address, Modifier.fillMaxSize())
                }
            }
            Spacer(Modifier.size(20.dp))
            Column(Modifier.weight(1f)) {
                listOf(
                    stringResource(R.string.settings_misc_upload_step_scan),
                    stringResource(R.string.settings_misc_upload_step_choose),
                    stringResource(R.string.settings_misc_upload_step_check),
                ).forEachIndexed { index, step ->
                    Text(
                        "${index + 1}.  $step",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Midnight.Text,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                Text(
                    stringResource(R.string.settings_misc_same_wifi),
                    style = MaterialTheme.typography.labelSmall,
                    color = Midnight.Text3,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        link?.let {
            Text(
                stringResource(R.string.settings_misc_no_camera_open, it),
                style = MaterialTheme.typography.labelSmall,
                color = Midnight.Text3,
                textAlign = TextAlign.Start,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        when (val s = state) {
            PhonePictureUpload.State.Waiting -> Text(
                stringResource(R.string.settings_misc_waiting_for_photo),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            is PhonePictureUpload.State.Receiving -> {
                Text(stringResource(R.string.settings_misc_receiving_photo), style = MaterialTheme.typography.bodyMedium, color = Midnight.Text)
                Spacer(Modifier.height(6.dp))
                val fraction = s.fraction
                if (fraction == null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                }
            }
            is PhonePictureUpload.State.Failed -> MidnightInlineNotice(s.message, tone = MidnightNoticeTone.ERROR)
            is PhonePictureUpload.State.Received -> Unit
        }
    }
}

private const val RECENT_LIMIT = 6
private const val TRENDING_LIMIT = 8
private const val SEARCH_DEBOUNCE_MS = 150L
