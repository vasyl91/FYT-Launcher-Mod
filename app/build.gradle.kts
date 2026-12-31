import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.ksp)
    alias(libs.plugins.dependency.analysis)
    alias(libs.plugins.baselineprofile)            // Baseline Profile consumer side
}
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun keystoreProp(key: String, default: String): String =
    keystoreProperties.getProperty(key) ?: default

android {
    namespace = "com.android.launcher66"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.android.launcher66"
        minSdk = 26
        targetSdk = 36

        val appVersionName = "1.2.1"
        versionName = appVersionName
        // 1.2.1 -> 10201; every release gets a higher versionCode automatically.
        // A higher versionCode in /oem/priv-app makes the system drop an older /data/app update.
        versionCode = appVersionName.split(".").map(String::toInt)
            .let { (major, minor, patch) -> major * 10_000 + minor * 100 + patch }

        // The commit the build was made from, in the header of every log (BuildIdentity): three
        // logs of 2026-12-19 came from an older install than the one believed to be in place.
        // "unknown" without git (a source archive) or outside a repository.
        val gitCommit = runCatching {
            providers.exec {
                commandLine("git", "rev-parse", "--short=8", "HEAD")
                isIgnoreExitValue = true
            }.standardOutput.asText.get().trim()
        }.getOrDefault("").ifEmpty { "unknown" }
        buildConfigField("String", "GIT_COMMIT", "\"$gitCommit\"")
        // Opt-in comparison of Shizuku callbacks on debug phones only.
        buildConfigField("boolean", "SHIZUKU_CONTROL",
            providers.gradleProperty("shizukuControl").orNull.toBoolean().toString())

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    flavorDimensions += "device"
    productFlavors {
        // Any Android 8+ device, a user app (privileged through the VD host's Magisk module or
        // Shizuku where there is one). Called "phone" up to 1.2.1.
        create("standard") {
            dimension = "device"
        }
        // The app signed with the platform key, with android:sharedUserId="android.uid.system"
        // (a system app, uid 1000). Android installs it only where the firmware is signed with
        // the same key (the public AOSP test key: FYT units and some custom ROMs), on any
        // device of that kind, FYT or not. The standard flavor installs everywhere else.
        create("system") {
            dimension = "device"
            // Android Studio selects this flavor by default (with release -> systemRelease).
            isDefault = true
        }
    }

    buildFeatures {
        buildConfig = true
    }

    signingConfigs {
        getByName("debug") {
            keyAlias = "android"
            keyPassword = "android"
            storeFile = file("keystore.jks")
            storePassword = "android"
        }
        create("release") {
            keyAlias = keystoreProp("keyAlias", "android")
            keyPassword = keystoreProp("keyPassword", "android")
            storeFile = rootProject.file(keystoreProp("storeFile", "app/keystore.jks"))
            storePassword = keystoreProp("storePassword", "android")
        }
    }

    buildTypes {
        release {
            // Default build type in Android Studio's Build Variants (with system -> systemRelease).
            isDefault = true
            signingConfig = signingConfigs.getByName("release")
            isCrunchPngs = true
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            buildConfigField("boolean", "IS_DEBUG_FEATURES_ENABLED", "false")
            // Direct boot (the Launcher activity before the first unlock, DirectBootPlan) only in debug builds until the
            // owner confirms it on the A55: the round 28 build hung that phone at boot (2026-11-26)
            manifestPlaceholders["launcherDirectBoot"] = "false"
        }

        debug {
            isCrunchPngs = false
            enableUnitTestCoverage = true
            // Off: it puts JaCoCo's probes into every class of the debug APK, the libraries' too
            // (JacocoTransform), and the A55's restart log of 2026-12-19 17:23 caught the main
            // thread in $jacocoInit in two of its three stalls of 1.5 s (androidx, ConstraintLayout,
            // DataPack). The project has no instrumented tests (no src/androidTest), so it measured
            // nothing. The unit tests' coverage is not in the APK and stays.
            enableAndroidTestCoverage = false
            buildConfigField("boolean", "IS_DEBUG_FEATURES_ENABLED", "true")
            manifestPlaceholders["launcherDirectBoot"] = "true"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    packaging {
        dex {
            useLegacyPackaging = false
        }
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "/META-INF/*.kotlin_module",
                "/META-INF/*.version",
                "/META-INF/*.SF",
                "/META-INF/*.DSA",
                "/META-INF/*.RSA",
            )
        }
    }

    bundle {
        storeArchive {
            enable = false
        }
    }

    testOptions {
        // JVM unit tests: framework calls in static initializers (Handler, Looper) return defaults
        // instead of throwing "not mocked".
        unitTests.isReturnDefaultValues = true
        // The tests of views (Robolectric) read the app's resources and manifest
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        // lintConfig = file("lint.xml")
        checkReleaseBuilds = false
    }
}

