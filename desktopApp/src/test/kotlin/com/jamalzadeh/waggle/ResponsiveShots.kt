package com.jamalzadeh.waggle

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jamalzadeh.waggle.data.apiary.BeeSessions
import com.jamalzadeh.waggle.data.settings.WaggleSettings
import com.jamalzadeh.waggle.di.initKoin
import com.jamalzadeh.waggle.domain.propolis.Base32
import com.jamalzadeh.waggle.domain.propolis.TotpEnrollment
import com.jamalzadeh.waggle.ui.navigation.ApiaryRoute
import com.jamalzadeh.waggle.ui.navigation.FieldGuideRoute
import com.jamalzadeh.waggle.ui.navigation.HiveRoute
import com.jamalzadeh.waggle.ui.navigation.KitRoute
import com.jamalzadeh.waggle.ui.navigation.PropolisRoute
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.koin.core.context.GlobalContext
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import java.io.File
import kotlin.test.Test

/**
 * Renders every screen at many window sizes, from a small phone to a wide desktop,
 * to catch layouts that break when the window shrinks.
 * Runs only when asked: ./gradlew :desktopApp:test --tests '*ResponsiveShots*' -Psizes=<output folder>
 */
class ResponsiveShots {

    private val out: File? = System.getProperty("waggle.sizes")?.takeIf { it.isNotBlank() }?.let(::File)

    private class ShotOwner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    /** Width x height in dp. */
    private val sizes = listOf(320 to 640, 360 to 780, 412 to 915, 600 to 900, 800 to 600, 1024 to 700, 1280 to 800, 1920 to 1080, 700 to 480)

    private val screens = listOf<Pair<String, Any>>(
        "apiary" to ApiaryRoute,
        "hive" to HiveRoute("demo-web"),
        "propolis" to PropolisRoute,
        "kit" to KitRoute,
        "guide" to FieldGuideRoute,
    )

    @Test
    fun render() {
        val folder = out ?: return
        folder.mkdirs()
        initKoin()
        loadKoinModules(module { single { WaggleSettings(MapSettings()).apply { setTourSeen(true) } } })
        val only = System.getProperty("waggle.sizes.only").orEmpty().split(",").filter { it.isNotBlank() }
        runBlocking(Dispatchers.Main) {
            val koin = GlobalContext.get()
            koin.get<WaggleSettings>().setPropolisSecret(Base32.encode(TotpEnrollment.newSecret()))
            koin.get<BeeSessions>().forHive("demo-web").ask("Why is my website down?")
            delay(16_000)
            for ((name, route) in screens) {
                if (only.isNotEmpty() && name !in only) continue
                for ((w, h) in sizes) {
                    val density = 1.5f
                    val owner = ShotOwner()
                    val scene = ImageComposeScene((w * density).toInt(), (h * density).toInt(), Density(density)) {
                        CompositionLocalProvider(LocalLifecycleOwner provides owner) { App(route) }
                    }
                    var time = 0L
                    repeat(12) {
                        scene.render(time)
                        delay(100)
                        time += 100_000_000L
                    }
                    val image = scene.render(time)
                    File(folder, "$name-${w}x$h.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
                    scene.close()
                }
            }
        }
    }
}
