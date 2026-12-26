import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// URL du backend (Cloudflare Worker). Surchargeable : gradle assembleDebug -PnovaApiBase=https://...
val novaApiBase: String = (findProperty("novaApiBase") as String?)
    ?: "https://novastream-oauth.ir-amanimulonkusu243.workers.dev"

// Adresse de contact de la politique de confidentialité (voir gradle.properties). Vide : la section n'est pas affichée.
val novaContactEmail: String = (findProperty("novaContactEmail") as String?) ?: ""

android {
    // Package interne du code (R, BuildConfig). Il peut rester tel quel : seul applicationId compte pour Google Play.
    namespace = "com.example.novastream"
    compileSdk = 36

    defaultConfig {
        // A CONFIRMER avant la première publication sur Google Play : il est impossible à changer ensuite.
        // "com.example.*" est refusé par le Play Store. Ce nom peut être modifié ici sans toucher au code.
        applicationId = "com.novastream.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "0.2.0"

        buildConfigField("String", "API_BASE_URL", "\"$novaApiBase\"")
        buildConfigField("String", "CONTACT_EMAIL", "\"$novaContactEmail\"")
    }

    // Signature stable des APK de debug : la CI fournit le fichier via le secret DEBUG_KEYSTORE_BASE64.
    // Sans cette variable, Android Studio / Gradle utilisent la clé de debug habituelle de la machine.
    signingConfigs {
        getByName("debug") {
            val keystorePath = System.getenv("NOVASTREAM_DEBUG_KEYSTORE")
            if (!keystorePath.isNullOrBlank() && file(keystorePath).exists()) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("NOVASTREAM_DEBUG_KEYSTORE_PASSWORD")
                    ?: error("NOVASTREAM_DEBUG_KEYSTORE_PASSWORD is required when using the CI debug keystore")
                keyAlias = System.getenv("NOVASTREAM_DEBUG_KEY_ALIAS")
                    ?: error("NOVASTREAM_DEBUG_KEY_ALIAS is required when using the CI debug keystore")
                keyPassword = System.getenv("NOVASTREAM_DEBUG_KEY_PASSWORD")
                    ?: error("NOVASTREAM_DEBUG_KEY_PASSWORD is required when using the CI debug keystore")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        // Le rapport lint est informatif pour l'instant : il ne doit pas casser la compilation.
        abortOnError = false
        checkReleaseBuilds = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.12.00")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.navigation:navigation-compose:2.9.6")
    // WebView : script posé au début de chaque page, dans tous les cadres (bouton de téléchargement du navigateur intégré).
    implementation("androidx.webkit:webkit:1.15.0")

    // Lecteur YouTube intégré OFFICIEL (IFrame Player API dans un WebView) : le seul moyen autorisé par les règles de
    // l'API YouTube pour lire une vidéo YouTube dans une application. Ni téléchargement, ni lecture en arrière-plan.
    implementation("com.pierfrancescosoffritti.androidyoutubeplayer:core:13.1.0")

    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-ui:1.11.1")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    // Vraie implémentation d'org.json pour les tests JVM (android.jar ne contient que des stubs).
    testImplementation("org.json:json:20240303")
}
