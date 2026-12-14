package com.example.novastream.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/** L'activité qui contient ce contexte (les contextes de Compose sont souvent enveloppés), ou null. */
fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
