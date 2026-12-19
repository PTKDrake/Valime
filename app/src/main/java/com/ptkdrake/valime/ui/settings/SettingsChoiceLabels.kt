package com.ptkdrake.valime.ui.settings

import android.content.res.Resources
import com.ptkdrake.valime.R
import com.ptkdrake.valime.data.remote.DohProvider
import com.ptkdrake.valime.data.settings.AppBackdropDim
import com.ptkdrake.valime.data.settings.CaptionBackgroundColor
import com.ptkdrake.valime.data.settings.CaptionEdgeStyle
import com.ptkdrake.valime.data.settings.CaptionFont
import com.ptkdrake.valime.data.settings.CaptionPosition
import com.ptkdrake.valime.data.settings.CaptionTextColor
import com.ptkdrake.valime.data.settings.AppBackdropSource
import com.ptkdrake.valime.data.settings.ClockFormat
import com.ptkdrake.valime.data.settings.DefaultQuality
import com.ptkdrake.valime.data.settings.DiscordStatus
import com.ptkdrake.valime.data.settings.DownloadDestination
import com.ptkdrake.valime.data.settings.DownloadQuality
import com.ptkdrake.valime.data.settings.FormFactorPreference
import com.ptkdrake.valime.data.settings.GlassSection
import com.ptkdrake.valime.data.settings.PlaybackBufferSize
import com.ptkdrake.valime.data.settings.DefaultSourceKind
import com.ptkdrake.valime.data.settings.TorrentCacheSize
import com.ptkdrake.valime.data.settings.TorrentResolution
import com.ptkdrake.valime.data.settings.TorrentUploadLimit
import com.ptkdrake.valime.data.settings.PlayerContentScale
import com.ptkdrake.valime.data.settings.PosterElement
import com.ptkdrake.valime.data.settings.PreferredAudioLanguage
import com.ptkdrake.valime.data.settings.SourceFilterLanguage
import com.ptkdrake.valime.data.settings.ThemeAccent
import com.ptkdrake.valime.data.settings.ThemeBackground
import com.ptkdrake.valime.data.settings.ThemeContrast
import com.ptkdrake.valime.data.settings.ThemePreset
import com.ptkdrake.valime.data.settings.ThemeStyle
import com.ptkdrake.valime.data.settings.UiScale
import com.ptkdrake.valime.data.settings.VideoCacheSize
import com.ptkdrake.valime.ui.adaptive.AppFormFactor
import com.ptkdrake.valime.ui.profile.MalImportProgress
import com.ptkdrake.valime.ui.profile.MalImportStage

/*
 * The settings choices as the menu language writes them.
 *
 * The enums in data/settings keep their English `label` and `description`: they are stored,
 * backed up, logged and matched against (SourceFilterLanguage.fromLabel), and the data layer has no
 * Resources to hand. What Settings draws goes through these instead, the same split
 * [localizedSettingTitle] makes for the row titles. A choice whose label is a number or a brand
 * (1080p, 256 MB, Google) is drawn as written.
 */

internal fun ThemeBackground.displayLabel(res: Resources): String = res.getString(
    when (this) {
        ThemeBackground.AMOLED -> R.string.settings_rv_bg_amoled
        ThemeBackground.DARK -> R.string.settings_rv_bg_dark
    },
)

internal fun ThemeBackground.displayDescription(res: Resources): String = res.getString(
    when (this) {
        ThemeBackground.AMOLED -> R.string.settings_rv_bg_amoled_desc
        ThemeBackground.DARK -> R.string.settings_rv_bg_dark_desc
    },
)

internal fun ThemeAccent.displayLabel(res: Resources): String = res.getString(
    when (this) {
        ThemeAccent.MONOCHROME -> R.string.settings_rv_accent_monochrome
        ThemeAccent.WALLPAPER -> R.string.settings_rv_accent_wallpaper
        ThemeAccent.CUSTOM -> R.string.settings_rv_accent_custom
        ThemeAccent.PURPLE -> R.string.settings_rv_accent_purple
        ThemeAccent.NEON_GREEN -> R.string.settings_rv_accent_neon_green
        ThemeAccent.BLOOD_RED -> R.string.settings_rv_accent_blood_red
        ThemeAccent.OCEAN_BLUE -> R.string.settings_rv_accent_ocean_blue
        ThemeAccent.CYAN -> R.string.settings_rv_accent_cyan
        ThemeAccent.SAKURA_PINK -> R.string.settings_rv_accent_sakura_pink
        ThemeAccent.SUNSET_ORANGE -> R.string.settings_rv_accent_sunset_orange
        ThemeAccent.GOLD -> R.string.settings_rv_accent_gold
        ThemeAccent.EMERALD -> R.string.settings_rv_accent_emerald
    },
)

