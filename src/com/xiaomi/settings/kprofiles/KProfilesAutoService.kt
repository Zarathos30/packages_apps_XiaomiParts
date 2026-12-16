/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.kprofiles

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import android.os.UserHandle

/** Auto KProfiles: battery mode while the screen is off, the saved mode once it's back on. */
class KProfilesAutoService : Service() {

    private val receiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> KProfiles.onScreenOff()
                    Intent.ACTION_SCREEN_ON -> KProfiles.onScreenOn(context)
                }
            }
        }

    override fun onCreate() {
        super.onCreate()
        registerReceiver(
            receiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            },
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onDestroy() {
        unregisterReceiver(receiver)
        // Turned off while the screen was off: don't leave battery mode behind
        KProfiles.onScreenOn(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        fun setEnabled(context: Context, enabled: Boolean) {
            val intent = Intent(context, KProfilesAutoService::class.java)
            if (enabled) {
                context.startServiceAsUser(intent, UserHandle.CURRENT)
            } else {
                context.stopServiceAsUser(intent, UserHandle.CURRENT)
            }
        }
    }
}
