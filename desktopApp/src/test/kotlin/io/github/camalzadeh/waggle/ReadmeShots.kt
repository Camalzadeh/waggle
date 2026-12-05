package io.github.camalzadeh.waggle

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.camalzadeh.waggle.data.apiary.BeeSessions
import io.github.camalzadeh.waggle.di.initKoin
import io.github.camalzadeh.waggle.ui.navigation.ApiaryRoute
import io.github.camalzadeh.waggle.ui.navigation.FieldGuideRoute
import io.github.camalzadeh.waggle.ui.navigation.HiveRoute
import io.github.camalzadeh.waggle.ui.navigation.KitRoute
import io.github.camalzadeh.waggle.ui.navigation.PropolisRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.koin.core.context.GlobalContext
import java.io.File
import kotlin.test.Test

/**
 * Renders the real screens off-screen into PNG files for the README.
 * Runs only when asked: ./gradlew :desktopApp:test -Pshots=<output folder>
 */
class ReadmeShots {

    private val out: File? = System.getProperty("waggle.shots")?.takeIf { it.isNotBlank() }?.let(::File)

    private class ShotOwner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    private suspend fun shot(name: String, width: Int, height: Int, density: Float, settle: Long, content: @Composable () -> Unit) {
        val owner = ShotOwner()
        val scene = ImageComposeScene(width, height, Density(density)) {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) { content() }
        }
        var time = 0L
        val steps = (settle / 100).coerceAtLeast(1)
        repeat(steps.toInt()) {
            scene.render(time)
            delay(100)
            time += 100_000_000L
        }
        val image = scene.render(time)
        File(out, "$name.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        scene.close()
    }

    @Test
    fun render() {
        val folder = out ?: return
        folder.mkdirs()
        initKoin()
        runBlocking(Dispatchers.Main) {
            val desktop = listOf(1440, 900, 1.25f)
            val phone = listOf(412, 900, 2.5f)
            for ((suffix, size) in listOf("desktop" to desktop, "phone" to phone)) {
                val w = ((size[0] as Int) * (size[2] as Float)).toInt()
                val h = ((size[1] as Int) * (size[2] as Float)).toInt()
                val d = size[2] as Float
                shot("apiary-$suffix", w, h, d, 3500) { App(ApiaryRoute) }
                shot("hive-$suffix", w, h, d, 3500) { App(HiveRoute("demo-web")) }
                shot("propolis-$suffix", w, h, d, 1500) { App(PropolisRoute) }
                shot("kit-$suffix", w, h, d, 1500) { App(KitRoute) }
                shot("guide-$suffix", w, h, d, 1500) { App(FieldGuideRoute) }
            }
            val sessions = GlobalContext.get().get<BeeSessions>()
            sessions.forHive("demo-web").ask("Why is the website down?")
            shot("hive-investigation-desktop", 1800, 1125, 1.25f, 9000) { App(HiveRoute("demo-web")) }
            shot("hive-investigation-phone", 1030, 2250, 2.5f, 1500) { App(HiveRoute("demo-web")) }
        }
    }
}
