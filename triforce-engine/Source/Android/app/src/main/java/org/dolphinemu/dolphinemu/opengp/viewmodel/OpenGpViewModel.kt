package org.dolphinemu.dolphinemu.opengp.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.dolphinemu.dolphinemu.NativeLibrary
import org.dolphinemu.dolphinemu.features.settings.model.BooleanSetting
import org.dolphinemu.dolphinemu.opengp.bridge.DolphinTriforceBridge
import org.dolphinemu.dolphinemu.opengp.data.CardFolderRepository
import org.dolphinemu.dolphinemu.opengp.data.DiscVerifier
import org.dolphinemu.dolphinemu.opengp.data.GhostRepository
import org.dolphinemu.dolphinemu.opengp.data.LanLinkManager
import org.dolphinemu.dolphinemu.opengp.data.SettingsRepository
import org.dolphinemu.dolphinemu.opengp.model.ArcadeGameDef
import org.dolphinemu.dolphinemu.opengp.model.CabinetControl
import org.dolphinemu.dolphinemu.opengp.model.ControlsConfig
import org.dolphinemu.dolphinemu.opengp.model.DeviceKind
import org.dolphinemu.dolphinemu.opengp.model.DiscInspectionResult
import org.dolphinemu.dolphinemu.opengp.model.GameCatalog
import org.dolphinemu.dolphinemu.opengp.model.GhostRunInfo
import org.dolphinemu.dolphinemu.opengp.model.LinkStatus
import org.dolphinemu.dolphinemu.opengp.model.MarioCardInfo
import org.dolphinemu.dolphinemu.opengp.model.NoticeKind
import org.dolphinemu.dolphinemu.opengp.model.NoticeMessage
import org.dolphinemu.dolphinemu.opengp.model.OpenGpSettings
import org.dolphinemu.dolphinemu.opengp.model.RegisteredGameImage
import org.dolphinemu.dolphinemu.opengp.model.SegabootStatus
import org.dolphinemu.dolphinemu.utils.DirectoryInitialization

