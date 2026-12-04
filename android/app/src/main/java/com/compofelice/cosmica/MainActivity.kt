package com.compofelice.cosmica

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.compofelice.cosmica.ads.LocalAds
import com.compofelice.cosmica.ui.RootScreen
import com.compofelice.cosmica.ui.design.CosmicaTheme
import kotlinx.coroutines.launch

/** Single activity. Owns the AppModel for the process and drives the session lifecycle (iOS CosmicaApp scenePhase). */
class MainActivity : ComponentActivity() {
    private val app: AppModel by lazy { (application as CosmicaApplication).model }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        app.activity = this
        app.ads.start(this)
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { app.session.runTickLoop() } }
        setContent {
            CompositionLocalProvider(LocalApp provides app, LocalAds provides app.ads) {
                CosmicaTheme { RootScreen() }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        app.activity = this
        app.session.onForeground()
        app.billing.refresh()
    }

    override fun onPause() {
        super.onPause()
        app.session.onInactive()
    }

    override fun onStop() {
        super.onStop()
        app.session.onBackground()
    }

    override fun onDestroy() {
        if (app.activity === this) app.activity = null
        super.onDestroy()
    }
}
