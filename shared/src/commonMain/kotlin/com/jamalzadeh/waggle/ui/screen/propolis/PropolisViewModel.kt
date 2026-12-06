package com.jamalzadeh.waggle.ui.screen.propolis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jamalzadeh.waggle.data.apiary.Apiary
import com.jamalzadeh.waggle.data.apiary.Seal
import com.jamalzadeh.waggle.data.settings.WaggleSettings
import com.jamalzadeh.waggle.domain.propolis.Base32
import com.jamalzadeh.waggle.domain.propolis.TotpEnrollment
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

    private val _rejected = MutableStateFlow<Long?>(null)
    /** The seal whose last code was refused, so its card can say so. */
    val rejected: StateFlow<Long?> = _rejected.asStateFlow()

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
            _rejected.value = if (accepted) null else key
        }
    }

    fun dismiss(key: Long) = apiary.dismissSeal(key)

    fun clearRejection() {
        _rejected.value = null
    }

    private fun uriFor(secret: String) = TotpEnrollment.otpauthUri(Base32.decode(secret), account = "beekeeper")
}
