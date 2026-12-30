package com.guessword

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import kotlinx.coroutines.delay

fun main(args: Array<String>) {
    val smokeMode = args.contains("--smoke")
    val initialCsvPath = args.firstOrNull { !it.startsWith("--") }
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "猜词大挑战",
            width = 1280,
            height = 760,
        ) {
            GuessWordApp(initialCsvPath = initialCsvPath)
            if (smokeMode) {
                LaunchedEffect(Unit) {
                    withFrameNanos { }
                    delay(250)
                    println("GuessWordGame smoke passed")
                    exitApplication()
                }
            }
        }
    }
}
