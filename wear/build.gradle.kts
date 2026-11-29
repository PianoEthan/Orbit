plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("kotlin-parcelize")
    alias(libs.plugins.cnwearoverlay)
}

val releaseKeystorePath = providers.environmentVariable("ORBIT_KEYSTORE_FILE").orNull
val releaseKeystorePassword = providers.environmentVariable("ORBIT_KEYSTORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("ORBIT_KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("ORBIT_KEY_PASSWORD").orNull
val universalApkOnly = providers.gradleProperty("orbit.universalApkOnly")
    .map { it.toBoolean() }
    .getOrElse(false)
val hasReleaseSigning = listOf(
    releaseKeystorePath,
    releaseKeystorePassword,
    releaseKeyAlias,
    releaseKeyPassword
).all { !it.isNullOrBlank() }

android {
    namespace = "com.qx.orbit.bili"
    compileSdk {
        version = release(37){
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.qx.orbit.bili"
        minSdk = 24
        targetSdk = 36
        versionCode = 524
        versionName = "0.5.24-Alpha"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        resValue("string", "app_verCode", versionCode.toString())
        resValue("string", "app_version", versionName.toString())
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(requireNotNull(releaseKeystorePath))
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "src/main/keepRules/rules.keep"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    useLibrary("wear-sdk")
    buildFeatures {
        compose = true
        buildConfig = true
    }
    flavorDimensions += "player"
    productFlavors {
        create("full") {
            dimension = "player"
            buildConfigField("boolean", "HAS_IJK", "true")
            proguardFiles("src/full/keepRules/ijk.keep")
            versionNameSuffix = "-full"
        }
        create("lite") {
            dimension = "player"
            buildConfigField("boolean", "HAS_IJK", "false")
            versionNameSuffix = "-lite"
        }
    }
    splits {
        abi {
            isEnable = !universalApkOnly
            reset()
            include("armeabi-v7a", "arm64-v8a")
            isUniversalApk = true
        }
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            val ver = output.versionName.get()
            val abi = output.filters
                .filter { it.filterType == com.android.build.api.variant.FilterConfiguration.FilterType.ABI }
                .map { it.identifier }
                .singleOrNull() ?: "universal"
            output.outputFileName.set("Orbit-${ver}-${abi}-release.apk")
        }
    }
}


dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.material3)
    implementation(libs.compose.navigation)
    implementation(libs.compose.ui.tooling)
    implementation(libs.material.icons.extended)
    implementation(libs.core.splashscreen)
    implementation(libs.ui)
    implementation(libs.ui.graphics)
    implementation(libs.ui.tooling.preview)
    implementation(libs.wear.tooling.preview)

    // Retrofit + OkHttp + Gson
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)
    implementation(libs.coroutines.core)
    implementation(libs.lifecycle.viewmodel.compose)

    // ijkplayer (full flavor only) + DFMNext + DanmakuFlameMaster
    "fullImplementation"(project(":ijkplayer-java"))
    implementation(project(":DFMNext"))
    implementation(project(":DanmakuFlameMaster"))

    // Brotli decompression
    implementation(libs.dec)

    // Protobuf (for danmaku parsing)
    implementation(libs.protobuf.javalite)

    // Jsoup (for HTML parsing in OpusApi, CookieRefreshApi)
    implementation(libs.jsoup)

    // Shizuku
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    // Coil for Compose
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)

    // Material Color Utilities (Monet)
    implementation(libs.material.color.utilities)

    // AppCompat + RecyclerView
    implementation(libs.appcompat)
    implementation(libs.recyclerview)

    // ZXing (for QR code in LoginApi)
    implementation(libs.core)

    // PhotoView (for image viewer)
    implementation(libs.photoview)

    // Horologist Audio UI
    implementation(libs.horologist.audio.ui)
    implementation(libs.horologist.media.ui)

    // Media3 (ExoPlayer)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.datasource.okhttp)

    // EventBus
    implementation(libs.eventbus)
    debugImplementation(libs.ui.test.manifest)
    debugImplementation(libs.ui.tooling)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:${libs.versions.coroutines.get()}")
    androidTestImplementation("androidx.test:runner:1.7.0")
}
