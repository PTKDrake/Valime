package com.ptkdrake.valime.data.torrent

/**
 * What a fansub release name says about itself: who made it, which episodes it holds and how it was
 * encoded.
 *
 * Torrent sites have no structured metadata worth the name, so this is the same reading Shiru's
 * anitomy pass does, narrowed to the fields the picker and the file chooser act on. It errs towards
 * "unknown": a release it cannot number keeps [episodes] null and is judged by the search that found
 * it, rather than being thrown away on a guess.
 */
internal data class ReleaseName(
    val group: String?,
    val resolution: Int?,
    /** The episodes this release holds; a single episode is a one-number range. Null when unreadable. */
    val episodes: IntRange?,
    val season: Int?,
    val batch: Boolean,
    val codec: VideoCodec,
    val tenBit: Boolean,
    val dualAudio: Boolean,
    /**
     * The subtitle language the name gives away, as an ISO 639-2 code, or [RAW_RELEASE] for a raw
     * with none at all. Null for the usual case: an English fansub says nothing about its language.
     */
    val subtitleLanguage: String? = null,
) {
    val singleEpisode: Int? get() = episodes?.takeIf { it.first == it.last }?.first
}

internal enum class VideoCodec { AVC, HEVC, AV1, UNKNOWN }

/** [ReleaseName.subtitleLanguage] for a raw: Japanese audio and no subtitles. */
internal const val RAW_RELEASE = "raw"

/**
 * Markers and groups that mean "not English subtitles". A release's seed count says nothing about
 * who it was made for, and the best-seeded copy of a new episode is as often a French or Chinese
 * release as an English one — which plays fine and is unwatchable for most viewers.
 */
private val LANGUAGE_MARKERS: List<Pair<Regex, String>> = listOf(
    Regex("""(?i)(?<![a-z0-9])(vostfr|vosta|truefrench|french|vf)(?![a-z0-9])""") to "fra",
    Regex("""(?i)(?<![a-z0-9])(sub[ -]?ita|ita(?:lian)?)(?![a-z0-9])""") to "ita",
    Regex("""(?i)(?<![a-z0-9])(ger(?:man)?[ -]?sub|german|deutsch|gersub)(?![a-z0-9])""") to "deu",
    Regex("""(?i)(?<![a-z0-9])(castellano|latino|espa[ñn]ol|spanish|sub[ -]?esp)(?![a-z0-9])""") to "spa",
    Regex("""(?i)(?<![a-z0-9])(pt[ -]?br|legendado|portugu[eê]s)(?![a-z0-9])""") to "por",
    Regex("""(?i)(?<![a-z0-9])(rus(?:sian)?|русские)(?![a-z0-9])""") to "rus",
    Regex("""(?i)(?<![a-z0-9])(chs|cht|big5|简|繁|简体|繁體|中文)(?![a-z0-9])""") to "zho",
    Regex("""(?i)(?<![a-z0-9])(arabic|ara)(?![a-z0-9])""") to "ara",
)

/** Groups known for one non-English language, when the name itself says nothing. */
private val GROUP_LANGUAGES = mapOf(
    "tsundere-raws" to "fra",
    "ani" to "zho",
    "lolihouse" to "zho",
    "lilith-raws" to "zho",
    "nc-raws" to "zho",
    "sakurato" to "zho",
    "ohys-raws" to RAW_RELEASE,
    "leopard-raws" to RAW_RELEASE,
    "snow-raws" to RAW_RELEASE,
    "moozzi2" to RAW_RELEASE,
    "u3-web" to RAW_RELEASE,
)

internal fun releaseSubtitleLanguage(name: String, group: String?): String? {
    val key = group?.lowercase()
    key?.let(GROUP_LANGUAGES::get)?.let { return it }
    // Scene-style names put the group last ("…x264-Tsundere-Raws.mkv"), so it is looked for anywhere.
    val lower = name.lowercase()
    GROUP_LANGUAGES.entries.firstOrNull { (group, _) ->
        group.length > 3 && Regex("""(?<![a-z0-9])${Regex.escape(group)}(?![a-z0-9])""").containsMatchIn(lower)
    }?.let { return it.value }
    LANGUAGE_MARKERS.firstOrNull { (pattern, _) -> pattern.containsMatchIn(name) }?.let { return it.second }
    // "-Raws" groups are raws unless they are Erai, whose name is historical: it ships English subs.
    val rawsGroup = Regex("""(?<![a-z0-9])([a-z0-9]+-raws)(?![a-z0-9])""").find(lower)?.groupValues?.get(1) ?: key
    if (rawsGroup != null && rawsGroup.endsWith("-raws") && rawsGroup != "erai-raws") return RAW_RELEASE
    if (Regex("""(?i)(?<![a-z0-9])raw(?![a-z0-9])""").containsMatchIn(name)) return RAW_RELEASE
    return null
}

