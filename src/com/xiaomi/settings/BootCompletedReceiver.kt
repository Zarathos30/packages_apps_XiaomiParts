/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.util.Log
import android.view.Display
import android.view.Display.HdrCapabilities
import com.xiaomi.settings.charge.ChargeLimit
import com.xiaomi.settings.charge.FastCharge
import com.xiaomi.settings.gamemode.GameModeService
import com.xiaomi.settings.gestures.ThreeFingerScreenshot
import com.xiaomi.settings.kprofiles.KProfiles

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (DEBUG) Log.d(TAG, "Received boot completed intent: ${intent.action}")
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> onBootCompleted(context)
            Intent.ACTION_LOCKED_BOOT_COMPLETED -> onLockedBootCompleted(context)
        }
    }

    private fun onBootCompleted(context: Context) {
    }

    private fun onLockedBootCompleted(context: Context) {
        // Charge limit
        ChargeLimit.apply(context)

        // FastCharge
        FastCharge.apply(context)

        // KProfiles
        KProfiles.restore(context)

        // Dolby Vision is left out: the display stack built from source doesn't load libdolbyclstc
        context.getSystemService(DisplayManager::class.java).overrideHdrTypes(
            Display.DEFAULT_DISPLAY,
            intArrayOf(
                HdrCapabilities.HDR_TYPE_HDR10,
                HdrCapabilities.HDR_TYPE_HLG,
                HdrCapabilities.HDR_TYPE_HDR10_PLUS,
            ),
        )

        // Game mode
        GameModeService.startService(context)

        // Three-finger screenshot
        ThreeFingerScreenshot.apply(context)
    }

    companion object {
        private const val TAG = "BootReceiver"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
    }
}
