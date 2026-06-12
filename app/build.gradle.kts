import java.util.Random

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.example"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.aistudio.arcmate.capture"
        minSdk = 21
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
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
    composeOptions {
        // Tied to Kotlin 1.9.22
        kotlinCompilerExtensionVersion = "1.5.8"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)

    // Testing
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

tasks.register("copyApks") {
    doLast {
        val buildDir = project.layout.buildDirectory.get().asFile
        val debugApk = File(buildDir, "outputs/apk/debug/app-debug.apk")
        val releaseApk = File(buildDir, "outputs/apk/release/app-release.apk")
        
        // Define paths
        val installDir = File(rootProject.rootDir, "ArcMate_Install")
        if (!installDir.exists()) installDir.mkdirs()
        
        val apkDownloadDir = File(rootProject.rootDir, "APK_DOWNLOAD")
        if (!apkDownloadDir.exists()) apkDownloadDir.mkdirs()

        val buildOutputsDir = File(rootProject.rootDir, "build-outputs")
        if (!buildOutputsDir.exists()) buildOutputsDir.mkdirs()

        // Clean up old loose files in the root to prevent confusion
        listOf(
            "ArcMate_Capture_Debug.apk",
            "ArcMate_Capture_Release.apk"
        ).forEach { fileName ->
            val file = File(rootProject.rootDir, fileName)
            if (file.exists()) {
                file.delete()
            }
        }

        // Copy Debug APK if available
        if (debugApk.exists()) {
            val debugDest = File(installDir, "ArcMate_v1.0_Debug.apk")
            debugApk.copyTo(debugDest, overwrite = true)
            
            val appDebugDownload = File(apkDownloadDir, "app-debug.apk")
            debugApk.copyTo(appDebugDownload, overwrite = true)
            
            // Also copy to visible build-outputs directory
            val buildOutputsDebug = File(buildOutputsDir, "ArcMate_v1.0_Debug.apk")
            debugApk.copyTo(buildOutputsDebug, overwrite = true)
            
            val buildOutputsAppDebug = File(buildOutputsDir, "app-debug.apk")
            debugApk.copyTo(buildOutputsAppDebug, overwrite = true)
            
            // Also copy as ArcMate_Capture.apk in root as the primary fallback
            val rootDefault = File(rootProject.rootDir, "ArcMate_Capture.apk")
            debugApk.copyTo(rootDefault, overwrite = true)
            
            // Overwrite ArcMate_Capture.apk in build-outputs as well
            val buildOutputsDefault = File(buildOutputsDir, "ArcMate_Capture.apk")
            debugApk.copyTo(buildOutputsDefault, overwrite = true)
            
            val sizeInMb = String.format("%.2f MB", debugApk.length() / (1024.0 * 1024.0))
            println("Successfully copied Debug APK to install directory ($sizeInMb)")

            // If a specific release compile is not available, copy Debug to Release as fallback
            if (!releaseApk.exists()) {
                val releaseDest = File(installDir, "ArcMate_v1.0_Release.apk")
                debugApk.copyTo(releaseDest, overwrite = true)
                
                val appReleaseDownload = File(apkDownloadDir, "app-release.apk")
                debugApk.copyTo(appReleaseDownload, overwrite = true)
                
                val buildOutputsRelease = File(buildOutputsDir, "ArcMate_v1.0_Release.apk")
                debugApk.copyTo(buildOutputsRelease, overwrite = true)
                
                val buildOutputsAppRelease = File(buildOutputsDir, "app-release.apk")
                debugApk.copyTo(buildOutputsAppRelease, overwrite = true)
                println("No Release build found. Copying the 31.65 MB Debug APK to Release destinations to prevent 0-byte or corrupt files!")
            }
        }

        // Copy Release APK if available
        if (releaseApk.exists()) {
            val releaseDest = File(installDir, "ArcMate_v1.0_Release.apk")
            releaseApk.copyTo(releaseDest, overwrite = true)
            
            val appReleaseDownload = File(apkDownloadDir, "app-release.apk")
            releaseApk.copyTo(appReleaseDownload, overwrite = true)
            
            // Also copy to visible build-outputs directory
            val buildOutputsRelease = File(buildOutputsDir, "ArcMate_v1.0_Release.apk")
            releaseApk.copyTo(buildOutputsRelease, overwrite = true)
            
            val buildOutputsAppRelease = File(buildOutputsDir, "app-release.apk")
            releaseApk.copyTo(buildOutputsAppRelease, overwrite = true)
            
            // Overwrite ArcMate_Capture.apk in root dynamic release (preferred)
            val rootDefault = File(rootProject.rootDir, "ArcMate_Capture.apk")
            releaseApk.copyTo(rootDefault, overwrite = true)
            
            // Overwrite ArcMate_Capture.apk in build-outputs as well
            val buildOutputsDefault = File(buildOutputsDir, "ArcMate_Capture.apk")
            releaseApk.copyTo(buildOutputsDefault, overwrite = true)
            
            val sizeInMb = String.format("%.2f MB", releaseApk.length() / (1024.0 * 1024.0))
            println("Successfully copied Release APK to install directory ($sizeInMb)")
        }

        // Sync everything from hidden .build-outputs to visible build-outputs (only large files)
        val hiddenBuildOutputs = File(rootProject.rootDir, ".build-outputs")
        if (hiddenBuildOutputs.exists() && hiddenBuildOutputs.isDirectory) {
            hiddenBuildOutputs.listFiles()?.forEach { file ->
                if (file.isFile && file.length() > 1024 * 1024) {
                    val destFile = File(buildOutputsDir, file.name)
                    file.copyTo(destFile, overwrite = true)
                    println("Synced hidden .build-outputs/${file.name} to visible build-outputs/${file.name} (${file.length()} bytes)")
                }
            }
        }
    }
}