internal fun ThemeStyle.displayLabel(res: Resources): String = res.getString(
    when (this) {
        ThemeStyle.VIVID -> R.string.settings_rv_style_vivid
        ThemeStyle.TONAL -> R.string.settings_rv_style_tonal
        ThemeStyle.NEUTRAL -> R.string.settings_rv_style_neutral
        ThemeStyle.VIBRANT -> R.string.settings_rv_style_vibrant
    },
)

internal fun ThemeStyle.displayDescription(res: Resources): String = res.getString(
    when (this) {
        ThemeStyle.VIVID -> R.string.settings_rv_style_vivid_desc
        ThemeStyle.TONAL -> R.string.settings_rv_style_tonal_desc
        ThemeStyle.NEUTRAL -> R.string.settings_rv_style_neutral_desc
        ThemeStyle.VIBRANT -> R.string.settings_rv_style_vibrant_desc
    },
)

internal fun ThemeContrast.displayLabel(res: Resources): String = res.getString(
    when (this) {
        ThemeContrast.STANDARD -> R.string.settings_rv_contrast_standard
        ThemeContrast.MEDIUM -> R.string.settings_rv_contrast_medium
        ThemeContrast.HIGH -> R.string.settings_rv_contrast_high
    },
)

internal fun ThemeContrast.displayDescription(res: Resources): String = res.getString(
    when (this) {
        ThemeContrast.STANDARD -> R.string.settings_rv_contrast_standard_desc
        ThemeContrast.MEDIUM -> R.string.settings_rv_contrast_medium_desc
        ThemeContrast.HIGH -> R.string.settings_rv_contrast_high_desc
    },
)

internal fun ThemePreset.displayLabel(res: Resources): String = res.getString(
    when (this) {
        ThemePreset.MIDNIGHT -> R.string.settings_rv_preset_midnight
        ThemePreset.CRIMSON_NIGHT -> R.string.settings_rv_preset_crimson_night
        ThemePreset.TOXIC -> R.string.settings_rv_preset_toxic
        ThemePreset.ROYAL -> R.string.settings_rv_preset_royal
        ThemePreset.DEEP_SEA -> R.string.settings_rv_preset_deep_sea
        ThemePreset.CYBER -> R.string.settings_rv_preset_cyber
        ThemePreset.SAKURA -> R.string.settings_rv_preset_sakura
        ThemePreset.EMBER -> R.string.settings_rv_preset_ember
        ThemePreset.GILDED -> R.string.settings_rv_preset_gilded
        ThemePreset.FOREST -> R.string.settings_rv_preset_forest
        ThemePreset.HIGH_CONTRAST -> R.string.settings_rv_preset_high_contrast
    },
)

internal fun AppBackdropSource.displayLabel(res: Resources): String = res.getString(
    when (this) {
        AppBackdropSource.NONE -> R.string.settings_rv_backdrop_none
        AppBackdropSource.ANIME -> R.string.settings_rv_backdrop_anime
        AppBackdropSource.IMAGE -> R.string.settings_rv_backdrop_image
    },
)

internal fun AppBackdropSource.displayDescription(res: Resources): String = res.getString(
    when (this) {
        AppBackdropSource.NONE -> R.string.settings_rv_backdrop_none_desc
        AppBackdropSource.ANIME -> R.string.settings_rv_backdrop_anime_desc
        AppBackdropSource.IMAGE -> R.string.settings_rv_backdrop_image_desc
    },
)

internal fun AppBackdropDim.displayLabel(res: Resources): String = res.getString(
    when (this) {
        AppBackdropDim.LIGHT -> R.string.settings_rv_dim_light
        AppBackdropDim.MEDIUM -> R.string.settings_rv_dim_medium
        AppBackdropDim.STRONG -> R.string.settings_rv_dim_strong
    },
)

