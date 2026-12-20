import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Versione: aumenta appVersion e appCode a ogni aggiornamento.
// Etichetta mostrata nell'app: "v1.0 (1) · 20.12.26k" (k = firmata con la chiave fissa)
val appVersion = "1.1"
val appCode = 2
val buildDate: String = LocalDate.now(ZoneId.of("Europe/Rome")).format(DateTimeFormatter.ofPattern("dd.MM.yy"))

// Chiave di firma fissa (4 Secrets su GitHub: KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD)
// oppure keystore.properties in locale. Senza KEY_PASSWORD vale la password del keystore.
val localProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signValue(env: String, key: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() } ?: localProps.getProperty(key)
val fixedStore: File? = (System.getenv("KEYSTORE_FILE")?.takeIf { it.isNotBlank() }
    ?: localProps.getProperty("storeFile"))?.let { rootProject.file(it) }
val hasFixedKey = fixedStore != null && fixedStore.exists()

android {
    namespace = "it.customband"
    compileSdk = 35

    defaultConfig {
        applicationId = "it.customband"
        minSdk = 26
        targetSdk = 35
        versionCode = appCode
        versionName = "v$appVersion ($appCode) · $buildDate" + (if (hasFixedKey) "k" else "")
    }

    signingConfigs {
        if (hasFixedKey) {
            create("fissa") {
                storeFile = fixedStore
                storePassword = signValue("KEYSTORE_PASSWORD", "storePassword")
                keyAlias = signValue("KEY_ALIAS", "keyAlias")
                keyPassword = signValue("KEY_PASSWORD", "keyPassword") ?: storePassword
            }
        }
    }

    buildTypes {
        debug {
            if (hasFixedKey) signingConfig = signingConfigs.getByName("fissa")
        }
        release {
            // senza chiave fissa l'APK si firma con la chiave di debug, così resta installabile
            signingConfig = signingConfigs.getByName(if (hasFixedKey) "fissa" else "debug")
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint { abortOnError = false; checkReleaseBuilds = false }
}
