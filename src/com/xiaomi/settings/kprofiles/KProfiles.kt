/*
 * SPDX-FileCopyrightText: 2022 CannedShroud
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.kprofiles

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.quicksettings.TileService
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.preference.PreferenceManager
import com.xiaomi.settings.R
import java.io.File

object KProfiles {
    private const val TAG = "KProfiles"

    private const val MODE_NODE = "/sys/kernel/kprofiles/kp_mode"

    const val KEY_MODE = "kprofiles_modes"
    const val KEY_AUTO = "kprofiles_auto"
    const val ACTION_CHANGED = "com.xiaomi.settings.kprofiles.KPROFILE_CHANGED"

    enum class Mode(
        val value: String,
        @StringRes val title: Int,
        @StringRes val description: Int,
        @DrawableRes val icon: Int,
    ) {
        NONE("0", R.string.kprofiles_modes_none, R.string.kprofiles_modes_none_description, R.drawable.ic_kprofiles),
        BATTERY("1", R.string.kprofiles_modes_battery, R.string.kprofiles_modes_battery_description, R.drawable.ic_leaf),
        BALANCED("2", R.string.kprofiles_modes_balanced, R.string.kprofiles_modes_balanced_description, R.drawable.ic_balance),
        PERFORMANCE("3", R.string.kprofiles_modes_performance, R.string.kprofiles_modes_performance_description, R.drawable.ic_rocket);

        val next: Mode
            get() = entries[(ordinal + 1) % entries.size]

        // The translated descriptions start with a "<Mode> Mode:" line, the mode title already says that.
        fun summary(context: Context) = context.getString(description).substringAfter('\n')

        companion object {
            fun of(value: String?) = entries.firstOrNull { it.value == value?.trim() } ?: NONE
        }
    }

    val isSupported: Boolean
        get() = File(MODE_NODE).exists()

    // The kernel's auto_kp no longer follows the screen, so auto mode is done here instead
    val isAutoSupported: Boolean
        get() = isSupported

    fun readMode() = Mode.of(read(MODE_NODE))

    fun readAuto(context: Context) = prefs(context).getBoolean(KEY_AUTO, false)

    fun setMode(context: Context, mode: Mode): Boolean {
        if (!write(MODE_NODE, mode.value)) return false
        prefs(context).edit().putString(KEY_MODE, mode.value).apply()
        context.sendBroadcast(Intent(ACTION_CHANGED).setPackage(context.packageName))
        TileService.requestListeningState(
            context, ComponentName(context, KProfilesTileService::class.java))
        return true
    }

    fun setAuto(context: Context, enabled: Boolean): Boolean {
        KProfilesAutoService.setEnabled(context, enabled)
        return true
    }

    /** Applies the saved mode and auto state, or the overlay default mode on first boot. */
    fun restore(context: Context) {
        if (!isSupported) return
        write(MODE_NODE, savedMode(context).value)
        if (readAuto(context)) KProfilesAutoService.setEnabled(context, true)
    }

    /** Battery mode while the screen is off, without touching the saved mode. */
    fun onScreenOff() = write(MODE_NODE, Mode.BATTERY.value)

    fun onScreenOn(context: Context) = write(MODE_NODE, savedMode(context).value)

    private fun savedMode(context: Context): Mode {
        val default = context.resources.getInteger(R.integer.kprofiles_modes_default).toString()
        return Mode.of(prefs(context).getString(KEY_MODE, default))
    }

    private fun prefs(context: Context) = PreferenceManager.getDefaultSharedPreferences(context)

    private fun read(path: String) =
        runCatching { File(path).readText() }
            .onFailure { Log.w(TAG, "Failed to read $path", it) }
            .getOrNull()

    private fun write(path: String, value: String) =
        runCatching { File(path).writeText(value) }
            .onFailure { Log.e(TAG, "Failed to write $path", it) }
            .isSuccess
}
