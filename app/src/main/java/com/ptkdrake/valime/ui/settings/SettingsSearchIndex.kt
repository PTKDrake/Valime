package com.ptkdrake.valime.ui.settings

import android.content.res.Resources
import com.ptkdrake.valime.BuildConfig
import com.ptkdrake.valime.R
import com.ptkdrake.valime.data.BrandLinks
import com.ptkdrake.valime.data.update.NostrUpdateSource

/**
 * One setting as the search field knows it: what it is called, which category holds it, and the
 * words somebody might reach for instead of its name.
 *
 * [keywords] carry the vocabulary the titles do not. Nobody types "Prefer dubbed audio" — they type
 * "dub". Nobody looks for "Blur episode images" by name; they look for "spoilers", which is the
 * thing the setting is actually for.
 */
internal data class SettingsSearchEntry(
    val sectionId: String,
    val sectionTitle: String,
    val title: String,
    val keywords: List<String> = emptyList(),
    /** [title] as drawn in the menu language; [title] itself stays the row's English identity. */
    val label: String = title,
    /** [sectionTitle] as drawn in the menu language. */
    val sectionLabel: String = sectionTitle,
)

/**
 * Every setting the page can open to, in the order the sections appear on the index.
 *
 * Hand-written rather than derived, because the rows are Compose calls scattered across two
 * thousand lines and there is nothing to enumerate at runtime. The cost is that it can drift from
 * the screen; `SettingsSearchIndexTest` pins the section ids against the real ones so at least a
 * renamed or removed *section* cannot go unnoticed.
 *
 * [isTv] follows the rows: Interface size and Spoken feedback are television-only, because a phone
 * reaches both through Android's own settings, and a television has no bars to keep on screen.
 */