androidComponents {
    // initWith() also copies isDefault, so the Baseline Profile build types (nonMinifiedRelease,
    // benchmarkRelease) would inherit it from "release" -> AGP reports an ambiguous default build
    // type and Studio would not pick systemRelease. Keep the flag on "release" only. Runs after the
    // plugin's finalizeDsl (registered at plugin apply), so those types already exist.
    finalizeDsl { extension ->
        extension.buildTypes
            .filter { it.name != "release" }
            .forEach { it.isDefault = false }
    }

    // The Baseline Profile plugin adds nonMinified* and benchmark* build types for every
    // non-debuggable build type. Only those made from release are used, for both flavors (the
    // system build installs only where the firmware has the platform key it is signed with, being
    // a system app; the standard build everywhere else):
    // <flavor>NonMinifiedRelease - the generator installs and profiles it on the device,
    // <flavor>BenchmarkRelease   - StartupBenchmark measures startup with the profile.
    // The generated profile itself is used by every release build (src/main, see baselineProfile {}).
    beforeVariants { v ->
        val bt = v.buildType.orEmpty()
        val addedByPlugin = bt.startsWith("nonMinified") || bt.startsWith("benchmark")
        val used = bt == "nonMinifiedRelease" || bt == "benchmarkRelease"
        if (addedByPlugin && !used) v.enable = false
    }

    onVariants { variant ->
        val flavor = variant.flavorName ?: ""
        val buildType = variant.buildType ?: ""

        variant.outputs.forEach { output ->
            if (output is com.android.build.api.variant.impl.VariantOutputImpl) {
                output.outputFileName = "${flavor}_${buildType}_${output.versionName.get()}.apk"
            }
        }
    }
}

// Baseline Profile consumer configuration
baselineProfile {
    // Do not generate on every assembleRelease (that would require a connected head unit).
    automaticGenerationDuringBuild = false
    // Save the result in src/ (committed to the repository).
    saveInSrc = true
    // In src/main/generated/baselineProfiles, for every flavor: standard runs the same code as system
    // (the flavors differ in the manifest only), so a profile made on either device serves both.
    mergeIntoMain = true
    // Startup profile -> R8 places startup classes in the primary DEX file.
    dexLayoutOptimization = true
    // The Baseline Profile variants disabled above are intentional.
    warnings {
        disabledVariants = false
    }
}

// The Android jar the tests of views run on, fetched by Gradle (cached with the build) instead of by Robolectric at test
// time from Maven Central, where CI runs failed with 429s and broken downloads. Robolectric reads it offline from here.
val robolectricRuntime: Configuration by configurations.creating {
    isTransitive = false
}
val robolectricDeps = tasks.register<Copy>("robolectricDeps") {
    from(robolectricRuntime)
    into(layout.buildDirectory.dir("robolectric-deps"))
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    dependsOn(robolectricDeps)
    val depsDir = layout.buildDirectory.dir("robolectric-deps").get().asFile.absolutePath
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", depsDir)
    // Two or more forks where the machine has the cores (a CI runner has four): the tests of views take most of the time
    maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(1)
    // The tests of views keep what they loaded until their fork ends. With Gradle's 512 MB a fork ended at 501 MB, and the
    // next few tests ran out of memory (2026-12-22)
    maxHeapSize = "1g"
}

configurations.configureEach {
    exclude(group = "commons-logging", module = "commons-logging")
}

dependencies {
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar"))))

    // ─── AndroidX ───
    implementation(libs.androidx.activity)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.coordinatorlayout)
    implementation(libs.androidx.core)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.customview)
    implementation(libs.androidx.drawerlayout)
    implementation(libs.androidx.dynamicanimation)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.legacy.support.core.utils)
    implementation(libs.androidx.lifecycle.common)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.loader)
    implementation(libs.androidx.preference)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.vectordrawable)
    implementation(libs.androidx.vectordrawable.animated)
    implementation(libs.androidx.viewpager)

    // ─── Coroutines ───
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    // ─── Misc ───
    implementation(libs.ackpine.api)
    runtimeOnly(libs.ackpine.core)
    implementation(libs.flexbox)
    implementation(libs.glide)
    implementation(libs.glide.annotations)
    implementation(libs.litepal)
    implementation(libs.material)
    implementation(libs.okhttp)
    implementation(libs.play.services.location)
    runtimeOnly(libs.androidx.startup.runtime)
    // Installs baseline.prof from the APK into ART (Android 7-13). implementation, not
    // runtimeOnly: BaselineProfileCompiler uses ProfileVerifier.
    implementation(libs.androidx.profileinstaller)

    // ─── Glide annotation processor (the only KSP user) ───
    ksp(libs.glide.ksp)

    // ─── VD host (Android 11+ panes, see vdhost/README.md) ───
    implementation(project(":vdhost-shared"))
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    // ─── Baseline Profile ───
    "baselineProfile"(project(":baselineprofile"))

    // ─── Debug ───
    debugImplementation(libs.leakcanary.android)

    // ─── Hidden framework classes, compile time only (see hiddenapi-stubs/build.gradle.kts) ───
    compileOnly(project(":hiddenapi-stubs"))

    // ─── Tests ───
    testImplementation(libs.junit.jupiter.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
    // Tests of views on the JVM: Robolectric, which runs on JUnit 4, through the vintage engine
    testImplementation(libs.robolectric)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.vintage.engine)
    robolectricRuntime(libs.robolectric.android.all)
}
