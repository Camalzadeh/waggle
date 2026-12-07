package com.jamalzadeh.waggle.data.settings

import com.russhwolf.settings.Settings
import com.jamalzadeh.waggle.data.llm.GeminiClient
import com.jamalzadeh.waggle.data.llm.OpenAiCompatibleClient
import com.jamalzadeh.waggle.domain.agent.FoldMemory
import com.jamalzadeh.waggle.domain.hive.HiveProfile
import com.jamalzadeh.waggle.domain.hive.KnownHosts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Which model provider Guard Bee talks to. */
enum class AiProvider(val title: String, val defaultModel: String, val defaultGuardModel: String, val keyHint: String) {
    Groq("Groq", OpenAiCompatibleClient.GROQ_DEFAULT_MODEL, OpenAiCompatibleClient.GROQ_GUARD_MODEL, "Free key at console.groq.com/keys"),
    Gemini("Google Gemini", GeminiClient.DEFAULT_MODEL, GeminiClient.DEFAULT_GUARD_MODEL, "Free key at aistudio.google.com/apikey"),
    OpenAiCompatible("OpenAI-compatible", "gpt-4o-mini", "gpt-4o-mini", "OpenAI, OpenRouter or a local Ollama server"),
}

data class AiSettings(
    val provider: AiProvider = AiProvider.Groq,
    val apiKey: String = "",
    val model: String = provider.defaultModel,
    val guardModel: String = provider.defaultGuardModel,
    val baseUrl: String = OpenAiCompatibleClient.GROQ_BASE_URL,
) {
    val isConfigured: Boolean get() = apiKey.isNotBlank() || provider == AiProvider.OpenAiCompatible && baseUrl.isNotBlank()
}

data class TelegramSettings(
    val botToken: String = "",
    val chatId: String = "",
    val enabled: Boolean = false,
    /** Hour of the day (0-23) for the daily Hive Inspection report, or -1 for none. */
    val dailyHour: Int = -1,
) {
    val isConfigured: Boolean get() = botToken.isNotBlank() && chatId.isNotBlank()
}

/**
 * Everything Waggle remembers between launches, backed by the platform's preferences store.
 * SSH passwords and private keys are written only when the beekeeper asks, and only encrypted.
 */
class WaggleSettings(private val settings: Settings = Settings()) {

    private val json = Json { ignoreUnknownKeys = true }

    private val _ai = MutableStateFlow(loadAi())
    val ai: StateFlow<AiSettings> = _ai.asStateFlow()

    private val _telegram = MutableStateFlow(loadTelegram())
    val telegram: StateFlow<TelegramSettings> = _telegram.asStateFlow()

    private val _hives = MutableStateFlow(loadHives())
    val hives: StateFlow<List<HiveProfile>> = _hives.asStateFlow()

    private val _propolisSecret = MutableStateFlow(settings.getStringOrNull(KEY_PROPOLIS))
    /** Base32 TOTP secret, or `null` before Propolis is set up. */
    val propolisSecret: StateFlow<String?> = _propolisSecret.asStateFlow()

    fun updateAi(value: AiSettings) {
        settings.putString(KEY_PROVIDER, value.provider.name)
        settings.putString(KEY_API_KEY + value.provider.name, value.apiKey)
        settings.putString(KEY_MODEL + value.provider.name, value.model)
        settings.putString(KEY_GUARD_MODEL + value.provider.name, value.guardModel)
        settings.putString(KEY_BASE_URL, value.baseUrl)
        _ai.value = value
    }

    /** Switches provider and restores what was saved for it before. */
    fun selectProvider(provider: AiProvider) {
        settings.putString(KEY_PROVIDER, provider.name)
        _ai.value = loadAi()
    }

    fun updateTelegram(value: TelegramSettings) {
        settings.putString(KEY_TG_TOKEN, value.botToken)
        settings.putString(KEY_TG_CHAT, value.chatId)
        settings.putBoolean(KEY_TG_ENABLED, value.enabled)
        settings.putInt(KEY_TG_DAILY, value.dailyHour)
        _telegram.value = value
    }

    /** The date of the last daily report, so a restart never sends it twice. */
    var lastDailyReport: String?
        get() = settings.getStringOrNull(KEY_TG_DAILY_SENT)
        set(value) = if (value == null) settings.remove(KEY_TG_DAILY_SENT) else settings.putString(KEY_TG_DAILY_SENT, value)

