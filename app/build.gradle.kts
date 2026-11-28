plugins {
    id("com.android.application")
}

val buildNumber = (System.getenv("VERSION_CODE") ?: "1").toInt()

android {
    namespace = "app.jubal.ktavkedem"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.jubal.ktavkedem"
        minSdk = 24
        targetSdk = 34
        versionCode = buildNumber
        versionName = "1.$buildNumber"
    }

    // A signing key from the repo's encrypted secrets, if one was added (see KEY.md).
    // Without it the build uses the debug key, which the GitHub workflow keeps between builds.
    val keystore = System.getenv("KTAV_KEYSTORE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (keystore != null) {
            create("ktav") {
                storeFile = keystore
                storePassword = System.getenv("KTAV_KEY_PASSWORD")
                keyAlias = System.getenv("KTAV_KEY_ALIAS")?.takeIf { it.isNotBlank() } ?: "ktav"
                keyPassword = System.getenv("KTAV_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("ktav") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}
