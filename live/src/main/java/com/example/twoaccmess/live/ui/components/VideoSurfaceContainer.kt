package com.example.twoaccmess.live.ui.components

import android.content.Context
import android.graphics.Color
import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.media3.exoplayer.ExoPlayer

/**
 * Host cho SurfaceView của ExoPlayer, tự letterbox theo tỉ lệ video thật.
 * Tránh phụ thuộc media3-ui và giữ được kiểm soát kích thước khi chia 4 ô.
 */
class VideoSurfaceContainer(context: Context) : FrameLayout(context) {

    private val surfaceView = SurfaceView(context)
    private var attachedPlayer: ExoPlayer? = null

    var aspectRatio: Float = 16f / 9f
        set(value) {
            if (value > 0.01f && value != field) {
                field = value
                requestLayout()
            }
        }

    init {
        setBackgroundColor(Color.BLACK)
        addView(
            surfaceView,
            LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    fun attachPlayer(player: ExoPlayer?) {
        if (attachedPlayer === player) return
        attachedPlayer?.clearVideoSurfaceView(surfaceView)
        attachedPlayer = player
        player?.setVideoSurfaceView(surfaceView)
    }

    fun detachPlayer() {
        attachedPlayer?.clearVideoSurfaceView(surfaceView)
        attachedPlayer = null
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val width = right - left
        val height = bottom - top
        if (width <= 0 || height <= 0) {
            surfaceView.layout(0, 0, width, height)
            return
        }
        val containerRatio = width.toFloat() / height
        val childWidth: Int
        val childHeight: Int
        if (containerRatio > aspectRatio) {
            childHeight = height
            childWidth = (height * aspectRatio).toInt()
        } else {
            childWidth = width
            childHeight = (width / aspectRatio).toInt()
        }
        val childLeft = (width - childWidth) / 2
        val childTop = (height - childHeight) / 2
        surfaceView.layout(childLeft, childTop, childLeft + childWidth, childTop + childHeight)
    }
}
