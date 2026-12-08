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
 * Xiaomi's battery protection (endurance_pro) mode: the mca driver stops charging at the limit
 * and resumes 5% below it, keeps running off the charger meanwhile and keeps the setting across
 * replugs, but not across reboots.
 */
object ChargeLimit {
    private const val TAG = "ChargeLimit"

    // /sys/class/xm_power/charger/smart_charge links here; apps can't follow the xm_power link.
    private val node = File("/sys/devices/platform/soc/soc:smart_charge/smart_chg")

    // smart_chg header: bit 0 enable, bit 4 endurance_pro, bits 16-23 the SoC limit.
    private const val ENABLE = 0x1
    private const val ENDURANCE_PRO = 0x10

    const val KEY = "charge_limit"
    const val KEY_LEVEL = "charge_limit_level"
    const val MIN_LEVEL = 60
    const val MAX_LEVEL = 95
    const val DEFAULT_LEVEL = 80

    fun isSupported() = node.canWrite()

    fun apply(context: Context) {
        if (!isSupported()) return
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        write(prefs.getBoolean(KEY, false), prefs.getInt(KEY_LEVEL, DEFAULT_LEVEL))
    }

    fun write(enabled: Boolean, level: Int): Boolean {
        val value =
            if (enabled) (level.coerceIn(MIN_LEVEL, MAX_LEVEL) shl 16) or ENDURANCE_PRO or ENABLE
            else ENDURANCE_PRO
        return try {
            node.writeText(value.toString())
            true
        } catch (e: IOException) {
            Log.e(TAG, "Failed to write $node", e)
            false
        }
    }
}
