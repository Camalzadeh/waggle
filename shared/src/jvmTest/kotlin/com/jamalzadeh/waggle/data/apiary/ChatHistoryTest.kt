package com.jamalzadeh.waggle.data.apiary

import com.jamalzadeh.waggle.data.hive.JschSshClient
import com.jamalzadeh.waggle.data.llm.LlmFactory
import com.jamalzadeh.waggle.data.settings.WaggleSettings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChatHistoryTest {

    @Test
    fun aNewInvestigationKeepsTheOldOneInHistory() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val settings = WaggleSettings(MapSettings())
        val apiary = Apiary(settings, JschSshClient(), scope)
        val session = BeeSession("demo-web", apiary, settings, LlmFactory(HttpClient()), scope)

        suspend fun askAndWait(question: String) {
            session.ask(question)
            withTimeout(60_000) { while (session.state.value.running || session.state.value.items.size < 2) delay(50) }
        }

        askAndWait("Why is my website down?")
        val first = session.state.value.items
        session.reset()
        assertTrue(session.state.value.items.isEmpty())
        val past = session.history.value.single()
        assertEquals("Why is my website down?", past.title)
        assertEquals(1, past.questions)

        askAndWait("Give me a quick health check")
        session.open(past.id)
        assertEquals(first.map { it::class }, session.state.value.items.map { it::class })
        assertEquals(listOf("Give me a quick health check"), session.history.value.map { it.title }, "the open one took its place")

        // A restart sees the same conversation and history.
        val again = BeeSession("demo-web", apiary, settings, LlmFactory(HttpClient()), scope)
        assertEquals(first.size, again.state.value.items.size)
        assertEquals(1, again.history.value.size)

        session.forget(session.history.value.single().id)
        assertTrue(session.history.value.isEmpty())
        scope.cancel()
    }
}
