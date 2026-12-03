plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.achudev.crabdokulite"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.achudev.crabdokulite"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    testImplementation(libs.junit)
    testImplementation(libs.org.json) // real org.json for JVM unit tests (android.jar only has stubs)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}