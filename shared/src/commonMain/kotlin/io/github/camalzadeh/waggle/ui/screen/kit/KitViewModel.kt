package io.github.camalzadeh.waggle.ui.screen.kit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.camalzadeh.waggle.data.settings.AiProvider
import io.github.camalzadeh.waggle.data.settings.AiSettings
import io.github.camalzadeh.waggle.data.settings.TelegramSettings
import io.github.camalzadeh.waggle.data.settings.WaggleSettings
import io.github.camalzadeh.waggle.data.telegram.DanceLogEntry
import io.github.camalzadeh.waggle.data.telegram.WaggleDance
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

    fun selectProvider(provider: AiProvider) = settings.selectProvider(provider)

    fun saveAi(value: AiSettings) = settings.updateAi(value)

    fun saveTelegram(value: TelegramSettings) = settings.updateTelegram(value)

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