internal fun settingsSearchEntries(
    isTv: Boolean,
    /** [BuildConfig.UPDATE_CHECKS_ENABLED]: off, the two update rows give way to "Releases on GitHub". */
    updateChecks: Boolean = BuildConfig.UPDATE_CHECKS_ENABLED,
    /** Whether the Announcements switch is drawn, which needs a Nostr signing key. */
    announcements: Boolean = NostrUpdateSource.isConfigured,
    /** Whether the Discord row is drawn, which needs an invite. */
    discord: Boolean = BrandLinks.discordInvite != null,
    /** The torrent rows under the switch are only drawn while torrent streaming is on. */
    torrentStreaming: Boolean = false,
): List<SettingsSearchEntry> = buildList {
    fun section(id: String, title: String, rows: List<Pair<String, List<String>>>) {
        rows.forEach { (row, keywords) -> add(SettingsSearchEntry(id, title, row, keywords)) }
    }
    section(
        "player", "Player",
        listOfNotNull(
            "Play when an episode opens" to listOf("autoplay", "start", "automatic"),
            "Open episodes in external player" to
                listOf("external", "video", "player", "vlc", "mpv", "automatic"),
            "External player" to
                listOf("external", "video", "player", "app", "open with", "chooser", "default",
                    "vlc", "mpv", "mpvnova", "nova", "mx player", "just player", "vimu"),
            "Autoplay next episode" to listOf("autoplay", "next", "continue", "binge"),
            "Keep playing in a mini player" to
                listOf("mini", "pip", "picture in picture", "floating", "background", "home"),
            "Show details when paused" to listOf("pause", "description", "synopsis"),
            "Auto-skip intro, recap and outro" to listOf("skip", "opening", "ending", "op", "ed"),
            "Skip filler episodes" to listOf("skip", "filler", "canon", "next", "autoplay"),
            "Skip button" to listOf("skip", "button"),
            "Skip button length" to listOf("skip", "seconds", "length", "85"),
            "Watched at" to listOf("progress", "watched", "percent", "complete"),
            "Default quality" to listOf("quality", "resolution", "1080", "720", "480", "data"),
            "Buffer size" to listOf("buffer", "buffering", "stutter", "stall", "freeze", "lag",
                "loading", "cache", "network", "wifi", "memory"),
            "Playback speed" to listOf("speed", "fast", "slow", "2x"),
            "Hold to change speed" to listOf("hold", "long press", "gesture", "toggle"),
            "Hold speed" to listOf("hold", "long press", "fast", "slow", "0.5x", "2x", "4x"),
            "Preferred audio language" to listOf("audio", "language", "dub", "english"),
            "Second choice audio" to listOf("audio", "language", "fallback"),
            "Default screen size" to listOf("screen", "size", "zoom", "crop", "fill", "aspect"),
            "Prefer dubbed audio" to listOf("dub", "dubbed", "sub", "audio"),
            "Brightness and volume gestures" to listOf("gesture", "brightness", "volume", "swipe"),
            "Drag to seek" to listOf("gesture", "seek", "scrub", "drag", "swipe"),
            ("Swipe gestures upright" to listOf("gesture", "swipe", "portrait", "upright", "vertical",
                "brightness", "volume", "seek")).takeIf { !isTv },
            "Status bar over the player" to listOf("status", "bar", "fullscreen", "notch"),
            "Clock and finishing time" to listOf("clock", "time", "ends", "ending", "finish",
                "bedtime", "night", "late", "watch"),
            ("Press Back twice to leave" to listOf("back", "exit", "leave", "twice", "double",
                "accident", "remote")).takeIf { isTv },
        ),
    )
    section(
        "subtitles", "Subtitles",
        listOf(
            "Show subtitles by default" to listOf("subtitle", "caption", "cc", "default"),
            "Also on dubbed audio" to listOf("subtitle", "dub", "caption"),
            "Preferred subtitle language" to listOf("subtitle", "language", "english"),
            "Second choice subtitles" to listOf("subtitle", "language", "fallback"),
            "Caption appearance" to listOf(
                "caption", "subtitle", "font", "size", "colour", "color", "background", "position",
                "opacity", "transparent", "move", "drag", "place", "margin",
            ),
            "OpenSubtitles" to listOf("opensubtitles", "account", "download", "subtitle"),
            "Subtitle search language" to listOf("opensubtitles", "language", "search"),
        ),
    )
    section(
        "downloads", "Downloads",
        listOf(
            "Download resolution" to listOf("download", "quality", "resolution", "size"),
            "Where downloads go" to listOf("download", "location", "folder", "sd", "card", "storage"),
            "Save location" to listOf("download", "location", "folder", "storage"),
        ),
    )
    section(
        "servers", "Servers",
        listOf(
            "Enabled servers" to listOf(
                "server", "source", "provider", "enable", "disable", "off", "on", "hide", "block",
            ),
            "Server priority" to listOf("server", "source", "provider", "order", "priority"),
            "Preferred server languages" to
                listOf("server", "source", "language", "filter", "tag", "english", "hindi"),
            // Nobody with a blocked source goes looking for "DNS over HTTPS" — they search for
            // what happened to them, which is their ISP blocking something.
            "DNS over HTTPS" to listOf(
                "dns", "doh", "isp", "block", "blocked", "bypass", "resolver", "unblock",
                "cloudflare", "google", "adguard", "quad9", "region", "censor",
            ),
            "Default source type" to listOf("source", "server", "torrent", "stream", "default", "type", "kind"),
            "Torrent streaming" to listOf(
                "torrent", "p2p", "bittorrent", "magnet", "nyaa", "seadex", "animetosho", "swarm",
                "seed", "peer", "server", "source",
            ),
        ) + listOf(
            "Torrents on Wi-Fi only" to listOf("torrent", "wifi", "mobile data", "metered", "cellular"),
            "Torrent upload speed" to listOf("torrent", "upload", "seed", "share", "limit", "speed"),
            "Torrent resolution" to listOf("torrent", "resolution", "quality", "1080", "720", "4k"),
            "Torrent cache" to listOf("torrent", "cache", "storage", "space", "disk"),
            "Clear torrent cache" to listOf("torrent", "cache", "clear", "delete", "storage", "space"),
        ).takeIf { torrentStreaming }.orEmpty(),
    )
    section(
        "accounts", "Accounts & sync",
        listOfNotNull(
            ("Manage profiles" to listOf("profile", "profiles", "user", "users", "switch", "who",
                "family", "avatar", "account")).takeIf { isTv },
            ("Profile lock" to listOf("lock", "pin", "code", "password", "profile", "parental", "private"))
                .takeIf { isTv },
            "AniList" to listOf("anilist", "account", "login", "sync"),
            "MyAnimeList" to listOf("mal", "myanimelist", "account", "login", "sync"),
            ("Link a TV" to listOf("tv", "television", "pair", "pairing", "link", "connect", "sign in",
                "login", "android tv", "google tv", "fire tv", "firestick", "device"))
                .takeIf { !isTv },
            "Sync episode progress" to listOf("sync", "progress", "episode", "anilist", "mal"),
            "Sync watchlist with Planning" to listOf("sync", "watchlist", "planning", "list"),
            "Discord" to listOf("discord", "account", "login", "presence", "status", "rich"),
            "Show what you're watching" to
                listOf("discord", "presence", "status", "rich", "profile", "share"),
            "Status while watching" to
                listOf("discord", "status", "online", "idle", "dnd", "do not disturb", "away"),
        ),
    )
    section(
        "notifications", "Notifications",
        listOfNotNull(
            "Notification alerts" to listOf("notification", "alert", "release", "airing", "reminder"),
            ("Announcements" to
                listOf("announcement", "broadcast", "notice", "developer", "outage", "emergency"))
                .takeIf { announcements },
        ),
    )
    section(
        "content", "Content",
        listOf(
            "Hide adult content" to listOf("adult", "nsfw", "hentai", "mature", "filter"),
            "Only episodes you can watch" to
                listOf(
                    "continue watching", "home", "episode", "airing", "tomorrow", "upcoming",
                    "hide", "schedule", "row", "week", "next episode", "caught up",
                ),
        ),
    )
    section(
        "appearance", "Appearance",
        buildList {
            add(
                "Theme presets" to listOf(
                    "theme", "preset", "look", "crimson", "toxic", "royal", "sakura", "cyber", "ember",
                    "gilded", "forest", "deep sea", "midnight", "high contrast",
                ),
            )
            add("Background" to listOf("theme", "amoled", "black", "oled", "dark", "grey", "gray", "canvas"))
            add(
                "Background image" to listOf(
                    "background", "wallpaper", "image", "picture", "photo", "backdrop", "anime", "custom",
                ),
            )
            add(
                "Accent colour" to listOf(
                    "theme", "color", "colour", "accent", "monochrome", "purple", "green", "neon",
                    "red", "blood", "blue", "cyan", "pink", "orange", "gold", "emerald",
                    "wallpaper", "material you", "dynamic",
                ),
            )
            add("Custom colour" to listOf("custom", "color", "colour", "hex", "hue", "picker", "own", "rgb"))
            add("Colour style" to listOf("theme", "color", "vivid", "tonal", "neutral", "vibrant", "material"))
            add("Contrast" to listOf("theme", "contrast", "readability", "legibility", "low vision"))
            add(
                "Colour anime pages by the show" to listOf(
                    "anime page", "detail", "show", "color", "colour", "accent", "poster", "theme",
                ),
            )
            add("Accent in the player" to listOf("player", "seek", "accent", "color", "colour"))
            // Keyed on the APK, like its row: only the mobile flavor has icon variants.
            if (BuildConfig.FLAVOR == "mobile") {
                add(
                    "Match app icon to theme" to listOf(
                        "icon", "app icon", "launcher", "home screen", "logo", "color", "colour", "accent",
                    ),
                )
            }
            add("Reset theme" to listOf("theme", "reset", "default", "restore"))
            if (isTv) add("Interface size" to listOf("size", "scale", "text", "big", "small", "zoom"))
            if (isTv) add("Overscan" to listOf("overscan", "edges", "cut off", "cropped", "bounds", "margin", "border", "fit"))
            add("Layout" to listOf("layout", "tv", "tablet", "phone", "form factor", "leanback"))
            add(
                "Keep the bars on screen" to listOf(
                    "bar", "chrome", "hide", "scroll", "menu", "top", "nav", "navigation", "fade",
                    "auto hide", "always", "pin",
                ),
            )
            add(
                "Search as you type" to listOf(
                    "search", "suggest", "suggestion", "autocomplete", "auto suggest", "typing",
                    "keyboard", "lag", "slow", "live", "instant", "firestick", "fire tv",
                ),
            )
            if (BuildConfig.FLAVOR == "tv") {
                add(
                    "Video intro" to listOf(
                        "intro", "video", "splash", "launch", "startup", "start up", "opening",
                        "animation", "logo", "sound", "skip",
                    ),
                )
            }
            add(
                "Arrange Home" to listOf(
                    "home", "rows", "row", "order", "reorder", "arrange", "layout", "customize",
                    "customise", "sections", "drag", "move", "hide", "show", "for you", "trending",
                ),
            )
            // "dub" is the one people will actually type: the setting exists because a viewer who
            // does not watch dubs reads that badge on half the catalogue as noise.
            add(
                "Card details" to listOf(
                    "poster", "card", "badge", "label", "tag", "dub", "score", "rating", "star",
                    "title", "name", "caption", "details", "cover", "artwork", "hide", "show",
                    "new", "progress", "18+", "adult", "clean", "minimal",
                ),
            )
            add("Blur episode images" to listOf("blur", "spoiler", "thumbnail", "image"))
            add("Series logos" to listOf("logo", "title", "name", "wordmark", "header", "clearlogo", "text"))
            add(
                "Time format" to
                    listOf("time", "clock", "12", "24", "hour", "am", "pm", "military", "schedule"),
            )
            if (isTv) add("Spoken feedback" to listOf("talkback", "screen reader", "accessibility", "voice"))
        },
    )
    section(
        "data", "Data",
        listOf(
            "Back up to a file" to listOf("backup", "export", "save", "transfer"),
            "Restore from a backup" to listOf("restore", "import", "backup", "transfer"),
            "Export MyAnimeList XML" to listOf("export", "mal", "myanimelist", "xml"),
            "Video cache" to listOf("cache", "storage", "space", "disk", "size", "seek"),
            "Clear cache" to listOf("cache", "clear", "storage", "space"),
            "Re-download metadata" to listOf("metadata", "refresh", "index", "catalogue", "catalog", "update", "data", "stale"),
            "Clear viewing history" to listOf("history", "clear", "watched", "continue"),
        ),
    )
    section(
        "app", "App",
        listOfNotNull(
            ("Check for updates on launch" to listOf("update", "version", "upgrade")).takeIf { updateChecks },
            ("Releases on GitHub" to listOf("update", "version", "upgrade", "release", "github", "download", "apk"))
                .takeIf { !updateChecks },
            "Send diagnostics" to listOf("diagnostics", "logs", "report", "bug"),
        ),
    )
    section(
        "about", "About",
        listOfNotNull(
            "Version" to listOf("version", "release", "changelog", "what's new", "about"),
            "Source code" to listOf("github", "source", "code", "open source", "repository", "license"),
            "Report a problem" to listOf("bug", "issue", "problem", "report", "feedback", "github", "help"),
            ("Discord server" to listOf("discord", "support", "community", "help")).takeIf { discord },
        ),
    )
}

