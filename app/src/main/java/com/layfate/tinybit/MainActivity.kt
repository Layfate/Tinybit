package com.layfate.tinybit

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.layfate.tinybit.ui.TinybitApp
import com.layfate.tinybit.ui.theme.TinybitTheme

class MainActivity : ComponentActivity() {
    /**
     * Asks for the display's fastest mode at the current resolution (120 Hz on most recent
     * phones). Without this, many phones keep apps at 60 Hz even when the panel can go higher.
     */
    private fun preferHighestRefreshRate() {
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        } ?: return
        val current = display.mode
        val best = display.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.also {
            it.preferredDisplayModeId = best.modeId
            it.preferredRefreshRate = best.refreshRate
        }
    }

    override fun onResume() {
        super.onResume()
        // Some phones drop the request when the app goes to the background; ask again.
        preferHighestRefreshRate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        preferHighestRefreshRate()
        setContent {
            TinybitTheme {
                TinybitApp()
            }
        }
    }
}
