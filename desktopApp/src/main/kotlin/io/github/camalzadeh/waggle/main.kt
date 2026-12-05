package io.github.camalzadeh.waggle

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.camalzadeh.waggle.di.initKoin

fun main() {
    initKoin()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Waggle",
            state = rememberWindowState(width = 1360.dp, height = 880.dp),
        ) {
            App()
        }
    }
}
