/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.gestures

import android.content.Context
import android.hardware.input.InputManagerGlobal
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Display
import android.view.InputDevice
import android.view.InputEvent
import android.view.InputEventReceiver
import android.view.MotionEvent
import androidx.preference.PreferenceManager
import com.android.internal.util.ScreenshotHelper

/**
 * Takes a screenshot when three fingers swipe down together. A gesture monitor sees every touch
 * on the default display without blocking it; once the swipe is recognised the touches are
 * pilfered, so the app underneath gets a cancel instead of a scroll.
 */
object ThreeFingerScreenshot {
    private const val TAG = "ThreeFingerScreenshot"

    const val KEY = "three_finger_screenshot"

    private var monitor: Monitor? = null

    fun apply(context: Context) =
        set(context, PreferenceManager.getDefaultSharedPreferences(context).getBoolean(KEY, false))

    @Synchronized
    fun set(context: Context, enabled: Boolean) {
        if (enabled == (monitor != null)) return
        monitor =
            if (enabled) {
                try {
                    Monitor(context.applicationContext)
                } catch (e: RuntimeException) {
                    Log.e(TAG, "Failed to monitor touches", e)
                    null
                }
            } else {
                monitor?.dispose()
                null
            }
    }

    private class Monitor(context: Context) {
        private val thread = HandlerThread(TAG).apply { start() }
        private val handler = Handler(thread.looper)
        private val screenshotHelper = ScreenshotHelper(context)
        private val takeScreenshot = Runnable {
            screenshotHelper.takeScreenshot(SCREENSHOT_VENDOR_GESTURE, handler, null)
        }
        private val minDistance = TRIGGER_DP * context.resources.displayMetrics.density
        private val inputMonitor =
            InputManagerGlobal.getInstance().monitorGestureInput(TAG, Display.DEFAULT_DISPLAY)
        private val receiver =
            object : InputEventReceiver(inputMonitor.inputChannel, thread.looper) {
                override fun onInputEvent(event: InputEvent) {
                    if (event is MotionEvent && event.isFromSource(InputDevice.SOURCE_TOUCHSCREEN)) {
                        onMotion(event)
                    }
                    finishInputEvent(event, false)
                }
            }

        private var firstDownTime = 0L
        // Pointer id to the Y it started at, while three fingers are down.
        private var startY: Map<Int, Float>? = null
        private var triggered = false

        private fun onMotion(event: MotionEvent) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    firstDownTime = event.eventTime
                    startY = null
                    triggered = false
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    startY =
                        if (
                            !triggered &&
                                event.pointerCount == FINGERS &&
                                event.eventTime - firstDownTime <= MAX_DOWN_DELAY_MS
                        ) {
                            (0 until FINGERS).associate { event.getPointerId(it) to event.getY(it) }
                        } else null
                }
                MotionEvent.ACTION_MOVE -> {
                    val start = startY ?: return
                    val swiped =
                        start.all { (id, y) ->
                            val index = event.findPointerIndex(id)
                            index >= 0 && event.getY(index) - y >= minDistance
                        }
                    if (swiped) {
                        startY = null
                        triggered = true
                        inputMonitor.pilferPointers()
                        handler.removeCallbacks(takeScreenshot)
                        handler.postDelayed(takeScreenshot, SCREENSHOT_DELAY_MS)
                    }
                }
                // A finger lifted or the gesture was cancelled.
                else -> startY = null
            }
        }

        // The receiver belongs to the monitor thread, so tear it down there.
        fun dispose() {
            handler.post {
                receiver.dispose()
                inputMonitor.dispose()
                thread.quitSafely()
            }
        }
    }

    private const val FINGERS = 3
    private const val TRIGGER_DP = 48f
    // All three fingers must land within this time of the first one.
    private const val MAX_DOWN_DELAY_MS = 300L
    private const val SCREENSHOT_DELAY_MS = 3000L
    // WindowManager.ScreenshotSource.SCREENSHOT_VENDOR_GESTURE (a Java annotation constant).
    private const val SCREENSHOT_VENDOR_GESTURE = 6
}
