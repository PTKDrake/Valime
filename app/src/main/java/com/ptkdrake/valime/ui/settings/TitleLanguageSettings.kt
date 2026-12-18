package com.ptkdrake.valime.ui.settings

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.ptkdrake.valime.R
import com.ptkdrake.valime.data.settings.ExtraTitleLanguage
import com.ptkdrake.valime.data.settings.SettingsStore
import com.ptkdrake.valime.ui.dialogs.MidnightDialogFooter
import com.ptkdrake.valime.ui.dialogs.MidnightDialogHost
import com.ptkdrake.valime.ui.dialogs.MidnightHelper
import com.ptkdrake.valime.ui.dialogs.MidnightMediaHeader
import com.ptkdrake.valime.ui.dialogs.MidnightSelectionRow
import com.ptkdrake.valime.ui.dialogs.MidnightSettingRow

internal fun ExtraTitleLanguage.displayLabel(res: Resources): String = when (this) {
    ExtraTitleLanguage.ROMAJI -> res.getString(R.string.title_language_romaji)
    else -> languageName(storedValue, res)
}

/** The Settings row for the names listed under a show's title, with its multi-choice picker. */
@Composable
internal fun ExtraTitleLanguagesRow() {
    val res = LocalResources.current
    val selected by SettingsStore.extraTitleLanguages.collectAsState()
    var picking by remember { mutableStateOf(false) }
    MidnightSettingRow(
        title = stringResource(R.string.title_languages_setting),
        description = stringResource(R.string.title_languages_description),
        value = if (selected.isEmpty()) {
            stringResource(R.string.title_languages_off)
        } else {
            ExtraTitleLanguage.entries.filter { it in selected }.joinToString(", ") { it.displayLabel(res) }
        },
        onClick = { picking = true },
    )
    if (picking) {
        MidnightDialogHost(
            onDismiss = { picking = false },
            header = { showClose ->
                MidnightMediaHeader(
                    kicker = stringResource(R.string.settings_section_app),
                    title = stringResource(R.string.title_languages_setting),
                    metadata = null,
                    onDismiss = { picking = false }.takeIf { showClose },
                )
            },
            footer = {
                MidnightDialogFooter(
                    extraQuietText = stringResource(R.string.title_languages_clear).takeIf { selected.isNotEmpty() },
                    onExtraQuiet = { SettingsStore.setExtraTitleLanguages(emptySet()) },
                    quietText = stringResource(R.string.settings_main_done),
                    onQuiet = { picking = false },
                )
            },
        ) {
            MidnightHelper(stringResource(R.string.title_languages_helper))
            ExtraTitleLanguage.entries.forEach { language ->
                MidnightSelectionRow(
                    title = language.displayLabel(res),
                    selected = language in selected,
                    onSelectedChange = { on ->
                        SettingsStore.setExtraTitleLanguages(if (on) selected + language else selected - language)
                    },
                    claimInitialFocus = language == ExtraTitleLanguage.entries.first(),
                )
            }
        }
    }
}
