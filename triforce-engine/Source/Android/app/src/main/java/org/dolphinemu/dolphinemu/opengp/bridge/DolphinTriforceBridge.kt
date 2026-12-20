package org.dolphinemu.dolphinemu.opengp.bridge

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.SystemClock
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.dolphinemu.dolphinemu.NativeLibrary
import org.dolphinemu.dolphinemu.activities.EmulationActivity
import org.dolphinemu.dolphinemu.features.input.model.ControllerInterface
import org.dolphinemu.dolphinemu.features.input.model.InputOverrider
import org.dolphinemu.dolphinemu.features.input.model.MappingCommon
import org.dolphinemu.dolphinemu.features.input.model.controlleremu.ControlGroup
import org.dolphinemu.dolphinemu.features.input.model.controlleremu.EmulatedController
import org.dolphinemu.dolphinemu.features.settings.model.BooleanSetting
import org.dolphinemu.dolphinemu.features.settings.model.IntSetting
import org.dolphinemu.dolphinemu.features.settings.model.NativeConfig
import org.dolphinemu.dolphinemu.features.settings.model.StringSetting
import org.dolphinemu.dolphinemu.opengp.model.AspectRatio
import org.dolphinemu.dolphinemu.opengp.model.CabinetControl
import org.dolphinemu.dolphinemu.opengp.model.ControlsConfig
import org.dolphinemu.dolphinemu.opengp.model.GraphicsApi
import org.dolphinemu.dolphinemu.opengp.model.OpenGpSettings
import org.dolphinemu.dolphinemu.opengp.model.SegabootStatus
import org.dolphinemu.dolphinemu.utils.DirectoryInitialization
import java.io.File

/**
 * Bridges OpenGP settings, Triforce AM Baseboard (SP1 = 6, SIDevice0 = 11),
 * segaboot.gcm BIOS import, and real-time InputOverrider / KeyEvent controls
 * directly to Dolphin's native core.
 */
object DolphinTriforceBridge {
    const val SERIAL_PORT_AM_BASEBOARD = 6
    const val SI_DEVICE_TRIFORCE_BASEBOARD = 11
    const val EXTRA_OPENGP_TEST_MENU = "OpenGpTestMenu"

    private const val CAMERA_BYPASS_PATCH_NAME = "\$Disable CAM"
    private val CAMERA_BYPASS_PATCHES = linkedMapOf(
        "GNLE82" to "0x80073BD8:dword:0x98650025",
        "GGPE02" to "0x80073BD8:dword:0x98650025",
        "GGPE01" to "0x800790A0:dword:0x98650025"
    )
    private val ON_FRAME_PATCH_LINE = Regex("^0[xX][0-9a-fA-F]+:.*")

    fun getTriforceDirectory(context: Context): File {
        val baseDir = if (DirectoryInitialization.areDolphinDirectoriesReady()) {
            File(DirectoryInitialization.getUserDirectory())
        } else {
            DirectoryInitialization.getUserDirectoryPath(context) ?: context.filesDir
        }
        return File(baseDir, "Triforce").apply { mkdirs() }
    }

    fun getSegabootFile(context: Context): File = File(getTriforceDirectory(context), "segaboot.gcm")

    fun inspectSegabootStatus(context: Context): SegabootStatus {
        val file = getSegabootFile(context)
        val exists = file.exists() && file.isFile && file.length() >= 64 * 1024L
        return SegabootStatus(
            installed = exists,
            path = file.absolutePath,
            sizeBytes = if (file.exists()) file.length() else 0L
        )
    }

    suspend fun importSegaboot(context: Context, uri: Uri): Result<SegabootStatus> =
        withContext(Dispatchers.IO) {
            runCatching {
                val target = getSegabootFile(context)
                val temp = File(target.parentFile, "segaboot.tmp")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    temp.outputStream().use { out ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                } ?: error("Could not read selected segaboot.gcm file.")

                val bytes = temp.length()
                if (bytes < 64 * 1024L || bytes > 64L * 1024L * 1024L) {
                    temp.delete()
                    error("Invalid segaboot.gcm size ($bytes bytes). Expected Triforce IPL BIOS (~16 MiB).")
                }
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                inspectSegabootStatus(context)
            }
        }

