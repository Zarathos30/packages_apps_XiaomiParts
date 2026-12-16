/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.charge

import android.os.Bundle
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import com.android.settingslib.widget.FooterPreference
import com.android.settingslib.widget.SelectorWithWidgetPreference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.xiaomi.settings.R
import com.xiaomi.settings.gamemode.ui.FragmentHostActivity

class FastChargeActivity : FragmentHostActivity() {
    override fun createFragment() = FastChargeFragment()
}

class FastChargeFragment :
    SettingsBasePreferenceFragment(), SelectorWithWidgetPreference.OnClickListener {

    private val selectors = mutableMapOf<String, SelectorWithWidgetPreference>()

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = requireContext()
        val screen = preferenceManager.createPreferenceScreen(context)
        val supported = FastCharge.isSupported()

        screen.addPreference(
            Preference(context).apply {
                layoutResource = R.layout.fast_charge_header
                setIcon(R.drawable.fast_charge_illustration)
                isSelectable = false
            }
        )

        val modes =
            PreferenceCategory(context).apply { title = getString(R.string.fast_charge_mode_title) }
        screen.addPreference(modes)
        FastCharge.modes.forEach { mode ->
            val selector =
                SelectorWithWidgetPreference(context).apply {
                    key = "fast_charge_$mode"
                    isPersistent = false
                    title = getString(FastCharge.labels.getValue(mode))
                    summary = getString(FastCharge.summaries.getValue(mode))
                    setIcon(FastCharge.icons.getValue(mode))
                    isEnabled = supported
                    setOnClickListener(this@FastChargeFragment)
                }
            modes.addPreference(selector)
            selectors[mode] = selector
        }

        if (!supported) {
            screen.addPreference(
                FooterPreference(context).apply {
                    title = getString(R.string.fast_charge_mode_not_supported)
                }
            )
        }

        preferenceScreen = screen
    }

    // The quick settings tile can change the mode while this screen is in the background
    override fun onResume() {
        super.onResume()
        select(FastCharge.currentMode(requireContext()))
    }

    override fun onRadioButtonClicked(emitter: SelectorWithWidgetPreference) {
        val mode = selectors.entries.first { it.value == emitter }.key
        if (FastCharge.setMode(requireContext(), mode)) select(mode)
    }

    private fun select(mode: String) {
        selectors.forEach { (m, pref) -> pref.isChecked = m == mode }
    }
}
