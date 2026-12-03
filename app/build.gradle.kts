plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")

val expectedCert = (System.getenv("CERT_SHA256") ?: providers.gradleProperty("certSha256").orNull ?: "")
    .lowercase().filter { it in "0123456789abcdef" }

val storeBuild = providers.gradleProperty("storeBuild").orElse("false").get() == "true"
val integrityProject = providers.gradleProperty("integrityCloudProject").orElse("0").get().filter { it.isDigit() }.ifEmpty { "0" }
val freeBuild = providers.gradleProperty("freeBuild").orElse("false").get() == "true"
val unsignedAllowed = providers.gradleProperty("allowUnsignedRelease").orElse("false").get() == "true"
val deviceTest = providers.gradleProperty("deviceTest").orElse("false").get().lowercase() in listOf("true", "on")
val allAbis = providers.gradleProperty("allAbis").orElse("false").get().lowercase() in listOf("true", "on")
val revenueCatDebugKey = providers.gradleProperty("revenueCatTestKey")
    .orElse("test_sIwyqhzVezorxUrlHNemPlSBEDQ").get()
val revenueCatReleaseKey = System.getenv("REVENUECAT_API_KEY")
    ?: providers.gradleProperty("revenueCatApiKey").orElse("").get()
val revenueCatPaywall = providers.gradleProperty("revenueCatPaywall").orElse("false").get() == "true"
val privacyUrl = providers.gradleProperty("privacyUrl").orElse("https://xunk-dev.github.io/frameout-privacy/").get()
val termsUrl = providers.gradleProperty("termsUrl").orElse("https://play.google.com/about/play-terms/").get()
val appProjectPath = project.path

val adsEnabled = providers.gradleProperty("adsEnabled").orElse("false").get() == "true"
val adsDebugEea = providers.gradleProperty("adsDebugEea").orElse("false").get() == "true"
val adsTestDevice = providers.gradleProperty("adsTestDevice").orElse("").get()
val testAdIds = mapOf(
    "app" to "ca-app-pub-3940256099942544~3347511713",
    "banner" to "ca-app-pub-3940256099942544/9214589741",
    "interstitial" to "ca-app-pub-3940256099942544/1033173712",
    "rewarded" to "ca-app-pub-3940256099942544/5224354917"
)

fun adValue(env: String, prop: String): String =
    System.getenv(env) ?: providers.gradleProperty(prop).orElse("").get()

val liveAdIds = mapOf(
    "app" to adValue("ADMOB_APP_ID", "admobAppId"),
    "banner" to adValue("ADMOB_BANNER_ID", "admobBannerId"),
    "interstitial" to adValue("ADMOB_INTERSTITIAL_ID", "admobInterstitialId"),
    "rewarded" to adValue("ADMOB_REWARDED_ID", "admobRewardedId")
)

gradle.taskGraph.whenReady {
    val shipping = allTasks.any { it.path.startsWith("$appProjectPath:") && Regex("(assemble|bundle|package)Release.*").matches(it.name) }
    val adIdsBad = liveAdIds.values.any { it.isBlank() || it.contains("3940256099942544") }
    if (shipping && adsEnabled && adIdsBad) {
        throw GradleException(
            "Release builds with -PadsEnabled=true need your real AdMob IDs: admobAppId, admobBannerId, " +
                "admobInterstitialId, admobRewardedId (or ADMOB_* environment variables). Google test IDs are not allowed in release."
        )
    }
    val packaging = allTasks.any { it.path.startsWith("$appProjectPath:") && Regex("(assemble|bundle|package)Release").matches(it.name) }
    if (packaging && storeBuild && freeBuild) {
        throw GradleException("-PstoreBuild=true and -PfreeBuild=true are mutually exclusive: pick the paywalled store build or the explicit free build.")
    }
    if (packaging && !storeBuild && !freeBuild) {
        throw GradleException(
            "Release builds must choose a monetisation mode: -PstoreBuild=true (paywall enforced) or -PfreeBuild=true " +
                "(every feature unlocked, no billing). Without a choice the paywall would be disabled silently."
        )
    }
    val araPackFile = rootProject.file("ara_model/src/main/assets/tessdata/ara.traineddata")
    if (shipping && storeBuild && !(araPackFile.exists() && araPackFile.length() > 0L)) {
        throw GradleException(
            "Store release builds ship the Arabic OCR model as the fast-follow asset pack ara_model. " +
                "Fetch it first: ARA_DEST=ara_model/src/main/assets/tessdata/ara.traineddata bash scripts/fetch-ara-model.sh"
        )
    }
    if (shipping && storeBuild && !revenueCatReleaseKey.startsWith("goog_")) {
        throw GradleException(
            "Store release builds need the RevenueCat Google Play key: pass -PrevenueCatApiKey=goog_... " +
                "(or set REVENUECAT_API_KEY). A blank or test_ key would crash the app."
        )
    }
}

