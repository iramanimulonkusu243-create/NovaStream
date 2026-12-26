plugins {
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.2.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.20" apply false
    // KSP remplace kapt pour Room (plus rapide, kapt est en maintenance).
    id("com.google.devtools.ksp") version "2.2.20-2.0.4" apply false
}
