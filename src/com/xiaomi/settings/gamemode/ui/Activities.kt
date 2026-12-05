/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.gamemode.ui

import android.os.Bundle
import androidx.fragment.app.Fragment
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import com.android.settingslib.collapsingtoolbar.R as CollapsingR

/** Hosts a single settings fragment under the collapsing toolbar. */
abstract class FragmentHostActivity : CollapsingToolbarBaseActivity() {

    abstract fun createFragment(): Fragment

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            supportFragmentManager
                .beginTransaction()
                .replace(CollapsingR.id.content_frame, createFragment())
                .commit()
        }
    }
}

class GameModeActivity : FragmentHostActivity() {
    override fun createFragment() = GameModeFragment()
}

class GameAppActivity : FragmentHostActivity() {
    override fun createFragment() = GameAppFragment()

    companion object {
        const val EXTRA_PACKAGE = "package"
    }
}

class AppPickerActivity : FragmentHostActivity() {
    override fun createFragment() = AppPickerFragment()
}

class TouchDiagnosticsActivity : FragmentHostActivity() {
    override fun createFragment() = TouchDiagnosticsFragment()
}
