/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.charge

import android.content.Context
import android.util.Log
import androidx.preference.PreferenceManager
import java.io.File
import java.io.IOException

/**
 * Xiaomi's smart night charging: the mca driver stops charging at 80% and resumes at 75%, keeps
 * running off the charger meanwhile and keeps the setting across replugs, but not across reboots.
 */
object ChargeLimit {
    private const val TAG = "ChargeLimit"

    // /sys/class/xm_power/charger/smart_charge links here; apps can't follow the xm_power link.
    private val node = File("/sys/devices/platform/soc/soc:smart_charge/smart_night")

    const val KEY = "charge_limit"

    fun isSupported() = node.canWrite()

    fun apply(context: Context) {
        if (!isSupported()) return
        write(PreferenceManager.getDefaultSharedPreferences(context).getBoolean(KEY, false))
    }

    fun write(enabled: Boolean): Boolean =
        try {
            node.writeText(if (enabled) "1" else "0")
            true
        } catch (e: IOException) {
            Log.e(TAG, "Failed to write $node", e)
            false
        }
}
