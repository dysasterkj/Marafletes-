plugins {
    id("com.android.application")
}

// La versión sube sola en cada compilación de GitHub (la app v2.6 instalada era versionCode 18).
val numero = (System.getenv("GITHUB_RUN_NUMBER") ?: "0").toInt()
val codigo = 18 + numero
val nombre = "2.${6 + numero}"

android {
    namespace = "cl.marafletes.pendientes"
    compileSdk = 35

    defaultConfig {
        applicationId = "cl.marafletes.pendientes"
        minSdk = 26
        targetSdk = 35
        versionCode = codigo
        versionName = nombre
    }

    // Misma llave con la que se instaló MF desde Android Studio:
    // así cada actualización se instala encima sin borrar servicios ni ajustes.
    signingConfigs {
        create("mf") {
            storeFile = file("firma-mf.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("mf")
        }
        getByName("debug") {
            signingConfig = signingConfigs.getByName("mf")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint { abortOnError = false; checkReleaseBuilds = false }
}