internal object ReleaseNames {
    private val GROUP = Regex("""^\s*[\[【]([^\]】]{1,60})[\]】]""")
    private val RESOLUTION = Regex("""(?i)(?<![0-9])(2160|1080|720|576|540|480|360)[pi](?![0-9a-z])""")
    private val RESOLUTION_WXH = Regex("""(?i)(?<![0-9])(?:3840|1920|1440|1280|1024|960|854|848|720|640)x(2160|1080|720|576|540|480|360)(?![0-9])""")
    private val FOUR_K = Regex("""(?i)(?<![a-z0-9])(4k|uhd)(?![a-z0-9])""")
    private val HEVC = Regex("""(?i)(?<![a-z0-9])(hevc|x\.?265|h\.?265)(?![a-z0-9])""")
    private val AV1 = Regex("""(?i)(?<![a-z0-9])av1(?![a-z0-9])""")
    private val AVC = Regex("""(?i)(?<![a-z0-9])(avc|x\.?264|h\.?264)(?![a-z0-9])""")
    private val TEN_BIT = Regex("""(?i)(?<![a-z0-9])(10[- ]?bits?|hi10p?|main ?10|yuv420p10)(?![a-z0-9])""")
    private val DUAL = Regex("""(?i)(?<![a-z0-9])(dual[- ]?audio|multi[- ]?audio)(?![a-z0-9])""")
    private val BATCH_WORD = Regex("""(?i)(?<![a-z0-9])(batch|complete|season pack|bd ?box|全集)(?![a-z0-9])""")
    private val SXXEYY = Regex("""(?i)(?<![a-z0-9])S(\d{1,2}) ?E(\d{1,4})(?: ?- ?E?(\d{1,4}))?(?![0-9])""")
    private val SEASON = listOf(
        Regex("""(?i)(?<![a-z0-9])S(\d{1,2})(?![0-9])"""),
        Regex("""(?i)(?<![a-z0-9])(\d{1,2})(?:st|nd|rd|th) Season(?![a-z])"""),
        Regex("""(?i)(?<![a-z0-9])Season ?(\d{1,2})(?![0-9])"""),
    )
    private val BRACKETED_RANGE = Regex("""[\[(]\s*(?:E|EP|Episodes?\s*)?(\d{1,4})\s*(?:-|~|to)\s*(\d{1,4})\s*[\])]""", RegexOption.IGNORE_CASE)
    private val RANGE = Regex("""(?<![0-9a-z.])(\d{1,4}) ?(?:-|~|to) ?(\d{1,4})(?![0-9]|p\b)""", RegexOption.IGNORE_CASE)
    private val DASH_EP = Regex("""(?:^|\s)-\s?(\d{1,4})(?:v\d)?(?=$|[\s(\[.])""")
    private val EP_WORD = Regex("""(?i)(?<![a-z0-9])(?:E|EP|Ep\.|Episode|第)\s?(\d{1,4})(?:v\d)?(?![0-9])""")
    private val TRAILING_NUMBER = Regex("""(?:^|\s)(\d{1,4})(?:v\d)?$""")
    private val BRACKETS = Regex("""[\[(【{][^\])】}]*[\])】}]""")
    private val EXTENSION = Regex("""(?i)\.(mkv|mp4|avi|webm|m4v|ts|torrent)$""")

