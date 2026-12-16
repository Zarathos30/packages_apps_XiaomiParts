/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.charge

import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.xiaomi.settings.R

/** Quick Settings tile that cycles through the FastCharge modes. */
class FastChargeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (!FastCharge.isSupported()) return
        val modes = FastCharge.modes
        val next = modes[(modes.indexOf(FastCharge.currentMode(this)) + 1) % modes.size]
        FastCharge.setMode(this, next)
        updateTile()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        if (!FastCharge.isSupported()) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.subtitle = null
        } else {
            val mode = FastCharge.currentMode(this)
            tile.state = if (mode == "none") Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
            tile.subtitle = getString(FastCharge.labels.getValue(mode))
            tile.icon = Icon.createWithResource(this, FastCharge.icons.getValue(mode))
        }
        tile.label = getString(R.string.fast_charge_title)
        tile.updateTile()
    }
}