android {
    namespace = "com.frameout.app"
    compileSdk = 37
    ndkVersion = "30.0.16248370"
    defaultConfig {
        applicationId = "com.frameout.app"
        minSdk = 24
        targetSdk = 37
        versionCode = providers.gradleProperty("appVersionCode").orElse("105").get().toInt()
        versionName = providers.gradleProperty("appVersionName").orElse("1.0.0").get()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "PLAY_BILLING", storeBuild.toString())
        buildConfigField("long", "INTEGRITY_CLOUD_PROJECT", "${integrityProject}L")
        buildConfigField("String", "REVENUECAT_ENTITLEMENT_ID", "\"frame_out_pro\"")
        buildConfigField("boolean", "REVENUECAT_PAYWALL", revenueCatPaywall.toString())
        buildConfigField("String", "PRIVACY_URL", "\"$privacyUrl\"")
        buildConfigField("String", "TERMS_URL", "\"$termsUrl\"")
        buildConfigField("boolean", "ADS_ENABLED", adsEnabled.toString())
        buildConfigField("boolean", "ADS_DEBUG_EEA", adsDebugEea.toString())
        buildConfigField("String", "ADS_TEST_DEVICE", "\"$adsTestDevice\"")
        buildConfigField("String", "ADMOB_BANNER_ID", "\"${testAdIds.getValue("banner")}\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"${testAdIds.getValue("interstitial")}\"")
        buildConfigField("String", "ADMOB_REWARDED_ID", "\"${testAdIds.getValue("rewarded")}\"")
        manifestPlaceholders["admobAppId"] = testAdIds.getValue("app")
        externalNativeBuild {
            cmake {
                cppFlags += "-std=c++17"
                arguments += listOf("-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON")
            }
        }
        if (deviceTest) ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    signingConfigs {
        create("release") {
            val ks = file("release.keystore")
            if (ks.exists()) {
                storeFile = ks
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("KEY_ALIAS") ?: "frameout"
                keyPassword = System.getenv("KEY_PASSWORD") ?: ""
            }
        }
    }
    buildTypes {
        release {
            buildConfigField("String", "CERT_SHA256", "\"$expectedCert\"")
            buildConfigField("boolean", "ALLOW_UNSIGNED", unsignedAllowed.toString())
            externalNativeBuild {
                cmake {
                    arguments += "-DFRAMEOUT_CERT_SHA256=$expectedCert"
                }
            }
            buildConfigField("String", "REVENUECAT_API_KEY", "\"$revenueCatReleaseKey\"")
            if (adsEnabled) {
                buildConfigField("String", "ADMOB_BANNER_ID", "\"${liveAdIds.getValue("banner")}\"")
                buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"${liveAdIds.getValue("interstitial")}\"")
                buildConfigField("String", "ADMOB_REWARDED_ID", "\"${liveAdIds.getValue("rewarded")}\"")
                manifestPlaceholders["admobAppId"] = liveAdIds.getValue("app")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val ks = file("release.keystore")
            if (ks.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            buildConfigField("String", "CERT_SHA256", "\"\"")
            buildConfigField("boolean", "ALLOW_UNSIGNED", "true")
            buildConfigField("String", "REVENUECAT_API_KEY", "\"$revenueCatDebugKey\"")
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    androidResources {
        localeFilters += listOf("en", "ar", "tr", "ru", "fa", "ckb", "ur", "fr", "pt", "hi", "ko", "ja", "zh", "zh-rTW", "de", "ro", "es", "uk", "it", "nb", "ms", "id", "in", "bn", "th", "vi", "nl", "pl", "sv", "fil", "cs")
    }
    if (storeBuild) {
        assetPacks += listOf(":ara_model")
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/*.kotlin_module"
            excludes += "META-INF/LICENSE*"
            excludes += "META-INF/NOTICE*"
            excludes += "META-INF/*.version"
            excludes += "META-INF/DEPENDENCIES"
            excludes += "META-INF/INDEX.LIST"
            excludes += "DebugProbesKt.bin"
            excludes += "kotlin-tooling-metadata.json"
        }
        jniLibs {
            useLegacyPackaging = true
        }
    }
    testOptions {
        managedDevices {
            localDevices {
                create("pixel6Api34") {
                    device = "Pixel 6"
                    apiLevel = 34
                    systemImageSource = "aosp"
                }
                create("pixel6Api29") {
                    device = "Pixel 6"
                    apiLevel = 29
                    systemImageSource = "aosp"
                }
            }
        }
    }
    splits {
        abi {
            isEnable = !deviceTest
            reset()
            if (allAbis) include("armeabi-v7a", "arm64-v8a", "x86_64") else include("arm64-v8a")
            isUniversalApk = allAbis
        }
    }
}

androidComponents {
    onVariants { variant ->
        val dir = "$projectDir/src/" + if (adsEnabled) "adsOn/java" else "adsOff/java"
        (variant.sources.kotlin ?: variant.sources.java)?.addStaticSourceDirectory(dir)
        val sealTask = tasks.register<EncryptProPayload>("encrypt${variant.name.replaceFirstChar { it.uppercase() }}ProPayload") {
            source.set(layout.projectDirectory.file("payload/pro_filters.txt"))
            certSha256.set(if (variant.buildType == "release") expectedCert else "")
        }
        variant.sources.assets?.addGeneratedSourceDirectory(sealTask, EncryptProPayload::outputDir)
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":engine"))
    implementation(project(":designsystem"))
    implementation(project(":codecpack"))
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.paging.runtime)
    implementation(libs.androidx.paging.compose)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.revenuecat.purchases)
    implementation(libs.revenuecat.purchases.ui)
    implementation(libs.play.integrity)
    implementation(libs.play.asset.delivery)
    implementation(libs.play.app.update)
    implementation(libs.play.blockstore)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.functions)
    implementation(libs.firebase.appcheck)
    implementation(libs.firebase.appcheck.playintegrity)
    if (adsEnabled) {
        implementation(libs.admob)
        implementation(libs.ump)
    }

    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.animation)
    implementation(libs.compose.runtime)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.room.runtime)
    androidTestImplementation(libs.kotlinx.coroutines.android)
    androidTestImplementation(composeBom)
    androidTestImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}

val requireReleaseSigning = tasks.register("requireReleaseSigning") {
    val keystoreExists = file("release.keystore").exists()
    val allowed = unsignedAllowed
    val certValid = expectedCert.length == 64
    doLast {
        if (!certValid && !allowed) {
            throw GradleException("CERT_SHA256 is missing or not 64 hex chars: the release signer check would be silently disabled. Set CERT_SHA256 or pass -PallowUnsignedRelease=true.")
        }
        if (!keystoreExists && !allowed) {
            throw GradleException("release.keystore is missing: refusing to build an unsigned release APK. Pass -PallowUnsignedRelease=true to build one on purpose.")
        }
    }
}

tasks.matching { it.name == "packageRelease" || it.name == "bundleRelease" }.configureEach {
    dependsOn(requireReleaseSigning)
}
