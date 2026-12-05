/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.gamemode.ui

import android.os.Bundle
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import com.android.settingslib.widget.ButtonPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.xiaomi.settings.R
import com.xiaomi.settings.gamemode.GameApps
import com.xiaomi.settings.touch.TouchFeatureWrapper
import com.xiaomi.settings.touch.TouchMode

/** Read-only view of what the touchfeature HAL reports for each game mode related mode. */
class TouchDiagnosticsFragment : SettingsBasePreferenceFragment() {

    private val modes =
        listOf(
            "Game mode" to TouchMode.GAME_MODE,
            "Active mode" to TouchMode.ACTIVE_MODE,
            "Touch-up threshold" to TouchMode.UP_THRESHOLD,
            "Tolerance" to TouchMode.TOLERANCE,
            "Aim sensitivity" to TouchMode.AIM_SENSITIVITY,
            "Tap stability" to TouchMode.TAP_STABILITY,
            "Expert mode" to TouchMode.EXPERT_MODE,
            "Edge filter" to TouchMode.EDGE_FILTER,
            "Panel orientation" to TouchMode.PANEL_ORIENTATION,
            "Report rate" to TouchMode.REPORT_RATE,
            "Super report" to TouchMode.SUPER_REPORT,
        )

    private val rows = mutableListOf<Pair<Preference, Int>>()

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = requireContext()
        val screen = preferenceManager.createPreferenceScreen(context)

        screen.addPreference(
            ButtonPreference(context).apply {
                title = getString(R.string.touch_diagnostics_refresh)
                setOnClickListener { refresh() }
            }
        )

        val category =
            PreferenceCategory(context).apply {
                title = getString(R.string.touch_diagnostics_modes_category)
            }
        screen.addPreference(category)
        modes.forEach { (label, mode) ->
            val pref =
                Preference(context).apply {
                    title = "$label ($mode)"
                    isSelectable = false
                    isIconSpaceReserved = false
                }
            category.addPreference(pref)
            rows.add(pref to mode)
        }

        preferenceScreen = screen
        refresh()
    }

    private fun refresh() {
        rows.forEach { (pref, _) -> pref.summary = getString(R.string.touch_diagnostics_querying) }
        GameApps.load({ rows.map { (_, mode) -> TouchFeatureWrapper.query(mode) } }) { results ->
            if (!isAdded) return@load
            rows.zip(results).forEach { (row, info) -> row.first.summary = format(info) }
        }
    }

    private fun format(info: TouchFeatureWrapper.ModeInfo): String {
        fun s(v: Int?) = v?.toString() ?: "–"
        val values = info.values?.joinToString(", ", "[", "]") ?: "–"
        return getString(
            R.string.touch_diagnostics_row,
            s(info.cur),
            s(info.def),
            s(info.min),
            s(info.max),
            values,
        )
    }
}
