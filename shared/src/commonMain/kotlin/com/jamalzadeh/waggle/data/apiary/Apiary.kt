package com.jamalzadeh.waggle.data.apiary

import com.jamalzadeh.waggle.data.demo.DemoInspection
import com.jamalzadeh.waggle.domain.inspection.InspectionParser
import com.jamalzadeh.waggle.domain.inspection.InspectionReport
import com.jamalzadeh.waggle.domain.inspection.InspectionScript

import com.jamalzadeh.waggle.data.demo.DemoHive
import com.jamalzadeh.waggle.data.demo.DemoScenario
import com.jamalzadeh.waggle.data.hive.SshHive
import com.jamalzadeh.waggle.data.settings.WaggleSettings
import com.jamalzadeh.waggle.domain.agent.ActionProposal
import com.jamalzadeh.waggle.domain.hive.AuthMethod
import com.jamalzadeh.waggle.domain.hive.Hive
import com.jamalzadeh.waggle.domain.hive.HiveProfile
import com.jamalzadeh.waggle.domain.hive.SshClient
import com.jamalzadeh.waggle.domain.hive.KnownHosts
import com.jamalzadeh.waggle.domain.hive.SshConfig
import com.jamalzadeh.waggle.domain.hive.SshPromptResponder
import com.jamalzadeh.waggle.domain.hive.NoVault
import com.jamalzadeh.waggle.domain.hive.SecretVault
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import com.jamalzadeh.waggle.domain.monitor.HealthAssessment
import com.jamalzadeh.waggle.domain.monitor.HiveSnapshot
import com.jamalzadeh.waggle.domain.propolis.ApprovalGate
import com.jamalzadeh.waggle.domain.propolis.Base32
import com.jamalzadeh.waggle.domain.propolis.Totp
import com.jamalzadeh.waggle.domain.propolis.TotpEnrollment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Clock

enum class HiveStatus { Offline, Connecting, Live, Error }

/** Everything the UI shows about one hive. */
data class HiveState(
    val id: String,
    val name: String,
    val isDemo: Boolean,
    val status: HiveStatus,
    val profile: HiveProfile? = null,
    val scenario: DemoScenario? = null,
    val snapshot: HiveSnapshot? = null,
    val vitality: Int? = null,
    val vitalityHistory: List<Int> = emptyList(),
    val error: String? = null,
    /** The login is saved on this device and opens with a Propolis code. */
    val remembered: Boolean = false,
)

enum class SealStatus { Waiting, Running, Done, Failed, Dismissed }

/** What happened to a code typed into a seal. */
enum class ApprovalResult { Approved, WrongCode, LockedOut, NotSetUp, Gone }

/** What happened to a Propolis code typed to open a remembered login. */
enum class UnlockResult { Opened, WrongCode, LockedOut, NotSetUp, Unreadable }

@Serializable
private data class SavedLogin(val secret: String, val passphrase: String? = null)

/** A change proposed by Guard Bee, waiting for the beekeeper's one-time code. */
data class Seal(
    val key: Long,
    val hiveId: String,
    val hiveName: String,
    val proposal: ActionProposal,
    /** Demo seals use a practice code that is shown on screen; real seals need the beekeeper's phone. */
    val isDemo: Boolean = false,
    val status: SealStatus = SealStatus.Waiting,
    val output: String? = null,
)

/** An interactive SSH question the UI must answer, e.g. a Google Authenticator code. */
data class SshPrompt(
    val hiveName: String,
    val prompt: String,
    val echo: Boolean,
    val answer: CompletableDeferred<String?>,
)

/**
 * The apiary: owns every hive connection, polls snapshots and keeps the Propolis queue.
 * One instance lives for the whole app so investigations survive navigation.
 */
