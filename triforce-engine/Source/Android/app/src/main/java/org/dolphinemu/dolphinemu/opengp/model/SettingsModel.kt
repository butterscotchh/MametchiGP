package org.dolphinemu.dolphinemu.opengp.model

const val OPENGP_VERSION = "1.1.1"

enum class AspectRatio(val wireName: String, val label: String) {
    Stretch("stretch", "Stretch to Window (Fullscreen)"),
    Auto("auto", "Auto"),
    Original("4:3", "4:3 (Original)"),
    Wide16x9("16:9", "16:9 (Widescreen)"),
    Wide16x10("16:10", "16:10"),
    Wide21x9("21:9", "21:9 (Ultrawide)");

    companion object {
        fun fromWire(value: String): AspectRatio =
            entries.firstOrNull { it.wireName == value } ?: Stretch
    }
}

enum class GraphicsApi(val wireName: String, val label: String) {
    Auto("auto", "Auto"),
    Vulkan("vulkan", "Vulkan"),
    OpenGLES("opengles", "OpenGL ES 3.2");

    companion object {
        fun fromWire(value: String): GraphicsApi =
            entries.firstOrNull { it.wireName == value } ?: Auto
    }
}

enum class CameraSource(val wireName: String, val label: String) {
    Off("off", "Disabled"),
    DeviceCamera("webcam", "Device Camera"),
    TestPattern("test", "Colour bars (test)");

    companion object {
        fun fromWire(value: String): CameraSource =
            entries.firstOrNull { it.wireName == value } ?: Off
    }
}

enum class GhostChoice(val wireName: String, val label: String) {
    Staff("staff", "Staff ghost"),
    Best("best", "Your best"),
    Off("off", "Off");

    companion object {
        fun fromWire(value: String): GhostChoice =
            entries.firstOrNull { it.wireName == value } ?: Staff
    }
}

enum class DeviceKind(val label: String) {
    Touch("Touch & Gyro"),
    Gamepad("Gamepad"),
    Keyboard("Keyboard")
}

enum class CabinetControl(
    val key: String,
    val label: String,
    val isAxis: Boolean = false,
    val isProfiler: Boolean = false
) {
    Steer("steer", "Steering", isAxis = true),
    SteerLeft("steer_left", "Steer left"),
    SteerRight("steer_right", "Steer right"),
    Gas("gas", "Gas"),
    Brake("brake", "Brake"),
    Item("item", "Item button"),
    Cancel("cancel", "VS cancel"),
    Start("start", "Start"),
    Coin("coin", "Coin"),
    Service("service", "Service"),
    Test("test", "Test"),
    Pause("pause", "Pause"),
    ProfileOverlay("profile_overlay", "Performance overlay", isProfiler = true)
}

data class OverlayButtonPlacement(
    val offsetXFraction: Float = 0f,
    val offsetYFraction: Float = 0f,
    val scale: Float = 1.0f,
    val opacity: Float? = null
)

data class OverlayLayoutConfig(
    val opacity: Float = 0.72f,
    val globalScale: Float = 1.0f,
    val buttons: Map<String, OverlayButtonPlacement> = emptyMap()
) {
    fun placementFor(id: String): OverlayButtonPlacement = buttons[id] ?: OverlayButtonPlacement()
    fun opacityFor(id: String): Float = (placementFor(id).opacity ?: opacity).coerceIn(0.15f, 1.0f)
}