    fun saveHive(profile: HiveProfile) {
        val updated = _hives.value.filterNot { it.id == profile.id } + profile
        persistHives(updated)
    }

    fun removeHive(id: String) = persistHives(_hives.value.filterNot { it.id == id })

    private val _tourSeen = MutableStateFlow(settings.getBoolean(KEY_TOUR, false))
    /** Whether Scout's first-launch tour has been shown. */
    val tourSeen: StateFlow<Boolean> = _tourSeen.asStateFlow()

    fun setTourSeen(seen: Boolean) {
        settings.putBoolean(KEY_TOUR, seen)
        _tourSeen.value = seen
    }

    fun setPropolisSecret(base32: String?) {
        if (base32 == null) settings.remove(KEY_PROPOLIS) else settings.putString(KEY_PROPOLIS, base32)
        settings.remove(KEY_PROPOLIS_STEP)
        _propolisSecret.value = base32
    }

    /** The time step of the last accepted Propolis code, so a used code stays used after a restart. */
    var propolisLastStep: Long
        get() = settings.getLong(KEY_PROPOLIS_STEP, Long.MIN_VALUE)
        set(value) = settings.putLong(KEY_PROPOLIS_STEP, value)

    /** What the context folder has learnt about conversation lengths, kept between launches. */
    val foldMemory: FoldMemory = object : FoldMemory {
        override fun pastLengths(): List<Int> =
            settings.getString(KEY_FOLD_LENGTHS, "").split(',').mapNotNull { it.toIntOrNull() }

        override fun addLength(rounds: Int) {
            val lengths = (pastLengths() + rounds).takeLast(FOLD_HISTORY)
            settings.putString(KEY_FOLD_LENGTHS, lengths.joinToString(","))
        }

        override fun removeLength(rounds: Int) {
            val lengths = pastLengths().toMutableList()
            val index = lengths.lastIndexOf(rounds)
            if (index < 0) return
            lengths.removeAt(index)
            settings.putString(KEY_FOLD_LENGTHS, lengths.joinToString(","))
        }

        override var openLength: Int
            get() = settings.getInt(KEY_FOLD_OPEN, 0)
            set(value) = settings.putInt(KEY_FOLD_OPEN, value)

        override var compression: Double?
            get() = settings.getDoubleOrNull(KEY_FOLD_RATIO)
            set(value) = if (value == null) settings.remove(KEY_FOLD_RATIO) else settings.putDouble(KEY_FOLD_RATIO, value)

    }

    /** The stored conversation of one hive (see StoredChat), or `null`. */
    fun loadChat(hiveId: String): String? = loadLarge(KEY_CHAT + hiveId)

    fun saveChat(hiveId: String, text: String?) = saveLarge(KEY_CHAT + hiveId, text)

    /** The list of a hive's earlier conversations (see PastChat), newest first. */
    fun loadPastIndex(hiveId: String): String? = loadLarge(KEY_PAST_INDEX + hiveId)

    fun savePastIndex(hiveId: String, text: String?) = saveLarge(KEY_PAST_INDEX + hiveId, text)

    fun loadPastChat(hiveId: String, id: String): String? = loadLarge("$KEY_PAST$hiveId.$id")

    fun savePastChat(hiveId: String, id: String, text: String?) = saveLarge("$KEY_PAST$hiveId.$id", text)

    /** A remembered SSH login, encrypted by the platform vault; the settings never see it in clear. */
    fun loadSealedLogin(hiveId: String): String? = loadLarge(KEY_LOGIN + hiveId)

    fun saveSealedLogin(hiveId: String, sealed: String?) = saveLarge(KEY_LOGIN + hiveId, sealed)

    /**
     * Desktop preferences cap one value at 8 KB, so long texts are stored in numbered parts.
     * The part count is written last, so a half-written text is never read.
     */
    private fun loadLarge(key: String): String? {
        val parts = settings.getInt("$key.parts", 0)
        if (parts <= 0) return null
        return buildString { repeat(parts) { append(settings.getStringOrNull("$key.$it") ?: return null) } }
    }

