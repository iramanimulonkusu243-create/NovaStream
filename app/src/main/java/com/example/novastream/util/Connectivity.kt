package com.example.novastream.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Vrai si le téléphone est relié à un réseau qui donne accès à Internet (Wi-Fi ou données mobiles). Sert à dire tout de
 * suite « pas de connexion » plutôt que d'attendre un délai : on ne vérifie pas que le réseau est « validé » par
 * Android, car cette vérification échoue dans certains pays alors qu'Internet fonctionne.
 */
fun isOnline(context: Context): Boolean {
    val manager = context.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return true
    return try {
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (e: SecurityException) {
        // Permission réseau absente : on laisse le lecteur essayer.
        true
    }
}
