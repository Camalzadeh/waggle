package io.github.camalzadeh.waggle.ui.screen.propolis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.camalzadeh.waggle.data.apiary.Apiary
import io.github.camalzadeh.waggle.data.apiary.Seal
import io.github.camalzadeh.waggle.data.settings.WaggleSettings
import io.github.camalzadeh.waggle.domain.propolis.Base32
import io.github.camalzadeh.waggle.domain.propolis.TotpEnrollment
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class Enrollment(val secret: String, val uri: String)

class PropolisViewModel(
    private val apiary: Apiary,
    private val settings: WaggleSettings,
) : ViewModel() {

    val seals: StateFlow<List<Seal>> = apiary.seals

    val enrollment: StateFlow<Enrollment?> = settings.propolisSecret
        .map { secret -> secret?.let { Enrollment(it, uriFor(it)) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settings.propolisSecret.value?.let { Enrollment(it, uriFor(it)) })

    private val _demoCode = MutableStateFlow<String?>(null)
    /** Live code for Demo Apiary seals, so visitors can try Propolis without a phone. */
    val demoCode: StateFlow<String?> = _demoCode.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                _demoCode.value = apiary.currentDemoCode()
                delay(1_000)
            }
        }
    }

    fun enroll() {
        settings.setPropolisSecret(Base32.encode(TotpEnrollment.newSecret()))
    }

    fun resetEnrollment() = settings.setPropolisSecret(null)

    fun approve(key: Long, code: String) {
        viewModelScope.launch {
            val accepted = apiary.approveSeal(key, code.filter { it.isDigit() })
            _message.value = if (accepted) null else "That code was not accepted. Use the current code; each code works once."
        }
    }

    fun dismiss(key: Long) = apiary.dismissSeal(key)

    fun clearMessage() {
        _message.value = null
    }

    private fun uriFor(secret: String) = TotpEnrollment.otpauthUri(Base32.decode(secret), account = "beekeeper")
}
