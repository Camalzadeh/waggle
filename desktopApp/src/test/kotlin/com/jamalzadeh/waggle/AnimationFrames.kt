package com.jamalzadeh.waggle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.jamalzadeh.waggle.ui.components.Bee
import com.jamalzadeh.waggle.ui.components.BeeRole
import com.jamalzadeh.waggle.ui.components.HoneyCell
import com.jamalzadeh.waggle.ui.components.RobberBlocked
import com.jamalzadeh.waggle.ui.components.WaggleDance
import com.jamalzadeh.waggle.ui.theme.HiveColors
import com.jamalzadeh.waggle.ui.theme.WaggleTheme
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/**
 * Renders animation frames (20 fps) for the README GIFs.
 * Runs only when asked: ./gradlew :desktopApp:test -Pframes=<output folder>
 */
class AnimationFrames {

    private val out: File? = System.getProperty("waggle.frames")?.takeIf { it.isNotBlank() }?.let(::File)

    private fun frames(name: String, width: Int, height: Int, millis: Long, content: @Composable () -> Unit) {
        val folder = File(out, name).apply { mkdirs() }
        val scene = ImageComposeScene(width, height, Density(2f)) {
            WaggleTheme(darkTheme = true) {
                Box(Modifier.fillMaxSize().background(HiveColors.NightComb), contentAlignment = Alignment.Center) {
                    content()
                }
            }
        }
        val step = 50L
        var index = 0
        var time = 0L
        while (time <= millis) {
            val image = scene.render(time * 1_000_000L)
            File(folder, "%03d.png".format(index++)).writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            time += step
        }
        scene.close()
    }

    @Test
    fun render() {
        out ?: return
        frames("robber", 900, 240, 2_600) { RobberBlocked(trigger = 1) }
        frames("dance", 360, 360, 3_600) { WaggleDance(active = true, modifier = Modifier.size(160.dp)) }
        frames("bees", 1200, 260, 1_100) {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                BeeRole.entries.forEach { Bee(it, size = 96.dp) }
            }
        }
        frames("honey", 900, 280, 2_800) {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(0.25f to HiveColors.Clover, 0.6f to HiveColors.Honey, 0.8f to HiveColors.Nectar, 0.95f to HiveColors.Sting)
                    .forEach { (fill, color) -> HoneyCell(fill = fill, color = color, modifier = Modifier.size(width = 96.dp, height = 84.dp)) }
            }
        }
    }
}
