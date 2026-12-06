package com.jamalzadeh.waggle

import androidx.compose.runtime.Composable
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
 * Renders the real screens off-screen into PNG files for the README.
 * Runs only when asked: ./gradlew :desktopApp:test -Pshots=<output folder>
 * Settings live in memory, so the renders never touch the app's saved preferences.
 */
class ReadmeShots {

    private val out: File? = System.getProperty("waggle.shots")?.takeIf { it.isNotBlank() }?.let(::File)
    private val only = System.getProperty("waggle.shots.only").orEmpty().split(",").filter { it.isNotBlank() }

    private class ShotOwner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    private data class Frame(val name: String, val width: Int, val height: Int, val density: Float)

    private val desktop = Frame("desktop", 1440, 900, 1.25f)
    private val phone = Frame("phone", 412, 900, 2.5f)

    @OptIn(ExperimentalComposeUiApi::class)
    private suspend fun shot(
        name: String,
        frame: Frame,
        settle: Long,
        tapDp: Offset? = null,
        content: @Composable () -> Unit,
    ) {
        if (only.isNotEmpty() && name !in only) return
        val owner = ShotOwner()
        val width = (frame.width * frame.density).toInt()
        val height = (frame.height * frame.density).toInt()
        val scene = ImageComposeScene(width, height, Density(frame.density)) {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) { content() }
        }
        var time = 0L
        suspend fun advance(millis: Long) {
            repeat((millis / 100).toInt().coerceAtLeast(1)) {
                scene.render(time)
                delay(100)
                time += 100_000_000L
            }
        }
        advance(600)
        tapDp?.let { dp ->
            val position = Offset(dp.x * frame.density, dp.y * frame.density)
            scene.sendPointerEvent(PointerEventType.Press, position)
            scene.sendPointerEvent(PointerEventType.Release, position)
        }
        advance(settle)
        val image = scene.render(time)
        File(out, "$name-${frame.name}.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        scene.close()
    }

    @Test
    fun render() {
        val folder = out ?: return
        folder.mkdirs()
        initKoin()
        loadKoinModules(module { single { WaggleSettings(MapSettings()).apply { setTourSeen(true) } } })
        runBlocking(Dispatchers.Main) {
            for (frame in listOf(desktop, phone)) {
                shot("apiary", frame, 3500) { App(ApiaryRoute) }
                shot("hive", frame, 3500) { App(HiveRoute("demo-web")) }
                shot("kit", frame, 1500) { App(KitRoute) }
                shot("guide", frame, 1500) { App(FieldGuideRoute) }
            }

            val koin = GlobalContext.get()
            koin.get<BeeSessions>().forHive("demo-web").ask("Why is the website down?")
            shot("investigation", desktop, 9000) { App(HiveRoute("demo-web")) }
            // Phone layout: open the Guard Bee tab.
            shot("investigation", phone, 1500, tapDp = Offset(206f, 89f)) { App(HiveRoute("demo-web")) }
            // The Hive Inspection: the third tab on a phone, the left pane's second tab on a desktop.
            shot("inspection", phone, 4000, tapDp = Offset(343f, 89f)) { App(HiveRoute("demo-web")) }
            shot("inspection", desktop, 4000, tapDp = Offset(553f, 89f)) { App(HiveRoute("demo-web")) }

            // Scout's tour: the welcome, then the spotlight on web-01 after one tap.
            koin.get<WaggleSettings>().setTourSeen(false)
            for (frame in listOf(desktop, phone)) {
                shot("tour-welcome", frame, 1800) { App(ApiaryRoute) }
                shot("tour-hive", frame, 2600, tapDp = Offset(30f, frame.height - 40f)) { App(ApiaryRoute) }
            }
            koin.get<WaggleSettings>().setTourSeen(true)

            koin.get<WaggleSettings>().setPropolisSecret(Base32.encode(TotpEnrollment.newSecret()))
            for (frame in listOf(desktop, phone)) {
                shot("propolis", frame, 1500) { App(PropolisRoute) }
            }
        }
    }
}
