/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.gamemode.ui

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Switch
import com.xiaomi.settings.R
import com.xiaomi.settings.gamemode.GameApps
import com.xiaomi.settings.gamemode.GameModeService
import com.xiaomi.settings.touch.TouchFeatureWrapper
import com.xiaomi.settings.touch.TouchMode

/**
 * Lets the user compare the report rate with game mode and 480 Hz reporting on and off. The
 * game mode service is paused while this is in front so the two don't fight over the HAL.
 */
class TouchTestActivity : Activity() {

    private lateinit var gameModeSwitch: Switch
    private lateinit var superReportSwitch: Switch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val testView = TouchTestView(this)
        val root = FrameLayout(this)
        root.addView(testView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        gameModeSwitch = controlSwitch(R.string.touch_test_game_mode)
        superReportSwitch = controlSwitch(R.string.touch_test_480hz)
        gameModeSwitch.setOnCheckedChangeListener { _, checked ->
            superReportSwitch.isEnabled = checked
            if (!checked) superReportSwitch.isChecked = false
            setHal(TouchMode.GAME_MODE, checked)
        }
        superReportSwitch.setOnCheckedChangeListener { _, checked ->
            setHal(TouchMode.SUPER_REPORT, checked)
        }
        superReportSwitch.isEnabled = false

        val panel =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(8), dp(20), dp(8))
                background =
                    GradientDrawable().apply {
                        cornerRadius = dp(28).toFloat()
                        setColor(getColor(android.R.color.system_neutral1_900))
                    }
                addView(gameModeSwitch, LinearLayout.LayoutParams(MATCH_PARENT, dp(56)))
                addView(superReportSwitch, LinearLayout.LayoutParams(MATCH_PARENT, dp(56)))
            }
        val panelParams =
            FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM).apply {
                setMargins(dp(16), 0, dp(16), dp(16))
            }
        root.addView(panel, panelParams)

        // Keep the panel clear of the gesture area and tell the view how much room it has left.
        root.setOnApplyWindowInsetsListener { _, insets ->
            val bars =
                insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            panelParams.bottomMargin = dp(16) + bars.bottom
            panel.layoutParams = panelParams
            testView.topInset = bars.top.toFloat()
            insets
        }
        panel.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            testView.bottomInset = (root.height - v.top).toFloat()
        }

        setContentView(root)
        window.insetsController?.apply {
            hide(WindowInsets.Type.systemBars())
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun controlSwitch(title: Int) =
        Switch(this).apply {
            text = getString(title)
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }

    private fun setHal(mode: Int, enabled: Boolean) {
        GameApps.load({ TouchFeatureWrapper.setModeValue(mode, if (enabled) 1 else 0) }) {}
    }

    override fun onResume() {
        super.onResume()
        GameModeService.setPaused(this, true)
    }

    override fun onPause() {
        super.onPause()
        // Leave the panel as we found it, then let the service take over again.
        gameModeSwitch.isChecked = false
        GameModeService.setPaused(this, false)
    }
}
