import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.aperture.gallery"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "com.aperture.gallery"
        minSdk = 31
        targetSdk = 37
        versionCode = 7
        versionName = "1.0.6"

        // Equivalent to resConfigs "en": keep English resources only.
        androidResources.localeFilters += arrayOf("en")

        // No ABI filter: keep every ABI the dependencies ship so the APK
        // installs on 32-bit, 64-bit and x86 devices alike.
    }

    val keystorePropertiesFile = rootProject.file("keystore.properties")
    val keystoreProperties = Properties()
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { stream -> keystoreProperties.load(stream) }
    }

    signingConfigs {
        create("release") {
            val storePath = keystoreProperties.getProperty("storeFile")
            if (storePath != null) {
                storeFile = file(storePath)
            }
            storePassword = keystoreProperties.getProperty("storePassword")
            keyAlias = keystoreProperties.getProperty("keyAlias")
            keyPassword = keystoreProperties.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = false
        aidl = false
        renderScript = false
        shaders = false
    }

    androidResources {
        // SF Symbols assets are trimmed after merging; see the ASSETS transform below.
        ignoreAssetsPattern = null
    }

    packaging {
        resources {
            excludes += setOf(
                "DebugProbesKt.bin",
                "kotlin-tooling-metadata.json",
                "kotlin/**",
                "META-INF/*.version",
                "META-INF/**/LICENSE",
                "META-INF/**/LICENSE.txt",
                "META-INF/**/NOTICE",
                "META-INF/**/NOTICE.txt",
                "META-INF/**/*.kotlin_module"
            )
        }
        dex {
            useLegacyPackaging = true
        }
        jniLibs {
            useLegacyPackaging = true
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.0")

    // Coil: local thumbnails and video frames only. No network artifact.
    implementation("io.coil-kt.coil3:coil-compose:3.7.0")
    implementation("io.coil-kt.coil3:coil-video:3.7.0")

    // Liquid glass: https://github.com/Kyant0/AndroidLiquidGlass
    // Kept until the Glasmio migration replaces it (removed in the last commit).
    implementation("io.github.kyant0:backdrop:2.0.2")

    // Glasmio: https://github.com/NEORUAA/Glasmio (Apache-2.0)
    implementation("io.github.neoruaa.glasmio:glasmio-ui:0.1.7")
    implementation("io.github.neoruaa.glasmio:glasmio-scaffold:0.1.7")
    implementation("io.github.neoruaa.glasmio:glasmio-icons:0.1.7")
}

/**
 * Trims the SF Symbols catalog to the shards shipped in app assets.
 *
 * The glasmio-icons AAR packages the complete public SFCompose catalog
 * (~80 MB). The app only uses the symbols packed into app/src/main/assets
 * (0.sfc, index.sfc, names.sfc), so every other numbered shard is dropped
 * from the merged assets before packaging.
 */
abstract class TrimSfSymbolAssets : DefaultTask() {
    @get:InputDirectory
    abstract val mergedAssets: DirectoryProperty

    @get:OutputDirectory
    abstract val trimmedAssets: DirectoryProperty

    @get:Input
    val keptShards: Set<String> = setOf("0.sfc", "index.sfc", "names.sfc")

    @TaskAction
    fun trim() {
        val input = mergedAssets.get().asFile
        val output = trimmedAssets.get().asFile
        output.deleteRecursively()
        input.copyRecursively(output, overwrite = true)
        File(output, "glasmio/sfcompose").listFiles()?.forEach { file ->
            if (file.name !in keptShards) file.delete()
        }
    }
}

androidComponents {
    onVariants { variant ->
        val trim = tasks.register<TrimSfSymbolAssets>(
            "trim${variant.name.replaceFirstChar { it.uppercase() }}SfSymbolAssets"
        )
        variant.artifacts.use(trim)
            .wiredWithDirectories(TrimSfSymbolAssets::mergedAssets, TrimSfSymbolAssets::trimmedAssets)
            .toTransform(com.android.build.api.artifact.SingleArtifact.ASSETS)
    }
}
