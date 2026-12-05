/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.touch

import android.os.Binder
import android.os.IBinder
import android.os.ServiceManager
import android.util.Log
import androidx.annotation.WorkerThread
import vendor.xiaomi.hw.touchfeature.ITouchFeature

/** Mode ids understood by the touchfeature HAL (see xiaomi_touch.h in the touch drivers). */
object TouchMode {
    const val GAME_MODE = 0
    const val ACTIVE_MODE = 1
    const val UP_THRESHOLD = 2
    const val TOLERANCE = 3
    const val AIM_SENSITIVITY = 4
    const val TAP_STABILITY = 5
    const val EXPERT_MODE = 6
    const val EDGE_FILTER = 7
    const val PANEL_ORIENTATION = 8
    const val REPORT_RATE = 9
    const val SUPER_REPORT = 202
}

/**
 * Thin wrapper around vendor.xiaomi.hw.touchfeature.ITouchFeature/default.
 *
 * Every call may block while the HAL starts up, so none of them may run on the main thread.
 */
object TouchFeatureWrapper {

    private const val TAG = "TouchFeatureWrapper"
    private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)

    private const val TOUCH_ID = 0
    private val FQ_NAME = "${ITouchFeature.DESCRIPTOR}/default"

    @Volatile private var touchFeature: ITouchFeature? = null

    /** Invoked (on a binder thread) when the HAL process dies. */
    @Volatile var onServiceDied: (() -> Unit)? = null

    private val deathRecipient =
        IBinder.DeathRecipient {
            Log.w(TAG, "touchfeature service died")
            touchFeature = null
            onServiceDied?.invoke()
        }

    @WorkerThread
    @Synchronized
    private fun getService(): ITouchFeature? {
        touchFeature?.let {
            return it
        }
        if (!runCatching { ServiceManager.isDeclared(FQ_NAME) }.getOrDefault(false)) {
            Log.e(TAG, "$FQ_NAME is not declared")
            return null
        }
        return runCatching {
                val binder = ServiceManager.waitForDeclaredService(FQ_NAME) ?: return null
                ITouchFeature.Stub.asInterface(Binder.allowBlocking(binder)).also {
                    it.asBinder().linkToDeath(deathRecipient, 0)
                }
            }
            .onSuccess { touchFeature = it }
            .onFailure { e -> Log.e(TAG, "failed to get touchfeature service", e) }
            .getOrNull()
    }

    @WorkerThread fun isAvailable(): Boolean = getService() != null

    @WorkerThread
    fun setModeValue(mode: Int, value: Int): Boolean {
        val service =
            getService()
                ?: run {
                    Log.e(TAG, "setModeValue($mode, $value): service unavailable")
                    return false
                }
        return runCatching { service.setModeValue(TOUCH_ID, mode, value) }
            .onSuccess { if (DEBUG) Log.d(TAG, "setModeValue($mode, $value) = $it") }
            .onFailure { e -> Log.e(TAG, "setModeValue($mode, $value) failed", e) }
            .isSuccess
    }

    @WorkerThread
    fun getCurrentValue(mode: Int): Int? =
        getService()?.let { service ->
            runCatching { service.getModeCurValue(TOUCH_ID, mode) }.getOrNull()
        }

    data class ModeInfo(
        val cur: Int?,
        val def: Int?,
        val min: Int?,
        val max: Int?,
        val values: List<Int>?,
    )

    @WorkerThread
    fun query(mode: Int): ModeInfo {
        val service = getService()
        fun <T> attempt(block: (ITouchFeature) -> T): T? =
            service?.let { runCatching { block(it) }.getOrNull() }
        return ModeInfo(
            cur = attempt { it.getModeCurValue(TOUCH_ID, mode) },
            def = attempt { it.getModeDefaultValue(TOUCH_ID, mode) },
            min = attempt { it.getModeMinValue(TOUCH_ID, mode) },
            max = attempt { it.getModeMaxValue(TOUCH_ID, mode) },
            values = attempt { it.getModeValue(TOUCH_ID, mode).toList() },
        )
    }
}
