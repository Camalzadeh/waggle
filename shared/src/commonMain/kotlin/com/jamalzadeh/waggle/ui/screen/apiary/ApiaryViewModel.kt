package com.jamalzadeh.waggle.ui.screen.apiary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jamalzadeh.waggle.data.apiary.Apiary
import com.jamalzadeh.waggle.data.apiary.HiveState
import com.jamalzadeh.waggle.data.apiary.SealStatus
import com.jamalzadeh.waggle.data.apiary.SshPrompt
import com.jamalzadeh.waggle.data.apiary.UnlockResult
import com.jamalzadeh.waggle.data.settings.WaggleSettings
import com.jamalzadeh.waggle.domain.hive.AuthMethod
import com.jamalzadeh.waggle.domain.hive.HiveProfile
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

class ApiaryViewModel(
    private val apiary: Apiary,
    private val settings: WaggleSettings,
) : ViewModel() {

    val hives: StateFlow<List<HiveState>> = apiary.hives

    val waitingSeals: StateFlow<Int> = apiary.seals
        .map { seals -> seals.count { it.status == SealStatus.Waiting } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val prompt: StateFlow<SshPrompt?> = apiary.prompt

    val aiConfigured: StateFlow<Boolean> = settings.ai
        .map { it.isConfigured }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), settings.ai.value.isConfigured)

    val tourSeen: StateFlow<Boolean> = settings.tourSeen

    fun finishTour() = settings.setTourSeen(true)

    fun addHive(name: String, host: String, port: Int, username: String, authMethod: AuthMethod): String {
        val id = "hive-" + Random.nextLong(0, Long.MAX_VALUE).toString(36)
        apiary.addHive(HiveProfile(id, name.ifBlank { host }, host.trim(), port, username.trim(), authMethod))
        return id
    }

    fun connect(id: String, secret: String, passphrase: String?, remember: Boolean) {
        viewModelScope.launch { apiary.connect(id, secret, passphrase, remember) }
    }

    fun canRemember(): Boolean = apiary.canRemember()

    fun unlock(id: String, code: String, onResult: (UnlockResult) -> Unit) {
        viewModelScope.launch { onResult(apiary.unlock(id, code)) }
    }

    fun forgetLogin(id: String) = apiary.forgetLogin(id)

    fun disconnect(id: String) = apiary.disconnect(id)

    fun remove(id: String) = apiary.removeHive(id)

    fun answerPrompt(answer: String?) {
        apiary.prompt.value?.answer?.complete(answer)
    }
}
