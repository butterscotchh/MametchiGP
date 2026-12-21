package org.dolphinemu.dolphinemu.opengp.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.dolphinemu.dolphinemu.opengp.model.AspectRatio
import org.dolphinemu.dolphinemu.opengp.model.CabinetControl
import org.dolphinemu.dolphinemu.opengp.model.CameraSource
import org.dolphinemu.dolphinemu.opengp.model.ControlsConfig
import org.dolphinemu.dolphinemu.opengp.model.DeviceKind
import org.dolphinemu.dolphinemu.opengp.model.GhostChoice
import org.dolphinemu.dolphinemu.opengp.model.GraphicsApi
import org.dolphinemu.dolphinemu.opengp.model.OpenGpSettings
import org.dolphinemu.dolphinemu.opengp.model.TargetResolutionPresets
import org.dolphinemu.dolphinemu.opengp.model.OverlayButtonPlacement
import org.dolphinemu.dolphinemu.opengp.model.OverlayLayoutConfig
import org.dolphinemu.dolphinemu.opengp.model.RegisteredGameImage
import org.json.JSONArray
import org.json.JSONObject

private val Context.openGpDataStore by preferencesDataStore(name = "opengp_prefs")

class SettingsRepository(private val context: Context) {
    private val settingsKey = stringPreferencesKey("settings_json")
    private val controlsKey = stringPreferencesKey("controls_json")
    private val imagesKey = stringPreferencesKey("images_json")

    val settingsFlow: Flow<OpenGpSettings> = context.openGpDataStore.data.map { prefs ->
        decodeSettings(prefs[settingsKey])
    }

    val controlsFlow: Flow<ControlsConfig> = context.openGpDataStore.data.map { prefs ->
        decodeControls(prefs[controlsKey])
    }

    val imagesFlow: Flow<Map<String, RegisteredGameImage>> = context.openGpDataStore.data.map { prefs ->
        decodeImages(prefs[imagesKey])
    }

    suspend fun updateSettings(transform: (OpenGpSettings) -> OpenGpSettings) {
        context.openGpDataStore.edit { prefs ->
            val updated = transform(decodeSettings(prefs[settingsKey]))
            prefs[settingsKey] = encodeSettings(updated)
        }
    }

    suspend fun updateControls(transform: (ControlsConfig) -> ControlsConfig) {
        context.openGpDataStore.edit { prefs ->
            val updated = transform(decodeControls(prefs[controlsKey]))
            prefs[controlsKey] = encodeControls(updated)
        }
    }

    suspend fun registerGameImage(image: RegisteredGameImage) {
        context.openGpDataStore.edit { prefs ->
            val current = decodeImages(prefs[imagesKey]).toMutableMap()
            current[image.gameId] = image
            prefs[imagesKey] = encodeImages(current)
        }
    }

    suspend fun removeGameImage(gameId: String) {
        context.openGpDataStore.edit { prefs ->
            val current = decodeImages(prefs[imagesKey]).toMutableMap()
            current.remove(gameId)
            prefs[imagesKey] = encodeImages(current)
        }
    }

    fun exportSettingsToml(s: OpenGpSettings): String = buildString {
        appendLine("# MametchiGP settings (Dolphin Triforce Offline)")
        appendLine("[video]")
        appendLine("fullscreen = ${s.fullscreen}")
        appendLine("resolution_preset = \"${s.resolutionPreset}\"")
        appendLine("aspect = \"${s.aspect.wireName}\"")
        appendLine("internal_resolution = ${s.internalResolutionScale}")
        appendLine("vsync = ${s.vsync}")
        appendLine("even_pacing = ${s.evenPacing}")
        appendLine("graphics_api = \"${s.graphicsApi.wireName}\"")
        appendLine()
        appendLine("[audio]")
        appendLine("volume = ${s.volume}")
        appendLine()
        appendLine("[game]")
        appendLine("free_play = ${s.freePlay}")
        appendLine("pause_in_menu = ${s.pauseInMenu}")
        appendLine("pause_in_background = ${s.pauseInBackground}")
        appendLine("brake_goes_back = ${s.brakeGoesBack}")
        appendLine("card_ggpe02 = \"${s.heldCards["GGPE02"] ?: ""}\"")
        appendLine("card_ggpe01 = \"${s.heldCards["GGPE01"] ?: ""}\"")
        appendLine("first_run_hint = ${s.firstRunHint}")
        appendLine()
        appendLine("[camera]")
        appendLine("source = \"${s.camera.wireName}\"")
        appendLine("facing = \"${s.cameraFacing}\"")
        appendLine("bypass_camera_check = ${s.bypassCameraCheck}")
        appendLine()
        appendLine("[time_attack]")
        appendLine("ghost = \"${s.ghost.wireName}\"")
        appendLine()
        appendLine("[link]")
        appendLine("cabinet = ${s.cabinet}")
        appendLine("lan = ${s.lan}")
        appendLine("port = ${s.linkPort}")
    }

