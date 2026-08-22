package com.abdallahmaher.playstoretoggle

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * اختصار Quick Settings Tile (من سحب شريط الإشعارات) لتبديل حالة متجر Play
 * بضغطة واحدة، بديل أسرع للويدجت لمن يفضّل الوصول من فوق.
 */
class QuickToggleTileService : TileService() {

    companion object {
        fun requestTileUpdate(context: Context) {
            requestListeningState(
                context,
                ComponentName(context, QuickToggleTileService::class.java)
            )
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        ToggleController.performToggle(this)
        updateTileState()
    }

    private fun updateTileState() {
        val enabled = ToggleController.isEnabled(this)
        qsTile?.apply {
            state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = "متجر Play"
            subtitle = if (enabled) "مفعّل" else "معطّل"
            icon = Icon.createWithResource(
                this@QuickToggleTileService,
                if (enabled) R.drawable.ic_widget_enabled else R.drawable.ic_widget_disabled
            )
            updateTile()
        }
    }
}
