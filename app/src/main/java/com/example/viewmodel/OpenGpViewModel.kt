package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CardFolderRepository
import com.example.data.DiscVerifier
import com.example.data.SettingsRepository
import com.example.model.ArcadeGameDef
import com.example.model.ControlsConfig
import com.example.model.DiscInspectionResult
import com.example.model.GameCatalog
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
    private val cardsFlow = MutableStateFlow<List<MarioCardInfo>>(emptyList())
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
        cardsFlow
    ) { inspecting, cards ->
        DynamicData(inspecting, cards)
    }

    val uiState: StateFlow<OpenGpUiState> = combine(
        baseDataFlow,
        dynamicFlow,
        notices
    ) { base, dyn, noticeList ->
        OpenGpUiState(
            selectedGameId = base.gameId,
            settings = base.settings,
            controls = base.controls,
            registeredImages = base.images,
            lastInspection = base.inspection,
            isInspectingDisc = dyn.inspecting,
            cards = dyn.cards,
            notices = noticeList
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OpenGpUiState())

    init {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { s ->
                refreshCards(selectedGameId.value, s.heldCards[selectedGameId.value].orEmpty())
            }
        }
        viewModelScope.launch {
            selectedGameId.collect { gid ->
                val held = uiState.value.settings.heldCards[gid].orEmpty()
                refreshCards(gid, held)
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

    fun selectHeldCard(gameId: String, cardName: String) {
        viewModelScope.launch {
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
            settingsRepo.updateSettings { s ->
                val map = s.heldCards.toMutableMap()
                map[gameId] = name
                s.copy(heldCards = map)
            }
            refreshCards(gameId, name)
            postNotice(
                if (createFileImmediately) "Created and selected \"$name\""
                else "Selected blank \"$name\" (creates on game start)",
                NoticeKind.Info
            )
        }
    }

    fun dispenseCardNow(gameId: String, name: String) {
        viewModelScope.launch {
            if (cardRepo.dispenseCardFile(gameId, name, overwrite = true)) {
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
            cardRepo.deleteCard(gameId, name)
            val held = uiState.value.settings.heldCards[gameId]
            if (held == name) {
                settingsRepo.updateSettings { s ->
                    val map = s.heldCards.toMutableMap()
                    map[gameId] = ""
                    s.copy(heldCards = map)
                }
            }
            refreshCards(gameId, if (held == name) "" else held.orEmpty())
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

    private data class DynamicData(
        val inspecting: Boolean,
        val cards: List<MarioCardInfo>
    )
}