/**
 * The drawn title of every row the index names, keyed by the English title that is the row's identity.
 *
 * The English literal is what ties a row to its scroll key, its index entry and its spotlight, so it
 * stays in the source; what the viewer reads is looked up here in the menu language. A title with no
 * entry (a brand name such as AniList) is drawn as written.
 */
internal val settingsTitleRes: Map<String, Int> = mapOf(
    "Play when an episode opens" to R.string.settings_main_title_play_on_open,
    "Open episodes in external player" to R.string.settings_main_title_open_external,
    "External player" to R.string.settings_main_title_external_player,
    "Autoplay next episode" to R.string.settings_main_title_autoplay_next,
    "Keep playing in a mini player" to R.string.settings_main_title_mini_player,
    "Show details when paused" to R.string.settings_main_title_pause_details,
    "Auto-skip intro, recap and outro" to R.string.settings_main_title_auto_skip,
    "Skip filler episodes" to R.string.settings_main_title_skip_filler,
    "Skip button" to R.string.settings_main_title_skip_button,
    "Skip button length" to R.string.settings_main_title_skip_button_length,
    "Watched at" to R.string.settings_main_title_watched_at,
    "Default quality" to R.string.settings_main_title_default_quality,
    "Buffer size" to R.string.settings_main_title_buffer_size,
    "Playback speed" to R.string.settings_main_title_playback_speed,
    "Hold to change speed" to R.string.settings_main_title_hold_to_change_speed,
    "Hold speed" to R.string.settings_main_title_hold_speed,
    "Preferred audio language" to R.string.settings_main_title_audio_language,
    "Second choice audio" to R.string.settings_main_title_second_audio,
    "Default screen size" to R.string.settings_main_title_screen_size,
    "Prefer dubbed audio" to R.string.settings_main_title_prefer_dub,
    "Brightness and volume gestures" to R.string.settings_main_title_gestures,
    "Drag to seek" to R.string.settings_main_title_drag_seek,
    "Swipe gestures upright" to R.string.settings_title_gestures_portrait,
    "Default source type" to R.string.settings_title_default_source_kind,
    "Torrent streaming" to R.string.settings_title_torrent,
    "Torrents on Wi-Fi only" to R.string.settings_title_torrent_wifi,
    "Torrent upload speed" to R.string.settings_title_torrent_upload,
    "Torrent resolution" to R.string.settings_title_torrent_resolution,
    "Torrent cache" to R.string.settings_title_torrent_cache,
    "Clear torrent cache" to R.string.settings_title_torrent_clear,
    "Status bar over the player" to R.string.settings_main_title_status_bar,
    "Clock and finishing time" to R.string.settings_main_title_clock,
    "Press Back twice to leave" to R.string.settings_main_title_double_back,
    "Show subtitles by default" to R.string.settings_main_title_subs_default,
    "Also on dubbed audio" to R.string.settings_main_title_subs_with_dub,
    "Preferred subtitle language" to R.string.settings_main_title_subtitle_language,
    "Second choice subtitles" to R.string.settings_main_title_second_subtitles,
    "Caption appearance" to R.string.settings_main_title_caption_appearance,
    "Subtitle search language" to R.string.settings_main_title_subtitle_search_language,
    "Download resolution" to R.string.settings_main_title_download_resolution,
    "Where downloads go" to R.string.settings_main_title_download_destination,
    "Save location" to R.string.settings_main_title_save_location,
    "Enabled servers" to R.string.settings_main_title_enabled_servers,
    "Server priority" to R.string.settings_main_title_server_priority,
    "Preferred server languages" to R.string.settings_main_title_server_languages,
    "DNS over HTTPS" to R.string.settings_main_title_doh,
    "Manage profiles" to R.string.settings_main_title_manage_profiles,
    "Profile lock" to R.string.settings_main_title_profile_lock,
    "Link a TV" to R.string.settings_main_title_link_tv,
    "Sync episode progress" to R.string.settings_main_title_sync_progress,
    "Sync watchlist with Planning" to R.string.settings_main_title_sync_planning,
    "Show what you're watching" to R.string.settings_main_title_discord_presence,
    "Status while watching" to R.string.settings_main_title_discord_status,
    "Notification alerts" to R.string.settings_main_title_notification_alerts,
    "Announcements" to R.string.settings_main_title_announcements,
    "Hide adult content" to R.string.settings_main_title_hide_adult,
    "Only episodes you can watch" to R.string.settings_main_title_only_watchable,
    "Theme presets" to R.string.settings_main_title_theme_presets,
    "Background" to R.string.settings_main_title_background,
    "Background image" to R.string.settings_main_title_background_image,
    "Accent colour" to R.string.settings_main_title_accent,
    "Custom colour" to R.string.settings_main_title_custom_colour,
    "Colour style" to R.string.settings_main_title_colour_style,
    "Contrast" to R.string.settings_main_title_contrast,
    "Colour anime pages by the show" to R.string.settings_main_title_colour_pages,
    "Accent in the player" to R.string.settings_main_title_player_accent,
    "Match app icon to theme" to R.string.settings_main_title_app_icon,
    "Reset theme" to R.string.settings_main_title_reset_theme,
    "Interface size" to R.string.settings_main_title_ui_scale,
    "Overscan" to R.string.settings_main_title_overscan,
    "Layout" to R.string.settings_main_title_layout,
    "Keep the bars on screen" to R.string.settings_main_title_static_chrome,
    "Search as you type" to R.string.settings_main_title_search_as_you_type,
    "Video intro" to R.string.settings_main_title_video_intro,
    "Arrange Home" to R.string.settings_main_title_arrange_home,
    "Card details" to R.string.settings_main_title_card_details,
    "Blur episode images" to R.string.settings_main_title_blur_episodes,
    "Series logos" to R.string.settings_main_title_series_logos,
    "Time format" to R.string.settings_main_title_time_format,
    "Spoken feedback" to R.string.settings_main_title_spoken_feedback,
    "Back up to a file" to R.string.settings_main_title_backup,
    "Restore from a backup" to R.string.settings_main_title_restore,
    "Export MyAnimeList XML" to R.string.settings_main_title_export_mal,
    "Video cache" to R.string.settings_main_title_video_cache,
    "Clear cache" to R.string.settings_main_title_clear_cache,
    "Re-download metadata" to R.string.settings_main_title_redownload_metadata,
    "Clear viewing history" to R.string.settings_main_title_clear_history,
    "Check for updates on launch" to R.string.settings_main_title_update_on_launch,
    "Releases on GitHub" to R.string.settings_rv_releases_title,
    "Version" to R.string.settings_rv_about_version,
    "Source code" to R.string.settings_rv_about_source,
    "Report a problem" to R.string.settings_rv_about_issues,
    "Send diagnostics" to R.string.settings_main_title_send_diagnostics,
    "Discord server" to R.string.settings_main_title_discord_server,
)

