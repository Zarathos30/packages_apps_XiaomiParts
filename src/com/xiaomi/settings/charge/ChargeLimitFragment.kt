/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.charge

import android.os.Bundle
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.android.settingslib.widget.TopIntroPreference
import com.xiaomi.settings.R
import com.xiaomi.settings.gamemode.ui.FragmentHostActivity

class ChargeLimitActivity : FragmentHostActivity() {
    override fun createFragment() = ChargeLimitFragment()
}

class ChargeLimitFragment : SettingsBasePreferenceFragment() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = requireContext()
        val screen = preferenceManager.createPreferenceScreen(context)

        screen.addPreference(
            TopIntroPreference(context).apply { title = getString(R.string.charge_limit_intro) }
        )
        screen.addPreference(
            SwitchPreferenceCompat(context).apply {
                key = ChargeLimit.KEY
                title = getString(R.string.charge_limit_title)
                summary = getString(R.string.charge_limit_switch_summary)
                isEnabled = ChargeLimit.isSupported()
                setOnPreferenceChangeListener { _, value -> ChargeLimit.write(value as Boolean) }
            }
        )

        preferenceScreen = screen
    }
}
