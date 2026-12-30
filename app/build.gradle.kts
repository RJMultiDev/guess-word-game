plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

val linuxRuntime = rootProject.layout.projectDirectory.dir("cmp-pc-native/build/linux")
val windowsRuntime = rootProject.layout.projectDirectory.dir("build/cmp-pc-native/Release")

kotlin {
    linuxX64 {
        binaries.executable {
            baseName = "GuessWordGame"
            entryPoint = "com.guessword.main"
            linkerOpts("-L${linuxRuntime.asFile.absolutePath}", "-lCmpLinux")
        }
    }

    mingwX64 {
        binaries.executable {
            baseName = "GuessWordGame"
            entryPoint = "com.guessword.main"
            linkerOpts(
                windowsRuntime.file("CmpWinSkiko.lib").asFile.absolutePath,
                "-limm32",
                "-lcomdlg32",
                "-mwindows",
            )
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation("rj.compose:cmp-pc-native:0.1.5")
            implementation(libs.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
