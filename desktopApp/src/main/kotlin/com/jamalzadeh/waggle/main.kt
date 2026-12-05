package com.jamalzadeh.waggle

import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.jamalzadeh.waggle.di.initKoin
import org.jetbrains.skia.Image

fun main() {
    initKoin()
    val icon = Thread.currentThread().contextClassLoader.getResourceAsStream("waggle.png")
        ?.use { BitmapPainter(Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap()) }
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Waggle",
            icon = icon,
            state = rememberWindowState(width = 1360.dp, height = 880.dp),
        ) {
            App()
        }
    }
}
