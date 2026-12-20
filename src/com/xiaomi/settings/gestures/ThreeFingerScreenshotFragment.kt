/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.gestures

import android.os.Bundle
import androidx.preference.SwitchPreferenceCompat
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.android.settingslib.widget.TopIntroPreference
import com.xiaomi.settings.R
import com.xiaomi.settings.gamemode.ui.FragmentHostActivity

class ThreeFingerScreenshotActivity : FragmentHostActivity() {
    override fun createFragment() = ThreeFingerScreenshotFragment()
}

class ThreeFingerScreenshotFragment : SettingsBasePreferenceFragment() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = requireContext()
        val screen = preferenceManager.createPreferenceScreen(context)

        screen.addPreference(
            TopIntroPreference(context).apply {
                title = getString(R.string.three_finger_screenshot_intro)
            }
        )

        screen.addPreference(
            SwitchPreferenceCompat(context).apply {
                key = ThreeFingerScreenshot.KEY
                title = getString(R.string.three_finger_screenshot_switch_title)
                setOnPreferenceChangeListener { _, value ->
                    ThreeFingerScreenshot.set(context, value as Boolean)
                    true
                }
            }
        )

        preferenceScreen = screen
    }
}
