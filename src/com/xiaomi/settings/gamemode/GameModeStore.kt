/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.gamemode

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import com.xiaomi.settings.R
import com.xiaomi.settings.touch.TouchMode

/** One manually adjustable touch parameter, with the range the touch IC accepts. */
enum class TuningParam(
    val mode: Int,
    val min: Int,
    val max: Int,
    val def: Int,
    @StringRes val title: Int,
    @StringRes val summary: Int,
) {
    AIM_SENSITIVITY(
        TouchMode.AIM_SENSITIVITY, 0, 4, 2,
        R.string.game_mode_tune_aim, R.string.game_mode_tune_aim_summary,
    ),
    TAP_STABILITY(
        TouchMode.TAP_STABILITY, 0, 4, 2,
        R.string.game_mode_tune_tap, R.string.game_mode_tune_tap_summary,
    ),
    TOLERANCE(
        TouchMode.TOLERANCE, 0, 4, 2,
        R.string.game_mode_tune_tolerance, R.string.game_mode_tune_tolerance_summary,
    ),
    UP_THRESHOLD(
        TouchMode.UP_THRESHOLD, 0, 4, 3,
        R.string.game_mode_tune_up, R.string.game_mode_tune_up_summary,
    ),
    EDGE_FILTER(
        TouchMode.EDGE_FILTER, 0, 3, 2,
        R.string.game_mode_tune_edge, R.string.game_mode_tune_edge_summary,
    ),
}

/** How touch response is tuned while game mode is active. */
enum class TouchResponse(val id: Int, @StringRes val title: Int, @StringRes val summary: Int) {
    STANDARD(0, R.string.game_mode_response_standard, R.string.game_mode_response_standard_summary),
    PRESET_1(1, R.string.game_mode_response_preset_1, R.string.game_mode_response_preset_summary),
    PRESET_2(2, R.string.game_mode_response_preset_2, R.string.game_mode_response_preset_summary),
    PRESET_3(3, R.string.game_mode_response_preset_3, R.string.game_mode_response_preset_summary),
    CUSTOM(4, R.string.game_mode_response_custom, R.string.game_mode_response_custom_summary);

    /** Value for TouchMode.EXPERT_MODE: the built-in preset level, or 0 for manual values. */
    val expertLevel: Int
        get() = if (this in PRESETS) id else 0

    companion object {
        val PRESETS = listOf(PRESET_1, PRESET_2, PRESET_3)

        fun fromId(id: Int) = entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

data class GameProfile(
    val superReport: Boolean,
    val response: TouchResponse,
    val custom: Map<TuningParam, Int>,
) {
    /** Manual values to write, or null when a built-in preset handles tuning. */
    val manualValues: Map<TuningParam, Int>?
        get() =
            when (response) {
                TouchResponse.CUSTOM -> custom
                TouchResponse.STANDARD -> TuningParam.entries.associateWith { it.def }
                else -> null
            }
}

/** Per-app game mode settings, kept in device-protected storage so they apply before unlock. */
class GameModeStore(context: Context) {

    val prefs: SharedPreferences =
        context.createDeviceProtectedStorageContext().getSharedPreferences(NAME, Context.MODE_PRIVATE)

    val addedPackages: Set<String>
        get() = prefs.getStringSet(KEY_ADDED, emptySet())!!.toSet()

    fun add(pkg: String) {
        prefs.edit()
            .putStringSet(KEY_ADDED, addedPackages + pkg)
            .putBoolean(enabledKey(pkg), true)
            .apply()
    }

    /** Forgets a manually added app together with all of its settings. */
    fun remove(pkg: String) {
        val editor = prefs.edit().putStringSet(KEY_ADDED, addedPackages - pkg)
        appKeys(pkg).forEach { editor.remove(it) }
        editor.apply()
    }

    fun isEnabled(pkg: String) = prefs.getBoolean(enabledKey(pkg), false)

    var bypassCharging: Boolean
        get() = prefs.getBoolean(KEY_BYPASS, false)
        set(value) = prefs.edit().putBoolean(KEY_BYPASS, value).apply()

    fun setEnabled(pkg: String, enabled: Boolean) =
        prefs.edit().putBoolean(enabledKey(pkg), enabled).apply()

    fun response(pkg: String) =
        TouchResponse.fromId(prefs.getInt(responseKey(pkg), TouchResponse.STANDARD.id))

    fun setResponse(pkg: String, response: TouchResponse) =
        prefs.edit().putInt(responseKey(pkg), response.id).apply()

    fun isSuperReport(pkg: String) = prefs.getBoolean(superKey(pkg), DEFAULT_SUPER_REPORT)

    fun tuning(pkg: String, param: TuningParam) =
        prefs.getInt(tuneKey(pkg, param), param.def).coerceIn(param.min, param.max)

    fun resetTuning(pkg: String) {
        val editor = prefs.edit()
        TuningParam.entries.forEach { editor.remove(tuneKey(pkg, it)) }
        editor.apply()
    }

    fun profile(pkg: String) =
        GameProfile(
            superReport = isSuperReport(pkg),
            response = response(pkg),
            custom = TuningParam.entries.associateWith { tuning(pkg, it) },
        )

    private fun appKeys(pkg: String) =
        listOf(enabledKey(pkg), superKey(pkg), responseKey(pkg)) +
            TuningParam.entries.map { tuneKey(pkg, it) }

    companion object {
        const val NAME = "game_mode"
        const val DEFAULT_SUPER_REPORT = true

        private const val KEY_ADDED = "added_packages"
        const val KEY_BYPASS = "bypass_charging"

        fun enabledKey(pkg: String) = "enabled:$pkg"

        fun superKey(pkg: String) = "super_report:$pkg"

        fun responseKey(pkg: String) = "response:$pkg"

        fun tuneKey(pkg: String, param: TuningParam) = "tune:$pkg:${param.name}"

        /** The package a settings key belongs to, or null for global keys. */
        fun packageOf(key: String?): String? = key?.split(':')?.getOrNull(1)
    }
}
