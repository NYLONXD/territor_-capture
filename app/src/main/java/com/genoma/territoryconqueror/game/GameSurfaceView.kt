package com.genoma.territoryconqueror.game

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.view.SurfaceHolder
import android.view.SurfaceView

/**
 * Hosts the game's drawing surface and hands it to the current [GameLoop].
 * The view itself draws nothing and holds no game state.
 */
@SuppressLint("ViewConstructor")
class GameSurfaceView(context: Context) : SurfaceView(context), SurfaceHolder.Callback {

    private var loop: GameLoop? = null
    private var surfaceReady = false
    private var surfaceWidth = 0
    private var surfaceHeight = 0

    init {
        holder.setFormat(PixelFormat.RGBA_8888) // the SurfaceView default (RGB_565) bands the glow
        holder.addCallback(this)
    }

    /** Connects (or disconnects, with null) the loop that should draw on this surface. */
    fun bind(newLoop: GameLoop?) {
        if (newLoop === loop) return
        loop?.detachSurface()
        loop = newLoop
        if (surfaceReady && surfaceWidth > 0 && surfaceHeight > 0) {
            newLoop?.attachSurface(holder.surface, surfaceWidth, surfaceHeight)
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        surfaceReady = true
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        surfaceWidth = width
        surfaceHeight = height
        loop?.attachSurface(holder.surface, width, height)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        surfaceReady = false
        loop?.detachSurface()
    }
}
