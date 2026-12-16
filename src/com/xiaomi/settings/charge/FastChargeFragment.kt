/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.charge

import android.os.Bundle
import androidx.preference.ListPreference
import androidx.preference.Preference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.xiaomi.settings.R
import com.xiaomi.settings.gamemode.ui.FragmentHostActivity

class FastChargeActivity : FragmentHostActivity() {
    override fun createFragment() = FastChargeFragment()
}

class FastChargeFragment : SettingsBasePreferenceFragment() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = requireContext()
        val screen = preferenceManager.createPreferenceScreen(context)

        screen.addPreference(
            Preference(context).apply {
                layoutResource = R.layout.fast_charge_header
                setIcon(R.drawable.fast_charge_illustration)
                isSelectable = false
            }
        )

        screen.addPreference(
            ListPreference(context).apply {
                key = FastCharge.KEY
                title = getString(R.string.fast_charge_mode_title)
                entries = FastCharge.modes.map { getString(FastCharge.labels.getValue(it)) }.toTypedArray()
                entryValues = FastCharge.modes.toTypedArray()
                setDefaultValue(FastCharge.defaultMode())
                isIconSpaceReserved = false
                isEnabled = FastCharge.isSupported()
                summary =
                    getString(
                        if (isEnabled) R.string.fast_charge_mode_summary
                        else R.string.fast_charge_mode_not_supported
                    )
                setOnPreferenceChangeListener { _, value -> FastCharge.write(value as String) }
            }
        )

        preferenceScreen = screen
    }
}
