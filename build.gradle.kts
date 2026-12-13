import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.1.20"
    id("org.jetbrains.compose") version "1.7.3"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.20"
}

group = "com.example.koofrhub.macos"
version = "1.0.0"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.json:json:20240303")

    // Remote network protocols: FTP/FTPS + SFTP
    implementation("commons-net:commons-net:3.11.1")
    implementation("com.github.mwiede:jsch:0.2.21")

    // Photo Hub EXIF / GPS / Camera / Date Created metadata reader
    implementation("com.drewnoakes:metadata-extractor:2.19.0")
}

compose.desktop {
    application {
        mainClass = "com.example.koofrhub.macos.MainKt"

        jvmArgs += listOf(
            "-Dapple.awt.application.appearance=system",
            "-Dapple.laf.useScreenMenuBar=true",
            "-Dapple.awt.application.name=Koofr Hub"
        )

        nativeDistributions {
            targetFormats(TargetFormat.Dmg)
            packageName = "Koofr Hub"
            packageVersion = "1.0.0"
            description = "Native macOS Finder-style Multi-Cloud Explorer, Photo Hub & Print Preprocessor"
            vendor = "Koofr Hub"
            includeAllModules = true

            macOS {
                bundleID = "com.example.koofrhub.macos"
                dockName = "Koofr Hub"
                iconFile.set(project.file("src/main/resources/icon.icns"))
            }
        }
    }
}
