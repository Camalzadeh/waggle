package io.github.camalzadeh.waggle.data.llm

import io.github.camalzadeh.waggle.data.settings.AiProvider
import io.github.camalzadeh.waggle.data.settings.AiSettings
import io.github.camalzadeh.waggle.domain.llm.LlmClient
import io.ktor.client.HttpClient

/** Builds model clients from the Beekeeper's Kit settings; `null` means "use the demo bee". */
class LlmFactory(private val http: HttpClient) {

    fun agent(settings: AiSettings): LlmClient? = create(settings, settings.model)

    fun guard(settings: AiSettings): LlmClient? = create(settings, settings.guardModel)

    private fun create(settings: AiSettings, model: String): LlmClient? {
        if (!settings.isConfigured) return null
        return when (settings.provider) {
            AiProvider.Groq -> OpenAiCompatibleClient(http, settings.apiKey, model, OpenAiCompatibleClient.GROQ_BASE_URL)
            AiProvider.Gemini -> GeminiClient(http, settings.apiKey, model)
            AiProvider.OpenAiCompatible -> OpenAiCompatibleClient(http, settings.apiKey, model, settings.baseUrl)
        }
    }
}