    private fun encodeSettings(s: OpenGpSettings): String {
        val obj = JSONObject()
        obj.put("fullscreen", s.fullscreen)
        obj.put("resolutionPreset", s.resolutionPreset)
        obj.put("aspect", s.aspect.wireName)
        obj.put("internalResolutionScale", s.internalResolutionScale)
        obj.put("vsync", s.vsync)
        obj.put("evenPacing", s.evenPacing)
        obj.put("graphicsApi", s.graphicsApi.wireName)
        obj.put("volume", s.volume)
        obj.put("freePlay", s.freePlay)
        obj.put("pauseInMenu", s.pauseInMenu)
        obj.put("pauseInBackground", s.pauseInBackground)
        obj.put("brakeGoesBack", s.brakeGoesBack)
        obj.put("firstRunHint", s.firstRunHint)
        obj.put("camera", s.camera.wireName)
        obj.put("cameraFacing", s.cameraFacing)
        obj.put("bypassCameraCheck", s.bypassCameraCheck)
        obj.put("ghost", s.ghost.wireName)
        obj.put("cabinet", s.cabinet)
        obj.put("lan", s.lan)
        obj.put("linkPort", s.linkPort)
        val cards = JSONObject()
        s.heldCards.forEach { (k, v) -> cards.put(k, v) }
        obj.put("heldCards", cards)
        return obj.toString()
    }

    private fun decodeSettings(raw: String?): OpenGpSettings {
        if (raw.isNullOrBlank()) return OpenGpSettings()
        return try {
            val obj = JSONObject(raw)
            val cardsObj = obj.optJSONObject("heldCards")
            val heldCards = mutableMapOf<String, String>()
            if (cardsObj != null) {
                cardsObj.keys().forEach { key ->
                    heldCards[key] = cardsObj.optString(key, "")
                }
            }
            OpenGpSettings(
                fullscreen = obj.optBoolean("fullscreen", true),
                resolutionPreset = TargetResolutionPresets.normalize(obj.optString("resolutionPreset", "Native")),
                aspect = AspectRatio.fromWire(obj.optString("aspect", "stretch")),
                internalResolutionScale = obj.optInt("internalResolutionScale", 0).coerceIn(0, 8),
                vsync = obj.optBoolean("vsync", true),
                evenPacing = obj.optBoolean("evenPacing", false),
                graphicsApi = GraphicsApi.fromWire(obj.optString("graphicsApi", "vulkan")),
                volume = obj.optInt("volume", 100).coerceIn(0, 100),
                freePlay = obj.optBoolean("freePlay", false),
                pauseInMenu = obj.optBoolean("pauseInMenu", true),
                pauseInBackground = obj.optBoolean("pauseInBackground", true),
                brakeGoesBack = obj.optBoolean("brakeGoesBack", true),
                heldCards = heldCards,
                firstRunHint = obj.optBoolean("firstRunHint", true),
                camera = CameraSource.fromWire(obj.optString("camera", "off")),
                cameraFacing = obj.optString("cameraFacing", "Front"),
                bypassCameraCheck = obj.optBoolean("bypassCameraCheck", true),
                ghost = GhostChoice.fromWire(obj.optString("ghost", "staff")),
                cabinet = obj.optInt("cabinet", 0).coerceIn(0, 4),
                lan = obj.optBoolean("lan", false),
                linkPort = obj.optInt("linkPort", 28500).coerceIn(1024, 65000)
            )
        } catch (_: Exception) {
            OpenGpSettings()
        }
    }

    private fun encodeControls(c: ControlsConfig): String {
        val obj = JSONObject()
        obj.put("activeDevice", c.activeDevice.name)
        obj.put("gyroSteeringEnabled", c.gyroSteeringEnabled)
        obj.put("steerSpeed", c.steerSpeed.toDouble())
        obj.put("gamepadDeadzonePercent", c.gamepadDeadzonePercent)
        obj.put("forceFeedbackPercent", c.forceFeedbackPercent)
        obj.put("backgroundInput", c.backgroundInput)
        obj.put("useDolphinOverlay", c.useDolphinOverlay)
        val layoutObj = JSONObject()
        layoutObj.put("opacity", c.overlayLayout.opacity.toDouble())
        layoutObj.put("globalScale", c.overlayLayout.globalScale.toDouble())
        val buttonsObj = JSONObject()
        c.overlayLayout.buttons.forEach { (id, placement) ->
            val pObj = JSONObject()
            pObj.put("x", placement.offsetXFraction.toDouble())
            pObj.put("y", placement.offsetYFraction.toDouble())
            pObj.put("s", placement.scale.toDouble())
            if (placement.opacity != null) {
                pObj.put("a", placement.opacity.toDouble())
            }
            buttonsObj.put(id, pObj)
        }
        layoutObj.put("buttons", buttonsObj)
        obj.put("overlayLayout", layoutObj)
        val devicesObj = JSONObject()
        c.bindings.forEach { (kind, controlMap) ->
            val ctrlObj = JSONObject()
            controlMap.forEach { (ctrl, list) ->
                val arr = JSONArray()
                list.forEach { arr.put(it) }
                ctrlObj.put(ctrl.key, arr)
            }
            devicesObj.put(kind.name, ctrlObj)
        }
        obj.put("bindings", devicesObj)
        return obj.toString()
    }