data class OpenGpUiState(
    val selectedGameId: String = "GGPE02",
    val settings: OpenGpSettings = OpenGpSettings(),
    val controls: ControlsConfig = ControlsConfig(),
    val registeredImages: Map<String, RegisteredGameImage> = emptyMap(),
    val lastInspection: DiscInspectionResult? = null,
    val isInspectingDisc: Boolean = false,
    val segabootStatus: SegabootStatus = SegabootStatus(),
    val isImportingSegaboot: Boolean = false,
    val cards: List<MarioCardInfo> = emptyList(),
    val ghosts: List<GhostRunInfo> = emptyList(),
    val linkStatus: LinkStatus = LinkStatus(),
    val showFpsOverlay: Boolean = false,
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

    private val selectedGameId = MutableStateFlow("GGPE02")
    private val lastInspection = MutableStateFlow<DiscInspectionResult?>(null)
    private val isInspectingDisc = MutableStateFlow(false)
    private val segabootStatus = MutableStateFlow(DolphinTriforceBridge.inspectSegabootStatus(application))
    private val isImportingSegaboot = MutableStateFlow(false)
    private val cardsFlow = MutableStateFlow<List<MarioCardInfo>>(emptyList())
    private val ghostsFlow = MutableStateFlow<List<GhostRunInfo>>(emptyList())
    private val showFpsOverlay = MutableStateFlow(
        if (DirectoryInitialization.areDolphinDirectoriesReady()) BooleanSetting.GFX_SHOW_FPS.boolean else false
    )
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

    private val storageDataFlow = combine(
        isInspectingDisc,
        segabootStatus,
        isImportingSegaboot,
        cardsFlow,
        ghostsFlow
    ) { inspecting, bios, importingBios, cards, ghosts ->
        StorageData(inspecting, bios, importingBios, cards, ghosts)
    }

    val uiState: StateFlow<OpenGpUiState> = combine(
        baseDataFlow,
        storageDataFlow,
        linkManager.status,
        showFpsOverlay,
        notices
    ) { base, storage, link, fps, noticeList ->
        OpenGpUiState(
            selectedGameId = base.gameId,
            settings = base.settings,
            controls = base.controls,
            registeredImages = base.images,
            lastInspection = base.inspection,
            isInspectingDisc = storage.inspecting,
            segabootStatus = storage.bios,
            isImportingSegaboot = storage.importingBios,
            cards = storage.cards,
            ghosts = storage.ghosts,
            linkStatus = link,
            showFpsOverlay = fps,
            notices = noticeList
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OpenGpUiState())

    init {
        viewModelScope.launch {
            combine(settingsRepo.settingsFlow, settingsRepo.controlsFlow, showFpsOverlay) { s, c, fps ->
                Triple(s, c, fps)
            }.collect { (s, c, fps) ->
                refreshCardsAndGhosts(selectedGameId.value, s.heldCards[selectedGameId.value].orEmpty())
                DolphinTriforceBridge.applySettingsToDolphin(s, c, fps)
                if (s.cabinet in 1..4) {
                    linkManager.start(s.cabinet, s.lan, s.linkPort, selectedGameId.value)
                } else {
                    linkManager.stop()
                }
            }
        }
        viewModelScope.launch {
            selectedGameId.collect { gid ->
                val s = uiState.value.settings
                val held = s.heldCards[gid].orEmpty()
                refreshCardsAndGhosts(gid, held)
                if (s.cabinet in 1..4) {
                    linkManager.start(s.cabinet, s.lan, s.linkPort, gid)
                }
            }
        }
    }

    fun onDolphinDirectoriesReady() {
        val app = getApplication<Application>()
        segabootStatus.value = DolphinTriforceBridge.inspectSegabootStatus(app)
        val snapshot = uiState.value
        DolphinTriforceBridge.applySettingsToDolphin(snapshot.settings, snapshot.controls, snapshot.showFpsOverlay)
        DolphinTriforceBridge.ensureTriforceControllerBindings()
        refreshCardsAndGhosts(snapshot.selectedGameId, snapshot.heldCardName)
    }

    fun refreshSegabootStatus() {
        segabootStatus.value = DolphinTriforceBridge.inspectSegabootStatus(getApplication())
    }

    fun selectGame(gameId: String) {
        selectedGameId.value = gameId
    }

    fun importSegaboot(uri: Uri) {
        viewModelScope.launch {
            isImportingSegaboot.value = true
            val result = DolphinTriforceBridge.importSegaboot(getApplication(), uri)
            isImportingSegaboot.value = false
            result.onSuccess { status ->
                segabootStatus.value = status
                postNotice("segaboot.gcm installed (${status.sizeBytes / 1024} KiB)", NoticeKind.Info)
            }.onFailure { err ->
                postNotice(err.message ?: "Failed to import segaboot.gcm", NoticeKind.Problem)
            }
        }
    }

    fun inspectAndAddDiscImage(uri: Uri) {
        viewModelScope.launch {
            isInspectingDisc.value = true
            val app = getApplication<Application>()
            runCatching {
                app.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val result = DiscVerifier.inspectUri(app, uri)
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
                postNotice(
                    "Verified ${GameCatalog.gameById(result.resolvedGameId).title}: ${result.displayName}",
                    NoticeKind.Info
                )
            } else {
                postNotice(result.message, NoticeKind.Problem)
            }
        }
    }

    fun removeRegisteredImage(gameId: String) {
        viewModelScope.launch {
            settingsRepo.removeGameImage(gameId)
            postNotice(
                "Removed disc image registration for ${GameCatalog.gameById(gameId).shortTitle}",
                NoticeKind.Info
            )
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
        updateControls { ControlsConfig() }
        postNotice("Restored default controls", NoticeKind.Info)
    }

    fun toggleFpsOverlay() {
        val next = !showFpsOverlay.value
        showFpsOverlay.value = next
        val snapshot = uiState.value
        DolphinTriforceBridge.applySettingsToDolphin(snapshot.settings, snapshot.controls, next)
    }

    fun launchInDolphin(
        activity: FragmentActivity,
        gameId: String,
        testMenuMode: Boolean = false
    ) {
        selectedGameId.value = gameId
        val snapshot = uiState.value
        val image = snapshot.registeredImages[gameId]
        if (image == null || !image.verified || image.uriString.isBlank()) {
            postNotice(
                "Verify a valid .iso, .gcm, or DVD .chd image for ${GameCatalog.gameById(gameId).shortTitle} first.",
                NoticeKind.Problem
            )
            return
        }
        val held = snapshot.settings.heldCards[gameId].orEmpty()
        cardRepo.syncActiveCardToDolphinBlocking(gameId, held)
        DolphinTriforceBridge.launchGame(
            activity = activity,
            gamePathOrUri = image.uriString,
            settings = snapshot.settings,
            controls = snapshot.controls,
            showFpsOverlay = snapshot.showFpsOverlay,
            testMenuMode = testMenuMode
        )
    }

    fun selectHeldCard(gameId: String, cardName: String) {
        viewModelScope.launch {
            settingsRepo.updateSettings { s ->
                val map = s.heldCards.toMutableMap()
                map[gameId] = cardName
                s.copy(heldCards = map)
            }
            cardRepo.syncActiveCardToDolphin(gameId, cardName)
            refreshCardsAndGhosts(gameId, cardName)
        }
    }

    fun createNewBlankCard(gameId: String, createFileImmediately: Boolean = false) {
        viewModelScope.launch {
            val name = cardRepo.unusedName(gameId)
            if (createFileImmediately) {
                cardRepo.dispenseCardFile(gameId, name, overwrite = true)
                cardRepo.syncActiveCardToDolphin(gameId, name)
            } else {
                cardRepo.syncActiveCardToDolphin(gameId, "")
            }
            settingsRepo.updateSettings { s ->
                val map = s.heldCards.toMutableMap()
                map[gameId] = name
                s.copy(heldCards = map)
            }
            refreshCardsAndGhosts(gameId, name)
            postNotice(
                if (createFileImmediately) "Created and selected \"$name\""
                else "Selected blank \"$name\"",
                NoticeKind.Info
            )
        }
    }

    fun dispenseCardNow(gameId: String, name: String) {
        viewModelScope.launch {
            if (cardRepo.dispenseCardFile(gameId, name, overwrite = true)) {
                if (uiState.value.settings.heldCards[gameId] == name) {
                    cardRepo.syncActiveCardToDolphin(gameId, name)
                }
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
                    cardRepo.syncActiveCardToDolphin(gameId, newName)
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
            val held = uiState.value.settings.heldCards[gameId]
            val wasHeld = held == name
            cardRepo.deleteCard(gameId, name, alsoRemoveDolphinSlot = wasHeld)
            if (wasHeld) {
                settingsRepo.updateSettings { s ->
                    val map = s.heldCards.toMutableMap()
                    map[gameId] = ""
                    s.copy(heldCards = map)
                }
            }
            refreshCardsAndGhosts(gameId, if (wasHeld) "" else held.orEmpty())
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
            if (NativeLibrary.IsUninitialized()) {
                cardRepo.syncCardBackFromDolphin(gameId, heldName)
            }
            cardsFlow.value = cardRepo.listCards(gameId, heldName, inserted = false)
            ghostsFlow.value = ghostRepo.listGhosts(gameId)
        }
    }

    override fun onCleared() {
        super.onCleared()
        linkManager.stop()
    }

    private data class BaseData(
        val gameId: String,
        val settings: OpenGpSettings,
        val controls: ControlsConfig,
        val images: Map<String, RegisteredGameImage>,
        val inspection: DiscInspectionResult?
    )

    private data class StorageData(
        val inspecting: Boolean,
        val bios: SegabootStatus,
        val importingBios: Boolean,
        val cards: List<MarioCardInfo>,
        val ghosts: List<GhostRunInfo>
    )
}
