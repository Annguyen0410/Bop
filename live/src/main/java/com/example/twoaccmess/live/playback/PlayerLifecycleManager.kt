package com.example.twoaccmess.live.playback

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner

/**
 * Tạm dừng toàn bộ player khi ứng dụng rời foreground và phục hồi khi quay lại.
 * Đăng ký trong MainActivity để tránh giữ player chạy nền.
 */
class PlayerLifecycleManager(
    lifecycle: Lifecycle,
    private val onHostStopped: () -> Unit,
    private val onHostStarted: () -> Unit,
) : DefaultLifecycleObserver {

    init {
        lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        onHostStarted()
    }

    override fun onStop(owner: LifecycleOwner) {
        onHostStopped()
    }

    fun dispose(lifecycle: Lifecycle) {
        lifecycle.removeObserver(this)
    }
}