/** The section names the index files its rows under, in the menu language. */
private val settingsSectionTitleRes: Map<String, Int> = mapOf(
    "player" to R.string.settings_section_player,
    "subtitles" to R.string.settings_section_subtitles,
    "downloads" to R.string.settings_section_downloads,
    "servers" to R.string.settings_section_servers,
    "accounts" to R.string.settings_section_accounts,
    "notifications" to R.string.settings_section_notifications,
    "content" to R.string.settings_section_content,
    "appearance" to R.string.settings_section_appearance,
    "data" to R.string.settings_section_data,
    "app" to R.string.settings_section_app,
    "about" to R.string.settings_section_about,
)

/** A row's [title] in the menu language, or the title itself when it is not translated. */
internal fun localizedSettingTitle(res: Resources, title: String): String =
    settingsTitleRes[title]?.let(res::getString) ?: title

/**
 * The same entries with their drawn names filled in, so the field matches and shows what the viewer
 * reads while the English titles keep naming the rows underneath.
 */
internal fun List<SettingsSearchEntry>.localized(res: Resources): List<SettingsSearchEntry> = map { entry ->
    entry.copy(
        label = localizedSettingTitle(res, entry.title),
        sectionLabel = settingsSectionTitleRes[entry.sectionId]?.let(res::getString) ?: entry.sectionTitle,
    )
}