internal fun AppBackdropDim.displayDescription(res: Resources): String = res.getString(
    when (this) {
        AppBackdropDim.LIGHT -> R.string.settings_rv_dim_light_desc
        AppBackdropDim.MEDIUM -> R.string.settings_rv_dim_medium_desc
        AppBackdropDim.STRONG -> R.string.settings_rv_dim_strong_desc
    },
)

internal fun GlassSection.displayLabel(res: Resources): String = res.getString(
    when (this) {
        GlassSection.NAVIGATION -> R.string.settings_rv_glass_navigation
        GlassSection.HOME -> R.string.settings_rv_glass_home
        GlassSection.DETAILS -> R.string.settings_rv_glass_details
        GlassSection.BROWSE -> R.string.settings_rv_glass_browse
        GlassSection.POPUPS -> R.string.settings_rv_glass_popups
        GlassSection.REFRESH -> R.string.settings_rv_glass_refresh
    },
)

internal fun GlassSection.displayDescription(res: Resources): String = res.getString(
    when (this) {
        GlassSection.NAVIGATION -> R.string.settings_rv_glass_navigation_desc
        GlassSection.HOME -> R.string.settings_rv_glass_home_desc
        GlassSection.DETAILS -> R.string.settings_rv_glass_details_desc
        GlassSection.BROWSE -> R.string.settings_rv_glass_browse_desc
        GlassSection.POPUPS -> R.string.settings_rv_glass_popups_desc
        GlassSection.REFRESH -> R.string.settings_rv_glass_refresh_desc
    },
)

internal fun ClockFormat.displayLabel(res: Resources): String = res.getString(
    when (this) {
        ClockFormat.SYSTEM -> R.string.settings_rv_clock_system
        ClockFormat.TWELVE_HOUR -> R.string.settings_rv_clock_12
        ClockFormat.TWENTY_FOUR_HOUR -> R.string.settings_rv_clock_24
    },
)

internal fun FormFactorPreference.displayLabel(res: Resources): String = res.getString(
    when (this) {
        FormFactorPreference.AUTOMATIC -> R.string.settings_rv_form_automatic
        FormFactorPreference.TELEVISION -> R.string.settings_rv_form_tv
        FormFactorPreference.HANDHELD -> R.string.settings_rv_form_handheld
    },
)

/** The layout Automatic landed on, as the Layout row names it after the choice. */
internal fun AppFormFactor.displayLabel(res: Resources): String = res.getString(
    when (this) {
        AppFormFactor.PHONE -> R.string.settings_rv_device_phone
        AppFormFactor.TABLET -> R.string.settings_rv_device_tablet
        AppFormFactor.TV -> R.string.settings_rv_device_tv
    },
)

internal fun UiScale.displayLabel(res: Resources): String = res.getString(
    when (this) {
        UiScale.SMALL -> R.string.settings_rv_size_small
        UiScale.MEDIUM -> R.string.settings_rv_size_medium
        UiScale.LARGE -> R.string.settings_rv_size_large
    },
)

internal fun DiscordStatus.displayLabel(res: Resources): String = res.getString(
    when (this) {
        DiscordStatus.ONLINE -> R.string.settings_rv_discord_online
        DiscordStatus.IDLE -> R.string.settings_rv_discord_idle
        DiscordStatus.DO_NOT_DISTURB -> R.string.settings_rv_discord_dnd
    },
)

internal fun DefaultQuality.displayLabel(res: Resources): String = when (this) {
    DefaultQuality.AUTO -> res.getString(R.string.settings_rv_quality_auto)
    DefaultQuality.HIGHEST -> res.getString(R.string.settings_rv_quality_highest)
    DefaultQuality.P360 -> res.getString(R.string.settings_rv_quality_data_saver, "${maxHeight}p")
    else -> label
}

internal fun DownloadQuality.displayLabel(res: Resources): String = when (this) {
    DownloadQuality.BEST -> res.getString(R.string.settings_rv_quality_best)
    else -> label
}

internal fun DownloadDestination.displayLabel(res: Resources): String = res.getString(
    when (this) {
        DownloadDestination.APP_ONLY -> R.string.settings_rv_dest_app
        DownloadDestination.DEVICE_ONLY -> R.string.settings_rv_dest_device
        DownloadDestination.BOTH -> R.string.settings_rv_dest_both
    },
)