    fun parse(name: String): ReleaseName {
        val group = GROUP.find(name)?.groupValues?.get(1)?.trim()?.takeIf(String::isNotEmpty)
        val resolution = RESOLUTION.find(name)?.groupValues?.get(1)?.toInt()
            ?: RESOLUTION_WXH.find(name)?.groupValues?.get(1)?.toInt()
            ?: if (FOUR_K.containsMatchIn(name)) 2160 else null
        val codec = when {
            AV1.containsMatchIn(name) -> VideoCodec.AV1
            HEVC.containsMatchIn(name) -> VideoCodec.HEVC
            AVC.containsMatchIn(name) -> VideoCodec.AVC
            else -> VideoCodec.UNKNOWN
        }
        var batch = BATCH_WORD.containsMatchIn(name)
        var season: Int? = null
        var episodes: IntRange? = null

        val sxe = SXXEYY.find(name)
        if (sxe != null) {
            season = sxe.groupValues[1].toInt()
            val first = sxe.groupValues[2].toInt()
            val last = sxe.groupValues[3].toIntOrNull() ?: first
            episodes = rangeOf(first, last)
            if (last > first) batch = true
        }
        if (episodes == null) {
            BRACKETED_RANGE.find(name)?.let { match ->
                rangeOf(match.groupValues[1].toInt(), match.groupValues[2].toInt())?.let {
                    episodes = it
                    batch = true
                }
            }
        }
        // The title itself, with the group, the bracketed tags and the extension out of the way. What
        // is left is "Show Name - 05" or "Show Name 01-12" in nearly every naming scheme in use.
        val bare = name.replace(EXTENSION, "")
            .let { if (it.count { c -> c == ' ' } < 2) it.replace('_', ' ').replace('.', ' ') else it.replace('_', ' ') }
            .replace(BRACKETS, " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (season == null) {
            season = SEASON.firstNotNullOfOrNull { it.find(bare)?.groupValues?.get(1)?.toIntOrNull() }
        }
        if (episodes == null) {
            RANGE.findAll(bare).firstNotNullOfOrNull { match ->
                val a = match.groupValues[1].toInt()
                val b = match.groupValues[2].toInt()
                rangeOf(a, b)?.takeUnless { looksLikeYear(a) && looksLikeYear(b) }
            }?.let {
                episodes = it
                batch = true
            }
        }
        if (episodes == null) {
            val single = DASH_EP.findAll(bare).lastOrNull()?.groupValues?.get(1)?.toInt()
                ?: EP_WORD.find(bare)?.groupValues?.get(1)?.toInt()
                ?: TRAILING_NUMBER.find(bare)?.groupValues?.get(1)?.toInt()?.takeUnless(::looksLikeYear)
            if (single != null) episodes = single..single
        }
        return ReleaseName(
            group = group,
            resolution = resolution,
            episodes = episodes,
            season = season,
            batch = batch,
            codec = codec,
            tenBit = TEN_BIT.containsMatchIn(name),
            dualAudio = DUAL.containsMatchIn(name),
            subtitleLanguage = releaseSubtitleLanguage(name, group),
        )
    }

    private fun rangeOf(first: Int, last: Int): IntRange? = when {
        last < first -> null
        last - first > 2000 -> null
        else -> first..last
    }

    private fun looksLikeYear(n: Int): Boolean = n in 1950..2099
}

/** One file inside a torrent, by its index in the torrent's file list. */
internal data class TorrentFileEntry(val index: Int, val path: String, val size: Long)

private val VIDEO_EXTENSIONS = setOf("mkv", "mp4", "m4v", "webm", "avi", "mov", "ts")
private val EXTRA_SEGMENT = Regex(
    """(?i)(?<![a-z0-9])(nc ?op\d*|nc ?ed\d*|creditless|extras?|bonus|menus?|pv\d*|cm\d*|previews?|trailers?|teasers?|specials?)(?![a-z])""",
)

internal fun isVideoPath(path: String): Boolean =
    path.substringAfterLast('.', "").lowercase() in VIDEO_EXTENSIONS

/**
 * Which file of a torrent plays [episode], or null when none can be named with confidence.
 *
 * A season pack holds the episodes, but also creditless openings, menus and specials that a bare
 * "largest file" rule would pick. Those are set aside by name, the expected file name SeaDex already
 * gave wins outright, and otherwise the file whose own name numbers this episode is chosen. A torrent
 * with one video in it is that video, whatever it is called.
 */
internal fun pickEpisodeFile(files: List<TorrentFileEntry>, episode: Int?, expectedName: String? = null): Int? {
    val videos = files.filter { isVideoPath(it.path) }
    if (videos.isEmpty()) return null
    expectedName?.let { wanted ->
        videos.firstOrNull { it.path.substringAfterLast('/').equals(wanted, ignoreCase = true) }?.let { return it.index }
    }
    val main = videos.filterNot { file -> file.path.split('/').any { EXTRA_SEGMENT.containsMatchIn(it) } }
        .ifEmpty { videos }
    if (episode == null) return main.maxByOrNull { it.size }?.index
    val exact = main.filter { ReleaseNames.parse(it.path.substringAfterLast('/')).singleEpisode == episode }
    if (exact.isNotEmpty()) return exact.maxBy { it.size }.index
    return main.singleOrNull()?.index
}
