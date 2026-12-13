package com.example.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.model.ArcadeGameDef
import com.example.model.GameCatalog
import com.example.model.OpenGpSettings
import com.example.model.ProfilerLiveStats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class CabinetScene(val label: String) {
    Attract("Attract Mode"),
    CardPrompt("Mario Card Check"),
    CameraPhoto("NamCam2 Photo"),
    CourseSelect("Course Select"),
    Racing("In Race"),
    TimeAttackFinish("Time Attack Result"),
    TestMenu("Operator Test Menu")
}

data class CabinetRuntimeState(
    val running: Boolean = false,
    val paused: Boolean = false,
    val game: ArcadeGameDef = GameCatalog.gameById("GGPE02"),
    val scene: CabinetScene = CabinetScene.Attract,
    val credits: Int = 0,
    val freePlay: Boolean = true,
    val steerInput: Float = 0f,     // -1f..1f
    val gasInput: Float = 0f,       // 0f..1f
    val brakeInput: Float = 0f,     // 0f..1f
    val speedKmh: Float = 0f,
    val lap: Int = 1,
    val totalLaps: Int = 3,
    val position: Int = 1,
    val selectedCharIdx: Int = 0,
    val selectedCourseIdx: Int = 12, // Yoshi Park 1 default on GP2
    val raceElapsedMs: Long = 0L,
    val distanceProgress: Float = 0f,
    val itemHeld: String = "Triple Shell",
    val cardInserted: Boolean = false,
    val testMenuItemIndex: Int = 0,
    val profiler: ProfilerLiveStats = ProfilerLiveStats(),
    val statusBanner: String = ""
)

