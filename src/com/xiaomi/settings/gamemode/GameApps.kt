/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.gamemode

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import androidx.annotation.WorkerThread
import androidx.core.graphics.drawable.toBitmap
import java.text.Collator
import java.util.concurrent.Executors

data class AppEntry(
    val packageName: String,
    val label: String,
    val icon: Drawable,
    /** Declared as a game by the app itself, as opposed to added by the user. */
    val isGame: Boolean,
)

object GameApps {

    private const val ICON_SIZE_DP = 40

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Runs [work] off the main thread and delivers its result on the main thread. */
    fun <T> load(work: () -> T, onResult: (T) -> Unit) {
        executor.execute {
            val result = work()
            mainHandler.post { onResult(result) }
        }
    }

    /** Apps shown on the main screen: everything declared as a game plus what the user added. */
    @WorkerThread
    fun listed(context: Context, store: GameModeStore): List<AppEntry> {
        val pm = context.packageManager
        val added = store.addedPackages
        return pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
            .filter { it.category == ApplicationInfo.CATEGORY_GAME || it.packageName in added }
            .map { entry(context, it) }
            .sortedWith(compareBy(Collator.getInstance()) { it.label })
    }

    /** Launchable apps the user can still add. */
    @WorkerThread
    fun candidates(context: Context, store: GameModeStore): List<AppEntry> {
        val pm = context.packageManager
        val listed = listed(context, store).map { it.packageName }.toSet()
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0))
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName !in listed && it.packageName != context.packageName }
            .map { entry(context, it) }
            .sortedWith(compareBy(Collator.getInstance()) { it.label })
    }

    @WorkerThread
    fun entry(context: Context, pkg: String): AppEntry? =
        runCatching {
                entry(context, context.packageManager.getApplicationInfo(pkg, 0))
            }
            .getOrNull()

    private fun entry(context: Context, info: ApplicationInfo): AppEntry {
        val pm = context.packageManager
        val size = (ICON_SIZE_DP * context.resources.displayMetrics.density).toInt()
        val icon = BitmapDrawable(context.resources, pm.getApplicationIcon(info).toBitmap(size, size))
        return AppEntry(
            packageName = info.packageName,
            label = pm.getApplicationLabel(info).toString(),
            icon = icon,
            isGame = info.category == ApplicationInfo.CATEGORY_GAME,
        )
    }
}