    /**
     * Applies Triforce hardware configuration, OpenGP video/audio settings, and
     * offline safeguards to Dolphin's active native INI config.
     */
    fun applySettingsToDolphin(
        settings: OpenGpSettings,
        controls: ControlsConfig,
        showFpsOverlay: Boolean
    ) {
        if (!DirectoryInitialization.areDolphinDirectoriesReady()) return

        runCatching {
            // Core Triforce AM Baseboard configuration
            IntSetting.MAIN_SERIAL_PORT_1.setInt(NativeConfig.LAYER_BASE, SERIAL_PORT_AM_BASEBOARD)
            IntSetting.MAIN_SI_DEVICE_0.setInt(NativeConfig.LAYER_BASE, SI_DEVICE_TRIFORCE_BASEBOARD)
            IntSetting.MAIN_SI_DEVICE_1.setInt(NativeConfig.LAYER_BASE, 0)
            IntSetting.MAIN_SI_DEVICE_2.setInt(NativeConfig.LAYER_BASE, 0)
            IntSetting.MAIN_SI_DEVICE_3.setInt(NativeConfig.LAYER_BASE, 0)
            BooleanSetting.MAIN_SKIP_IPL.setBoolean(NativeConfig.LAYER_BASE, true)
            // Force Dolphin Triforce core networking to loopback offline
            StringSetting.MAIN_TRIFORCE_IP_REDIRECTIONS.setString(
                NativeConfig.LAYER_BASE,
                "0.0.0.0/0=127.0.0.1"
            )
            BooleanSetting.MAIN_ENABLE_CHEATS.setBoolean(NativeConfig.LAYER_BASE, true)
            BooleanSetting.MAIN_ADAPTER_RUMBLE_0.setBoolean(
                NativeConfig.LAYER_BASE,
                controls.forceFeedbackPercent > 0
            )
            IntSetting.MAIN_AUDIO_VOLUME.setInt(NativeConfig.LAYER_BASE, settings.volume)

            // Always bind overlay/overrider to GameCube port 0 (AM-Baseboard)
            IntSetting.MAIN_OVERLAY_GC_CONTROLLER.setInt(NativeConfig.LAYER_BASE, 0)
            // Respect user preference between MametchiGP floating deck and Dolphin built-in overlay
            BooleanSetting.MAIN_SHOW_INPUT_OVERLAY.setBoolean(
                NativeConfig.LAYER_BASE,
                controls.useDolphinOverlay
            )

            // Force Dolphin core telemetry & RetroAchievements offline
            BooleanSetting.MAIN_ANALYTICS_ENABLED.setBoolean(NativeConfig.LAYER_BASE, false)
            BooleanSetting.MAIN_ANALYTICS_PERMISSION_ASKED.setBoolean(NativeConfig.LAYER_BASE, true)
            BooleanSetting.ACHIEVEMENTS_ENABLED.setBoolean(NativeConfig.LAYER_BASE, false)

            // Force fullscreen edge-to-edge display inside cutout area with scaled EFB copies
            BooleanSetting.MAIN_EXPAND_TO_CUTOUT_AREA.setBoolean(NativeConfig.LAYER_BASE, true)
            BooleanSetting.GFX_CROP_TO_ASPECT_RATIO.setBoolean(NativeConfig.LAYER_BASE, false)
            BooleanSetting.GFX_CROP_CUSTOM.setBoolean(NativeConfig.LAYER_BASE, false)
            BooleanSetting.GFX_HACK_COPY_EFB_SCALED.setBoolean(NativeConfig.LAYER_BASE, true)

            // Graphics backend (only editable when emulation isn't running)
            if (NativeLibrary.IsUninitialized()) {
                val backend = when (settings.graphicsApi) {
                    GraphicsApi.OpenGLES -> "OGL"
                    GraphicsApi.Vulkan, GraphicsApi.Auto -> "Vulkan"
                }
                StringSetting.MAIN_GFX_BACKEND.setString(NativeConfig.LAYER_BASE, backend)
            }

            // Runtime-safe graphics tweaks (3 = Stretch to Window in Dolphin arrays.xml)
            val dolphinAspect = when (settings.aspect) {
                AspectRatio.Stretch, AspectRatio.Wide21x9 -> 3
                AspectRatio.Wide16x9, AspectRatio.Wide16x10 -> 1
                AspectRatio.Original -> 2
                AspectRatio.Auto -> if (settings.fullscreen) 3 else 0
            }
            IntSetting.GFX_ASPECT_RATIO.setInt(NativeConfig.LAYER_BASE, dolphinAspect)
            IntSetting.GFX_EFB_SCALE.setInt(
                NativeConfig.LAYER_BASE,
                if (settings.internalResolutionScale <= 0) 1 else settings.internalResolutionScale
            )
            BooleanSetting.GFX_VSYNC.setBoolean(NativeConfig.LAYER_BASE, settings.vsync)
            BooleanSetting.GFX_SHOW_FPS.setBoolean(NativeConfig.LAYER_BASE, showFpsOverlay)
            BooleanSetting.GFX_SHOW_FTIMES.setBoolean(NativeConfig.LAYER_BASE, showFpsOverlay)

            NativeConfig.save(NativeConfig.LAYER_BASE)
            ensureCameraBypassPatches(settings.bypassCameraCheck)
        }
    }

