plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "dev.uem.em"
    compileSdk = 36

    defaultConfig {
        // Separate id from the web-based app (dev.uem.esportsmanager): both can be installed side by side.
        applicationId = "dev.uem.em"
        buildConfigField("boolean", "ARENA", "false")
        manifestPlaceholders.putAll(mapOf("gameName" to "@string/app_name", "gameIcon" to "@mipmap/ic_launcher", "gameRound" to "@mipmap/ic_launcher_round"))
        minSdk = 26
        targetSdk = 36
        // Both builds share the version, so either installs over the other (keeping the saves).
        versionCode = 2
        versionName = "0.2.0-native"
    }

    // A release build is signed with your own key when UEM_STORE_FILE etc. are set (see docs), otherwise with the
    // same debug key as the debug build: it then installs over the debug build and keeps the saves.
    signingConfigs {
        create("own") {
            System.getenv("UEM_STORE_FILE")?.let { f ->
                storeFile = file(f); storePassword = System.getenv("UEM_STORE_PASSWORD")
                keyAlias = System.getenv("UEM_KEY_ALIAS"); keyPassword = System.getenv("UEM_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        // The build to play: not debuggable (Android runs it fully optimised; a debuggable app, Compose above all, runs
        // much slower), libraries shrunk and optimised by R8; the game's own code is kept whole (see proguard-rules.pro).
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (System.getenv("UEM_STORE_FILE") != null) signingConfigs.getByName("own") else signingConfigs.getByName("debug")
        }
        // Same sources, resources and signing path. Android gives Arena its own saves and settings.
        for ((name, base) in listOf("arena" to "release", "arenaDebug" to "debug")) {
            create(name) {
                initWith(getByName(base))
                matchingFallbacks += base
                applicationIdSuffix = ".arena"
                buildConfigField("boolean", "ARENA", "true")
                manifestPlaceholders.putAll(mapOf("gameName" to "@string/arena_name", "gameIcon" to "@drawable/arena_icon", "gameRound" to "@drawable/arena_icon"))
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        // No check of every argument at the start of every function: Kotlin's own rules keep nulls out already, and until Android has compiled the
        // app's code (the first hours after an update) these checks were a tenth of the work of opening a career.
        freeCompilerArgs += listOf("-Xno-param-assertions", "-Xno-call-assertions", "-Xno-receiver-assertions")
    }
    buildFeatures { compose = true; buildConfig = true }
    // The real-data snapshot is shared with the web build (one copy in the repository).
    sourceSets["main"].assets.srcDirs("../../src/data/real")
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        unitTests.all { it.systemProperty("robolectric.pixelCopyRenderMode", "hardware"); it.maxHeapSize = System.getenv("UEM_TEST_HEAP") ?: "3g"; if (System.getenv("UEM_JFR") != null) it.jvmArgs("-XX:FlightRecorderOptions:stackdepth=256", "-XX:StartFlightRecording=filename=" + System.getenv("UEM_JFR") + ",settings=profile") }
    }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

// The world is one mutable object graph that screens read directly; with strong skipping a screen
// given the same World instance would not redraw after the simulation changed it.
composeCompiler {
    featureFlags.add(org.jetbrains.kotlin.compose.compiler.gradle.ComposeFeatureFlag.StrongSkipping.disabled())
}

/**
 * Android 15 and newer compile the parts of an app that a profile names while the app is being installed, when the APK carries that profile at
 * `assets/art-profile/baseline.prof`. The build tools only pack the older form (`assets/dexopt/`), which counts from the first night on the
 * charger. Until then a new version ran uncompiled: the first career opened after an update took many times as long as the second week's
 * (30 Dec 2026). This writes the same profile (src/main/baseline-prof.txt and the libraries' own) in the form the installer reads.
 */
abstract class InstallProfile : DefaultTask() {
    @get:InputDirectory abstract val assets: DirectoryProperty
    @get:InputFile abstract val profile: RegularFileProperty
    @get:InputFile abstract val meta: RegularFileProperty
    @get:OutputDirectory abstract val out: DirectoryProperty

    @TaskAction fun write() {
        val to = out.get().asFile.apply { deleteRecursively(); mkdirs() }
        assets.get().asFile.copyRecursively(to, true)
        val p = com.android.tools.profgen.ArtProfile(profile.get().asFile)!!.addMetadata(com.android.tools.profgen.ArtProfile(meta.get().asFile)!!, com.android.tools.profgen.MetadataVersion.V_002)
        File(to, "art-profile/baseline.prof").apply { parentFile.mkdirs() }.outputStream().use { p.save(it, com.android.tools.profgen.ArtProfileSerializer.V0_1_5_S) }
    }
}
androidComponents.onVariants { v ->
    if (v.debuggable) return@onVariants
    val name = v.name.replaceFirstChar { it.uppercase() }
    val made = layout.buildDirectory
    val task = tasks.register<InstallProfile>("install${name}Profile") {
        dependsOn("compile${name}ArtProfile")
        profile.set(made.file("intermediates/binary_art_profile/${v.name}/compile${name}ArtProfile/baseline.prof"))
        meta.set(made.file("intermediates/binary_art_profile_metadata/${v.name}/compile${name}ArtProfile/baseline.profm"))
    }
    v.artifacts.use(task).wiredWithDirectories(InstallProfile::assets, InstallProfile::out).toTransform(com.android.build.api.artifact.SingleArtifact.ASSETS)
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.06.00")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-protobuf:1.8.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    add("arenaDebugImplementation", "androidx.compose.ui:ui-test-manifest")
}
