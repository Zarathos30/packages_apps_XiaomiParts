/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.gamemode.ui

import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.widget.ButtonPreference
import com.android.settingslib.widget.MainSwitchPreference
import com.android.settingslib.widget.SelectorWithWidgetPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.android.settingslib.widget.SliderPreference
import com.xiaomi.settings.R
import com.xiaomi.settings.gamemode.AppEntry
import com.xiaomi.settings.gamemode.GameApps
import com.xiaomi.settings.gamemode.GameModeStore
import com.xiaomi.settings.gamemode.TouchResponse
import com.xiaomi.settings.gamemode.TuningParam

/** Game mode settings for one app. */
class GameAppFragment :
    SettingsBasePreferenceFragment(), SelectorWithWidgetPreference.OnClickListener {

    private lateinit var pkg: String
    private lateinit var store: GameModeStore

    private lateinit var header: Preference
    private lateinit var mainSwitch: MainSwitchPreference
    private lateinit var superReport: SwitchPreferenceCompat
    private lateinit var responseCategory: PreferenceCategory
    private lateinit var customCategory: PreferenceCategory
    private lateinit var removeButton: ButtonPreference
    private val selectors = mutableMapOf<TouchResponse, SelectorWithWidgetPreference>()
    private val sliders = mutableMapOf<TuningParam, SliderPreference>()

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        pkg =
            requireActivity().intent.getStringExtra(GameAppActivity.EXTRA_PACKAGE)
                ?: run {
                    requireActivity().finish()
                    return
                }
        store = GameModeStore(requireContext())

        preferenceManager.setStorageDeviceProtected()
        preferenceManager.sharedPreferencesName = GameModeStore.NAME

        buildScreen()

        val context = requireContext().applicationContext
        GameApps.load({ GameApps.entry(context, pkg) }) { app ->
            if (!isAdded) return@load
            if (app == null) {
                // Uninstalled while we were looking at it.
                requireActivity().finish()
                return@load
            }
            showHeader(app)
        }
    }

    private fun buildScreen() {
        val context = requireContext()
        val screen = preferenceManager.createPreferenceScreen(context)

        header =
            Preference(context).apply {
                layoutResource = R.layout.game_app_header
                isSelectable = false
            }
        screen.addPreference(header)

        mainSwitch =
            MainSwitchPreference(context).apply {
                key = GameModeStore.enabledKey(pkg)
                title = getString(R.string.game_mode_use)
                setDefaultValue(false)
                setOnPreferenceChangeListener { _, newValue ->
                    updateEnabled(newValue as Boolean)
                    true
                }
            }
        screen.addPreference(mainSwitch)

        superReport =
            SwitchPreferenceCompat(context).apply {
                key = GameModeStore.superKey(pkg)
                title = getString(R.string.game_mode_480hz_title)
                summary = getString(R.string.game_mode_480hz_summary)
                setDefaultValue(GameModeStore.DEFAULT_SUPER_REPORT)
                isIconSpaceReserved = false
            }
        screen.addPreference(superReport)

        responseCategory =
            PreferenceCategory(context).apply {
                title = getString(R.string.game_mode_response_category)
            }
        screen.addPreference(responseCategory)
        TouchResponse.entries.forEach { response ->
            val selector =
                SelectorWithWidgetPreference(context).apply {
                    key = "response_option:${response.name}"
                    isPersistent = false
                    title = getString(response.title)
                    summary =
                        if (response in TouchResponse.PRESETS) {
                            getString(response.summary, response.id)
                        } else {
                            getString(response.summary)
                        }
                    setOnClickListener(this@GameAppFragment)
                }
            responseCategory.addPreference(selector)
            selectors[response] = selector
        }

        customCategory =
            PreferenceCategory(context).apply {
                title = getString(R.string.game_mode_custom_category)
            }
        screen.addPreference(customCategory)
        TuningParam.entries.forEach { param ->
            val slider =
                SliderPreference(context).apply {
                    key = GameModeStore.tuneKey(pkg, param)
                    title = getString(param.title)
                    summary = getString(param.summary)
                    min = param.min
                    max = param.max
                    sliderIncrement = 1
                    setDefaultValue(param.def)
                    isIconSpaceReserved = false
                }
            customCategory.addPreference(slider)
            sliders[param] = slider
        }
        customCategory.addPreference(
            ButtonPreference(context).apply {
                title = getString(R.string.game_mode_custom_reset)
                setOnClickListener { resetCustom() }
            }
        )

        removeButton =
            ButtonPreference(context).apply {
                title = getString(R.string.game_mode_remove_app)
                isVisible = pkg in store.addedPackages
                setOnClickListener { confirmRemove() }
            }
        screen.addPreference(removeButton)

        preferenceScreen = screen

        selectResponse(store.response(pkg))
        updateEnabled(store.isEnabled(pkg))
    }

    private fun showHeader(app: AppEntry) {
        header.icon = app.icon
        header.title = app.label
        header.summary =
            getString(
                if (app.isGame) R.string.game_mode_detected_game
                else R.string.game_mode_added_manually
            )
        requireActivity().title = app.label
    }

    override fun onRadioButtonClicked(emiter: SelectorWithWidgetPreference) {
        val response = selectors.entries.first { it.value == emiter }.key
        store.setResponse(pkg, response)
        selectResponse(response)
    }

    private fun selectResponse(response: TouchResponse) {
        selectors.forEach { (r, pref) -> pref.isChecked = r == response }
        customCategory.isVisible = response == TouchResponse.CUSTOM
    }

    /** Everything below the main switch only means something while game mode is on. */
    private fun updateEnabled(enabled: Boolean) {
        superReport.isEnabled = enabled
        responseCategory.isEnabled = enabled
        customCategory.isEnabled = enabled
    }

    private fun resetCustom() {
        store.resetTuning(pkg)
        sliders.forEach { (param, slider) -> slider.value = param.def }
    }

    private fun confirmRemove() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.game_mode_remove_app)
            .setMessage(getString(R.string.game_mode_remove_message, header.title))
            .setPositiveButton(R.string.game_mode_remove_confirm) { _, _ ->
                store.remove(pkg)
                requireActivity().finish()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
