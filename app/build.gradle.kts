plugins {
    id("com.android.application") version "9.1.1"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10"
}

android {
    namespace = "com.aistudio.birthdayautopilot"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aistudio.birthdayautopilot.krmxqv"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }
}
