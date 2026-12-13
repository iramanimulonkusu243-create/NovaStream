package com.example.novastream

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.novastream.ui.NovaRoot
import com.example.novastream.ui.theme.NovaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Obligatoire avec targetSdk 36 : l'app dessine sous les barres système, les écrans gèrent les marges.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as NovaApp).container
        setContent {
            NovaTheme {
                NovaRoot(container = container, onQuit = { finish() })
            }
        }
    }
}
