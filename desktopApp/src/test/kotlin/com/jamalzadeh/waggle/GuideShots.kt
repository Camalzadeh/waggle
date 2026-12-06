package com.jamalzadeh.waggle

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jamalzadeh.waggle.ui.navigation.FieldGuideRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/**
 * Renders the Field Guide at many window sizes, closed and with a cell tapped open, to check
 * the layout by eye. Runs only when asked: ./gradlew :desktopApp:test --tests '*GuideShots*' -Pshots=<folder>
 */
class GuideShots {

    private val out: File? = System.getProperty("waggle.shots")?.takeIf { it.isNotBlank() }?.let(::File)

    private class ShotOwner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    /** [taps] are in dp and sent one after another, with [pause] ms of animation after each. */
    @OptIn(ExperimentalComposeUiApi::class)
    private suspend fun shot(name: String, width: Int, height: Int, density: Float, taps: List<Offset> = emptyList(), pause: Long = 1600) {
        val owner = ShotOwner()
        val scene = ImageComposeScene((width * density).toInt(), (height * density).toInt(), Density(density)) {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                App(FieldGuideRoute)
            }
        }
        var time = 0L
        suspend fun advance(millis: Long) {
            repeat((millis / 50).toInt()) {
                scene.render(time)
                delay(5)
                time += 50_000_000L
            }
        }
        advance(2000)
        for (tap in taps) {
            val position = Offset(tap.x * density, tap.y * density)
            scene.sendPointerEvent(PointerEventType.Press, position)
            scene.sendPointerEvent(PointerEventType.Release, position)
            advance(pause)
        }
        File(out, "guide-$name-${width}x$height.png").writeBytes(scene.render(time).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        scene.close()
    }

    @Test
    fun render() {
        val folder = out ?: return
        folder.mkdirs()
        runBlocking(Dispatchers.Main) {
            shot("phone", 412, 900, 2f)
            shot("phone-open", 412, 900, 2f, listOf(Offset(206f, 380f)))
            shot("phone-opening", 412, 900, 2f, listOf(Offset(206f, 380f)), pause = 150)
            shot("small", 320, 640, 2f)
            shot("small-open", 320, 640, 2f, listOf(Offset(160f, 400f)))
            shot("short", 700, 500, 1.5f)
            shot("short-open", 700, 500, 1.5f, listOf(Offset(350f, 300f)))
            shot("tablet", 700, 900, 1.5f)
            shot("tablet-open", 700, 900, 1.5f, listOf(Offset(350f, 300f)))
            shot("narrow-desktop", 900, 700, 1.25f)
            shot("desktop", 1440, 900, 1.25f)
            shot("desktop-open", 1440, 900, 1.25f, listOf(Offset(420f, 330f)))
            shot("desktop-short", 1440, 500, 1.25f)
            shot("wide", 1920, 1080, 1f)
            shot("phone-section", 412, 900, 2f, listOf(Offset(245f, 153f)))
            shot("desktop-section", 1440, 900, 1.25f, listOf(Offset(424f, 94f)))
            shot("desktop-step", 1440, 900, 1.25f, listOf(Offset(1344f, 558f), Offset(1344f, 558f)), pause = 120)
        }
    }
}
