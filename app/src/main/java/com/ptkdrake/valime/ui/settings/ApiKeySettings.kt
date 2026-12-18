package com.ptkdrake.valime.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ptkdrake.valime.R
import com.ptkdrake.valime.data.AppGraph
import com.ptkdrake.valime.data.settings.ApiKeys
import com.ptkdrake.valime.data.settings.maskedKey
import com.ptkdrake.valime.ui.dialogs.MidnightFilledAction
import com.ptkdrake.valime.ui.dialogs.MidnightInlineNotice
import com.ptkdrake.valime.ui.dialogs.MidnightModal
import com.ptkdrake.valime.ui.dialogs.MidnightModalTitle
import com.ptkdrake.valime.ui.dialogs.MidnightNoticeTone
import com.ptkdrake.valime.ui.dialogs.MidnightQuietAction
import com.ptkdrake.valime.ui.dialogs.MidnightSettingRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Which of the app's third-party keys a row edits. */
internal enum class ApiKeyKind { TMDB, OPEN_SUBTITLES }

/**
 * One Settings row for a third-party API key, with the dialog that edits it.
 *
 * The row says where the key in use comes from — the viewer's own, the build's, or none — and the
 * dialog checks a new key against the service before keeping it, so a pasted typo is caught here
 * rather than as features that silently stay off.
 */
@Composable
internal fun ApiKeyRow(kind: ApiKeyKind) {
    val userKey by when (kind) {
        ApiKeyKind.TMDB -> ApiKeys.tmdbUserToken
        ApiKeyKind.OPEN_SUBTITLES -> ApiKeys.openSubtitlesUserKey
    }.collectAsState()
    val buildHasKey = when (kind) {
        ApiKeyKind.TMDB -> ApiKeys.buildHasTmdbToken
        ApiKeyKind.OPEN_SUBTITLES -> ApiKeys.buildHasOpenSubtitlesKey
    }
    var editing by remember { mutableStateOf(false) }
    MidnightSettingRow(
        title = stringResource(if (kind == ApiKeyKind.TMDB) R.string.api_key_tmdb_title else R.string.api_key_opensubtitles_title),
        description = stringResource(if (kind == ApiKeyKind.TMDB) R.string.api_key_tmdb_description else R.string.api_key_opensubtitles_description),
        value = when {
            userKey.isNotBlank() -> maskedKey(userKey)
            buildHasKey -> stringResource(R.string.api_key_value_build)
            else -> stringResource(R.string.api_key_value_none)
        },
        onClick = { editing = true },
    )
    if (editing) {
        ApiKeyDialog(kind = kind, hasUserKey = userKey.isNotBlank(), buildHasKey = buildHasKey, onDismiss = { editing = false })
    }
}

@Composable
private fun ApiKeyDialog(kind: ApiKeyKind, hasUserKey: Boolean, buildHasKey: Boolean, onDismiss: () -> Unit) {
    val res = LocalResources.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun save(value: String) {
        when (kind) {
            ApiKeyKind.TMDB -> ApiKeys.setTmdbToken(value)
            ApiKeyKind.OPEN_SUBTITLES -> ApiKeys.setOpenSubtitlesKey(value)
        }
    }

    MidnightModal(onDismiss = { if (!busy) onDismiss() }) {
        MidnightModalTitle(
            kicker = stringResource(R.string.api_key_kicker),
            title = stringResource(if (kind == ApiKeyKind.TMDB) R.string.api_key_tmdb_title else R.string.api_key_opensubtitles_title),
            body = stringResource(if (kind == ApiKeyKind.TMDB) R.string.api_key_tmdb_help else R.string.api_key_opensubtitles_help) +
                if (buildHasKey) "\n\n" + stringResource(R.string.api_key_build_fallback) else "",
        )
        OutlinedTextField(
            value = input,
            onValueChange = { input = it; error = null },
            label = {
                Text(stringResource(if (kind == ApiKeyKind.TMDB) R.string.api_key_tmdb_field else R.string.api_key_opensubtitles_field))
            },
            enabled = !busy,
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
        )
        error?.let { MidnightInlineNotice(it, tone = MidnightNoticeTone.ERROR) }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasUserKey) {
                MidnightQuietAction(
                    text = stringResource(R.string.api_key_remove),
                    onClick = { save(""); onDismiss() },
                    enabled = !busy,
                    destructive = true,
                )
            }
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MidnightQuietAction(text = stringResource(R.string.settings_main_cancel), onClick = onDismiss, enabled = !busy)
                MidnightFilledAction(
                    text = stringResource(if (busy) R.string.api_key_checking else R.string.api_key_save),
                    enabled = !busy && input.isNotBlank(),
                    modifier = Modifier.padding(start = 4.dp),
                    onClick = {
                        val candidate = input.trim()
                        busy = true
                        scope.launch {
                            val accepted = try {
                                when (kind) {
                                    ApiKeyKind.TMDB -> AppGraph.tmdb.verifyToken(candidate)
                                    ApiKeyKind.OPEN_SUBTITLES -> AppGraph.openSubtitles.verifyApiKey(candidate)
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null
                            }
                            busy = false
                            when (accepted) {
                                true -> { save(candidate); onDismiss() }
                                false -> error = res.getString(R.string.api_key_rejected)
                                null -> error = res.getString(R.string.api_key_unreachable)
                            }
                        }
                    },
                )
            }
        }
    }
}
