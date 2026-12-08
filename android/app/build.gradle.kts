plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.compofelice.cosmica"
    compileSdk = 36

    // Signing secrets from local.properties (gitignored) with an env-var fallback for CI.
    val localProps: Map<String, String> = rootProject.file("local.properties")
        .takeIf { it.exists() }
        ?.readLines()
        ?.mapNotNull { line ->
            val t = line.trim()
            if (t.isEmpty() || t.startsWith("#") || !t.contains("=")) null
            else t.substringBefore("=").trim() to t.substringAfter("=").trim()
        }
        ?.toMap()
        ?: emptyMap()
    fun secret(key: String): String? = localProps[key] ?: System.getenv(key)

    defaultConfig {
        applicationId = "com.compofelice.cosmica"
        minSdk = 26
        targetSdk = 36
        // Bump versionCode for every Play upload (CI refuses a code Play already has).
        // versionName tracks the iOS content version it matches.
        versionCode = 3
        versionName = "4.0.9"

        fun prop(name: String) = (project.findProperty("cosmica.$name") as String?)?.trim().orEmpty()
        // Live Android AdMob app (gradle.properties); Google's public test app ID if blank. Debug overrides below.
        val testApp = "ca-app-pub-3940256099942544~3347511713"
        manifestPlaceholders["admobAppId"] = prop("admobAppId").ifEmpty { testApp }
        buildConfigField("String", "ADMOB_REWARDED", "\"${prop("admobRewarded")}\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL", "\"${prop("admobInterstitial")}\"")
        buildConfigField("String", "ADMOB_BANNER", "\"${prop("admobBanner")}\"")
    }

    signingConfigs {
        // Shared, committed throwaway debug keystore so every machine signs debug builds the same way.
        getByName("debug") {
            storeFile = file("$rootDir/keystore/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // Upload key: never committed. Wired up only when the keystore and password are present.
        create("release") {
            val ksFile = rootProject.file(secret("RELEASE_STORE_FILE") ?: "keystore/release.keystore")
            val ksPass = secret("RELEASE_STORE_PASSWORD")
            if (ksFile.exists() && ksPass != null) {
                storeFile = ksFile
                storePassword = ksPass
                keyAlias = secret("RELEASE_KEY_ALIAS") ?: "upload"
                keyPassword = secret("RELEASE_KEY_PASSWORD") ?: ksPass
            }
        }
    }

    buildTypes {
        // Debug builds never touch the live AdMob app: test app ID here, test units in AdConfig.
        debug {
            manifestPlaceholders["admobAppId"] = "ca-app-pub-3940256099942544~3347511713"
        }
        release {
            val relSigning = signingConfigs.getByName("release")
            if (relSigning.storeFile != null) signingConfig = relSigning
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.billing.ktx)
    implementation(libs.play.services.ads)
    implementation(libs.ump)
    implementation(libs.play.review)
    // Play services pull an old androidx.fragment that Play flags as outdated; pin a current one.
    implementation(libs.androidx.fragment)
    debugImplementation(libs.androidx.ui.tooling)
    testImplementation(libs.junit)
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
