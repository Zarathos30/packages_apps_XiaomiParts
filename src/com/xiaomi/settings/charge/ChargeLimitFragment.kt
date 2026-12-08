/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.charge

import android.os.Bundle
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.android.settingslib.widget.SliderPreference
import com.android.settingslib.widget.TopIntroPreference
import com.xiaomi.settings.R
import com.xiaomi.settings.gamemode.ui.FragmentHostActivity

class ChargeLimitActivity : FragmentHostActivity() {
    override fun createFragment() = ChargeLimitFragment()
}

class ChargeLimitFragment : SettingsBasePreferenceFragment() {

    private lateinit var switch: SwitchPreferenceCompat
    private lateinit var slider: SliderPreference

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = requireContext()
        val screen = preferenceManager.createPreferenceScreen(context)
        val supported = ChargeLimit.isSupported()

        screen.addPreference(
            TopIntroPreference(context).apply { title = getString(R.string.charge_limit_intro) }
        )

        switch =
            SwitchPreferenceCompat(context).apply {
                key = ChargeLimit.KEY
                title = getString(R.string.charge_limit_switch_title)
                isEnabled = supported
                setOnPreferenceChangeListener { _, value ->
                    ChargeLimit.write(value as Boolean, slider.value)
                }
            }
        screen.addPreference(switch)

        slider =
            SliderPreference(context).apply {
                key = ChargeLimit.KEY_LEVEL
                title = getString(R.string.charge_limit_level_title)
                min = ChargeLimit.MIN_LEVEL
                max = ChargeLimit.MAX_LEVEL
                sliderIncrement = 5
                setDefaultValue(ChargeLimit.DEFAULT_LEVEL)
                isIconSpaceReserved = false
                isEnabled = supported
                setOnPreferenceChangeListener { _, value ->
                    val level = value as Int
                    (!switch.isChecked || ChargeLimit.write(true, level)).also {
                        if (it) updateSummary(level)
                    }
                }
            }
        screen.addPreference(slider)

        preferenceScreen = screen
        updateSummary(slider.value)
    }

    private fun updateSummary(level: Int) {
        slider.summary = getString(R.string.charge_limit_level_summary, level, level - 5)
    }
}