data class ControlsConfig(
    val activeDevice: DeviceKind = DeviceKind.Touch,
    val gyroSteeringEnabled: Boolean = false,
    val steerSpeed: Float = 3.0f,
    val gamepadDeadzonePercent: Int = 12,
    val forceFeedbackPercent: Int = 100,
    val backgroundInput: Boolean = false,
    val useDolphinOverlay: Boolean = false,
    val overlayLayout: OverlayLayoutConfig = OverlayLayoutConfig(),
    val bindings: Map<DeviceKind, Map<CabinetControl, List<String>>> = defaultBindings()
) {
    companion object {
        fun defaultBindings(): Map<DeviceKind, Map<CabinetControl, List<String>>> = mapOf(
            DeviceKind.Touch to mapOf(
                CabinetControl.SteerLeft to listOf("Left Button"),
                CabinetControl.SteerRight to listOf("Right Button"),
                CabinetControl.Gas to listOf("Gas Button"),
                CabinetControl.Brake to listOf("Brake Button"),
                CabinetControl.Item to listOf("Item Button"),
                CabinetControl.Cancel to listOf("Cancel Button"),
                CabinetControl.Start to listOf("Start Button"),
                CabinetControl.Coin to listOf("Coin Button"),
                CabinetControl.Service to listOf("Service (F1)"),
                CabinetControl.Test to listOf("Test (F2)"),
                CabinetControl.Pause to listOf("Pause / Menu"),
                CabinetControl.ProfileOverlay to listOf("FPS Overlay")
            ),
            DeviceKind.Gamepad to mapOf(
                CabinetControl.Steer to listOf("Left Stick X"),
                CabinetControl.SteerLeft to listOf("D-Pad Left"),
                CabinetControl.SteerRight to listOf("D-Pad Right"),
                CabinetControl.Gas to listOf("R2 / Right Trigger"),
                CabinetControl.Brake to listOf("L2 / Left Trigger"),
                CabinetControl.Item to listOf("A (South)", "R1"),
                CabinetControl.Cancel to listOf("B (East)", "L1"),
                CabinetControl.Start to listOf("Start"),
                CabinetControl.Coin to listOf("Select / Back"),
                CabinetControl.Pause to listOf("Guide / Back+Start"),
                CabinetControl.ProfileOverlay to listOf("R3")
            ),
            DeviceKind.Keyboard to mapOf(
                CabinetControl.SteerLeft to listOf("Left", "A"),
                CabinetControl.SteerRight to listOf("Right", "D"),
                CabinetControl.Gas to listOf("Up", "W"),
                CabinetControl.Brake to listOf("Down", "S"),
                CabinetControl.Item to listOf("Space", "J"),
                CabinetControl.Cancel to listOf("Backspace", "K"),
                CabinetControl.Start to listOf("Enter", "1"),
                CabinetControl.Coin to listOf("5", "C"),
                CabinetControl.Service to listOf("F1"),
                CabinetControl.Test to listOf("F2"),
                CabinetControl.Pause to listOf("P"),
                CabinetControl.ProfileOverlay to listOf("F7")
            )
        )
    }
}

data class OpenGpSettings(
    // [video]
    val fullscreen: Boolean = true,
    val resolutionPreset: String = "Native",
    val aspect: AspectRatio = AspectRatio.Stretch,
    val internalResolutionScale: Int = 0, // 0 = Auto, 1..8 = 1x..8x of 640x528
    val vsync: Boolean = true,
    val evenPacing: Boolean = false,
    val graphicsApi: GraphicsApi = GraphicsApi.Vulkan,
    // [audio]
    val volume: Int = 100,
    // [game]
    val freePlay: Boolean = false,
    val pauseInMenu: Boolean = true,
    val pauseInBackground: Boolean = true,
    val brakeGoesBack: Boolean = true,
    val heldCards: Map<String, String> = emptyMap(),
    val firstRunHint: Boolean = true,
    // [camera]
    val camera: CameraSource = CameraSource.Off,
    val cameraFacing: String = "Front",
    val bypassCameraCheck: Boolean = true,
    // [time_attack]
    val ghost: GhostChoice = GhostChoice.Staff,
    // [link]
    val cabinet: Int = 0, // 0 = Test menu, 1..4
    val lan: Boolean = false,
    val linkPort: Int = 28500
)

object TargetResolutionPresets {
    val options: List<Pair<String, String>> = listOf(
        "360p" to "360p (Ultra Low)",
        "480p" to "480p (Low)",
        "540p" to "540p (Balanced)",
        "720p" to "720p (HD)",
        "1080p" to "1080p (Full HD)",
        "Native" to "Native"
    )

    fun normalize(raw: String): String = when (raw) {
        "360p" -> "360p"
        "480p", "640×480" -> "480p"
        "540p", "640×528" -> "540p"
        "720p", "1280×720" -> "720p"
        "1080p", "1920×1080", "1600×900" -> "1080p"
        else -> "Native"
    }

    fun shortSidePx(raw: String): Int? = when (normalize(raw)) {
        "360p" -> 360
        "480p" -> 480
        "540p" -> 540
        "720p" -> 720
        "1080p" -> 1080
        else -> null
    }
}

enum class NoticeKind { Info, Problem }

data class NoticeMessage(
    val id: Long,
    val text: String,
    val kind: NoticeKind
)

data class LinkPeer(
    val cabinetNumber: Int,
    val gameId: String,
    val address: String,
    val version: String,
    val compatible: Boolean,
    val lastSeenEpochMs: Long
)

data class LinkStatus(
    val on: Boolean = false,
    val cabinet: Int = 0,
    val clash: Boolean = false,
    val connected: List<Int> = emptyList(),
    val found: List<Int> = emptyList(),
    val incompatible: List<String> = emptyList(),
    val error: String = ""
)

data class SegabootStatus(
    val installed: Boolean = false,
    val path: String = "",
    val sizeBytes: Long = 0L
)
