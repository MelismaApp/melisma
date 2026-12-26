import java.util.Properties

/**
 * Release signing.
 *
 * Locally: a gitignored `keystore.properties` beside this file's project root, pointing at
 * a keystore kept *outside* the repository. In CI: the same four values as environment
 * variables, with the keystore written to disk by the workflow from a base64 secret.
 *
 * With neither, `assembleRelease` still succeeds and produces an unsigned APK — a fresh
 * clone must build without anybody's key.
 */
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingValue(propertyKey: String, environmentKey: String): String? =
    keystoreProperties.getProperty(propertyKey)?.takeIf { it.isNotBlank() }
        ?: System.getenv(environmentKey)?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("storeFile", "BL_KEYSTORE_FILE")
val releaseStorePassword = signingValue("storePassword", "BL_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "BL_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "BL_KEY_PASSWORD")
val canSignRelease = listOf(
    releaseStoreFile, releaseStorePassword, releaseKeyAlias, releaseKeyPassword,
).all { it != null } && file(releaseStoreFile!!).exists()

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.melisma.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.melisma.app"
        minSdk = 29
        targetSdk = 36
        // The release workflow derives both from the git tag; a local build gets the
        // defaults, so nothing depends on the environment being set.
        versionCode = (System.getenv("BL_VERSION_CODE")?.toIntOrNull()) ?: 1
        versionName = System.getenv("BL_VERSION_NAME") ?: "0.1.0"

        // Whether this build may fetch and install its own updates. See the playRelease
        // build type, which is the one build where it may not.
        buildConfigField("boolean", "SELF_UPDATE", "true")
    }

    if (canSignRelease) {
        signingConfigs {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = true
            }
        }
    }

    buildTypes {
        release {
            // ML Kit's translation engine ships a ~17 MB native library per ABI, and x86_64 exists
            // for emulators. Nobody installs a release build on an emulator, so shipping it there
            // was a third of the download for a case that never happens. Debug keeps both.
            //
            // 32-bit is here for televisions: Fire TV and most cheap Android TV sets run 32-bit
            // Android whatever their processor.
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }

            if (canSignRelease) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
            // Both, so the app still runs on an emulator.
            ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
            applicationIdSuffix = ".debug"
        }

        /**
         * The build that goes to Google Play, which is the same app without its own updater.
         *
         * Play refuses `UPDATE_PACKAGES_WITHOUT_USER_ACTION` outright, and its policy forbids an
         * app updating itself at all, so `src/playRelease/AndroidManifest.xml` drops both install
         * permissions and `SELF_UPDATE` switches off every path that used them. Play does the
         * updating instead, which is also what keeps the car screen working: the install record
         * stays Play's across an update, where installing an APK ourselves would take it away.
         *
         * A build type rather than a product flavour on purpose: a flavour renames every variant
         * task in the project — `testDebugUnitTest` becomes `testGithubDebugUnitTest` — and every
         * script and document naming one would have to change with it. This adds tasks and renames
         * none.
         */
        create("playRelease") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            buildConfigField("boolean", "SELF_UPDATE", "false")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
        // The one interface the privileged installer is reached through.
        aidl = true
    }

    testOptions {
        unitTests {
            // Robolectric needs the real android.jar, not the stub that throws on every
            // call — the TTML parser runs entirely through android.util.Xml.
            isIncludeAndroidResources = true
        }
    }

    packaging {
        // One APK for every device, because the updater in versions already installed takes
        // whichever APK it finds first on a release. Compressed, the native libraries for two ABIs
        // download smaller than one did stored. An app bundle ignores this and sends each device
        // only its own.
        jniLibs { useLegacyPackaging = true }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // kuromoji-core and kuromoji-ipadic each ship their own copies of these.
            excludes += "/META-INF/{CONTRIBUTORS.md,LICENSE.md,NOTICE.md,README.md}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.palette)
    // Injects a script before any page script runs, which is the only reliable way to see a
    // header the Spotify player sets on its own requests. The platform WebView cannot do it.
    implementation(libs.androidx.webkit)

    // Android Auto. `app` alone is what a templated app needs; the projected and automotive
    // artifacts are for functionality this does not use.
    implementation(libs.androidx.car.app)
    implementation(libs.androidx.car.app.projected)

    // Optional: installs an update through Shizuku when the user has granted it. `provider`
    // is what hands the app Shizuku's binder; neither pulls anything in at run time when
    // Shizuku is absent.
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)

    // Japanese morphological analysis -> reading -> romaji.
    implementation(libs.kuromoji.ipadic)

    // On-device translation (models are downloaded on demand, per language).
    implementation(libs.mlkit.translate)
    // Which language a lyric is in. Needed because a Latin script says nothing
    // about that — Spanish, French and English are indistinguishable by alphabet.
    implementation(libs.mlkit.language.id)

    // Settings from a phone to a TV: draws the code there, and reads it in the phone's picture.
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    // The TTML parser goes through android.util.Xml, so its tests need a real
    // Android runtime rather than the stubbed one.
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.car.app.testing)
    // ApplicationProvider, for the handful of tests that need a real Context.
    testImplementation(libs.androidx.test.core)
}
