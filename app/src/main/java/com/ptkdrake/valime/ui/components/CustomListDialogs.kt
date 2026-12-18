package com.ptkdrake.valime.ui.components

import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.ptkdrake.valime.data.auth.AccountService
import com.ptkdrake.valime.data.library.CustomList
import com.ptkdrake.valime.data.library.CustomListStore
import com.ptkdrake.valime.data.library.MAX_CUSTOM_LIST_NAME
import com.ptkdrake.valime.data.library.normalizedListName
import com.ptkdrake.valime.ui.adaptive.LocalAppDeviceProfile
import com.ptkdrake.valime.ui.adaptive.TvNativeTextField
import com.ptkdrake.valime.ui.adaptive.rememberTvFocusTarget
import com.ptkdrake.valime.ui.dialogs.MidnightConfirmDialog
import com.ptkdrake.valime.ui.dialogs.MidnightFilledAction
import com.ptkdrake.valime.ui.dialogs.MidnightInlineNotice
import com.ptkdrake.valime.ui.dialogs.MidnightModal
import com.ptkdrake.valime.ui.dialogs.MidnightModalTitle
import com.ptkdrake.valime.ui.dialogs.MidnightNoticeTone
import com.ptkdrake.valime.ui.dialogs.MidnightQuietAction
import com.ptkdrake.valime.ui.dialogs.midnightInitialFocus
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ptkdrake.valime.R

/** Where a list lives, in the words the naming and managing dialogs use. */
@Composable
internal fun customListHome(service: AccountService?): String = when (service) {
    AccountService.ANILIST -> stringResource(R.string.shell_list_home_anilist)
    AccountService.MAL -> stringResource(R.string.shell_list_home_mal)
    null -> stringResource(R.string.shell_list_home_local)
}

/**
 * Asks for a list's name, for a new list or a renamed one. [onSave] answers with the name it stored,
 * or null to keep the dialog open — the name is taken, or has nothing left once tidied.
 */
@Composable
internal fun CustomListNameDialog(
    title: String,
    confirmText: String,
    onSave: (String) -> String?,
    onDismiss: () -> Unit,
    initial: String = "",
) {
    val device = LocalAppDeviceProfile.current
    var value by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    val fieldFocus = rememberTvFocusTarget()
    val phoneFocus = remember { FocusRequester() }
    val res = LocalResources.current
    fun save() {
        val name = normalizedListName(value)
        if (name == null) {
            error = res.getString(R.string.shell_list_name_required)
            return
        }
        if (onSave(name) == null) error = res.getString(R.string.shell_list_name_taken, name)
    }
    MidnightModal(onDismiss = onDismiss) {
        MidnightModalTitle(
            kicker = stringResource(R.string.shell_my_lists),
            title = title,
            body = customListHome(AccountService.active),
        )
        val fieldModifier = Modifier.fillMaxWidth().padding(top = 14.dp)
        if (device.isTv) {
            TvNativeTextField(
                value = value,
                onValueChange = {
                    value = it.take(MAX_CUSTOM_LIST_NAME)
                    error = null
                },
                hint = stringResource(R.string.shell_list_name),
                modifier = fieldModifier,
                imeAction = EditorInfo.IME_ACTION_DONE,
                onImeAction = ::save,
                tvFocusTarget = fieldFocus,
                autoOpenKeyboard = true,
                autoOpenToken = title,
            )
        } else {
            OutlinedTextField(
                value = value,
                onValueChange = {
                    value = it.take(MAX_CUSTOM_LIST_NAME)
                    error = null
                },
                modifier = fieldModifier.focusRequester(phoneFocus),
                placeholder = { Text(stringResource(R.string.shell_list_name)) },
                singleLine = true,
                shape = RoundedCornerShape(9.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { save() }),
            )
        }
        error?.let { MidnightInlineNotice(it, tone = MidnightNoticeTone.ERROR) }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MidnightQuietAction(text = stringResource(R.string.shell_cancel), onClick = onDismiss, modifier = Modifier.padding(end = 6.dp))
            MidnightFilledAction(text = confirmText, onClick = ::save)
        }
    }
    LaunchedEffect(Unit) {
        if (device.isTv) {
            delay(80)
            runCatching { fieldFocus.requester.requestFocus() }
        } else {
            awaitFrame()
            runCatching { phoneFocus.requestFocus() }
        }
    }
}

/**
 * Rename or delete one list: the header's Edit on My List. Each choice opens its own dialog in place
 * of this one rather than on top of it, which a remote's Back key cannot sort out.
 */
@Composable
internal fun CustomListManageDialog(list: CustomList, onDismiss: () -> Unit) {
    var mode by remember(list.name) { mutableStateOf(ManageMode.CHOOSE) }
    val service = AccountService.active
    when (mode) {
        ManageMode.RENAME -> CustomListNameDialog(
            title = stringResource(R.string.shell_rename_list, list.name),
            confirmText = stringResource(R.string.shell_rename),
            initial = list.name,
            onSave = { name -> CustomListStore.rename(list.name, name)?.also { onDismiss() } },
            onDismiss = onDismiss,
        )
        ManageMode.DELETE -> MidnightConfirmDialog(
            kicker = stringResource(R.string.shell_delete_list),
            title = stringResource(R.string.shell_delete_list_title, list.name),
            body = buildString {
                append(
                    when (list.entries.size) {
                        0 -> stringResource(R.string.shell_delete_list_empty)
                        else -> pluralStringResource(R.plurals.shell_delete_list_with_entries, list.entries.size, list.entries.size)
                    },
                )
                append(" ")
                append(
                    when (service) {
                        AccountService.ANILIST -> stringResource(R.string.shell_delete_list_anilist)
                        AccountService.MAL -> stringResource(R.string.shell_delete_list_mal)
                        null -> stringResource(R.string.shell_delete_list_local)
                    },
                )
            },
            confirmText = stringResource(R.string.shell_delete),
            onConfirm = {
                CustomListStore.delete(list.name)
                onDismiss()
            },
            onDismiss = onDismiss,
        )
        ManageMode.CHOOSE -> MidnightModal(onDismiss = onDismiss) {
            MidnightModalTitle(
                kicker = stringResource(R.string.shell_my_lists),
                title = list.name,
                body = stringResource(R.string.shell_list_entries_summary, list.entries.size, customListHome(service)),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MidnightQuietAction(
                    text = stringResource(R.string.shell_delete),
                    onClick = { mode = ManageMode.DELETE },
                    destructive = true,
                    modifier = Modifier.padding(end = 6.dp),
                )
                MidnightQuietAction(
                    text = stringResource(R.string.shell_close),
                    onClick = onDismiss,
                    modifier = Modifier.padding(end = 6.dp),
                )
                MidnightFilledAction(
                    text = stringResource(R.string.shell_rename),
                    onClick = { mode = ManageMode.RENAME },
                    modifier = Modifier.midnightInitialFocus(),
                )
            }
        }
    }
}

private enum class ManageMode { CHOOSE, RENAME, DELETE }

/** A new list made from inside a title's menu, which also puts that title in it. */
internal fun createListWith(name: String, entry: com.ptkdrake.valime.data.library.WatchlistEntry): String? {
    val created = CustomListStore.create(name) ?: return null
    CustomListStore.setMember(created, entry, true)
    return created
}

/** Whether [anilistId] is in [list], for the checkboxes that show it. */
internal fun CustomList.holds(anilistId: Int): Boolean = entries.any { it.anilistId == anilistId }
