plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
}

kotlin.jvmToolchain(17)
kotlin.target.compilations["test"].compileTaskProvider.configure { compilerOptions.optIn.add("androidx.compose.ui.test.ExperimentalTestApi") }

// The app's own files, all but the ones that need Android.
sourceSets.main {
    kotlin.srcDir("../app/src/main/kotlin")
    kotlin.exclude("dev/cupy/app/android/**")
}

dependencies {
    implementation(libs.desktop.foundation)
    implementation(if (System.getProperty("os.arch") == "aarch64") libs.desktop.linux.arm64 else libs.desktop.linux.x64)
    implementation(libs.json)
    testImplementation(libs.desktop.test)
    testImplementation(libs.junit)
}

val assets = rootProject.file("app/src/main/assets")

// Compose on a computer can't choose a weight of a variable font, so each is made a file. A phone needs none of this.
val fonts = listOf(400, 500, 600, 700).map { weight ->
    tasks.register<Exec>("font$weight") {
        val out = layout.buildDirectory.file("fonts/$weight.ttf")
        inputs.file("$assets/Lexend-latin.ttf")
        outputs.file(out)
        commandLine("uvx", "--from", "fonttools==4.60.1", "fonttools", "varLib.instancer", "-q", "-o", out.get().asFile.path, "$assets/Lexend-latin.ttf", "wght=$weight")
    }
}

tasks.test {
    dependsOn(fonts)
    systemProperty("cupy.themes", "$assets/themes.json")
    systemProperty("cupy.fonts", layout.buildDirectory.dir("fonts").get().asFile.path)
    systemProperty("cupy.shots", layout.buildDirectory.dir("shots").get().asFile.path)
    systemProperty("java.awt.headless", "true")
    maxHeapSize = "768m"
    maxParallelForks = 2
    outputs.upToDateWhen { false }
    testLogging.events("passed", "failed")
}
