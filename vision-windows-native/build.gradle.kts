plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

val windowsRuntime = rootProject.layout.projectDirectory.dir("build/cmp-win-native/Release")

kotlin {
    mingwX64 {
        binaries.executable {
            baseName = "OrbitVisionNative"
            entryPoint = "com.qx.orbit.bili.vision.windows.main"
            linkerOpts(
                windowsRuntime.file("CmpWinSkiko.lib").asFile.absolutePath,
                "-limm32",
                "-mwindows",
            )
        }
    }

    sourceSets {
        mingwX64Main {
            dependencies {
                implementation(project(":core"))
                implementation(libs.coroutines.core)
                implementation("rj.compose:cmp-win-native:0.1.5")
            }
        }
    }
}
