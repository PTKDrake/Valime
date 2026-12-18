package com.ptkdrake.valime.ui.watch

import androidx.annotation.StringRes
import com.ptkdrake.valime.R

/** What the current episode's skip-intro/outro capability is doing. */
enum class SkipTimingStatus(@StringRes val playerMessageRes: Int) {
    PROVIDER(R.string.watch_a_skip_provider),
    WAITING_FOR_DURATION(R.string.watch_a_skip_waiting),
    CHECKING(R.string.watch_a_skip_checking),
    ANISKIP(R.string.watch_a_skip_aniskip),
    UNAVAILABLE(R.string.watch_a_skip_unavailable),
    SERVICE_ERROR(R.string.watch_a_skip_service_error),
}

/**
 * How far a report of a wrong AniSkip timing has got.
 *
 * The database is community-submitted, so a downvote is the only thing that improves a bad window
 * for anyone else. The row reports its own progress rather than raising a toast, because the player
 * is regularly fullscreen on a television where a toast is both easy to miss and unreachable.
 */
enum class SkipReportState(@StringRes val rowTitleRes: Int, @StringRes val rowDescriptionRes: Int?) {
    IDLE(R.string.watch_a_skip_report_idle, R.string.watch_a_skip_report_idle_desc),
    SENDING(R.string.watch_a_skip_report_sending, null),
    SENT(R.string.watch_a_skip_report_sent, R.string.watch_a_skip_report_sent_desc),
    FAILED(R.string.watch_a_skip_report_failed, R.string.watch_a_skip_report_failed_desc),
}
