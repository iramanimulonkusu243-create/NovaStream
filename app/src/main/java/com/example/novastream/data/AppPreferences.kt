package com.example.novastream.data

import android.content.Context

/** Réglages simples de l'app. Pour l'instant : l'acceptation de la politique de confidentialité. */
class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("novastream_prefs", Context.MODE_PRIVATE)

    fun hasAcceptedCurrentPolicy(): Boolean = prefs.getInt(KEY_POLICY_VERSION, 0) >= CURRENT_POLICY_VERSION

    fun acceptCurrentPolicy() {
        prefs.edit().putInt(KEY_POLICY_VERSION, CURRENT_POLICY_VERSION).apply()
    }

    companion object {
        /** À incrémenter quand la politique de confidentialité change : l'écran d'acceptation réapparaît alors. */
        const val CURRENT_POLICY_VERSION = 1
        private const val KEY_POLICY_VERSION = "accepted_policy_version"
    }
}
