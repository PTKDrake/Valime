package com.ptkdrake.valime.ui.settings

import androidx.compose.ui.res.stringResource
import com.ptkdrake.valime.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.ptkdrake.valime.data.library.CustomListStore
import com.ptkdrake.valime.data.library.listKey
import com.ptkdrake.valime.data.settings.SettingsStore
import com.ptkdrake.valime.ui.dialogs.MidnightDialogFooter
import com.ptkdrake.valime.ui.dialogs.MidnightDialogHost
import com.ptkdrake.valime.ui.dialogs.MidnightHelper
import com.ptkdrake.valime.ui.dialogs.MidnightInlineNotice
import com.ptkdrake.valime.ui.dialogs.MidnightModalTitle
import com.ptkdrake.valime.ui.dialogs.MidnightSelectionRow

/**
 * Which of the MyAnimeList account's tags show up as lists on My List.
 *
 * On MAL a custom list is a tag, so every tag the viewer ever used for their own bookkeeping comes
 * with the account. Unticking one only stops it being shown here: the tag stays on MyAnimeList as
 * it was, and the app writes it back unchanged whenever it touches a title that carries it.
 */
@Composable
internal fun MalTagsDialog(onDismiss: () -> Unit) {
    val tags by CustomListStore.malTags.collectAsState()
    val hidden by SettingsStore.hiddenMalTags.collectAsState()
    fun isHidden(tag: String) = hidden.any { listKey(it) == listKey(tag) }
    MidnightDialogHost(
        onDismiss = onDismiss,
        header = {
            MidnightModalTitle(
                kicker = "MyAnimeList",
                title = stringResource(R.string.settings_misc_mal_tags_title),
                body = stringResource(R.string.settings_misc_mal_tags_body),
            )
        },
        footer = { MidnightDialogFooter(quietText = stringResource(R.string.settings_misc_done), onQuiet = onDismiss) },
    ) {
        if (tags.isEmpty()) {
            MidnightInlineNotice(
                stringResource(R.string.settings_misc_mal_tags_empty),
            )
            return@MidnightDialogHost
        }
        MidnightHelper(stringResource(R.string.settings_misc_mal_tags_shown_count, tags.count { !isHidden(it) }, tags.size))
        tags.forEachIndexed { index, tag ->
            MidnightSelectionRow(
                title = tag,
                selected = !isHidden(tag),
                onSelectedChange = { show ->
                    val others = hidden.filterNot { listKey(it) == listKey(tag) }.toSet()
                    SettingsStore.setHiddenMalTags(if (show) others else others + tag)
                    // Takes effect on the next refresh; asking for one now makes it immediate.
                    com.ptkdrake.valime.data.library.LibraryStore.refreshRemoteLibrary(force = true)
                },
                claimInitialFocus = index == 0,
            )
        }
    }
}
