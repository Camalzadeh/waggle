package com.jamalzadeh.waggle

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.loadXmlImageVector
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.EncodedImageFormat
import org.xml.sax.InputSource
import java.io.File
import kotlin.test.Test

/**
 * Renders the Android vector icon into the PNG used for the desktop app icons.
 * Runs only when asked: ./gradlew :desktopApp:test -Picons=<output png>
 */
class IconRender {

    private val out: File? = System.getProperty("waggle.icons")?.takeIf { it.isNotBlank() }?.let(::File)

    @Test
    fun render() {
        val target = out ?: return
        val res = File("../androidApp/src/main/res/drawable")
        val density = Density(1f)
        val background = File(res, "ic_launcher_background.xml").inputStream().use { loadXmlImageVector(InputSource(it), density) }
        val foreground = File(res, "ic_launcher_foreground.xml").inputStream().use { loadXmlImageVector(InputSource(it), density) }
        val size = 1024
        val scene = ImageComposeScene(size, size, density) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22))) {
                Image(rememberVectorPainter(background), null, Modifier.fillMaxSize())
                Image(rememberVectorPainter(foreground), null, Modifier.fillMaxSize().scale(1.45f))
            }
        }
        val image = scene.render()
        target.parentFile?.mkdirs()
        target.writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        scene.close()
    }
}