    private fun saveLarge(key: String, text: String?) {
        val old = settings.getInt("$key.parts", 0)
        settings.remove("$key.parts")
        repeat(old) { settings.remove("$key.$it") }
        if (text.isNullOrEmpty()) return
        // Preferences reject U+0000, which raw server output can contain.
        val chunks = text.replace("\u0000", "").chunked(PART_CHARS)
        chunks.forEachIndexed { i, chunk -> settings.putString("$key.$i", chunk) }
        settings.putInt("$key.parts", chunks.size)
    }

    val knownHosts: KnownHosts = object : KnownHosts {
        override fun fingerprintFor(hostKey: String): String? = loadKnownHosts()[hostKey]
        override fun remember(hostKey: String, fingerprint: String) {
            val map = loadKnownHosts() + (hostKey to fingerprint)
            settings.putString(KEY_KNOWN_HOSTS, json.encodeToString(knownHostsSerializer, map))
        }
    }

    fun forgetHostKey(hostKey: String) {
        val map = loadKnownHosts() - hostKey
        settings.putString(KEY_KNOWN_HOSTS, json.encodeToString(knownHostsSerializer, map))
    }

    private fun loadAi(): AiSettings {
        val provider = settings.getStringOrNull(KEY_PROVIDER)
            ?.let { name -> AiProvider.entries.firstOrNull { it.name == name } } ?: AiProvider.Groq
        return AiSettings(
            provider = provider,
            apiKey = settings.getString(KEY_API_KEY + provider.name, ""),
            model = settings.getString(KEY_MODEL + provider.name, provider.defaultModel),
            guardModel = settings.getString(KEY_GUARD_MODEL + provider.name, provider.defaultGuardModel),
            baseUrl = settings.getString(KEY_BASE_URL, OpenAiCompatibleClient.GROQ_BASE_URL),
        )
    }

    private fun loadTelegram() = TelegramSettings(
        botToken = settings.getString(KEY_TG_TOKEN, ""),
        chatId = settings.getString(KEY_TG_CHAT, ""),
        enabled = settings.getBoolean(KEY_TG_ENABLED, false),
        dailyHour = settings.getInt(KEY_TG_DAILY, -1),
    )

    private fun loadHives(): List<HiveProfile> = settings.getStringOrNull(KEY_HIVES)
        ?.let { runCatching { json.decodeFromString(hivesSerializer, it) }.getOrNull() }
        .orEmpty()

    private fun persistHives(list: List<HiveProfile>) {
        settings.putString(KEY_HIVES, json.encodeToString(hivesSerializer, list))
        _hives.value = list
    }

    private fun loadKnownHosts(): Map<String, String> = settings.getStringOrNull(KEY_KNOWN_HOSTS)
        ?.let { runCatching { json.decodeFromString(knownHostsSerializer, it) }.getOrNull() }
        .orEmpty()

    private companion object {
        const val KEY_PROVIDER = "ai.provider"
        const val KEY_API_KEY = "ai.key."
        const val KEY_MODEL = "ai.model."
        const val KEY_GUARD_MODEL = "ai.guardModel."
        const val KEY_BASE_URL = "ai.baseUrl"
        const val KEY_TG_TOKEN = "telegram.token"
        const val KEY_TG_CHAT = "telegram.chat"
        const val KEY_TG_ENABLED = "telegram.enabled"
        const val KEY_TG_DAILY = "telegram.dailyHour"
        const val KEY_TG_DAILY_SENT = "telegram.dailySent"
        const val KEY_HIVES = "hives"
        const val KEY_KNOWN_HOSTS = "knownHosts"
        const val KEY_PROPOLIS = "propolis.secret"
        const val KEY_PROPOLIS_STEP = "propolis.lastStep"
        const val KEY_FOLD_LENGTHS = "fold.lengths"
        const val KEY_FOLD_OPEN = "fold.open"
        const val KEY_FOLD_RATIO = "fold.ratio"
        const val FOLD_HISTORY = 200
        const val KEY_CHAT = "chat."
        const val KEY_PAST_INDEX = "pastIndex."
        const val KEY_PAST = "past."
        const val KEY_LOGIN = "login."
        const val PART_CHARS = 7000
        const val KEY_TOUR = "tour.seen"
        val hivesSerializer = ListSerializer(HiveProfile.serializer())
        val knownHostsSerializer = MapSerializer(String.serializer(), String.serializer())
    }
}
