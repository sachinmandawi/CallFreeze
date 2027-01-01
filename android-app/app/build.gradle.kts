plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val testAdmobAppId = "ca-app-pub-3940256099942544~3347511713"
val testRewardedUnitId = "ca-app-pub-3940256099942544/5224354917"

val releaseAdmobAppId = (project.findProperty("CALLFREEZE_ADMOB_APP_ID") as? String)
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
    ?: System.getenv("CALLFREEZE_ADMOB_APP_ID")?.trim()?.takeIf { it.isNotEmpty() }
    ?: testAdmobAppId

val releaseRewardedUnitId = (project.findProperty("CALLFREEZE_REWARDED_UNIT_ID") as? String)
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
    ?: System.getenv("CALLFREEZE_REWARDED_UNIT_ID")?.trim()?.takeIf { it.isNotEmpty() }
    ?: testRewardedUnitId

val keystoreFilePath = System.getenv("KEYSTORE_PATH")?.trim()?.takeIf { it.isNotEmpty() }
val keystorePassword = System.getenv("KEYSTORE_PASSWORD")?.trim()?.takeIf { it.isNotEmpty() }
val keystoreAlias = System.getenv("KEY_ALIAS")?.trim()?.takeIf { it.isNotEmpty() }
val keystoreKeyPassword = System.getenv("KEY_PASSWORD")?.trim()?.takeIf { it.isNotEmpty() }
val hasReleaseKeystore = keystoreFilePath != null &&
    file(keystoreFilePath).exists() &&
    keystorePassword != null &&
    keystoreAlias != null &&
    keystoreKeyPassword != null

android {
    namespace = "com.callfreeze.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.callfreeze.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "1.1.0-test"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("callfreezeRelease") {
                storeFile = file(keystoreFilePath!!)
                storePassword = keystorePassword
                keyAlias = keystoreAlias
                keyPassword = keystoreKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            manifestPlaceholders["admobAppId"] = testAdmobAppId
            buildConfigField("String", "ADMOB_REWARDED_UNIT_ID", "\"$testRewardedUnitId\"")
            buildConfigField("boolean", "USING_TEST_ADS", "true")
            if (hasReleaseKeystore) {
                signingConfig = signingConfigs.getByName("callfreezeRelease")
            }
        }
        release {
            manifestPlaceholders["admobAppId"] = releaseAdmobAppId
            buildConfigField("String", "ADMOB_REWARDED_UNIT_ID", "\"$releaseRewardedUnitId\"")
            buildConfigField("boolean", "USING_TEST_ADS", (releaseRewardedUnitId == testRewardedUnitId).toString())
            if (hasReleaseKeystore) {
                signingConfig = signingConfigs.getByName("callfreezeRelease")
            }
            isMinifyEnabled = true
            isShrinkResources = true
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
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += setOf(
                "DebugProbesKt.bin",
                "/META-INF/{AL2.0,LGPL2.1}"
            )
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    // Shizuku Integration (reused from CleanBar)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    // Opt-in Rewarded AdMob ads + UMP consent (reused from CleanBar)
    implementation(libs.play.services.ads)
    implementation(libs.user.messaging.platform)

    // Unit Testing
    testImplementation(libs.junit)
}
