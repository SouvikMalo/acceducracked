package com.souvik.sudarshan

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    // Bumps every time the app comes to the foreground, so the list re-syncs with the website
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applySystemBars(Repo.isDark(this))
        setContent { SudarshanApp(resumeTick) { dark -> applySystemBars(dark) } }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }

    private fun applySystemBars(dark: Boolean) {
        val status = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
        else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        // Android 6-7 can't draw dark navigation icons, so a light theme keeps a soft dark scrim there
        val nav = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
        else SystemBarStyle.light(Color.TRANSPARENT, 0x801B1B1B.toInt())
        enableEdgeToEdge(statusBarStyle = status, navigationBarStyle = nav)
    }
}
