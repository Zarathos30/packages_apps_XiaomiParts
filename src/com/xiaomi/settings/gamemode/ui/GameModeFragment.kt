/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.gamemode.ui

import android.content.Intent
import android.os.Bundle
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.PrimarySwitchPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.android.settingslib.widget.TopIntroPreference
import com.xiaomi.settings.R
import com.xiaomi.settings.charge.ChargeLimit
import com.xiaomi.settings.gamemode.AppEntry
import com.xiaomi.settings.gamemode.GameApps
import com.xiaomi.settings.gamemode.GameModeStore
import com.xiaomi.settings.touch.TouchFeatureWrapper

/**
 * Entry screen: every game (detected or added) is one row whose switch toggles game mode and
 * whose body opens that app's tuning.
 */
class GameModeFragment : SettingsBasePreferenceFragment() {

    private lateinit var store: GameModeStore
    private lateinit var statusPref: Preference
    private lateinit var appsCategory: PreferenceCategory
    private lateinit var addPref: Preference

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = requireContext()
        store = GameModeStore(context)
        val screen = preferenceManager.createPreferenceScreen(context)

        screen.addPreference(
            TopIntroPreference(context).apply { title = getString(R.string.game_mode_intro) }
        )

        statusPref =
            Preference(context).apply {
                icon = context.getDrawable(R.drawable.ic_game_mode_error)
                title = getString(R.string.game_mode_hal_unavailable_title)
                summary = getString(R.string.game_mode_hal_unavailable_summary)
                isVisible = false
                setOnPreferenceClickListener {
                    checkHal()
                    true
                }
            }
        screen.addPreference(statusPref)

        screen.addPreference(
            SwitchPreferenceCompat(context).apply {
                isPersistent = false
                title = getString(R.string.game_mode_bypass_title)
                summary = getString(R.string.game_mode_bypass_summary)
                isEnabled = ChargeLimit.isSupported()
                isChecked = store.bypassCharging
                setOnPreferenceChangeListener { _, value ->
                    store.bypassCharging = value as Boolean
                    true
                }
            }
        )

        appsCategory =
            PreferenceCategory(context).apply { title = getString(R.string.game_mode_apps_category) }
        screen.addPreference(appsCategory)

        addPref =
            Preference(context).apply {
                icon = context.getDrawable(R.drawable.ic_game_mode_add)
                title = getString(R.string.game_mode_add_apps)
                order = Int.MAX_VALUE
                setOnPreferenceClickListener {
                    startActivity(Intent(context, AppPickerActivity::class.java))
                    true
                }
            }

        val tools =
            PreferenceCategory(context).apply { title = getString(R.string.game_mode_tools_category) }
        screen.addPreference(tools)
        tools.addPreference(
            Preference(context).apply {
                title = getString(R.string.touch_test_title)
                summary = getString(R.string.touch_test_summary)
                setOnPreferenceClickListener {
                    startActivity(Intent(context, TouchTestActivity::class.java))
                    true
                }
            }
        )
        tools.addPreference(
            Preference(context).apply {
                title = getString(R.string.touch_diagnostics_title)
                summary = getString(R.string.touch_diagnostics_summary)
                setOnPreferenceClickListener {
                    startActivity(Intent(context, TouchDiagnosticsActivity::class.java))
                    true
                }
            }
        )

        preferenceScreen = screen
        checkHal()
    }

    override fun onResume() {
        super.onResume()
        val context = requireContext().applicationContext
        GameApps.load({ GameApps.listed(context, store) }) { apps ->
            if (isAdded) showApps(apps)
        }
    }

    private fun checkHal() {
        GameApps.load({ TouchFeatureWrapper.isAvailable() }) { available ->
            if (isAdded) statusPref.isVisible = !available
        }
    }

    private fun showApps(apps: List<AppEntry>) {
        val context = requireContext()
        appsCategory.removeAll()

        if (apps.isEmpty()) {
            appsCategory.addPreference(
                Preference(context).apply {
                    summary = getString(R.string.game_mode_no_apps)
                    isSelectable = false
                }
            )
        }

        apps.forEach { app ->
            appsCategory.addPreference(
                PrimarySwitchPreference(context).apply {
                    key = "app:${app.packageName}"
                    isPersistent = false
                    title = app.label
                    icon = app.icon
                    setChecked(store.isEnabled(app.packageName))
                    summary = summaryFor(app.packageName)
                    setOnPreferenceChangeListener { pref, newValue ->
                        store.setEnabled(app.packageName, newValue as Boolean)
                        pref.summary = summaryFor(app.packageName)
                        true
                    }
                    setOnPreferenceClickListener {
                        startActivity(
                            Intent(context, GameAppActivity::class.java)
                                .putExtra(GameAppActivity.EXTRA_PACKAGE, app.packageName)
                        )
                        true
                    }
                }
            )
        }

        appsCategory.addPreference(addPref)
    }

    private fun summaryFor(pkg: String): String {
        if (!store.isEnabled(pkg)) return getString(R.string.game_mode_off)
        val response = store.response(pkg)
        val parts = buildList {
            add(getString(response.title))
            if (store.isSuperReport(pkg)) add(getString(R.string.game_mode_480hz_short))
        }
        return parts.joinToString(getString(R.string.game_mode_summary_separator))
    }
}
