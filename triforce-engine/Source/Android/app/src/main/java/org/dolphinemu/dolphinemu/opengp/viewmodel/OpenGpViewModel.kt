package org.dolphinemu.dolphinemu.opengp.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.dolphinemu.dolphinemu.NativeLibrary
import org.dolphinemu.dolphinemu.features.settings.model.BooleanSetting
import org.dolphinemu.dolphinemu.opengp.bridge.DolphinTriforceBridge
import org.dolphinemu.dolphinemu.opengp.data.CardFolderRepository
import org.dolphinemu.dolphinemu.opengp.data.DiscVerifier
import org.dolphinemu.dolphinemu.opengp.data.SettingsRepository
import org.dolphinemu.dolphinemu.opengp.model.ArcadeGameDef
import org.dolphinemu.dolphinemu.opengp.model.ControlsConfig
import org.dolphinemu.dolphinemu.opengp.model.DiscInspectionResult
import org.dolphinemu.dolphinemu.opengp.model.GameCatalog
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

    private val selectedGameId = MutableStateFlow("GGPE02")
    private val lastInspection = MutableStateFlow<DiscInspectionResult?>(null)
    private val isInspectingDisc = MutableStateFlow(false)
    private val segabootStatus = MutableStateFlow(DolphinTriforceBridge.inspectSegabootStatus(application))
    private val isImportingSegaboot = MutableStateFlow(false)
    private val cardsFlow = MutableStateFlow<List<MarioCardInfo>>(emptyList())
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
        cardsFlow
    ) { inspecting, bios, importingBios, cards ->
        StorageData(inspecting, bios, importingBios, cards)
    }

    val uiState: StateFlow<OpenGpUiState> = combine(
        baseDataFlow,
        storageDataFlow,
        showFpsOverlay,
        notices
    ) { base, storage, fps, noticeList ->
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
            showFpsOverlay = fps,
            notices = noticeList
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OpenGpUiState())

    @OptIn(FlowPreview::class)
    private fun observeReactiveSync() {
        // Refresh card list only when active game or held card changes
        viewModelScope.launch {
            combine(
                selectedGameId,
                settingsRepo.settingsFlow.map { it.heldCards }
            ) { gid, heldMap ->
                gid to heldMap[gid].orEmpty()
            }.distinctUntilChanged().collect { (gid, held) ->
                refreshCards(gid, held)
            }
        }

        // Write Dolphin INI only when Dolphin-relevant settings change (debounced for sliders)
        viewModelScope.launch {
            combine(
                settingsRepo.settingsFlow,
                settingsRepo.controlsFlow,
                showFpsOverlay
            ) { s, c, fps ->
                DolphinSyncSnapshot(
                    aspect = s.aspect,
                    fullscreen = s.fullscreen,
                    internalResolutionScale = s.internalResolutionScale,
                    vsync = s.vsync,
                    graphicsApi = s.graphicsApi,
                    volume = s.volume,
                    bypassCameraCheck = s.bypassCameraCheck,
                    useDolphinOverlay = c.useDolphinOverlay,
                    rumbleEnabled = c.forceFeedbackPercent > 0,
                    showFpsOverlay = fps,
                    settings = s,
                    controls = c
                )
            }.distinctUntilChanged { old, new ->
                old.aspect == new.aspect &&
                    old.fullscreen == new.fullscreen &&
                    old.internalResolutionScale == new.internalResolutionScale &&
                    old.vsync == new.vsync &&
                    old.graphicsApi == new.graphicsApi &&
                    old.volume == new.volume &&
                    old.bypassCameraCheck == new.bypassCameraCheck &&
                    old.useDolphinOverlay == new.useDolphinOverlay &&
                    old.rumbleEnabled == new.rumbleEnabled &&
                    old.showFpsOverlay == new.showFpsOverlay
            }.debounce(120L).collect { snap ->
                DolphinTriforceBridge.applySettingsToDolphin(snap.settings, snap.controls, snap.showFpsOverlay)
            }
        }
    }

    init {
        observeReactiveSync()
    }

    fun onDolphinDirectoriesReady() {
        val app = getApplication<Application>()
        segabootStatus.value = DolphinTriforceBridge.inspectSegabootStatus(app)
        val snapshot = uiState.value
        DolphinTriforceBridge.applySettingsToDolphin(snapshot.settings, snapshot.controls, snapshot.showFpsOverlay)
        DolphinTriforceBridge.ensureTriforceControllerBindings()
        refreshCardsAfterResume()
    }

    fun refreshCardsAfterResume() {
        viewModelScope.launch {
            val gid = selectedGameId.value
            val currentHeld = uiState.value.settings.heldCards[gid].orEmpty()
            var nextHeld = currentHeld
            if (NativeLibrary.IsUninitialized()) {
                val autoSaved = cardRepo.syncSlotBackToOwner(gid)
                if (autoSaved != null) {
                    nextHeld = autoSaved
                    settingsRepo.updateSettings { s ->
                        val map = s.heldCards.toMutableMap()
                        map[gid] = autoSaved
                        s.copy(heldCards = map)
                    }
                    postNotice("Saved new Mario Card \"$autoSaved\"", NoticeKind.Info)
                }
            }
            refreshCards(gid, nextHeld)
        }
    }

    suspend fun syncAndApplyCardForReboot() {
        val gid = selectedGameId.value
        val desiredHeld = uiState.value.settings.heldCards[gid].orEmpty()
        cardRepo.switchActiveCard(gid, desiredHeld, allowSyncOldBack = true)
        refreshCards(gid, desiredHeld)
    }

    fun syncCardBackAfterExitBlockingSafe() {
        val gid = selectedGameId.value
        runCatching {
            cardRepo.syncSlotBackToOwnerBlocking(gid)
        }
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
        cardRepo.switchActiveCardBlocking(gameId, held, allowSyncOldBack = true)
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
            if (NativeLibrary.IsUninitialized()) {
                // Atomically flush old slot owner FIRST, then copy chosen card BEFORE updating settingsFlow
                cardRepo.switchActiveCard(gameId, cardName, allowSyncOldBack = true)
            }
            settingsRepo.updateSettings { s ->
                val map = s.heldCards.toMutableMap()
                map[gameId] = cardName
                s.copy(heldCards = map)
            }
            refreshCards(gameId, cardName)
        }
    }

    fun createNewBlankCard(gameId: String, createFileImmediately: Boolean = false) {
        viewModelScope.launch {
            val name = cardRepo.unusedName(gameId)
            if (createFileImmediately) {
                cardRepo.dispenseCardFile(gameId, name, overwrite = true)
            }
            if (NativeLibrary.IsUninitialized()) {
                // Flush old card into its true owner FIRST, then load new card (or clear slot if blank-pending)
                cardRepo.switchActiveCard(gameId, name, allowSyncOldBack = true)
            }
            settingsRepo.updateSettings { s ->
                val map = s.heldCards.toMutableMap()
                map[gameId] = name
                s.copy(heldCards = map)
            }
            refreshCards(gameId, name)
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
                if (NativeLibrary.IsUninitialized() && uiState.value.settings.heldCards[gameId] == name) {
                    cardRepo.switchActiveCard(gameId, name, allowSyncOldBack = false)
                }
                refreshCards(gameId, name)
                postNotice("Created card \"$name\"", NoticeKind.Info)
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
                refreshCards(gameId, if (held == oldName) newName else held.orEmpty())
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
            refreshCards(gameId, if (wasHeld) "" else held.orEmpty())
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
                .onSuccess { bytes ->
                    refreshCards(gameId, uiState.value.heldCardName)
                    postNotice("Exported \"$name.bin\" ($bytes bytes)", NoticeKind.Info)
                }
                .onFailure { postNotice(it.message ?: "Export failed", NoticeKind.Problem) }
        }
    }

    fun postNotice(text: String, kind: NoticeKind = NoticeKind.Info) {
        val id = noticeSeq++
        notices.value = (notices.value + NoticeMessage(id, text, kind)).takeLast(3)
        viewModelScope.launch {
            delay(4500L)
            notices.value = notices.value.filterNot { it.id == id }
        }
    }

    private fun refreshCards(gameId: String, heldName: String) {
        viewModelScope.launch {
            // Never call syncCardBackFromDolphin(heldName) here - only list cards safely.
            cardsFlow.value = cardRepo.listCards(gameId, heldName, inserted = false)
        }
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
        val cards: List<MarioCardInfo>
    )

    private data class DolphinSyncSnapshot(
        val aspect: org.dolphinemu.dolphinemu.opengp.model.AspectRatio,
        val fullscreen: Boolean,
        val internalResolutionScale: Int,
        val vsync: Boolean,
        val graphicsApi: org.dolphinemu.dolphinemu.opengp.model.GraphicsApi,
        val volume: Int,
        val bypassCameraCheck: Boolean,
        val useDolphinOverlay: Boolean,
        val rumbleEnabled: Boolean,
        val showFpsOverlay: Boolean,
        val settings: OpenGpSettings,
        val controls: ControlsConfig
    )
}
