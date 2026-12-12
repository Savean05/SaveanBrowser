import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Secrets live in local.properties (gitignored), not in source control.
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun localProp(key: String): String =
    (localProps.getProperty(key) ?: "").replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.example.saveanbrowser"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.example.saveanbrowser"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "1.1"

        buildConfigField("String", "DEFAULT_LOGIN_EMAIL", "\"${localProp("savean.login.email")}\"")
        buildConfigField("String", "DEFAULT_LOGIN_PASSWORD", "\"${localProp("savean.login.password")}\"")
    }

    buildTypes {
        debug {
            resValue("string", "app_name", "SaveanBrowser")
        }
        release {
            signingConfig = signingConfigs.getByName("debug")
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        resValues = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.tv.foundation)
    implementation(libs.androidx.tv.material)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    // Security Library required for EncryptedSharedPreferences hardware cryptography
    implementation(libs.androidx.security.crypto)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.webkit)
}