internal fun PlaybackBufferSize.displayLabel(res: Resources): String = res.getString(
    when (this) {
        PlaybackBufferSize.AUTOMATIC -> R.string.settings_rv_automatic
        PlaybackBufferSize.SMALL -> R.string.settings_rv_size_small
        PlaybackBufferSize.MEDIUM -> R.string.settings_rv_size_medium
        PlaybackBufferSize.LARGE -> R.string.settings_rv_size_large
        PlaybackBufferSize.VERY_LARGE -> R.string.settings_rv_size_very_large
    },
)

internal fun PlaybackBufferSize.displayDescription(res: Resources): String = res.getString(
    when (this) {
        PlaybackBufferSize.AUTOMATIC -> R.string.settings_rv_buffer_auto_desc
        PlaybackBufferSize.SMALL -> R.string.settings_rv_buffer_small_desc
        PlaybackBufferSize.MEDIUM -> R.string.settings_rv_buffer_medium_desc
        PlaybackBufferSize.LARGE -> R.string.settings_rv_buffer_large_desc
        PlaybackBufferSize.VERY_LARGE -> R.string.settings_rv_buffer_very_large_desc
    },
)

internal fun VideoCacheSize.displayLabel(res: Resources): String = when (this) {
    VideoCacheSize.AUTOMATIC -> res.getString(R.string.settings_rv_automatic)
    VideoCacheSize.OFF -> res.getString(R.string.settings_main_off)
    else -> label
}

internal fun PlayerContentScale.displayLabel(res: Resources): String = res.getString(
    when (this) {
        PlayerContentScale.FIT -> R.string.settings_rv_scale_fit
        PlayerContentScale.CROP -> R.string.settings_rv_scale_crop
        PlayerContentScale.FILL -> R.string.settings_rv_scale_fill
    },
)

internal fun PosterElement.displayLabel(res: Resources): String = res.getString(
    when (this) {
        PosterElement.SCORE -> R.string.settings_rv_poster_score
        PosterElement.DUB -> R.string.settings_rv_poster_dub
        PosterElement.NEW_EPISODES -> R.string.settings_rv_poster_new
        PosterElement.PROGRESS -> R.string.settings_rv_poster_progress
        PosterElement.ADULT -> R.string.settings_rv_poster_adult
        PosterElement.TITLE -> R.string.settings_rv_poster_title
        PosterElement.DETAILS -> R.string.settings_rv_poster_details
    },
)

internal fun PosterElement.displayDescription(res: Resources): String = res.getString(
    when (this) {
        PosterElement.SCORE -> R.string.settings_rv_poster_score_desc
        PosterElement.DUB -> R.string.settings_rv_poster_dub_desc
        PosterElement.NEW_EPISODES -> R.string.settings_rv_poster_new_desc
        PosterElement.PROGRESS -> R.string.settings_rv_poster_progress_desc
        PosterElement.ADULT -> R.string.settings_rv_poster_adult_desc
        PosterElement.TITLE -> R.string.settings_rv_poster_title_desc
        PosterElement.DETAILS -> R.string.settings_rv_poster_details_desc
    },
)

/** Automatic and None are sentences; a resolver is its brand, with what it filters translated. */
internal fun DohProvider.displayLabel(res: Resources): String = when (this) {
    DohProvider.AUTO -> res.getString(R.string.settings_rv_automatic)
    DohProvider.NONE -> res.getString(R.string.settings_rv_doh_none)
    else -> label
}

internal fun DohProvider.displayDescription(res: Resources): String {
    val host = description.substringBefore(" · ")
    return when (this) {
        DohProvider.AUTO -> res.getString(R.string.settings_rv_doh_auto_desc)
        DohProvider.NONE -> res.getString(R.string.settings_rv_doh_none_desc)
        DohProvider.ADGUARD -> res.getString(R.string.settings_rv_doh_ads, host)
        DohProvider.CLOUDFLARE_SECURITY, DohProvider.QUAD9 -> res.getString(R.string.settings_rv_doh_malicious, host)
        else -> res.getString(R.string.settings_rv_doh_no_filter, host)
    }
}

internal fun PreferredAudioLanguage.displayLabel(res: Resources): String =
    if (this == PreferredAudioLanguage.AUTOMATIC) {
        res.getString(R.string.settings_rv_automatic)
    } else {
        languageName(storedValue, res)
    }

