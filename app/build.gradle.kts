plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.colorenhance.oneplus"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.colorenhance.oneplus"
        minSdk = 31
        targetSdk = 35
        versionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1
        versionName = (project.findProperty("versionName") as String?) ?: "1.0.0"
    }

    signingConfigs {
        create("colorEnhanceFixed") {
            storeFile = file("colorenhance-signing.p12")
            storePassword = "colorenhance"
            storeType = "PKCS12"
            keyAlias = "colorenhance"
            keyPassword = "colorenhance"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("colorEnhanceFixed")
        }
        release {
            signingConfig = signingConfigs.getByName("colorEnhanceFixed")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:4.3")
    testImplementation("junit:junit:4.13.2")
}
