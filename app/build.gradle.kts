plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// Screenshot test of every app language (app/src/screenshotTest, workflow "Screenshots").
// Only with -Padebt.screenshots=true, so normal and F-Droid builds don't need its test libraries.
val screenshots = providers.gradleProperty("adebt.screenshots").orNull == "true"

android {
    namespace = "de.adebt"
    compileSdk = 35

    defaultConfig {
        applicationId = "de.adebt"
        minSdk = 26
        targetSdk = 35
        versionCode = 24
        versionName = "1.11.0"
    }

    // Every ABI carries its own copy of the SQLCipher native library (1-2 MB
    // each since SQLCipher 4.17 uses libtomcrypt instead of OpenSSL). CI builds one small APK per ABI plus a universal APK (all four),
    // enabled with -Padebt.abiSplits=true. Without the flag (local and F-Droid
    // builds) a single universal APK is produced, as before.
    splits {
        abi {
            isEnable = providers.gradleProperty("adebt.abiSplits").orNull == "true"
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
            isUniversalApk = true
        }
    }

    // UI texts live in Strings*.kt; keep only library translations for the app's languages ("in" = Indonesian).
    androidResources { localeFilters += listOf("en", "zh", "hi", "es", "ar", "fr", "bn", "pt", "ru", "in", "ur", "de", "ja") }

    // Release signing key comes from CI secrets (never committed). Without it,
    // release builds fall back to the debug key and must not be published.
    val ksFile = System.getenv("ADEBT_KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (ksFile != null) create("adebt") {
            storeFile = ksFile
            storePassword = System.getenv("ADEBT_KEYSTORE_PASSWORD")
            keyAlias = "adebt"
            keyPassword = System.getenv("ADEBT_KEYSTORE_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("adebt") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    if (screenshots) sourceSets["test"].java.srcDir("src/screenshotTest/java")
    testOptions {
        // Robolectric renders the Compose UI in the screenshot test.
        unitTests.isIncludeAndroidResources = screenshots
        unitTests.all {
            if (screenshots) it.systemProperty("roborazzi.test.record", "true")
            it.testLogging {
                events("failed")
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            }
        }
    }
    // F-Droid: no Google-encrypted dependency info block
    dependenciesInfo { includeInApk = false; includeInBundle = false }
    packaging {
        resources.excludes += listOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "/META-INF/*.version",
            "/kotlin/**",
            "DebugProbesKt.bin",
            "kotlin-tooling-metadata.json",
        )
        // Keep native libs uncompressed and page-aligned in the APK, so Android
        // loads them in place instead of extracting a second copy on install.
        jniLibs.useLegacyPackaging = false
    }
}

ksp { arg("room.generateKotlin", "true") }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.01.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    // 4.17.0: libtomcrypt instead of OpenSSL, 2-4 MB smaller per ABI. Newer
    // versions need androidx.sqlite 2.7 and Kotlin 2.2; 4.17 works with Room 2.6.
    implementation("net.zetetic:sqlcipher-android:4.17.0@aar")
    implementation("androidx.sqlite:sqlite:2.4.0")

    testImplementation("junit:junit:4.13.2")
    // Real org.json for unit tests (the Android stub jar only throws)
    testImplementation("org.json:json:20250517")
    if (screenshots) {
        testImplementation(platform("androidx.compose:compose-bom:2025.01.00"))
        testImplementation("org.robolectric:robolectric:4.14.1")
        testImplementation("io.github.takahirom.roborazzi:roborazzi:1.43.1")
        testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.43.1")
        testImplementation("androidx.compose.ui:ui-test-junit4")
        debugImplementation("androidx.compose.ui:ui-test-manifest") // empty test activity, debug builds only
    }
}