    private fun decodeControls(raw: String?): ControlsConfig {
        if (raw.isNullOrBlank()) return ControlsConfig()
        return try {
            val obj = JSONObject(raw)
            val defaults = ControlsConfig.defaultBindings().toMutableMap()
            val devicesObj = obj.optJSONObject("bindings")
            if (devicesObj != null) {
                DeviceKind.entries.forEach { kind ->
                    val ctrlObj = devicesObj.optJSONObject(kind.name)
                    if (ctrlObj != null) {
                        val map = defaults[kind]?.toMutableMap() ?: mutableMapOf()
                        CabinetControl.entries.forEach { ctrl ->
                            if (ctrlObj.has(ctrl.key)) {
                                val arr = ctrlObj.optJSONArray(ctrl.key)
                                val list = mutableListOf<String>()
                                if (arr != null) {
                                    for (i in 0 until arr.length()) {
                                        list.add(arr.optString(i))
                                    }
                                }
                                map[ctrl] = list
                            }
                        }
                        defaults[kind] = map
                    }
                }
            }
            val layoutObj = obj.optJSONObject("overlayLayout")
            val parsedButtons = mutableMapOf<String, OverlayButtonPlacement>()
            val buttonsObj = layoutObj?.optJSONObject("buttons")
            if (buttonsObj != null) {
                buttonsObj.keys().forEach { id ->
                    val pObj = buttonsObj.optJSONObject(id) ?: return@forEach
                    parsedButtons[id] = OverlayButtonPlacement(
                        offsetXFraction = pObj.optDouble("x", 0.0).toFloat().coerceIn(-0.85f, 0.85f),
                        offsetYFraction = pObj.optDouble("y", 0.0).toFloat().coerceIn(-0.85f, 0.85f),
                        scale = pObj.optDouble("s", 1.0).toFloat().coerceIn(0.6f, 1.5f),
                        opacity = if (pObj.has("a")) pObj.optDouble("a", 0.72).toFloat().coerceIn(0.15f, 1.0f) else null
                    )
                }
            }
            val overlayLayout = if (layoutObj != null) {
                OverlayLayoutConfig(
                    opacity = layoutObj.optDouble("opacity", 0.72).toFloat().coerceIn(0.15f, 1.0f),
                    globalScale = layoutObj.optDouble("globalScale", 1.0).toFloat().coerceIn(0.65f, 1.45f),
                    buttons = parsedButtons
                )
            } else {
                OverlayLayoutConfig()
            }
            ControlsConfig(
                activeDevice = DeviceKind.entries.firstOrNull { it.name == obj.optString("activeDevice") }
                    ?: DeviceKind.Touch,
                gyroSteeringEnabled = obj.optBoolean("gyroSteeringEnabled", false),
                steerSpeed = obj.optDouble("steerSpeed", 3.0).toFloat().coerceIn(0.5f, 10.0f),
                gamepadDeadzonePercent = obj.optInt("gamepadDeadzonePercent", 12).coerceIn(0, 50),
                forceFeedbackPercent = obj.optInt("forceFeedbackPercent", 100).coerceIn(0, 200),
                backgroundInput = obj.optBoolean("backgroundInput", false),
                useDolphinOverlay = obj.optBoolean("useDolphinOverlay", false),
                overlayLayout = overlayLayout,
                bindings = defaults
            )
        } catch (_: Exception) {
            ControlsConfig()
        }
    }

    private fun encodeImages(map: Map<String, RegisteredGameImage>): String {
        val arr = JSONArray()
        map.values.forEach { img ->
            val o = JSONObject()
            o.put("gameId", img.gameId)
            o.put("displayName", img.displayName)
            o.put("uriString", img.uriString)
            o.put("fileSizeBytes", img.fileSizeBytes)
            o.put("isChd", img.isChd)
            o.put("dolSha1", img.dolSha1)
            o.put("verified", img.verified)
            o.put("statusMessage", img.statusMessage)
            o.put("updatedAtEpochMs", img.updatedAtEpochMs)
            arr.put(o)
        }
        return arr.toString()
    }

    private fun decodeImages(raw: String?): Map<String, RegisteredGameImage> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val arr = JSONArray(raw)
            val result = mutableMapOf<String, RegisteredGameImage>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val gameId = o.optString("gameId")
                if (gameId.isNotBlank()) {
                    result[gameId] = RegisteredGameImage(
                        gameId = gameId,
                        displayName = o.optString("displayName"),
                        uriString = o.optString("uriString"),
                        fileSizeBytes = o.optLong("fileSizeBytes"),
                        isChd = o.optBoolean("isChd"),
                        dolSha1 = o.optString("dolSha1"),
                        verified = o.optBoolean("verified"),
                        statusMessage = o.optString("statusMessage"),
                        updatedAtEpochMs = o.optLong("updatedAtEpochMs")
                    )
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }
}
