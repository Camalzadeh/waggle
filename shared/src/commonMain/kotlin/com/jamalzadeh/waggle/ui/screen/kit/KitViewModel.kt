package com.jamalzadeh.waggle.ui.screen.kit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jamalzadeh.waggle.data.settings.AiProvider
import com.jamalzadeh.waggle.data.settings.AiSettings
import com.jamalzadeh.waggle.data.settings.TelegramSettings
import com.jamalzadeh.waggle.data.settings.WaggleSettings
import com.jamalzadeh.waggle.data.telegram.DanceLogEntry
import com.jamalzadeh.waggle.data.telegram.WaggleDance
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class KitViewModel(
    private val settings: WaggleSettings,
    private val dance: WaggleDance,
) : ViewModel() {

    val ai: StateFlow<AiSettings> = settings.ai
    val telegram: StateFlow<TelegramSettings> = settings.telegram
    val danceLog: StateFlow<List<DanceLogEntry>> = dance.log

    private val _telegramStatus = MutableStateFlow<String?>(null)
    val telegramStatus: StateFlow<String?> = _telegramStatus.asStateFlow()

    fun replayTour() = settings.setTourSeen(false)

    fun selectProvider(provider: AiProvider) = settings.selectProvider(provider)

    fun saveAi(value: AiSettings) = settings.updateAi(value)

    fun saveTelegram(value: TelegramSettings) = settings.updateTelegram(value)

    private val _foundChatId = MutableStateFlow<String?>(null)

    /** The chat id found by [findChat], for the screen to fill in. */
    val foundChatId: StateFlow<String?> = _foundChatId.asStateFlow()

    fun findChat(botToken: String) {
        _telegramStatus.value = "Looking for your chat..."
        viewModelScope.launch {
            dance.findChatId(botToken).fold(
                onSuccess = { chat ->
                    _foundChatId.value = chat.id
                    _telegramStatus.value = "Found the chat \"${chat.title}\". If that is not you, send your bot a message and tap again."
                },
                onFailure = { _telegramStatus.value = it.message },
            )
        }
    }

    fun testTelegram(value: TelegramSettings) {
        settings.updateTelegram(value)
        _telegramStatus.value = "Dancing..."
        viewModelScope.launch {
            _telegramStatus.value = dance.sendTest(value).fold(
                onSuccess = { "The bees danced! Check your Telegram." },
                onFailure = { "Could not reach Telegram: ${it.message}" },
            )
        }
    }
}
