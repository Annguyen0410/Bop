package com.example.twoaccmess.live

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.twoaccmess.live.playback.PlayerLifecycleManager
import com.example.twoaccmess.live.ui.LiveQuadApp
import com.example.twoaccmess.live.ui.theme.LiveQuadTheme
import com.example.twoaccmess.live.viewmodel.LiveQuadViewModel
import com.example.twoaccmess.live.webview.PlatformWebViewManager

class LiveQuadActivity : ComponentActivity() {

    private val viewModel: LiveQuadViewModel by viewModels {
        LiveQuadViewModel.Factory(applicationContext)
    }

    private lateinit var webViewManager: PlatformWebViewManager
    private var lifecycleManager: PlayerLifecycleManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        webViewManager = PlatformWebViewManager(this)
        lifecycleManager = PlayerLifecycleManager(
            lifecycle = lifecycle,
            onHostStopped = viewModel::onHostStopped,
            onHostStarted = viewModel::onHostStarted,
        )

        setContent {
            LiveQuadTheme {
                LiveQuadApp(
                    viewModel = viewModel,
                    webViewManager = webViewManager,
                    playerProvider = { index -> viewModel.exoPlayerAt(index) },
                )
            }
        }
    }

    override fun onDestroy() {
        lifecycleManager?.dispose(lifecycle)
        lifecycleManager = null
        webViewManager.destroyAll()
        super.onDestroy()
    }
}
