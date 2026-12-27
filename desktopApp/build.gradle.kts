plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(projects.shared)
    implementation(compose.desktop.currentOs)
    implementation(libs.coroutines.swing)
    implementation(libs.jna.platform)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.compose.ui.test.desktop)
}

val desktopJar = tasks.jar
tasks.register<Sync>("stageWindowsApp") {
    from(desktopJar)
    from(configurations.runtimeClasspath) {
        // Some AndroidX and JetBrains artifacts share a filename.
        eachFile { name = "${file.parentFile.name}-$name" }
    }
    into(layout.buildDirectory.dir("windows/input"))
}

compose.desktop {
    application {
        mainClass = "com.apps.adrcotfas.goodtime.desktop.MainKt"
    }
}
