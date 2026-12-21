package com.example.novastream

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.novastream.ui.NovaRoot
import com.example.novastream.ui.player.LocalPictureInPicture
import com.example.novastream.ui.player.PictureInPictureController
import com.example.novastream.ui.theme.NovaTheme
import com.example.novastream.util.LocaleSupport

class MainActivity : ComponentActivity() {
    /** Petite fenêtre flottante des vidéos hors ligne (le lecteur la configure, l'activité la déclenche). */
    private val pictureInPicture by lazy { PictureInPictureController(this) }

    /** Langue choisie dans le menu « Langue » (la langue du téléphone tant que rien n'est choisi). */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleSupport.wrap(newBase))
    }

    /** Bouton d'accueil pendant la lecture d'une vidéo hors ligne : la vidéo continue dans une petite fenêtre (Android 8 à 11). */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        pictureInPicture.onUserLeaveHint()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Obligatoire avec targetSdk 36 : l'app dessine sous les barres système, les écrans gèrent les marges.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as NovaApp).container
        setContent {
            // Par défaut, le thème du téléphone (clair ou sombre) ; l'utilisateur peut forcer clair ou sombre dans Paramètres.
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

            // Menu Sécurité : écran masqué dans les applications récentes et captures d'écran bloquées.
            val secureScreen by container.preferences.secureScreen.collectAsStateWithLifecycle()
            DisposableEffect(secureScreen) {
                if (secureScreen) {
                    this@MainActivity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    this@MainActivity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                onDispose { }
            }

            CompositionLocalProvider(LocalPictureInPicture provides pictureInPicture) {
                NovaTheme(darkTheme = darkTheme) {
                    NovaRoot(container = container, onQuit = { finish() })
                }
            }
        }
    }
}
