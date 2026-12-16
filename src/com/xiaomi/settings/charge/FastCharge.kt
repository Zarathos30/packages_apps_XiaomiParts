/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.charge

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import android.util.Log
import androidx.preference.PreferenceManager
import com.xiaomi.settings.R
import java.io.File
import java.io.IOException

/**
 * FastCharge through the mca quick charge strategy. Each mode is a list of values written to
 * the node in order, separated by ';', set by the xiaomi_parts Soong config. The kernel boots
 * with every mode on, so it doesn't keep the setting across reboots.
 */
object FastCharge {
    private const val TAG = "FastCharge"

    const val KEY = "fast_charge"

    // Slowest first; a mode left empty in the Soong config isn't offered
    val modes =
        listOf(
                "none" to FastChargeConfig.VALUE_NONE,
                "fast_charge" to FastChargeConfig.VALUE_FAST_CHARGE,
                "super_fast_charge" to FastChargeConfig.VALUE_SUPER_FAST_CHARGE,
            )
            .filter { it.second.isNotEmpty() }
            .map { it.first }

    val labels =
        mapOf(
            "none" to R.string.fast_charge_none,
            "fast_charge" to R.string.fast_charge_fast_charge,
            "super_fast_charge" to R.string.fast_charge_super_fast_charge,
        )

    val summaries =
        mapOf(
            "none" to R.string.fast_charge_none_summary,
            "fast_charge" to R.string.fast_charge_fast_charge_summary,
            "super_fast_charge" to R.string.fast_charge_super_fast_charge_summary,
        )

    val icons =
        mapOf(
            "none" to R.drawable.ic_fast_charge_slow,
            "fast_charge" to R.drawable.ic_fast_charge_fast,
            "super_fast_charge" to R.drawable.ic_fast_charge_super_fast,
        )

    private val node = File(FastChargeConfig.NODE)

    fun isSupported() = FastChargeConfig.NODE.isNotEmpty() && modes.isNotEmpty() && node.canWrite()

    fun defaultMode() = modes.last()

    fun currentMode(context: Context) =
        PreferenceManager.getDefaultSharedPreferences(context)
            .getString(KEY, null)
            ?.takeIf { it in modes } ?: defaultMode()

    fun apply(context: Context) {
        if (!isSupported()) return
        write(currentMode(context))
    }

    fun setMode(context: Context, mode: String): Boolean {
        if (!write(mode)) return false
        PreferenceManager.getDefaultSharedPreferences(context).edit().putString(KEY, mode).apply()
        TileService.requestListeningState(
            context, ComponentName(context, FastChargeTileService::class.java))
        return true
    }

    fun write(mode: String): Boolean {
        val value =
            when (mode) {
                "none" -> FastChargeConfig.VALUE_NONE
                "fast_charge" -> FastChargeConfig.VALUE_FAST_CHARGE
                "super_fast_charge" -> FastChargeConfig.VALUE_SUPER_FAST_CHARGE
                else -> ""
            }
        if (value.isEmpty()) return false
        return try {
            value.split(';').forEach { node.writeText(it) }
            true
        } catch (e: IOException) {
            Log.e(TAG, "Failed to write $node", e)
            false
        }
    }
}