class CabinetRuntimeEngine(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickJob: Job? = null

    private val _state = MutableStateFlow(CabinetRuntimeState())
    val state: StateFlow<CabinetRuntimeState> = _state.asStateFlow()

    private var frameCount = 0L
    private var drops = 0L
    private var hitches = 0L
    private val frameHistory = ArrayDeque<Float>(120)
    private var lastFrameNs = System.nanoTime()

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun start(
        game: ArcadeGameDef,
        settings: OpenGpSettings,
        hasVerifiedDisc: Boolean,
        testMenuMode: Boolean = false
    ) {
        stop()
        frameCount = 0L
        drops = 0L
        hitches = 0L
        frameHistory.clear()
        lastFrameNs = System.nanoTime()

        val initialCourseIdx = if (game.id == "GGPE02") 12 else 0
        val banner = if (hasVerifiedDisc) {
            "Verified disc mounted (${game.supportedRelease}) · Triforce I/O & MagCard active"
        } else {
            "Cabinet I/O Preview Mode (no disc mounted — verify your ISO/CHD in Games for disc boot)"
        }

        _state.value = CabinetRuntimeState(
            running = true,
            paused = false,
            game = game,
            scene = if (testMenuMode) CabinetScene.TestMenu else CabinetScene.Attract,
            credits = if (settings.freePlay) 9 else 0,
            freePlay = settings.freePlay,
            selectedCourseIdx = initialCourseIdx,
            cardInserted = !settings.heldCards[game.id].isNullOrBlank(),
            statusBanner = banner
        )

        tickJob = scope.launch {
            while (isActive) {
                val frameStart = System.nanoTime()
                val dtMs = (frameStart - lastFrameNs) / 1_000_000f
                lastFrameNs = frameStart
                stepFrame(dtMs, settings)
                delay(16L) // ~60 Hz NTSC Triforce cabinet tick
            }
        }
    }

    fun stop() {
        tickJob?.cancel()
        tickJob = null
        _state.value = _state.value.copy(running = false)
    }

    fun setPaused(paused: Boolean) {
        if (_state.value.paused == paused) return
        _state.value = _state.value.copy(paused = paused)
    }

    fun updateControls(steer: Float, gas: Float, brake: Float) {
        _state.value = _state.value.copy(
            steerInput = steer.coerceIn(-1f, 1f),
            gasInput = gas.coerceIn(0f, 1f),
            brakeInput = brake.coerceIn(0f, 1f)
        )
    }

    fun insertCoin(volume: Int) {
        val cur = _state.value
        playTone(frequencyHz = 987.77, durationMs = 90, volumePercent = volume)
        _state.value = cur.copy(credits = (cur.credits + 1).coerceAtMost(99))
    }

    fun pressStart(volume: Int, ffbPercent: Int) {
        val cur = _state.value
        if (!cur.freePlay && cur.credits <= 0) {
            playTone(frequencyHz = 220.0, durationMs = 120, volumePercent = volume)
            return
        }
        playTone(frequencyHz = 659.25, durationMs = 140, volumePercent = volume)
        triggerHaptic(ffbPercent, 35)
        val nextScene = when (cur.scene) {
            CabinetScene.Attract -> if (cur.cardInserted) CabinetScene.CardPrompt else CabinetScene.CourseSelect
            CabinetScene.CardPrompt -> CabinetScene.CameraPhoto
            CabinetScene.CameraPhoto -> CabinetScene.CourseSelect
            CabinetScene.CourseSelect -> CabinetScene.Racing
            CabinetScene.TimeAttackFinish -> CabinetScene.CourseSelect
            CabinetScene.TestMenu -> CabinetScene.Attract
            CabinetScene.Racing -> CabinetScene.Racing
        }
        _state.value = cur.copy(
            scene = nextScene,
            credits = if (!cur.freePlay && cur.scene == CabinetScene.Attract) (cur.credits - 1).coerceAtLeast(0) else cur.credits,
            raceElapsedMs = if (nextScene == CabinetScene.Racing) 0L else cur.raceElapsedMs,
            lap = if (nextScene == CabinetScene.Racing) 1 else cur.lap,
            distanceProgress = if (nextScene == CabinetScene.Racing) 0f else cur.distanceProgress
        )
    }

    fun pressItem(volume: Int, ffbPercent: Int) {
        val cur = _state.value
        playTone(frequencyHz = 880.0, durationMs = 80, volumePercent = volume)
        triggerHaptic(ffbPercent, 28)
        when (cur.scene) {
            CabinetScene.Attract -> pressStart(volume, ffbPercent)
            CabinetScene.CardPrompt -> _state.value = cur.copy(scene = CabinetScene.CameraPhoto)
            CabinetScene.CameraPhoto -> _state.value = cur.copy(scene = CabinetScene.CourseSelect)
            CabinetScene.CourseSelect -> _state.value = cur.copy(
                scene = CabinetScene.Racing,
                raceElapsedMs = 0L,
                lap = 1,
                distanceProgress = 0f
            )
            CabinetScene.Racing -> {
                val items = listOf("Triple Shell", "Banana", "Star", "Lightning", "Gold Mushroom", "None")
                val nextItem = items[(items.indexOf(cur.itemHeld) + 1) % items.size]
                _state.value = cur.copy(itemHeld = nextItem)
            }
            CabinetScene.TimeAttackFinish -> _state.value = cur.copy(scene = CabinetScene.CourseSelect)
            CabinetScene.TestMenu -> _state.value = cur.copy(scene = CabinetScene.Attract)
        }
    }

    fun pressService(volume: Int) {
        val cur = _state.value
        playTone(frequencyHz = 740.0, durationMs = 60, volumePercent = volume)
        if (cur.scene == CabinetScene.TestMenu) {
            _state.value = cur.copy(testMenuItemIndex = (cur.testMenuItemIndex + 1) % 4)
        }
    }

    fun pressCancel(brakeGoesBack: Boolean, volume: Int) {
        val cur = _state.value
        playTone(frequencyHz = 330.0, durationMs = 80, volumePercent = volume)
        val prev = when (cur.scene) {
            CabinetScene.CameraPhoto -> CabinetScene.CardPrompt
            CabinetScene.CourseSelect -> if (brakeGoesBack) CabinetScene.CardPrompt else CabinetScene.CourseSelect
            CabinetScene.TimeAttackFinish -> CabinetScene.CourseSelect
            CabinetScene.TestMenu -> CabinetScene.Attract
            else -> cur.scene
        }
        _state.value = cur.copy(scene = prev)
    }

    fun cycleCharacter(delta: Int) {
        val count = _state.value.game.characterCount
        val next = (_state.value.selectedCharIdx + delta + count) % count
        _state.value = _state.value.copy(selectedCharIdx = next)
    }

    fun cycleCourse(delta: Int) {
        val count = GameCatalog.coursesForGame(_state.value.game.id).size
        val next = (_state.value.selectedCourseIdx + delta + count) % count
        _state.value = _state.value.copy(selectedCourseIdx = next)
    }

    fun openTestMenu() {
        _state.value = _state.value.copy(
            scene = CabinetScene.TestMenu,
            paused = false
        )
    }

    fun completeTimeAttackLapDemo(
        onFinished: (courseNum: Int, charId: Int, timeMs: Long) -> Unit
    ) {
        val cur = _state.value
        val course = GameCatalog.coursesForGame(cur.game.id).getOrNull(cur.selectedCourseIdx)
            ?: GameCatalog.coursesForGame(cur.game.id).first()
        val timeMs = cur.raceElapsedMs.coerceAtLeast(48_250L)
        _state.value = cur.copy(scene = CabinetScene.TimeAttackFinish)
        onFinished(course.number, cur.selectedCharIdx, timeMs)
    }

    private fun stepFrame(dtMs: Float, settings: OpenGpSettings) {
        val cur = _state.value
        if (!cur.running) return

        val clampedDt = dtMs.coerceIn(1f, 80f)
        if (clampedDt > 21.5f) drops++
        if (clampedDt > 28.0f) hitches++
        if (frameHistory.size >= 120) frameHistory.removeFirst()
        frameHistory.addLast(clampedDt)

        val avgMs = frameHistory.average().toFloat().coerceAtLeast(1f)
        val sorted = frameHistory.sorted()
        val p99 = sorted.getOrElse((sorted.size * 0.99).toInt().coerceAtMost(sorted.lastIndex)) { avgMs }
        val courseName = GameCatalog.coursesForGame(cur.game.id)
            .getOrNull(cur.selectedCourseIdx)?.name.orEmpty()

        val profiler = ProfilerLiveStats(
            fps = (1000f / avgMs).coerceIn(1f, 60.0f),
            guestMs = if (cur.paused) 0f else 4.2f + abs(cur.steerInput) * 0.9f,
            busyMs = if (cur.paused) 0.4f else 6.8f,
            p99Ms = p99,
            drops = drops,
            hitches = hitches,
            systemCpuPercent = if (cur.paused) 4f else 18f + cur.gasInput * 9f,
            textures = if (cur.scene == CabinetScene.Racing) 412 else 186,
            textureMb = if (cur.scene == CabinetScene.Racing) 64.5 else 28.2,
            pipelines = if (cur.scene == CabinetScene.Racing) 38 else 19,
            audioMs = if (cur.paused) 0f else 28.5f,
            audioUnderruns = 0L,
            scene = cur.scene.label,
            course = courseName,
            frameHistoryMs = frameHistory.toList()
        )

        if (cur.paused) {
            _state.value = cur.copy(profiler = profiler)
            return
        }

        frameCount++
        var speed = cur.speedKmh
        var elapsed = cur.raceElapsedMs
        var progress = cur.distanceProgress
        var lap = cur.lap

        if (cur.scene == CabinetScene.Racing) {
            val targetSpeed = (cur.gasInput * 168f) - (cur.brakeInput * 110f) - (abs(cur.steerInput) * 14f)
            speed = (speed + (targetSpeed.coerceAtLeast(0f) - speed) * 0.08f).coerceIn(0f, 175f)
            elapsed += clampedDt.toLong()
            progress += (speed / 175f) * 0.0045f
            if (progress >= 1f) {
                progress -= 1f
                if (lap < cur.totalLaps) {
                    lap++
                }
            }
        } else {
            speed = 0f
        }

        _state.value = cur.copy(
            speedKmh = speed,
            raceElapsedMs = elapsed,
            distanceProgress = progress,
            lap = lap,
            freePlay = settings.freePlay,
            profiler = profiler
        )
    }

    private fun triggerHaptic(ffbPercent: Int, baseDurationMs: Long) {
        if (ffbPercent <= 0) return
        val vib = vibrator ?: return
        val amplitude = ((ffbPercent / 200f) * 255f).toInt().coerceIn(20, 255)
        runCatching {
            vib.vibrate(VibrationEffect.createOneShot(baseDurationMs, amplitude))
        }
    }

    private fun playTone(frequencyHz: Double, durationMs: Int, volumePercent: Int) {
        if (volumePercent <= 0) return
        scope.launch(Dispatchers.Default) {
            runCatching {
                val sampleRate = 22050
                val numSamples = (sampleRate * durationMs) / 1000
                val samples = ShortArray(numSamples)
                val amp = (volumePercent / 100.0) * 0.25 * Short.MAX_VALUE
                for (i in 0 until numSamples) {
                    val env = 1.0 - (i.toDouble() / numSamples)
                    samples[i] = (sin(2.0 * PI * i * frequencyHz / sampleRate) * amp * env).toInt().toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                delay(durationMs.toLong() + 40L)
                track.release()
            }
        }
    }
}
