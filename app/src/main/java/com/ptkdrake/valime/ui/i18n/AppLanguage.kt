package com.ptkdrake.valime.ui.i18n

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.ptkdrake.valime.data.settings.MenuLanguage
import java.util.Locale

/**
 * Draws [content] in the language chosen under Settings › App › Language.
 *
 * The app's text lives in `res/values/strings.xml` (English) with one translation per
 * `res/values-xx/` folder, read through `stringResource`. Compose resolves those through
 * [LocalResources], so swapping that one local for resources configured with the chosen locale
 * re-translates everything below it at once, with no activity restart and without touching
 * [LocalContext] — which code all over the app unwraps to find its Activity.
 *
 * [MenuLanguage.SYSTEM] provides nothing and leaves Android to match the device's language,
 * falling back to English for a language that has no folder yet.
 */
@Composable
fun ProvideAppLanguage(language: MenuLanguage, content: @Composable () -> Unit) {
    val tag = language.localeTag
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val systemResources = LocalResources.current
    val resources = remember(tag, configuration, context, systemResources) {
        if (tag == null) return@remember systemResources
        val localized = Configuration(configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
        context.createConfigurationContext(localized).resources
    }
    // Always the same provider, whatever the choice: switching between System and a fixed language
    // must only swap the value, never the shape of the tree, or every screen's state below
    // (navigation, the launch splash's saved "already shown") would be thrown away and rebuilt.
    CompositionLocalProvider(LocalResources provides resources, content = content)
}