    /**
     * Non-destructively writes or removes the verified Dolphin [OnFrame] `$Disable CAM`
     * patch inside User/GameSettings/<GameID>.ini for GNLE82, GGPE02, and GGPE01 so
     * Triforce boots cleanly past CAMERA CHECKING / CAMERA ERROR while keeping CARD OK.
     */
    fun ensureCameraBypassPatches(enabled: Boolean) {
        if (!DirectoryInitialization.areDolphinDirectoriesReady()) return
        runCatching {
            val gameSettingsDir = File(DirectoryInitialization.getUserDirectory(), "GameSettings")
            if (enabled) gameSettingsDir.mkdirs()
            CAMERA_BYPASS_PATCHES.forEach { (gameId, patchLine) ->
                val iniFile = File(gameSettingsDir, "$gameId.ini")
                if (!enabled && !iniFile.exists()) return@forEach

                val originalText = if (iniFile.exists()) iniFile.readText() else ""
                val updatedText = updateGameSettingsIni(
                    existingText = originalText,
                    patchLine = patchLine,
                    enabled = enabled
                )
                if (updatedText != originalText) {
                    gameSettingsDir.mkdirs()
                    iniFile.writeText(updatedText)
                }
            }
        }
    }

    private fun updateGameSettingsIni(
        existingText: String,
        patchLine: String,
        enabled: Boolean
    ): String {
        val sections = linkedMapOf<String, MutableList<String>>()
        var currentSection = ""
        if (existingText.isNotEmpty()) {
            existingText.lines().forEach { line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("[") && trimmed.endsWith("]") && trimmed.length >= 3) {
                    currentSection = trimmed.substring(1, trimmed.length - 1).trim()
                    sections.getOrPut(currentSection) { mutableListOf() }
                } else {
                    sections.getOrPut(currentSection) { mutableListOf() }.add(line)
                }
            }
        }

        fun trimTrailingBlank(list: MutableList<String>) {
            while (list.isNotEmpty() && list.last().isBlank()) {
                list.removeAt(list.lastIndex)
            }
        }

        fun upsertCoreKey(lines: MutableList<String>, key: String, value: String, overwrite: Boolean) {
            val idx = lines.indexOfFirst {
                val t = it.trim()
                t.startsWith(key, ignoreCase = true) && t.substring(key.length).trimStart().startsWith("=")
            }
            if (idx >= 0) {
                if (overwrite) lines[idx] = "$key = $value"
            } else {
                trimTrailingBlank(lines)
                lines.add("$key = $value")
            }
        }

        if (enabled) {
            val coreLines = sections.getOrPut("Core") { mutableListOf() }
            upsertCoreKey(coreLines, "EnableCheats", "True", overwrite = true)
            upsertCoreKey(coreLines, "SerialPort1", SERIAL_PORT_AM_BASEBOARD.toString(), overwrite = false)
            upsertCoreKey(coreLines, "SIDevice0", SI_DEVICE_TRIFORCE_BASEBOARD.toString(), overwrite = false)
        }

        val onFrameLines = sections["OnFrame"] ?: if (enabled) {
            sections.getOrPut("OnFrame") { mutableListOf() }
        } else null
        if (onFrameLines != null) {
            val filtered = mutableListOf<String>()
            var skippingDisableCam = false
            for (line in onFrameLines) {
                val t = line.trim()
                if (t == CAMERA_BYPASS_PATCH_NAME) {
                    skippingDisableCam = true
                    continue
                }
                if (skippingDisableCam) {
                    if (ON_FRAME_PATCH_LINE.matches(t)) {
                        continue
                    }
                    skippingDisableCam = false
                }
                filtered.add(line)
            }
            trimTrailingBlank(filtered)
            if (enabled) {
                filtered.add(CAMERA_BYPASS_PATCH_NAME)
                filtered.add(patchLine)
            }
            sections["OnFrame"] = filtered
        }

        val onFrameEnabledLines = sections["OnFrame_Enabled"] ?: if (enabled) {
            sections.getOrPut("OnFrame_Enabled") { mutableListOf() }
        } else null
        if (onFrameEnabledLines != null) {
            val filtered = onFrameEnabledLines
                .filterNot { it.trim() == CAMERA_BYPASS_PATCH_NAME }
                .toMutableList()
            trimTrailingBlank(filtered)
            if (enabled) {
                filtered.add(CAMERA_BYPASS_PATCH_NAME)
            }
            sections["OnFrame_Enabled"] = filtered
        }

