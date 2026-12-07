package com.jamalzadeh.waggle.ui.screen.hive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jamalzadeh.waggle.data.apiary.Apiary
import com.jamalzadeh.waggle.data.apiary.BeeSessions
import com.jamalzadeh.waggle.data.apiary.HiveState
import com.jamalzadeh.waggle.data.apiary.PastChat
import com.jamalzadeh.waggle.data.apiary.SessionState
import com.jamalzadeh.waggle.data.telegram.WaggleDance
import com.jamalzadeh.waggle.domain.guard.GuardStats
import com.jamalzadeh.waggle.domain.inspection.InspectionReport
import com.jamalzadeh.waggle.domain.inspection.InspectionScript
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the Hive Inspection pane shows. */
data class InspectionState(
    val running: Boolean = false,
    val report: InspectionReport? = null,
    val error: String? = null,
    val sending: Boolean = false,
    val telegramNote: String? = null,
)

class HiveViewModel(
    val hiveId: String,
    private val apiary: Apiary,
    sessions: BeeSessions,
    private val dance: WaggleDance,
) : ViewModel() {

    private val session = sessions.forHive(hiveId)

    val hive: StateFlow<HiveState?> = apiary.hives
        .map { list -> list.firstOrNull { it.id == hiveId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), apiary.state(hiveId))

    val chat: StateFlow<SessionState> = session.state
    val guardStats: StateFlow<GuardStats> = session.guardStats

    private val _inspection = MutableStateFlow(InspectionState())
    val inspection: StateFlow<InspectionState> = _inspection.asStateFlow()

    fun ask(question: String) = session.ask(question)
    fun stop() = session.stop()
    fun reset() = session.reset()
    val history: StateFlow<List<PastChat>> = session.history
    fun openPast(id: String) = session.open(id)
    fun forgetPast(id: String) = session.forget(id)

    fun inspect() {
        if (_inspection.value.running) return
        _inspection.update { it.copy(running = true, error = null) }
        viewModelScope.launch {
            val result = apiary.inspect(hiveId)
            _inspection.update {
                it.copy(running = false, report = result.getOrNull() ?: it.report, error = result.exceptionOrNull()?.message)
            }
        }
    }

    fun sendToTelegram() {
        if (_inspection.value.sending) return
        _inspection.update { it.copy(sending = true, telegramNote = null) }
        viewModelScope.launch {
            val result = dance.sendInspection(hiveId)
            _inspection.update {
                it.copy(
                    sending = false,
                    telegramNote = if (result.isSuccess) "Sent to Telegram." else result.exceptionOrNull()?.message ?: "Telegram did not accept it.",
                )
            }
        }
    }

    /** Adds a website to check. Returns false when the address is not a plain http(s) URL. */
    fun addSite(input: String): Boolean {
        val profile = hive.value?.profile ?: return false
        val url = InspectionScript.normalizeSite(input) ?: return false
        if (url in profile.sites || profile.sites.size >= InspectionScript.MAX_SITES) return false
        apiary.updateInspection(hiveId, profile.sites + url, profile.backupFolder)
        inspect()
        return true
    }

    fun removeSite(url: String) {
        val profile = hive.value?.profile ?: return
        apiary.updateInspection(hiveId, profile.sites - url, profile.backupFolder)
        inspect()
    }

    /** Sets the backup folder. Returns false when it is not a plain absolute path. */
    fun setBackupFolder(path: String): Boolean {
        val profile = hive.value?.profile ?: return false
        val folder = path.trim().trimEnd('/').ifEmpty { if (path.isBlank()) "" else "/" }
        if (folder.isNotEmpty() && !InspectionScript.isValidFolder(folder)) return false
        apiary.updateInspection(hiveId, profile.sites, folder.ifEmpty { null })
        inspect()
        return true
    }
}
