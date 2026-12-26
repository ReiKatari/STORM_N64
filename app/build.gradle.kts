import java.io.File
import com.android.build.gradle.internal.cxx.configure.gradleLocalProperties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}


// Portable sccache detection for fast incremental C/C++ rebuilds
val stormSccacheExe: String? = run {
    val candidates = listOf(
        "C:/Users/ReiKa/AppData/Local/Microsoft/WinGet/Packages/Mozilla.sccache_Microsoft.Winget.Source_8wekyb3d8bbwe/sccache-v0.21.0-x86_64-pc-windows-msvc/sccache.exe",
        "C:/ProgramData/chocolatey/bin/sccache.exe",
    )
    candidates.firstOrNull { File(it).isFile } ?: run {
        val bin = if (System.getProperty("os.name").lowercase().contains("win")) "sccache.exe" else "sccache"
        val pathEnv = System.getenv("PATH") ?: ""
        pathEnv.split(File.pathSeparatorChar)
            .filter { it.isNotBlank() }
            .map { File(it, bin) }
            .firstOrNull { it.isFile }
            ?.absolutePath
            ?.replace("\\", "/")
    }
}

android {
    namespace = "com.stormn64.emulator"
    compileSdk = 36
    ndkVersion = "28.0.13004108"

    val stormSigningProps = Properties().apply {
        val centralProps = file("F:/STORM ALL PROJECTS/.storm-secrets/storm_signing.properties")
        val envProps = System.getenv("STORM_SIGNING_PROPS")?.let { file(it) }
        val activePropsFile = listOfNotNull(envProps, centralProps).firstOrNull { it.exists() }
        if (activePropsFile != null) {
            activePropsFile.inputStream().use { load(it) }
        }
    }
    val localProps = gradleLocalProperties(rootDir, providers)
    val unifiedCertFile = (
        System.getenv("STORM_CERT_FILE")
            ?: localProps.getProperty("STORM_CERT_FILE")
            ?: stormSigningProps.getProperty("STORM_CERT_FILE")
        )?.let { file(it) }?.takeIf { it.exists() }
    val unifiedCertPassword = System.getenv("STORM_CERT_PASSWORD")
        ?: localProps.getProperty("STORM_CERT_PASSWORD")
        ?: stormSigningProps.getProperty("STORM_CERT_PASSWORD")
        ?: ""
    val unifiedKeyAlias = System.getenv("STORM_KEY_ALIAS")
        ?: localProps.getProperty("STORM_KEY_ALIAS")
        ?: stormSigningProps.getProperty("STORM_KEY_ALIAS")
        ?: ""
    val unifiedKeyPassword = System.getenv("STORM_KEY_PASSWORD")
        ?: localProps.getProperty("STORM_KEY_PASSWORD")
        ?: stormSigningProps.getProperty("STORM_KEY_PASSWORD")
        ?: ""

    signingConfigs {
        create("release") {
            if (unifiedCertFile != null) {
                storeFile = unifiedCertFile
                storePassword = unifiedCertPassword
                keyAlias = unifiedKeyAlias
                keyPassword = unifiedKeyPassword
            }
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
        getByName("debug") {
            if (unifiedCertFile != null) {
                storeFile = unifiedCertFile
                storePassword = unifiedCertPassword
                keyAlias = unifiedKeyAlias
                keyPassword = unifiedKeyPassword
            }
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    defaultConfig {
        applicationId = "com.stormn64.emulator"
        minSdk = 26
        targetSdk = 36
        versionCode = 151
        versionName = "1.3.21"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        externalNativeBuild {
            cmake {
                arguments(
                    "-DANDROID_STL=c++_shared",
                    "-DANDROID_ARM_NEON=TRUE",
                    "-DSTORM_N64_BUILD_TESTS=OFF",
                    "-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON",
                    "-DCMAKE_BUILD_PARALLEL_LEVEL=2",
                )
                if (stormSccacheExe != null) {
                    arguments(
                        "-DCMAKE_C_COMPILER_LAUNCHER=$stormSccacheExe",
                        "-DCMAKE_CXX_COMPILER_LAUNCHER=$stormSccacheExe",
                    )
                }
                targets("storm_n64_core")
            }
        }
        vectorDrawables.useSupportLibrary = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")?.takeIf { it.storeFile != null }
                ?: signingConfigs.getByName("debug")
            externalNativeBuild {
                cmake {
                    cFlags("-O3", "-ffunction-sections", "-fdata-sections")
                    cppFlags("-O3", "-fvisibility-inlines-hidden", "-ffunction-sections", "-fdata-sections")
                    arguments("-DCMAKE_SHARED_LINKER_FLAGS_RELEASE=-Wl,-z,max-page-size=16384,-Wl,-O3,--gc-sections,-Wl,-Bsymbolic-functions")
                }
            }
        }
        getByName("debug") {
            applicationIdSuffix = ".dev"
        }
    }

    externalNativeBuild {
        cmake {
            path = file("../core/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
            pickFirsts += "**/libc++_shared.so"
        }
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/LICENSE.md",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/NOTICE.md",
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }

    lint {
        checkReleaseBuilds = true
        abortOnError = true
        disable += setOf("GradleDependency", "OldTargetApi", "Aligned16KB")
    }
}

dependencies {
    implementation(libs.androidx.activity)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.preference)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.splashscreen)
    implementation(libs.android.material)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.material)
    implementation(libs.compose.material.icons)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.coil)
    implementation(libs.kotlin.coroutines)
    implementation(libs.kotlin.serialization)
    implementation(libs.okhttp)
    implementation(libs.commons.compress)
    implementation(libs.xz)
    implementation(libs.markwon)

    testImplementation(libs.junit)
}

tasks.register("copyNamedReleaseApk") {
    val releaseDirProvider = layout.buildDirectory.dir("outputs/apk/release")
    val apkName = "STORM_N64_${android.defaultConfig.versionName}.apk"
    val releasesDir = rootDir.resolve("releases")
    doLast {
        val releaseDir = releaseDirProvider.get().asFile
        val defaultApk = File(releaseDir, "app-release.apk")
        val targetApk = File(releaseDir, apkName)
        releasesDir.mkdirs()
        val persistentApk = File(releasesDir, apkName)
        if (defaultApk.exists()) {
            defaultApk.copyTo(targetApk, overwrite = true)
            defaultApk.copyTo(persistentApk, overwrite = true)
        }
    }
}

tasks.matching { it.name == "assembleRelease" }.configureEach {
    finalizedBy("copyNamedReleaseApk")
}
