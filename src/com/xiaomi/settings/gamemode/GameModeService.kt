/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.gamemode

import android.app.ActivityTaskManager
import android.app.Service
import android.app.TaskStackListener
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.UserHandle
import android.util.Log
import android.view.Display
import com.xiaomi.settings.charge.ChargeLimit
import com.xiaomi.settings.touch.TouchFeatureWrapper
import com.xiaomi.settings.touch.TouchMode

/**
 * Turns touch game mode on while an enabled app is in the foreground and restores the previous
 * touch state when it leaves. All HAL work happens on [handler].
 */
class GameModeService : Service() {

    private lateinit var store: GameModeStore
    private lateinit var thread: HandlerThread
    private lateinit var handler: Handler
    private lateinit var displayManager: DisplayManager

    private var activePkg: String? = null
    private var paused = false
    private var savedState: Map<Int, Int> = emptyMap()
    private var lastRotation = -1
    private var bypassHeld = false

    private val taskListener =
        object : TaskStackListener() {
            override fun onTaskStackChanged() {
                handler.post { evaluate() }
            }
        }

    private val prefsListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            handler.post {
                val pkg = activePkg ?: return@post
                if (key == GameModeStore.KEY_BYPASS) updateBypass()
                if (GameModeStore.packageOf(key) == pkg) evaluate(reapply = true)
            }
        }

    private val displayListener =
        object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {}

            override fun onDisplayRemoved(displayId: Int) {}

            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) updateOrientation(force = false)
            }
        }

    /** Plugging in mid-game holds the level the battery is at now, not the one at game start. */
    private val powerReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                handler.post { if (bypassHeld) ChargeLimit.hold(this@GameModeService) }
            }
        }

    /** The touch IC can drop its mode across suspend, so push the profile again on wake. */
    private val screenOnReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                handler.post { if (activePkg != null) evaluate(reapply = true) }
            }
        }

    override fun onCreate() {
        super.onCreate()
        store = GameModeStore(this)
        displayManager = getSystemService(DisplayManager::class.java)
        thread = HandlerThread(TAG).apply { start() }
        handler = Handler(thread.looper)

        TouchFeatureWrapper.onServiceDied = {
            handler.postDelayed({ if (activePkg != null) evaluate(reapply = true) }, HAL_RETRY_MS)
        }
        store.prefs.registerOnSharedPreferenceChangeListener(prefsListener)
        registerReceiver(screenOnReceiver, IntentFilter(Intent.ACTION_SCREEN_ON), null, handler)
        registerReceiver(powerReceiver, IntentFilter(Intent.ACTION_POWER_CONNECTED), null, handler)
        runCatching { ActivityTaskManager.getService().registerTaskStackListener(taskListener) }
            .onFailure { e -> Log.e(TAG, "failed to register task stack listener", e) }

        // Drop a bypass hold left behind if the service died mid-game.
        handler.post {
            ChargeLimit.apply(this)
            evaluate()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE ->
                handler.post {
                    paused = true
                    if (activePkg != null) stop()
                }
            ACTION_RESUME ->
                handler.post {
                    paused = false
                    evaluate()
                }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { ActivityTaskManager.getService().unregisterTaskStackListener(taskListener) }
        unregisterReceiver(screenOnReceiver)
        unregisterReceiver(powerReceiver)
        store.prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
        TouchFeatureWrapper.onServiceDied = null
        handler.post {
            if (activePkg != null) stop()
            thread.quitSafely()
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun evaluate(reapply: Boolean = false) {
        if (paused) return

        val foreground = focusedPackage()
        val target = foreground?.takeIf { store.isEnabled(it) }
        val current = activePkg

        when {
            target == null && current != null -> stop()
            target != null && current == null -> start(target)
            target != null && (target != current || reapply) -> apply(target)
        }
    }

    private fun start(pkg: String) {
        Log.i(TAG, "enabling game mode for $pkg")
        savedState = snapshot()
        activePkg = pkg
        apply(pkg)
        TouchFeatureWrapper.setModeValue(TouchMode.GAME_MODE, 1)
        displayManager.registerDisplayListener(displayListener, handler)
        updateOrientation(force = true)
        updateBypass()
    }

    private fun apply(pkg: String) {
        activePkg = pkg
        val profile = store.profile(pkg)
        if (DEBUG) Log.d(TAG, "applying $profile for $pkg")

        TouchFeatureWrapper.setModeValue(TouchMode.EXPERT_MODE, profile.response.expertLevel)
        profile.manualValues?.forEach { (param, value) ->
            TouchFeatureWrapper.setModeValue(param.mode, value)
        }
        TouchFeatureWrapper.setModeValue(TouchMode.SUPER_REPORT, if (profile.superReport) 1 else 0)
    }

    private fun stop() {
        Log.i(TAG, "disabling game mode for $activePkg")
        displayManager.unregisterDisplayListener(displayListener)
        TouchFeatureWrapper.setModeValue(TouchMode.GAME_MODE, 0)
        TouchFeatureWrapper.setModeValue(TouchMode.SUPER_REPORT, 0)
        savedState.forEach { (mode, value) -> TouchFeatureWrapper.setModeValue(mode, value) }
        savedState = emptyMap()
        activePkg = null
        lastRotation = -1
        updateBypass()
    }

    /** Holds the battery level while a game is active and bypass charging is on. */
    private fun updateBypass() {
        val want = activePkg != null && store.bypassCharging
        if (want == bypassHeld) return
        Log.i(TAG, "bypass charging ${if (want) "on" else "off"}")
        bypassHeld = want
        if (want) ChargeLimit.hold(this) else ChargeLimit.apply(this)
    }

    /** Current values of everything [apply] touches, so they can be put back afterwards. */
    private fun snapshot(): Map<Int, Int> =
        (listOf(TouchMode.EXPERT_MODE) + TuningParam.entries.map { it.mode })
            .mapNotNull { mode -> TouchFeatureWrapper.getCurrentValue(mode)?.let { mode to it } }
            .toMap()

    /**
     * Game mode filters are orientation dependent. A display listener is used instead of
     * configuration changes because a 180 degree rotation doesn't change the configuration.
     */
    private fun updateOrientation(force: Boolean) {
        if (activePkg == null) return
        val rotation = displayManager.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: return
        if (!force && rotation == lastRotation) return
        lastRotation = rotation
        if (DEBUG) Log.d(TAG, "panel orientation -> $rotation")
        TouchFeatureWrapper.setModeValue(TouchMode.PANEL_ORIENTATION, rotation)
    }

    private fun focusedPackage(): String? =
        runCatching {
                ActivityTaskManager.getService().focusedRootTaskInfo?.topActivity?.packageName
            }
            .onFailure { e -> Log.e(TAG, "failed to get focused task", e) }
            .getOrNull()

    companion object {
        private const val TAG = "GameModeService"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)

        private const val HAL_RETRY_MS = 1000L

        private const val ACTION_PAUSE = "com.xiaomi.settings.gamemode.PAUSE"
        private const val ACTION_RESUME = "com.xiaomi.settings.gamemode.RESUME"

        fun startService(context: Context) {
            context.startServiceAsUser(
                Intent(context, GameModeService::class.java),
                UserHandle.CURRENT,
            )
        }

        /** Hands the touch controller to the touch test screen, which drives it directly. */
        fun setPaused(context: Context, paused: Boolean) {
            context.startServiceAsUser(
                Intent(context, GameModeService::class.java)
                    .setAction(if (paused) ACTION_PAUSE else ACTION_RESUME),
                UserHandle.CURRENT,
            )
        }
    }
}