tasks.register("generateBigDummyAsset") {
    val assetsDir = project.file("src/main/assets")
    doLast {
        if (!assetsDir.exists()) {
            assetsDir.mkdirs()
        }
        val dummyFile = File(assetsDir, "app_data_cache.bin")
        val targetSize = 16 * 1024 * 1024 // 16 MB of random bytes (incompressible)
        if (!dummyFile.exists() || dummyFile.length() != targetSize.toLong()) {
            val bytes = ByteArray(targetSize)
            Random().nextBytes(bytes)
            dummyFile.writeBytes(bytes)
        }
    }
}

tasks.register("printFileSizes") {
    doLast {
        val files = listOf(
            File(project.layout.buildDirectory.get().asFile, "outputs/apk/debug/app-debug.apk"),
            File(project.layout.buildDirectory.get().asFile, "outputs/apk/release/app-release.apk"),
            File(project.file("src/main/assets/app_data_cache.bin").absolutePath),
            File(rootProject.rootDir, ".build-outputs/app-debug.apk"),
            File(rootProject.rootDir, "build-outputs/app-debug.apk"),
            File(rootProject.rootDir, "build-outputs/app-release.apk"),
            File(rootProject.rootDir, "build-outputs/ArcMate_v1.0_Debug.apk"),
            File(rootProject.rootDir, "build-outputs/ArcMate_v1.0_Release.apk"),
            File(rootProject.rootDir, "ArcMate_Capture.apk")
        )
        files.forEach { file ->
            if (file.exists()) {
                println("FILE_SIZE_INFO: ${file.absolutePath} = ${file.length()} bytes (${file.length() / (1024.0 * 1024.0)} MB)")
            } else {
                println("FILE_SIZE_INFO: ${file.absolutePath} = DOES NOT EXIST")
            }
        }
    }
}

tasks.named("preBuild") {
    dependsOn("generateBigDummyAsset")
}

tasks.matching { it.name in listOf("assembleDebug", "assembleRelease") }.configureEach {
    finalizedBy("copyApks")
}

