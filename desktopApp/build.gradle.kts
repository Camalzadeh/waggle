import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(projects.shared)

    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.compose.uiToolingPreview)
    implementation(libs.koin.core)

    testImplementation(kotlin("test"))
    testImplementation(libs.androidx.lifecycle.runtimeCompose)
    testImplementation(libs.multiplatform.settings)
    testImplementation(libs.multiplatform.settings.test)
    testImplementation(libs.ktor.client.core)
}

// README screenshots: ./gradlew :desktopApp:test -Pshots=<folder>
// Docker test hives:   ./gradlew :desktopApp:test -Phives=true
// Real services:       ./gradlew :desktopApp:test --tests '*LiveChecks*' -Penv=<.env> [-Plive.host=... -Plive.user=... -Plive.key=...]
tasks.test {
    systemProperty("waggle.shots", findProperty("shots")?.toString().orEmpty())
    systemProperty("waggle.hives", findProperty("hives")?.toString().orEmpty())
    systemProperty("waggle.icons", findProperty("icons")?.toString().orEmpty())
    systemProperty("waggle.frames", findProperty("frames")?.toString().orEmpty())
    systemProperty("waggle.sizes", findProperty("sizes")?.toString().orEmpty())
    systemProperty("waggle.sizes.only", findProperty("sizes.only")?.toString().orEmpty())
    systemProperty("waggle.shots.only", findProperty("shots.only")?.toString().orEmpty())
    systemProperty("waggle.env", findProperty("env")?.toString().orEmpty())
    systemProperty("waggle.live.host", findProperty("live.host")?.toString().orEmpty())
    systemProperty("waggle.live.port", findProperty("live.port")?.toString().orEmpty())
    systemProperty("waggle.live.user", findProperty("live.user")?.toString().orEmpty())
    systemProperty("waggle.live.key", findProperty("live.key")?.toString().orEmpty())
    systemProperty("waggle.mfa.port", findProperty("mfa.port")?.toString().orEmpty())
    testLogging { showStandardStreams = true }
    outputs.upToDateWhen { false }
}

compose.desktop {
    application {
        mainClass = "com.jamalzadeh.waggle.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Waggle"
            packageVersion = providers.gradleProperty("waggle.version").get()
            description = "Bee-themed server monitoring with a guarded AI agent"
            vendor = "Humbat Jamalov"
            modules("java.naming", "jdk.crypto.ec", "java.sql")

            windows {
                iconFile.set(project.file("icons/waggle.ico"))
                menuGroup = "Waggle"
                shortcut = true
                // Installs into the user's own profile (%LOCALAPPDATA%), so no administrator rights are needed.
                perUserInstall = true
                // Keeps upgrades in place instead of installing side by side.
                upgradeUuid = "6f1d5c2e-8a43-4f0b-9c7e-3b2a1d9e7c41"
            }
            macOS {
                iconFile.set(project.file("icons/waggle.icns"))
                bundleID = "com.jamalzadeh.waggle"
            }
            linux {
                iconFile.set(project.file("icons/waggle.png"))
                shortcut = true
            }
        }
    }
}
