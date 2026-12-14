package com.example.novastream

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.novastream.ui.NovaRoot
import com.example.novastream.ui.theme.NovaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Obligatoire avec targetSdk 36 : l'app dessine sous les barres système, les écrans gèrent les marges.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as NovaApp).container
        setContent {
            // Thème clair par défaut ; l'utilisateur peut choisir sombre ou « comme le téléphone » dans Paramètres.
            val themeMode by container.preferences.themeMode.collectAsStateWithLifecycle()
            val darkTheme = themeMode.isDark(isSystemInDarkTheme())

            // Les icônes des barres système suivent le thème de l'app, pas celui du téléphone : sans cela,
            // un téléphone en mode sombre afficherait des icônes blanches sur le fond clair de l'app.
            DisposableEffect(darkTheme) {
                this@MainActivity.enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        Color.argb(0xe6, 0xFF, 0xFF, 0xFF),
                        Color.argb(0x80, 0x1b, 0x1b, 0x16)
                    ) { darkTheme }
                )
                // Fond de la fenêtre derrière Compose (visible une fraction de seconde lors des rotations).
                this@MainActivity.window.setBackgroundDrawable(
                    ColorDrawable(if (darkTheme) 0xFF101014.toInt() else 0xFFF4F4F6.toInt())
                )
                onDispose { }
            }

            NovaTheme(darkTheme = darkTheme) {
                NovaRoot(container = container, onQuit = { finish() })
            }
        }
    }
}
