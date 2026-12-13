package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CabinetRuntimeEngine
import com.example.data.CabinetRuntimeState
import com.example.data.CardFolderRepository
import com.example.data.DiscVerifier
import com.example.data.GhostRepository
import com.example.data.LanLinkManager
import com.example.data.SettingsRepository
import com.example.model.ArcadeGameDef
import com.example.model.CabinetControl
import com.example.model.ControlsConfig
import com.example.model.DeviceKind
import com.example.model.DiscInspectionResult
import com.example.model.GameCatalog
import com.example.model.GhostRunInfo
import com.example.model.LinkStatus
import com.example.model.MarioCardInfo
import com.example.model.NoticeKind
import com.example.model.NoticeMessage
import com.example.model.OpenGpSettings
import com.example.model.RegisteredGameImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class OpenGpUiState(
    val selectedGameId: String = "GGPE02",
    val settings: OpenGpSettings = OpenGpSettings(),
    val controls: ControlsConfig = ControlsConfig(),
    val registeredImages: Map<String, RegisteredGameImage> = emptyMap(),
    val lastInspection: DiscInspectionResult? = null,
    val isInspectingDisc: Boolean = false,
    val cards: List<MarioCardInfo> = emptyList(),
    val ghosts: List<GhostRunInfo> = emptyList(),
    val linkStatus: LinkStatus = LinkStatus(),
    val runtimeState: CabinetRuntimeState = CabinetRuntimeState(),
    val profilerOverlay: Boolean = false,
    val notices: List<NoticeMessage> = emptyList()
) {
    val selectedGame: ArcadeGameDef get() = GameCatalog.gameById(selectedGameId)
    val selectedImage: RegisteredGameImage? get() = registeredImages[selectedGameId]
    val heldCardName: String get() = settings.heldCards[selectedGameId].orEmpty()
}

class OpenGpViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepo = SettingsRepository(application)
    private val cardRepo = CardFolderRepository(application)
    private val ghostRepo = GhostRepository(application)
    private val linkManager = LanLinkManager()
    private val runtimeEngine = CabinetRuntimeEngine(application)

    private val selectedGameId = MutableStateFlow("GGPE02")
    private val lastInspection = MutableStateFlow<DiscInspectionResult?>(null)
    private val isInspectingDisc = MutableStateFlow(false)
    private val cardsFlow = MutableStateFlow<List<MarioCardInfo>>(emptyList())
    private val ghostsFlow = MutableStateFlow<List<GhostRunInfo>>(emptyList())
    private val profilerOverlay = MutableStateFlow(false)
    private val notices = MutableStateFlow<List<NoticeMessage>>(emptyList())
    private var noticeSeq = 1L

    private val baseDataFlow = combine(
        selectedGameId,
        settingsRepo.settingsFlow,
        settingsRepo.controlsFlow,
        settingsRepo.imagesFlow,
        lastInspection
    ) { gameId, settings, controls, images, inspection ->
        BaseData(gameId, settings, controls, images, inspection)
    }

    private val dynamicFlow = combine(
        isInspectingDisc,
        cardsFlow,
        ghostsFlow,
        profilerOverlay
    ) { inspecting, cards, ghosts, overlay ->
        DynamicData(inspecting, cards, ghosts, overlay)
    }

    val uiState: StateFlow<OpenGpUiState> = combine(
        baseDataFlow,
        dynamicFlow,
        linkManager.status,
        runtimeEngine.state,
        notices
    ) { base, dyn, link, runtime, noticeList ->
        OpenGpUiState(
            selectedGameId = base.gameId,
            settings = base.settings,
            controls = base.controls,
            registeredImages = base.images,
            lastInspection = base.inspection,
            isInspectingDisc = dyn.inspecting,
            cards = dyn.cards,
            ghosts = dyn.ghosts,
            linkStatus = link,
            runtimeState = runtime,
            profilerOverlay = dyn.overlay,
            notices = noticeList
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OpenGpUiState())

    init {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { s ->
                refreshCardsAndGhosts(selectedGameId.value, s.heldCards[selectedGameId.value].orEmpty())
                if (s.cabinet in 1..4) {
                    linkManager.start(s.cabinet, s.lan, s.linkPort, selectedGameId.value)
                } else {
                    linkManager.stop()
                }
            }
        }
        viewModelScope.launch {
            selectedGameId.collect { gid ->
                val held = uiState.value.settings.heldCards[gid].orEmpty()
                refreshCardsAndGhosts(gid, held)
                val s = uiState.value.settings
                if (s.cabinet in 1..4) {
                    linkManager.start(s.cabinet, s.lan, s.linkPort, gid)
                }
            }
        }
    }

    fun selectGame(gameId: String) {
        selectedGameId.value = gameId
    }

    fun inspectAndAddDiscImage(uri: Uri) {
        viewModelScope.launch {
            isInspectingDisc.value = true
            val result = DiscVerifier.inspectUri(getApplication(), uri)
            lastInspection.value = result
            isInspectingDisc.value = false
            if (result.isPlayable && result.resolvedGameId != null) {
                settingsRepo.registerGameImage(
                    RegisteredGameImage(
                        gameId = result.resolvedGameId,
                        displayName = result.displayName,
                        uriString = result.uriString,
                        fileSizeBytes = result.fileSizeBytes,
                        isChd = result.isChd,
                        dolSha1 = result.dolSha1,
                        verified = true,
                        statusMessage = result.message,
                        updatedAtEpochMs = result.verifiedAtEpochMs
                    )
                )
                selectedGameId.value = result.resolvedGameId
                postNotice("Verified ${GameCatalog.gameById(result.resolvedGameId).title}: ${result.displayName}", NoticeKind.Info)
            } else {
                postNotice(result.message, NoticeKind.Problem)
            }
        }
    }

    fun removeRegisteredImage(gameId: String) {
        viewModelScope.launch {
            settingsRepo.removeGameImage(gameId)
            postNotice("Removed disc image registration for ${GameCatalog.gameById(gameId).shortTitle}", NoticeKind.Info)
        }
    }

    fun dismissLastInspection() {
        lastInspection.value = null
    }

    fun updateSettings(transform: (OpenGpSettings) -> OpenGpSettings) {
        viewModelScope.launch {
            settingsRepo.updateSettings(transform)
        }
    }

    fun updateControls(transform: (ControlsConfig) -> ControlsConfig) {
        viewModelScope.launch {
            settingsRepo.updateControls(transform)
        }
    }

    fun addControlBinding(device: DeviceKind, control: CabinetControl, inputLabel: String) {
        val clean = inputLabel.trim()
        if (clean.isEmpty()) return
        updateControls { cfg ->
            val devMap = cfg.bindings[device]?.toMutableMap() ?: mutableMapOf()
            val list = devMap[control]?.toMutableList() ?: mutableListOf()
            if (!list.contains(clean)) list.add(clean)
            devMap[control] = list
            val all = cfg.bindings.toMutableMap()
            all[device] = devMap
            cfg.copy(bindings = all)
        }
    }

    fun removeControlBinding(device: DeviceKind, control: CabinetControl, index: Int) {
        updateControls { cfg ->
            val devMap = cfg.bindings[device]?.toMutableMap() ?: return@updateControls cfg
            val list = devMap[control]?.toMutableList() ?: return@updateControls cfg
            if (index in list.indices) list.removeAt(index)
            devMap[control] = list
            val all = cfg.bindings.toMutableMap()
            all[device] = devMap
            cfg.copy(bindings = all)
        }
    }

    fun restoreDefaultControls() {
        updateControls {
            ControlsConfig()
        }
        postNotice("Restored default controls", NoticeKind.Info)
    }

    fun selectHeldCard(gameId: String, cardName: String) {
        viewModelScope.launch {
            settingsRepo.updateSettings { s ->
                val map = s.heldCards.toMutableMap()
                map[gameId] = cardName
                s.copy(heldCards = map)
            }
            refreshCardsAndGhosts(gameId, cardName)
        }
    }

    fun createNewBlankCard(gameId: String, createFileImmediately: Boolean = false) {
        viewModelScope.launch {
            val name = cardRepo.unusedName(gameId)
            if (createFileImmediately) {
                cardRepo.dispenseCardFile(gameId, name)
            }
            settingsRepo.updateSettings { s ->
                val map = s.heldCards.toMutableMap()
                map[gameId] = name
                s.copy(heldCards = map)
            }
            refreshCardsAndGhosts(gameId, name)
            postNotice(
                if (createFileImmediately) "Created and selected \"$name\""
                else "Selected blank \"$name\" — will dispense on first game start",
                NoticeKind.Info
            )
        }
    }

    fun dispenseCardNow(gameId: String, name: String) {
        viewModelScope.launch {
            if (cardRepo.dispenseCardFile(gameId, name)) {
                refreshCardsAndGhosts(gameId, name)
                postNotice("Formatted Sanwa CRP-1231LR tracks for \"$name\"", NoticeKind.Info)
            }
        }
    }

    fun renameCard(gameId: String, oldName: String, newName: String) {
        viewModelScope.launch {
            if (cardRepo.renameCard(gameId, oldName, newName)) {
                val held = uiState.value.settings.heldCards[gameId]
                if (held == oldName) {
                    settingsRepo.updateSettings { s ->
                        val map = s.heldCards.toMutableMap()
                        map[gameId] = newName
                        s.copy(heldCards = map)
                    }
                }
                refreshCardsAndGhosts(gameId, if (held == oldName) newName else held.orEmpty())
                postNotice("Renamed card to \"$newName\"", NoticeKind.Info)
            } else {
                postNotice("Could not rename card (name invalid or already exists)", NoticeKind.Problem)
            }
        }
    }

    fun deleteCard(gameId: String, name: String) {
        viewModelScope.launch {
            cardRepo.deleteCard(gameId, name)
            val held = uiState.value.settings.heldCards[gameId]
            if (held == name) {
                settingsRepo.updateSettings { s ->
                    val map = s.heldCards.toMutableMap()
                    map[gameId] = ""
                    s.copy(heldCards = map)
                }
            }
            refreshCardsAndGhosts(gameId, if (held == name) "" else held.orEmpty())
            postNotice("Deleted \"$name\"", NoticeKind.Info)
        }
    }

    fun importCard(gameId: String, uri: Uri, displayName: String) {
        viewModelScope.launch {
            cardRepo.importCard(gameId, uri, displayName)
                .onSuccess { savedName ->
                    selectHeldCard(gameId, savedName)
                    postNotice("Imported Mario Card \"$savedName\"", NoticeKind.Info)
                }
                .onFailure {
                    postNotice(it.message ?: "Failed to import card", NoticeKind.Problem)
                }
        }
    }

    fun exportCard(gameId: String, name: String, destinationUri: Uri) {
        viewModelScope.launch {
            cardRepo.exportCard(gameId, name, destinationUri)
                .onSuccess { postNotice("Exported \"$name.bin\"", NoticeKind.Info) }
                .onFailure { postNotice(it.message ?: "Export failed", NoticeKind.Problem) }
        }
    }

    fun importGhost(gameId: String, uri: Uri, displayName: String) {
        viewModelScope.launch {
            ghostRepo.importGhost(gameId, uri, displayName)
                .onSuccess {
                    refreshCardsAndGhosts(gameId, uiState.value.heldCardName)
                    postNotice("Imported ghost for ${it.courseName} (${it.formattedTime})", NoticeKind.Info)
                }
                .onFailure { postNotice(it.message ?: "Ghost import failed", NoticeKind.Problem) }
        }
    }

    fun exportGhost(gameId: String, fileName: String, destinationUri: Uri) {
        viewModelScope.launch {
            ghostRepo.exportGhost(gameId, fileName, destinationUri)
                .onSuccess { postNotice("Exported ghost \"$fileName\"", NoticeKind.Info) }
                .onFailure { postNotice(it.message ?: "Ghost export failed", NoticeKind.Problem) }
        }
    }

    fun deleteGhost(gameId: String, fileName: String) {
        viewModelScope.launch {
            ghostRepo.deleteGhost(gameId, fileName)
            refreshCardsAndGhosts(gameId, uiState.value.heldCardName)
            postNotice("Deleted ghost \"$fileName\"", NoticeKind.Info)
        }
    }

    // Runtime & Cabinet Controls
    fun startGameRuntime(gameId: String, testMenuMode: Boolean = false) {
        selectedGameId.value = gameId
        val game = GameCatalog.gameById(gameId)
        val settings = uiState.value.settings
        val hasVerified = uiState.value.registeredImages[gameId]?.verified == true
        runtimeEngine.start(game, settings, hasVerified, testMenuMode)
        if (settings.firstRunHint) {
            postNotice("Tip: Insert a coin or enable Free Play, steer and press Gas to race!", NoticeKind.Info)
            updateSettings { it.copy(firstRunHint = false) }
        }
    }

    fun stopGameRuntime() {
        runtimeEngine.stop()
    }

    fun setRuntimePaused(paused: Boolean) {
        runtimeEngine.setPaused(paused)
    }

    fun toggleProfilerOverlay() {
        profilerOverlay.value = !profilerOverlay.value
    }

    fun updateRuntimeAnalog(steer: Float, gas: Float, brake: Float) {
        runtimeEngine.updateControls(steer, gas, brake)
    }

    fun runtimeInsertCoin() {
        runtimeEngine.insertCoin(uiState.value.settings.volume)
    }

    fun runtimePressStart() {
        val s = uiState.value.settings
        val c = uiState.value.controls
        runtimeEngine.pressStart(s.volume, c.forceFeedbackPercent)
    }

    fun runtimePressItem() {
        val s = uiState.value.settings
        val c = uiState.value.controls
        runtimeEngine.pressItem(s.volume, c.forceFeedbackPercent)
    }

    fun runtimePressCancel() {
        val s = uiState.value.settings
        runtimeEngine.pressCancel(s.brakeGoesBack, s.volume)
    }

    fun runtimePressService() {
        runtimeEngine.pressService(uiState.value.settings.volume)
    }

    fun runtimeCycleCharacter(delta: Int) = runtimeEngine.cycleCharacter(delta)
    fun runtimeCycleCourse(delta: Int) = runtimeEngine.cycleCourse(delta)
    fun runtimeOpenTestMenu() = runtimeEngine.openTestMenu()

    fun runtimeFinishTimeAttack() {
        runtimeEngine.completeTimeAttackLapDemo { courseNum, charId, timeMs ->
            onTimeAttackFinished(courseNum, charId, timeMs)
        }
    }

    private fun onTimeAttackFinished(courseNum: Int, charId: Int, timeMs: Long) {
        val game = uiState.value.selectedGame
        viewModelScope.launch {
            ghostRepo.saveRecordedRun(game.id, courseNum, charId, timeMs, frameCount = 720)
            val held = uiState.value.heldCardName
            if (held.isNotBlank()) {
                cardRepo.dispenseCardFile(game.id, held)
            }
            refreshCardsAndGhosts(game.id, held)
        }
    }

    fun exportSettingsTomlPreview(): String = settingsRepo.exportSettingsToml(uiState.value.settings)

    fun postNotice(text: String, kind: NoticeKind = NoticeKind.Info) {
        val id = noticeSeq++
        notices.value = (notices.value + NoticeMessage(id, text, kind)).takeLast(3)
        viewModelScope.launch {
            delay(4500L)
            notices.value = notices.value.filterNot { it.id == id }
        }
    }

    private fun refreshCardsAndGhosts(gameId: String, heldName: String) {
        viewModelScope.launch {
            cardsFlow.value = cardRepo.listCards(gameId, heldName, inserted = runtimeEngine.state.value.running)
            ghostsFlow.value = ghostRepo.listGhosts(gameId)
        }
    }

    override fun onCleared() {
        super.onCleared()
        runtimeEngine.stop()
        linkManager.stop()
    }

    private data class BaseData(
        val gameId: String,
        val settings: OpenGpSettings,
        val controls: ControlsConfig,
        val images: Map<String, RegisteredGameImage>,
        val inspection: DiscInspectionResult?
    )

    private data class DynamicData(
        val inspecting: Boolean,
        val cards: List<MarioCardInfo>,
        val ghosts: List<GhostRunInfo>,
        val overlay: Boolean
    )
}