class Apiary(
    private val settings: WaggleSettings,
    private val sshClient: SshClient,
    private val scope: CoroutineScope,
    private val vault: SecretVault = NoVault,
) {
    private val connections = mutableMapOf<String, Hive>()
    private val pollers = mutableMapOf<String, Job>()

    private val _hives = MutableStateFlow(initialHives())
    val hives: StateFlow<List<HiveState>> = _hives.asStateFlow()

    private val _seals = MutableStateFlow<List<Seal>>(emptyList())
    val seals: StateFlow<List<Seal>> = _seals.asStateFlow()

    private val _prompt = MutableStateFlow<SshPrompt?>(null)
    val prompt: StateFlow<SshPrompt?> = _prompt.asStateFlow()

    private var gate: ApprovalGate? = null
    private var gateSecret: String? = null
    private var nextSealKey = 1L

    init {
        DemoScenario.entries.forEach { scenario ->
            val hive = DemoHive(scenario)
            connections[scenario.id] = hive
            startPolling(scenario.id, hive, DEMO_INTERVAL_MILLIS)
        }
        scope.launch {
            settings.hives.collect { profiles -> syncProfiles(profiles) }
        }
    }

    fun connection(id: String): Hive? = connections[id]

    fun state(id: String): HiveState? = _hives.value.firstOrNull { it.id == id }

    fun addHive(profile: HiveProfile) = settings.saveHive(profile)

    /** Saves the websites and backup folder the Hive Inspection should look at. */
    fun updateInspection(id: String, sites: List<String>, backupFolder: String?) {
        val profile = state(id)?.profile ?: return
        settings.saveHive(profile.copy(sites = sites, backupFolder = backupFolder?.takeIf { it.isNotBlank() }))
    }

    /** Runs a Hive Inspection: one read-only SSH round trip for sites, containers, security and backups. */
    suspend fun inspect(id: String): Result<InspectionReport> = runCatching {
        val hive = connections[id] ?: error("Connect to this hive first.")
        val state = state(id)
        val scenario = state?.scenario
        val sites = scenario?.let(DemoInspection::sites) ?: state?.profile?.sites.orEmpty()
        val backup = scenario?.let(DemoInspection::backupFolder) ?: state?.profile?.backupFolder
        val result = hive.run(InspectionScript.build(sites, backup))
        if (result.stdout.isBlank()) error(result.stderr.ifBlank { "The server sent no answer." }.take(200))
        InspectionParser.parse(result.stdout, sites, backup, Clock.System.now().epochSeconds)
    }

    /** Removes a hive and forgets its host key, so a rebuilt server can be added again. */
    fun removeHive(id: String) {
        val profile = state(id)?.profile
        disconnect(id)
        settings.removeHive(id)
        settings.saveChat(id, null)
        PastChat.decodeList(settings.loadPastIndex(id)).forEach { settings.savePastChat(id, it.id, null) }
        settings.savePastIndex(id, null)
        settings.saveSealedLogin(id, null)
        profile?.let { settings.forgetHostKey(KnownHosts.idFor(it.host, it.port)) }
    }

    /** Whether a login can be remembered: it needs a working vault and Propolis, whose code then opens it. */
    fun canRemember(): Boolean = settings.propolisSecret.value != null && vault.seal("check") != null

    /**
     * Opens a remembered login with a code from the beekeeper's authenticator app. The code is
     * checked by the same gate as Propolis seals: one use per code, and a lockout after wrong ones.
     */
    suspend fun unlock(id: String, code: String): UnlockResult {
        val gate = currentGate() ?: return UnlockResult.NotSetUp
        if (gate.lockedForSeconds() > 0) return UnlockResult.LockedOut
        if (!gate.approve(code)) return if (gate.lockedForSeconds() > 0) UnlockResult.LockedOut else UnlockResult.WrongCode
        val login = settings.loadSealedLogin(id)?.let(vault::open)
            ?.let { runCatching { loginJson.decodeFromString(SavedLogin.serializer(), it) }.getOrNull() }
            ?: return UnlockResult.Unreadable
        connect(id, login.secret, login.passphrase)
        return UnlockResult.Opened
    }

    fun forgetLogin(id: String) {
        settings.saveSealedLogin(id, null)
        updateHive(id) { it.copy(remembered = false) }
    }

    suspend fun connect(id: String, secret: String, passphrase: String? = null, remember: Boolean = false) {
        val profile = state(id)?.profile ?: return
        updateHive(id) { it.copy(status = HiveStatus.Connecting, error = null) }
        try {
            val config = SshConfig(
                host = profile.host,
                port = profile.port,
                username = profile.username,
                password = secret.takeIf { profile.authMethod == AuthMethod.Password },
                privateKey = secret.takeIf { profile.authMethod == AuthMethod.PrivateKey },
                privateKeyPassphrase = passphrase?.takeIf { it.isNotEmpty() },
            )
            val responder = SshPromptResponder { text, echo ->
                val deferred = CompletableDeferred<String?>()
                _prompt.value = SshPrompt(profile.name, text, echo, deferred)
                try {
                    deferred.await()
                } finally {
                    _prompt.value = null
                }
            }
            val session = sshClient.connect(config, responder, settings.knownHosts)
            val hive = SshHive(session, profile.name)
            connections[id]?.close()
            connections[id] = hive
            startPolling(id, hive, LIVE_INTERVAL_MILLIS)
            if (remember && canRemember()) {
                vault.seal(loginJson.encodeToString(SavedLogin.serializer(), SavedLogin(secret, passphrase?.takeIf { it.isNotEmpty() })))?.let {
                    settings.saveSealedLogin(id, it)
                    updateHive(id) { state -> state.copy(remembered = true) }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            updateHive(id) { it.copy(status = HiveStatus.Error, error = friendlyError(e)) }
        }
    }

    fun disconnect(id: String) {
        if (state(id)?.isDemo == true) return
        pollers.remove(id)?.cancel()
        connections.remove(id)?.close()
        updateHive(id) { it.copy(status = HiveStatus.Offline) }
    }

    fun propose(hiveId: String, proposal: ActionProposal) {
        val name = state(hiveId)?.name ?: hiveId
        _seals.update { it + Seal(nextSealKey++, hiveId, name, proposal, isDemo = state(hiveId)?.isDemo == true) }
    }

    fun dismissSeal(key: Long) = updateSeal(key) { it.copy(status = SealStatus.Dismissed) }

    /** Verifies the one-time code, then runs the fixed command of the proposal on its hive. */
    suspend fun approveSeal(key: Long, code: String): ApprovalResult {
        val seal = _seals.value.firstOrNull { it.key == key && it.status == SealStatus.Waiting } ?: return ApprovalResult.Gone
        // Demo seals and real seals never share a secret: the practice code cannot open a real server.
        val approvalGate = (if (seal.isDemo) demoGate else currentGate()) ?: return ApprovalResult.NotSetUp
        if (approvalGate.lockedForSeconds() > 0) return ApprovalResult.LockedOut
        if (!approvalGate.approve(code)) {
            return if (approvalGate.lockedForSeconds() > 0) ApprovalResult.LockedOut else ApprovalResult.WrongCode
        }
        val hive = connections[seal.hiveId]
        if (hive == null) {
            updateSeal(key) { it.copy(status = SealStatus.Failed, output = "The hive is not connected.") }
            return ApprovalResult.Approved
        }
        updateSeal(key) { it.copy(status = SealStatus.Running) }
        val result = runCatching { hive.run(seal.proposal.command) }
        updateSeal(key) {
            result.fold(
                onSuccess = { r ->
                    val text = (r.stdout + "\n" + r.stderr).trim()
                    val failed = r.exitCode != 0 || text.startsWith("Job for") || text.contains("password is required")
                    it.copy(status = if (failed) SealStatus.Failed else SealStatus.Done, output = text.ifEmpty { null })
                },
                onFailure = { e -> it.copy(status = SealStatus.Failed, output = e.message) },
            )
        }
        refreshNow(seal.hiveId)
        return ApprovalResult.Approved
    }

    /** Seconds until the gate for this seal accepts codes again after too many wrong ones. */
    fun lockedForSeconds(seal: Seal): Long = (if (seal.isDemo) demoGate else currentGate())?.lockedForSeconds() ?: 0

    /**
     * The practice code for Demo Apiary seals. It comes from a secret that lives only in memory
     * and only opens demo seals, so showing it on screen gives nothing away.
     */
    fun currentDemoCode(): String = demoTotp.code(Clock.System.now().epochSeconds)

    private val demoTotp = Totp(TotpEnrollment.newSecret())
    private val demoGate = ApprovalGate(demoTotp, { Clock.System.now().epochSeconds })

    private fun currentGate(): ApprovalGate? {
        val secret = settings.propolisSecret.value ?: return null
        if (secret != gateSecret) {
            gateSecret = secret
            gate = ApprovalGate(
                Totp(Base32.decode(secret)),
                { Clock.System.now().epochSeconds },
                initialLastStep = settings.propolisLastStep,
                onAccepted = { settings.propolisLastStep = it },
            )
        }
        return gate
    }

    private fun refreshNow(id: String) {
        val hive = connections[id] ?: return
        scope.launch { runCatching { hive.snapshot() }.onSuccess { publish(id, it) } }
    }

    private fun startPolling(id: String, hive: Hive, intervalMillis: Long) {
        pollers.remove(id)?.cancel()
        pollers[id] = scope.launch {
            while (isActive) {
                try {
                    publish(id, hive.snapshot())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    updateHive(id) { it.copy(status = HiveStatus.Error, error = friendlyError(e)) }
                }
                delay(intervalMillis)
            }
        }
    }

    private fun publish(id: String, snapshot: HiveSnapshot) {
        val vitality = HealthAssessment.score(snapshot)
        updateHive(id) {
            it.copy(
                status = HiveStatus.Live,
                snapshot = snapshot,
                vitality = vitality,
                vitalityHistory = (it.vitalityHistory + vitality).takeLast(HISTORY_SIZE),
                error = null,
            )
        }
    }

    private fun syncProfiles(profiles: List<HiveProfile>) {
        _hives.update { current ->
            val demo = current.filter { it.isDemo }
            val real = profiles.map { profile ->
                val remembered = settings.loadSealedLogin(profile.id) != null
                current.firstOrNull { it.id == profile.id }?.copy(name = profile.name, profile = profile, remembered = remembered)
                    ?: HiveState(profile.id, profile.name, isDemo = false, status = HiveStatus.Offline, profile = profile, remembered = remembered)
            }
            real + demo
        }
    }

    private fun initialHives(): List<HiveState> = DemoScenario.entries.map {
        HiveState(it.id, it.hostname, isDemo = true, status = HiveStatus.Connecting, scenario = it)
    }

    private fun updateHive(id: String, change: (HiveState) -> HiveState) =
        _hives.update { list -> list.map { if (it.id == id) change(it) else it } }

    private fun updateSeal(key: Long, change: (Seal) -> Seal) =
        _seals.update { list -> list.map { if (it.key == key) change(it) else it } }

    private fun friendlyError(e: Exception): String {
        val message = e.message.orEmpty()
        val friendly = when {
            "Auth fail" in message || "Auth cancel" in message -> "Login failed: check the username, password or key."
            "Too many authentication failures" in message -> "Login failed: the password, key or one-time code was not accepted."
            "timeout" in message.lowercase() -> "The server did not answer in time. Is the host and port right?"
            "UnknownHost" in e::class.simpleName.orEmpty() || "nodename" in message -> "Unknown host name."
            "Connection refused" in message -> "Connection refused: is SSH running on that port?"
            else -> null
        }
        val detail = listOfNotNull(e::class.simpleName, message.takeIf { it.isNotBlank() }).joinToString(": ")
        return if (friendly == null) detail.ifEmpty { "Unknown error" } else "$friendly\n($detail)"
    }

    private companion object {
        const val DEMO_INTERVAL_MILLIS = 3_000L
        const val LIVE_INTERVAL_MILLIS = 5_000L
        const val HISTORY_SIZE = 40
        val loginJson = Json { ignoreUnknownKeys = true }
    }
}
