plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }

android {
    namespace = "vn.syduong.tvmusic"
    compileSdk = 35
    defaultConfig {
        applicationId = "vn.syduong.tvmusic"
        minSdk = 23
        targetSdk = 35
        versionCode = System.getenv("VERSION_CODE")?.toInt() ?: 1
        versionName = System.getenv("VERSION_NAME") ?: "1.0.0"
    }
    val store = System.getenv("KEYSTORE_FILE")
    if (store != null) {
        val s = signingConfigs.create("release") {
            storeFile = file(store)
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
        }
        buildTypes.getByName("release").signingConfig = s
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint { disable += "UnsafeOptInUsageError" }
}

dependencies {
    implementation("org.eclipse.paho:org.eclipse.paho.client.mqttv3:1.2.5")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-session:1.5.1")
}