internal fun SourceFilterLanguage.displayLabel(res: Resources): String = languageName(storedValue, res)

/** The MyAnimeList import's progress line under its row. */
internal fun MalImportProgress.displayLabel(res: Resources): String = when (stage) {
    MalImportStage.READING -> res.getString(R.string.settings_rv_mal_reading)
    MalImportStage.PARSING -> res.getString(R.string.settings_rv_mal_parsing)
    MalImportStage.MATCHING -> if (total > 0) {
        res.getString(R.string.settings_rv_mal_matching_count, completed, total)
    } else {
        res.getString(R.string.settings_rv_mal_matching)
    }
    MalImportStage.SAVING -> res.getString(R.string.settings_rv_mal_saving)
}

internal fun CaptionPosition.displayLabel(res: Resources): String = res.getString(
    when (this) {
        CaptionPosition.BOTTOM -> R.string.caption_pos_bottom
        CaptionPosition.TOP -> R.string.caption_pos_top
    },
)

internal fun CaptionTextColor.displayLabel(res: Resources): String = res.getString(
    when (this) {
        CaptionTextColor.WHITE -> R.string.caption_color_white
        CaptionTextColor.YELLOW -> R.string.caption_color_yellow
        CaptionTextColor.CYAN -> R.string.caption_color_cyan
        CaptionTextColor.GREEN -> R.string.caption_color_green
        CaptionTextColor.MAGENTA -> R.string.caption_color_magenta
    },
)

internal fun CaptionBackgroundColor.displayLabel(res: Resources): String = res.getString(
    when (this) {
        CaptionBackgroundColor.BLACK -> R.string.caption_color_black
        CaptionBackgroundColor.GRAY -> R.string.caption_color_gray
        CaptionBackgroundColor.NAVY -> R.string.caption_color_navy
        CaptionBackgroundColor.WHITE -> R.string.caption_color_white
    },
)

internal fun CaptionFont.displayLabel(res: Resources): String = res.getString(
    when (this) {
        CaptionFont.SANS -> R.string.caption_font_sans
        CaptionFont.SERIF -> R.string.caption_font_serif
        CaptionFont.MONOSPACE -> R.string.caption_font_mono
        CaptionFont.CONDENSED -> R.string.caption_font_narrow
        CaptionFont.CASUAL -> R.string.caption_font_casual
        CaptionFont.CURSIVE -> R.string.caption_font_script
    },
)

internal fun CaptionEdgeStyle.displayLabel(res: Resources): String = res.getString(
    when (this) {
        CaptionEdgeStyle.NONE -> R.string.caption_edge_none
        CaptionEdgeStyle.OUTLINE -> R.string.caption_edge_outline
        CaptionEdgeStyle.DROP_SHADOW -> R.string.caption_edge_shadow
    },
)

internal fun TorrentUploadLimit.displayLabel(res: Resources): String = res.getString(
    when (this) {
        TorrentUploadLimit.MINIMAL -> R.string.torrent_upload_minimal
        TorrentUploadLimit.LOW -> R.string.torrent_upload_low
        TorrentUploadLimit.HIGH -> R.string.torrent_upload_high
        TorrentUploadLimit.UNLIMITED -> R.string.torrent_upload_unlimited
    },
)

internal fun TorrentResolution.displayLabel(res: Resources): String =
    if (this == TorrentResolution.ANY) res.getString(R.string.torrent_resolution_any) else label

/** Sizes are written the same way in every language this app ships. */
internal fun TorrentCacheSize.displayLabel(): String = label

internal fun DefaultSourceKind.displayLabel(res: Resources): String = res.getString(
    when (this) {
        DefaultSourceKind.STREAM -> R.string.source_kind_stream
        DefaultSourceKind.TORRENT -> R.string.source_kind_torrent
        DefaultSourceKind.ALL -> R.string.source_kind_all
    },
)

internal fun DefaultSourceKind.displayDescription(res: Resources): String = res.getString(
    when (this) {
        DefaultSourceKind.STREAM -> R.string.source_kind_stream_desc
        DefaultSourceKind.TORRENT -> R.string.source_kind_torrent_desc
        DefaultSourceKind.ALL -> R.string.source_kind_all_desc
    },
)
