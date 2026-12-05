package com.ratiod.portalprobe

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.ratiod.portalprobe.data.AppState
import com.ratiod.portalprobe.ui.RatiodRoot
import com.ratiod.portalprobe.ui.theme.parseTheme

class MainActivity : ComponentActivity() {
    private var wasBackgrounded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Existing installs: pull the Capacitor WebView's data across once, holding
        // the system splash until it's done (bounded by a 5s timeout inside).
        com.ratiod.portalprobe.data.LegacyMigration.cleanupIfDone(this)
        if (com.ratiod.portalprobe.data.LegacyMigration.needed(this)) {
            var migrating = true
            splash.setKeepOnScreenCondition { migrating }
            com.ratiod.portalprobe.data.LegacyMigration.run(this) { imported ->
                if (imported) AppState.loadFromStorage()
                migrating = false
            }
        }
        DebugSeed.apply(this, intent)

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) { wasBackgrounded = true }
            override fun onStart(owner: LifecycleOwner) {
                if (wasBackgrounded) { wasBackgrounded = false; AppState.onForeground() }
            }
        })

        com.ratiod.portalprobe.ui.common.Haptics.attach(window.decorView)
        setContent {
            val theme by AppState.theme.collectAsState()
            val dark = parseTheme(theme).isDark
            LaunchedEffect(dark) {
                // bar icons follow the theme, like <meta name="theme-color"> + color-scheme did
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            // The UI was designed in CSS px inside a WebView that ignored the system
            // font scale; pin fontScale to 1 so 1sp == 1dp == 1 CSS px everywhere.
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, 1f)) {
                RatiodRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        DebugSeed.apply(this, intent)
    }
}
