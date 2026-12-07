package com.jamalzadeh.waggle.ui.screen.propolis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jamalzadeh.waggle.data.apiary.Apiary
import com.jamalzadeh.waggle.data.apiary.ApprovalResult
import com.jamalzadeh.waggle.data.apiary.Seal
import com.jamalzadeh.waggle.data.settings.WaggleSettings
import com.jamalzadeh.waggle.domain.propolis.ApprovalGate
import com.jamalzadeh.waggle.domain.propolis.Base32
import com.jamalzadeh.waggle.domain.propolis.Totp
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
import kotlin.time.Clock

data class Enrollment(val secret: String, val uri: String)

/** A message under one seal's code field. */
data class SealNotice(val key: Long, val text: String)

class PropolisViewModel(
    private val apiary: Apiary,
    private val settings: WaggleSettings,
) : ViewModel() {

    val seals: StateFlow<List<Seal>> = apiary.seals

    /** The saved secret: real servers are sealed when this is not null. */
    val enrollment: StateFlow<Enrollment?> = settings.propolisSecret
        .map { secret -> secret?.let(::enrollmentFor) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settings.propolisSecret.value?.let(::enrollmentFor))

    private val _pending = MutableStateFlow<Enrollment?>(null)
    /** A new secret being set up: it is saved only after the phone proves it has it. */
    val pending: StateFlow<Enrollment?> = _pending.asStateFlow()

    private val _setupError = MutableStateFlow<String?>(null)
    val setupError: StateFlow<String?> = _setupError.asStateFlow()

    private val _qrVisible = MutableStateFlow(false)
    val qrVisible: StateFlow<Boolean> = _qrVisible.asStateFlow()

    private val _demoCode = MutableStateFlow(apiary.currentDemoCode())
    /** Live practice code for Demo Apiary seals. It only opens demo seals. */
    val demoCode: StateFlow<String> = _demoCode.asStateFlow()

    private val _notice = MutableStateFlow<SealNotice?>(null)
    val notice: StateFlow<SealNotice?> = _notice.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                _demoCode.value = apiary.currentDemoCode()
                delay(1_000)
            }
        }
    }

    fun startSetup() {
        _setupError.value = null
        _pending.value = enrollmentFor(Base32.encode(TotpEnrollment.newSecret()))
    }

    fun cancelSetup() {
        _pending.value = null
        _setupError.value = null
    }

    /** Saves the new secret once the beekeeper types a code their authenticator made from it. */
    fun confirmSetup(code: String) {
        val pending = _pending.value ?: return
        if (matches(pending.secret, code)) {
            settings.setPropolisSecret(pending.secret)
            _pending.value = null
            _setupError.value = null
        } else {
            _setupError.value = "That code does not match. Type the newest code, and check that the phone's clock is set automatically."
        }
    }

    /** The QR code holds the secret itself, so it is shown again only to someone who has the phone. */
    fun revealQr(code: String): Boolean {
        val secret = settings.propolisSecret.value ?: return false
        return matches(secret, code).also { _qrVisible.value = it }
    }

    fun hideQr() {
        _qrVisible.value = false
    }

    fun resetEnrollment() {
        _qrVisible.value = false
        settings.setPropolisSecret(null)
    }

    fun approve(key: Long, code: String) {
        viewModelScope.launch {
            val seal = apiary.seals.value.firstOrNull { it.key == key }
            _notice.value = when (apiary.approveSeal(key, code.filter { it.isDigit() })) {
                ApprovalResult.Approved, ApprovalResult.Gone -> null
                ApprovalResult.WrongCode -> SealNotice(key, "Not accepted. Type the newest code; each code works once.")
                ApprovalResult.LockedOut -> SealNotice(
                    key,
                    "Too many wrong codes. Propolis is closed for ${seal?.let(apiary::lockedForSeconds) ?: ApprovalGate.LOCK_SECONDS} s.",
                )
                ApprovalResult.NotSetUp -> SealNotice(key, "Set up Propolis first (the card above).")
            }
        }
    }

    fun dismiss(key: Long) = apiary.dismissSeal(key)

    fun clearNotice() {
        _notice.value = null
    }

    private fun matches(secret: String, code: String): Boolean {
        val digits = code.filter { it.isDigit() }
        return digits.length == 6 && Totp(Base32.decode(secret)).matchingStep(digits, Clock.System.now().epochSeconds, 1) != null
    }

    private fun enrollmentFor(secret: String) =
        Enrollment(secret, TotpEnrollment.otpauthUri(Base32.decode(secret), account = "beekeeper"))
}
