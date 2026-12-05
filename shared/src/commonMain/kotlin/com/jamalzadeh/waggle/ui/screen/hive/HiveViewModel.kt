package com.jamalzadeh.waggle.ui.screen.hive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jamalzadeh.waggle.data.apiary.Apiary
import com.jamalzadeh.waggle.data.apiary.BeeSessions
import com.jamalzadeh.waggle.data.apiary.HiveState
import com.jamalzadeh.waggle.data.apiary.SessionState
import com.jamalzadeh.waggle.domain.guard.GuardStats
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class HiveViewModel(
    val hiveId: String,
    private val apiary: Apiary,
    sessions: BeeSessions,
) : ViewModel() {

    private val session = sessions.forHive(hiveId)

    val hive: StateFlow<HiveState?> = apiary.hives
        .map { list -> list.firstOrNull { it.id == hiveId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), apiary.state(hiveId))

    val chat: StateFlow<SessionState> = session.state
    val guardStats: StateFlow<GuardStats> = session.guardStats

    fun ask(question: String) = session.ask(question)
    fun stop() = session.stop()
    fun reset() = session.reset()
}