        val out = StringBuilder()
        sections.entries.forEach { (section, lines) ->
            trimTrailingBlank(lines)
            if (section.isEmpty()) {
                if (lines.any { it.isNotBlank() }) {
                    lines.forEach { out.appendLine(it) }
                    out.appendLine()
                }
            } else {
                if (!enabled && lines.isEmpty() && (section == "OnFrame" || section == "OnFrame_Enabled")) {
                    return@forEach
                }
                out.appendLine("[$section]")
                lines.forEach { out.appendLine(it) }
                out.appendLine()
            }
        }
        return out.toString().trimEnd() + if (out.isNotBlank()) "\n" else ""
    }

    @Volatile
    private var isOverrideRegistered: Boolean = false

    @Volatile
    private var activeSensorDevice: String = "Android/0/Device Sensors"

    fun setDolphinOverlayEnabled(enabled: Boolean) {
        if (!DirectoryInitialization.areDolphinDirectoriesReady()) return
        runCatching {
            IntSetting.MAIN_OVERLAY_GC_CONTROLLER.setInt(NativeConfig.LAYER_BASE, 0)
            BooleanSetting.MAIN_SHOW_INPUT_OVERLAY.setBoolean(NativeConfig.LAYER_BASE, enabled)
            NativeConfig.save(NativeConfig.LAYER_BASE)
        }
    }

    /**
     * Ensures GCPad 0 has a valid default device, enabled groups, and complete Touchscreen +
     * Triforce Coin / Service / Test bindings synced with C++ ControlReferences.
     * Preserves Dolphin's native Device Sensors (`Accel Down`) shake-to-coin and physical keyboard
     * bindings while also attaching Virtual / Touchscreen mappings when available.
     */
    fun ensureTriforceControllerBindings() {
        if (!DirectoryInitialization.areDolphinDirectoriesReady()) return
        runCatching {
            val gcPad = EmulatedController.getGcPad(0)
            val allDevices = runCatching { ControllerInterface.getAllDeviceStrings().toList() }
                .getOrDefault(emptyList())
            val touchDevice = allDevices.firstOrNull {
                it.startsWith("Android/") && it.endsWith("/Touchscreen")
            } ?: allDevices.firstOrNull {
                it.contains("Touchscreen", ignoreCase = true)
            } ?: "Android/0/Touchscreen"
            val touchInputs = runCatching {
                ControllerInterface.getDevice(touchDevice)?.getInputs()?.map { it.getName() }.orEmpty()
            }.getOrDefault(emptyList())

            val sensorDevice = allDevices.firstOrNull {
                it.equals("Android/0/Device Sensors", ignoreCase = true)
            } ?: allDevices.firstOrNull {
                it.contains("Device Sensors", ignoreCase = true)
            }
            if (!sensorDevice.isNullOrBlank()) {
                activeSensorDevice = sensorDevice
            }

            val virtualDevice = allDevices.firstOrNull {
                it.equals("Android/0/Virtual", ignoreCase = true)
            } ?: allDevices.firstOrNull {
                it.endsWith("/Virtual", ignoreCase = true)
            }
            val virtualInputs = if (virtualDevice != null) {
                runCatching {
                    ControllerInterface.getDevice(virtualDevice)?.getInputs()?.map { it.getName() }.orEmpty()
                }.getOrDefault(emptyList())
            } else emptyList()

            val keyboardDevice = allDevices.firstOrNull {
                it.contains("Keyboard", ignoreCase = true)
            }
            val keyboardInputs = if (keyboardDevice != null) {
                runCatching {
                    ControllerInterface.getDevice(keyboardDevice)?.getInputs()?.map { it.getName() }.orEmpty()
                }.getOrDefault(emptyList())
            } else emptyList()

            val groupCount = gcPad.getGroupCount()
            var hasAnyExpression = false
            for (g in 0 until groupCount) {
                val group = gcPad.getGroup(g)
                val ctrlCount = group.getControlCount()
                for (c in 0 until ctrlCount) {
                    val ref = group.getControl(c).getControlReference()
                    if (ref.isInput() && ref.getExpression().isNotBlank()) {
                        hasAnyExpression = true
                        break
                    }
                }
                if (hasAnyExpression) break
            }

            var changed = false
            var defaultDeviceChanged = false
            val initialDefault = gcPad.getDefaultDevice()
            if (initialDefault.isBlank() || (touchInputs.isNotEmpty() && initialDefault != touchDevice)) {
                gcPad.setDefaultDevice(touchDevice)
                defaultDeviceChanged = true
                changed = true
            }
            if (!hasAnyExpression) {
                gcPad.loadDefaultSettings()
                changed = true
                defaultDeviceChanged = true
            }

            val activeDefault = gcPad.getDefaultDevice().ifBlank { touchDevice }

            fun findMatchingControlName(inputs: List<String>, candidates: List<String>): String? {
                if (inputs.isEmpty()) return null
                for (candidate in candidates) {
                    val exact = inputs.firstOrNull { it.equals(candidate, ignoreCase = true) }
                    if (exact != null) return exact
                }
                val normInputs = inputs.map { it to it.lowercase().replace(Regex("[^a-z0-9+-]"), "") }
                for (candidate in candidates) {
                    val normCand = candidate.lowercase().replace(Regex("[^a-z0-9+-]"), "")
                    val match = normInputs.firstOrNull { it.second == normCand }
                    if (match != null) return match.first
                }
                return null
            }

            fun buildExpr(device: String, inputs: List<String>, vararg candidates: String): String? {
                val matched = findMatchingControlName(inputs, candidates.toList()) ?: return null
                return MappingCommon.getExpressionForControl(matched, device, activeDefault)
                    .takeIf { it.isNotBlank() }
            }

            // Clean up any stale unqualified synthetic key tokens written by earlier builds
            val staleBareTokens = setOf(
                "`KEYCODE_5`", "`KEYCODE_C`", "`BUTTON_SELECT`", "`KEYCODE_F1`", "`KEYCODE_F2`"
            )

            fun mergeExpressions(existingRaw: String, vararg requiredExprs: String?): String {
                val parts = existingRaw
                    .split('|')
                    .map { it.trim() }
                    .filter { it.isNotBlank() && it !in staleBareTokens }
                    .toMutableList()
                for (expr in requiredExprs) {
                    if (!expr.isNullOrBlank() && parts.none { it == expr }) {
                        parts.add(expr)
                    }
                }
                return parts.joinToString(" | ")
            }

            // Pre-read Buttons group Z/X/Y expressions in case touchInputs wasn't populated yet
            var fallbackButtonsZ = ""
            var fallbackButtonsX = ""
            var fallbackButtonsY = ""
            for (g in 0 until groupCount) {
                val group = gcPad.getGroup(g)
                if (group.getGroupType() == ControlGroup.TYPE_BUTTONS ||
                    group.getUiName().equals("Buttons", ignoreCase = true)
                ) {
                    for (c in 0 until group.getControlCount()) {
                        val ctrl = group.getControl(c)
                        val ref = ctrl.getControlReference()
                        if (!ref.isInput()) continue
                        when (ctrl.getUiName().lowercase()) {
                            "z" -> fallbackButtonsZ = ref.getExpression().trim()
                            "x" -> fallbackButtonsX = ref.getExpression().trim()
                            "y" -> fallbackButtonsY = ref.getExpression().trim()
                        }
                    }
                }
            }

            val touchZExpr = buildExpr(touchDevice, touchInputs, "Button Z", "Z")
                ?: fallbackButtonsZ.takeIf { it.isNotBlank() }
            val touchXExpr = buildExpr(touchDevice, touchInputs, "Button X", "X")
                ?: fallbackButtonsX.takeIf { it.isNotBlank() }
            val touchYExpr = buildExpr(touchDevice, touchInputs, "Button Y", "Y")
                ?: fallbackButtonsY.takeIf { it.isNotBlank() }
            val touchAExpr = buildExpr(touchDevice, touchInputs, "Button A", "A")
            val touchBExpr = buildExpr(touchDevice, touchInputs, "Button B", "B")
            val touchStartExpr = buildExpr(touchDevice, touchInputs, "Start", "Button Start")
            val touchLExpr = buildExpr(touchDevice, touchInputs, "Trigger L", "Button L", "L")
            val touchRExpr = buildExpr(touchDevice, touchInputs, "Trigger R", "Button R", "R")
            val touchLAnalogExpr = buildExpr(touchDevice, touchInputs, "Trigger L-Analog", "L-Analog", "Trigger L", "L")
            val touchRAnalogExpr = buildExpr(touchDevice, touchInputs, "Trigger R-Analog", "R-Analog", "Trigger R", "R")

            val key5Expr = if (keyboardDevice != null) {
                buildExpr(keyboardDevice, keyboardInputs, "5", "KEYCODE_5")
            } else null
            val keyF1Expr = if (keyboardDevice != null) {
                buildExpr(keyboardDevice, keyboardInputs, "F1", "KEYCODE_F1")
            } else null
            val keyF2Expr = if (keyboardDevice != null) {
                buildExpr(keyboardDevice, keyboardInputs, "F2", "KEYCODE_F2")
            } else null

            val virtual5Expr = if (virtualDevice != null) {
                buildExpr(virtualDevice, virtualInputs, "5", "KEYCODE_5")
            } else null
            val virtualF1Expr = if (virtualDevice != null) {
                buildExpr(virtualDevice, virtualInputs, "F1", "KEYCODE_F1")
            } else null
            val virtualF2Expr = if (virtualDevice != null) {
                buildExpr(virtualDevice, virtualInputs, "F2", "KEYCODE_F2")
            } else null

            val sensorCoinExpr = if (!sensorDevice.isNullOrBlank()) {
                "pulse(`$sensorDevice:Accel Down` > 15, 0.1)"
            } else null

            val debugDump = StringBuilder()

            for (g in 0 until groupCount) {
                val group = gcPad.getGroup(g)
                val groupName = group.getUiName()
                val groupType = group.getGroupType()
                val groupDef = group.getDefaultEnabledValue()
                val groupNameLower = groupName.lowercase()

                if (groupDef != ControlGroup.DEFAULT_ENABLED_ALWAYS &&
                    !group.getEnabled() &&
                    (groupNameLower.contains("triforce") ||
                        groupNameLower.contains("button") ||
                        groupNameLower.contains("trigger") ||
                        groupNameLower.contains("stick") ||
                        groupNameLower.contains("d-pad") ||
                        groupNameLower.contains("dpad"))
                ) {
                    group.setEnabled(true)
                    changed = true
                }

                debugDump.append("[Group:$groupName(t=$groupType,def=$groupDef,en=${group.getEnabled()}) ")

                val ctrlCount = group.getControlCount()
                for (c in 0 until ctrlCount) {
                    val control = group.getControl(c)
                    val uiName = control.getUiName()
                    val name = uiName.lowercase()
                    val ref = control.getControlReference()
                    if (!ref.isInput()) continue

                    val current = ref.getExpression().trim()
                    val desiredTouchExpr: String? = when {
                        name.contains("coin") -> touchZExpr
                        name.contains("service") -> touchXExpr
                        name.contains("test") -> touchYExpr
                        groupType == ControlGroup.TYPE_BUTTONS || groupNameLower == "buttons" -> when (name) {
                            "a" -> touchAExpr
                            "b" -> touchBExpr
                            "x" -> touchXExpr
                            "y" -> touchYExpr
                            "z" -> touchZExpr
                            "start" -> touchStartExpr
                            else -> null
                        }
                        groupType == ControlGroup.TYPE_TRIGGERS ||
                            groupType == ControlGroup.TYPE_MIXED_TRIGGERS ||
                            groupNameLower.contains("trigger") -> when (name) {
                            "l" -> touchLExpr
                            "r" -> touchRExpr
                            "l-analog", "l analog" -> touchLAnalogExpr
                            "r-analog", "r analog" -> touchRAnalogExpr
                            else -> null
                        }
                        groupNameLower.contains("control stick") || groupNameLower.contains("main stick") -> when (name) {
                            "up" -> buildExpr(touchDevice, touchInputs, "Control Stick Up", "Main Stick Up", "Main Up", "Main Stick Y+", "Up")
                            "down" -> buildExpr(touchDevice, touchInputs, "Control Stick Down", "Main Stick Down", "Main Down", "Main Stick Y-", "Down")
                            "left" -> buildExpr(touchDevice, touchInputs, "Control Stick Left", "Main Stick Left", "Main Left", "Main Stick X-", "Left")
                            "right" -> buildExpr(touchDevice, touchInputs, "Control Stick Right", "Main Stick Right", "Main Right", "Main Stick X+", "Right")
                            else -> null
                        }
                        groupNameLower.contains("d-pad") || groupNameLower.contains("dpad") -> when (name) {
                            "up" -> buildExpr(touchDevice, touchInputs, "D-Pad Up", "Pad N", "DPad Up", "Up")
                            "down" -> buildExpr(touchDevice, touchInputs, "D-Pad Down", "Pad S", "DPad Down", "Down")
                            "left" -> buildExpr(touchDevice, touchInputs, "D-Pad Left", "Pad W", "DPad Left", "Left")
                            "right" -> buildExpr(touchDevice, touchInputs, "D-Pad Right", "Pad E", "DPad Right", "Right")
                            else -> null
                        }
                        else -> null
                    }

                    val extraKeyExpr: String? = when {
                        name.contains("coin") -> key5Expr
                        name.contains("service") -> keyF1Expr
                        name.contains("test") -> keyF2Expr
                        else -> null
                    }
                    val extraVirtualExpr: String? = when {
                        name.contains("coin") -> virtual5Expr
                        name.contains("service") -> virtualF1Expr
                        name.contains("test") -> virtualF2Expr
                        else -> null
                    }
                    val extraSensorExpr: String? = when {
                        name.contains("coin") && !current.contains("Accel Down", ignoreCase = true) -> sensorCoinExpr
                        else -> null
                    }

                    val updated = if (desiredTouchExpr != null ||
                        extraKeyExpr != null ||
                        extraVirtualExpr != null ||
                        extraSensorExpr != null ||
                        staleBareTokens.any { current.contains(it) }
                    ) {
                        mergeExpressions(current, extraSensorExpr, desiredTouchExpr, extraKeyExpr, extraVirtualExpr)
                    } else {
                        current
                    }

                    var finalExpr = current
                    if (updated != current) {
                        val exprError = ref.setExpression(updated)
                        if (exprError == null) {
                            gcPad.updateSingleControlReference(ref)
                            finalExpr = updated
                            changed = true
                        } else {
                            Log.w(
                                "MametchiGPInput",
                                "setExpression rejected for $groupName/$uiName expr='$updated': $exprError"
                            )
                            ref.setExpression(current)
                            gcPad.updateSingleControlReference(ref)
                        }
                    } else if (defaultDeviceChanged) {
                        gcPad.updateSingleControlReference(ref)
                    }
                    debugDump.append("$uiName='$finalExpr' ")
                }
                debugDump.append("] ")
            }

            if (changed) {
                MappingCommon.save()
            }
            Log.i(
                "MametchiGPInput",
                "ensureTriforceControllerBindings: running=${NativeLibrary.IsRunning()} " +
                    "si0=${IntSetting.MAIN_SI_DEVICE_0.int} overlayGc=${IntSetting.MAIN_OVERLAY_GC_CONTROLLER.int} " +
                    "showOverlay=${BooleanSetting.MAIN_SHOW_INPUT_OVERLAY.boolean} " +
                    "defaultDevice='${gcPad.getDefaultDevice()}' touchDevice='$touchDevice' " +
                    "sensorDevice='$activeSensorDevice' virtualDevice='$virtualDevice' " +
                    "touchInputs=$touchInputs virtualInputs=$virtualInputs keyboardInputs=$keyboardInputs " +
                    "devices=$allDevices changed=$changed groups=$debugDump"
            )
        }.onFailure { err ->
            Log.e("MametchiGPInput", "ensureTriforceControllerBindings failed", err)
        }
    }

    fun launchGame(
        activity: FragmentActivity,
        gamePathOrUri: String,
        settings: OpenGpSettings,
        controls: ControlsConfig,
        showFpsOverlay: Boolean,
        testMenuMode: Boolean = false
    ) {
        applySettingsToDolphin(settings, controls, showFpsOverlay)
        ensureCameraBypassPatches(settings.bypassCameraCheck)
        ensureTriforceControllerBindings()
        isOverrideRegistered = false
        val intent = Intent(activity, EmulationActivity::class.java).apply {
            putExtra(EmulationActivity.EXTRA_SELECTED_GAMES, arrayOf(gamePathOrUri))
            putExtra(EmulationActivity.EXTRA_RIIVOLUTION, false)
            putExtra(EXTRA_OPENGP_TEST_MENU, testMenuMode)
        }
        activity.startActivity(intent)
    }

    fun registerInputOverride(force: Boolean = false) {
        if (!NativeLibrary.IsRunning()) {
            isOverrideRegistered = false
            return
        }
        if (!force && isOverrideRegistered) return
        runCatching {
            InputOverrider.registerGameCube(0)
            isOverrideRegistered = true
        }.onFailure { err ->
            Log.e("MametchiGPInput", "registerGameCube(0) failed", err)
            isOverrideRegistered = false
        }
    }

    fun unregisterInputOverride() {
        runCatching {
            InputOverrider.unregisterGameCube(0)
        }
        isOverrideRegistered = false
    }

    private fun ensureInputReady(): Boolean {
        if (!NativeLibrary.IsRunning()) return false
        if (!isOverrideRegistered) {
            registerInputOverride(force = true)
        }
        return isOverrideRegistered
    }

    fun sendAnalogState(steer: Float, gas: Float, brake: Float) {
        if (!ensureInputReady()) return
        val clampedSteer = steer.coerceIn(-1f, 1f).toDouble()
        val clampedGas = gas.coerceIn(0f, 1f).toDouble()
        val clampedBrake = brake.coerceIn(0f, 1f).toDouble()
        runCatching {
            InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_MAIN_STICK_X, clampedSteer)
            InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_MAIN_STICK_Y, 0.0)
            InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_R_ANALOG, clampedGas)
            InputOverrider.setControlState(
                0,
                InputOverrider.ControlId.GCPAD_R_DIGITAL,
                if (clampedGas > 0.2f) 1.0 else 0.0
            )
            InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_L_ANALOG, clampedBrake)
            InputOverrider.setControlState(
                0,
                InputOverrider.ControlId.GCPAD_L_DIGITAL,
                if (clampedBrake > 0.2f) 1.0 else 0.0
            )
        }
    }

    fun setDigitalButton(control: CabinetControl, pressed: Boolean) {
        if (!ensureInputReady()) return
        val value = if (pressed) 1.0 else 0.0
        runCatching {
            when (control) {
                CabinetControl.Item -> InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_A_BUTTON, value)
                CabinetControl.Cancel -> InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_B_BUTTON, value)
                CabinetControl.Start -> InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_START_BUTTON, value)
                CabinetControl.SteerLeft -> InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_DPAD_LEFT, value)
                CabinetControl.SteerRight -> InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_DPAD_RIGHT, value)
                CabinetControl.Coin -> {
                    InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_Z_BUTTON, value)
                    dispatchSensorCoin(pressed)
                    dispatchSyntheticKey(KeyEvent.KEYCODE_5, pressed)
                }
                CabinetControl.Service -> {
                    InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_X_BUTTON, value)
                    dispatchSyntheticKey(KeyEvent.KEYCODE_F1, pressed)
                }
                CabinetControl.Test -> {
                    InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_Y_BUTTON, value)
                    dispatchSyntheticKey(KeyEvent.KEYCODE_F2, pressed)
                }
                CabinetControl.Gas -> {
                    InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_R_ANALOG, value)
                    InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_R_DIGITAL, value)
                }
                CabinetControl.Brake -> {
                    InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_L_ANALOG, value)
                    InputOverrider.setControlState(0, InputOverrider.ControlId.GCPAD_L_DIGITAL, value)
                }
                else -> Unit
            }
        }
    }

    /**
     * Triggers Dolphin Triforce's native default Coin binding:
     * `pulse(\`Android/0/Device Sensors:Accel Down\` > 15, 0.1)`.
     * Dolphin maps negative Z acceleration to positive "Accel Down".
     */
    private fun dispatchSensorCoin(pressed: Boolean) {
        val sensorQualifier = activeSensorDevice.ifBlank { "Android/0/Device Sensors" }
        val value = if (pressed) -25f else 0f
        runCatching {
            ControllerInterface.dispatchSensorEvent(sensorQualifier, "Accel Down", value)
        }.onFailure { err ->
            Log.w("MametchiGPInput", "dispatchSensorCoin failed for '$sensorQualifier'", err)
        }
    }

    private fun findTargetKeyboardDeviceIds(): List<Int> {
        val ids = linkedSetOf<Int>()
        val ciDevices = runCatching { ControllerInterface.getAllDeviceStrings().toList() }
            .getOrDefault(emptyList())
        val ciKeyboardNames = ciDevices
            .filter {
                it.contains("keyboard", ignoreCase = true) ||
                    it.endsWith("/Virtual", ignoreCase = true)
            }
            .map { it.substringAfterLast('/') }
            .toSet()

        runCatching {
            for (devId in InputDevice.getDeviceIds()) {
                val device = InputDevice.getDevice(devId) ?: continue
                val isPowerButton = device.name.contains("power", ignoreCase = true)
                if (isPowerButton) continue
                val hasKeyboardSource =
                    (device.sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD
                val matchesCiKeyboard = ciKeyboardNames.any {
                    it.equals(device.name, ignoreCase = true)
                }
                if (matchesCiKeyboard ||
                    (hasKeyboardSource && device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC)
                ) {
                    ids.add(devId)
                }
            }
        }
        ids.add(KeyCharacterMap.VIRTUAL_KEYBOARD)
        return ids.toList()
    }

    private fun dispatchSyntheticKey(keyCode: Int, pressed: Boolean) {
        val now = SystemClock.uptimeMillis()
        val action = if (pressed) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP
        for (devId in findTargetKeyboardDeviceIds()) {
            val event = KeyEvent(
                now,
                now,
                action,
                keyCode,
                0,
                0,
                devId,
                0,
                0,
                InputDevice.SOURCE_KEYBOARD
            )
            ControllerInterface.dispatchKeyEvent(event)
        }
    }

    fun triggerHapticPulse(context: Context, forceFeedbackPercent: Int, strong: Boolean = false) {
        if (forceFeedbackPercent <= 0) return
        val durationMs = if (strong) 40L else 18L
        val amplitude = ((forceFeedbackPercent / 200f) * if (strong) 220f else 110f)
            .toInt()
            .coerceIn(1, 255)
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(durationMs)
                }
            }
        }
    }
}