/**
 * The settings a typed query should offer, best first.
 *
 * Ranked rather than merely filtered, because the useful answer to "sub" is the subtitle settings
 * and not the first row that happens to contain those three letters. A title the query starts
 * outranks a title that merely contains it, which outranks a match found only in the keywords or in
 * the category's own name.
 *
 * Matching is per-word so "skip length" finds "Skip button length"; every word has to land
 * somewhere, or a second word could only ever widen the result.
 */
internal fun searchSettings(
    query: String,
    entries: List<SettingsSearchEntry>,
    limit: Int = 8,
): List<SettingsSearchEntry> {
    val words = query.trim().lowercase().split(' ').filter(String::isNotBlank)
    if (words.isEmpty()) return emptyList()
    return entries
        .mapNotNull { entry ->
            // Both the English title and the drawn one match, so a query in either language lands.
            val titles = listOf(entry.title, entry.label).map { it.lowercase() }.distinct()
            val sections = listOf(entry.sectionTitle, entry.sectionLabel).map { it.lowercase() }.distinct()
            var best = Int.MAX_VALUE
            for (word in words) {
                val rank = when {
                    titles.any { it.startsWith(word) } -> 0
                    titles.any { title -> title.split(' ', ',').any { it.startsWith(word) } } -> 1
                    titles.any { it.contains(word) } -> 2
                    entry.keywords.any { it.startsWith(word) } -> 3
                    entry.keywords.any { it.contains(word) } -> 4
                    sections.any { it.contains(word) } -> 5
                    else -> return@mapNotNull null
                }
                best = minOf(best, rank)
            }
            entry to best
        }
        .sortedBy { it.second }
        .take(limit)
        .map { it.first }
}
