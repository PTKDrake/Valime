package com.ptkdrake.valime.data.profiles

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import com.ptkdrake.valime.MainActivity
import java.io.File

/**
 * Restarts the app into the profile [Profiles.switchTo] just selected.
 *
 * Declared in a process of its own (`:profile_restart`), because the thing being restarted is the
 * process that asked: it kills the app's main process, then launches the main activity, which comes
 * up in a fresh one where [Profiles.init] moves the new profile's files into place before anything
 * reads them. Started from a visible activity, so the launch it makes in turn is a foreground one
 * and is not caught by Android's background activity-start limits the way an alarm would be.
 */
class ProfileRestartActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pid = intent.getIntExtra(EXTRA_PID, -1)
        if (pid > 0 && pid != Process.myPid()) Process.killProcess(pid)
        markSwitch(this)
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(EXTRA_PROFILE_SWITCHED, true),
        )
        finish()
        Runtime.getRuntime().exit(0)
    }

    companion object {
        const val EXTRA_PID = "com.ptkdrake.valime.extra.PROFILE_RESTART_PID"
        const val EXTRA_PROFILE_SWITCHED = "com.ptkdrake.valime.extra.PROFILE_SWITCHED"

        private const val MARKER = "profile-switch.marker"
        private const val MARKER_MAX_AGE_MS = 30_000L

        /**
         * MainActivity is exported, so [EXTRA_PROFILE_SWITCHED] alone is something any app could set
         * to walk past a locked profile's PIN. The switch therefore also leaves this marker in the
         * app's private storage, which only this app can write, and the launch honours the extra
         * only when it finds a fresh one.
         */
        private fun markSwitch(context: Context) {
            runCatching {
                File(context.noBackupFilesDir, MARKER).writeText(System.currentTimeMillis().toString())
            }
        }

        /** Whether a switch made by this app just happened. Single use: the marker is deleted. */
        fun consumeSwitch(context: Context): Boolean {
            val marker = File(context.noBackupFilesDir, MARKER)
            if (!marker.exists()) return false
            val written = runCatching { marker.readText().trim().toLong() }.getOrNull()
            marker.delete()
            val age = written?.let { System.currentTimeMillis() - it } ?: return false
            return age in 0..MARKER_MAX_AGE_MS
        }
    }
}
