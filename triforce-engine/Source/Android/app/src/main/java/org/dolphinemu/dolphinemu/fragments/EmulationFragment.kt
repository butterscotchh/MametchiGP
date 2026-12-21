// SPDX-License-Identifier: GPL-2.0-or-later

package org.dolphinemu.dolphinemu.fragments

import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.view.LayoutInflater
import android.view.SurfaceHolder
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.dolphinemu.dolphinemu.NativeLibrary
import org.dolphinemu.dolphinemu.activities.EmulationActivity
import org.dolphinemu.dolphinemu.databinding.FragmentEmulationBinding
import org.dolphinemu.dolphinemu.features.netplay.NetplayManager
import org.dolphinemu.dolphinemu.features.settings.model.BooleanSetting
import org.dolphinemu.dolphinemu.features.settings.model.Settings
import org.dolphinemu.dolphinemu.opengp.bridge.DolphinTriforceBridge
import org.dolphinemu.dolphinemu.opengp.model.TargetResolutionPresets
import org.dolphinemu.dolphinemu.overlay.InputOverlay
import org.dolphinemu.dolphinemu.utils.AfterDirectoryInitializationRunner
import org.dolphinemu.dolphinemu.utils.Log
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

class EmulationFragment : Fragment(), SurfaceHolder.Callback {
    private var inputOverlay: InputOverlay? = null

    private var gamePaths: Array<String>? = null
    private var riivolution = false
    private var runWhenSurfaceIsValid = false
    private var loadPreviousTemporaryState = false
    private var launchSystemMenu = false
    @Volatile
    private var pendingColdReboot = false
    private var currentTargetResolutionPreset: String = "Native"
    private var lastAppliedFixedSize: Pair<Int, Int>? = null

    private var emulationActivity: EmulationActivity? = null

    private var _binding: FragmentEmulationBinding? = null
    private val binding get() = _binding!!

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is EmulationActivity) {
            emulationActivity = context
            NativeLibrary.setEmulationActivity(context)
        } else {
            throw IllegalStateException("EmulationFragment must have EmulationActivity parent")
        }
    }

    /**
     * Initialize anything that doesn't depend on the layout / views in here.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requireArguments().apply {
            gamePaths = getStringArray(KEY_GAMEPATHS)
            riivolution = getBoolean(KEY_RIIVOLUTION)
            launchSystemMenu = getBoolean(KEY_SYSTEM_MENU)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentEmulationBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // The new Surface created here will get passed to the native code via onSurfaceChanged.
        val surfaceView = binding.surfaceEmulation
        surfaceView.holder.addCallback(this)

        inputOverlay = binding.surfaceInputOverlay
        inputOverlay?.visibility =
            if (BooleanSetting.MAIN_SHOW_INPUT_OVERLAY.boolean) View.VISIBLE else View.GONE

        val doneButton = binding.doneControlConfig
        doneButton?.setOnClickListener { stopConfiguringControls() }

        if (inputOverlay != null) {
            val updateSurfacePosition = {
                val overlay = inputOverlay
                if (overlay != null) {
                    val overlayX = overlay.left
                    val overlayY = overlay.top
                    overlay.setSurfacePosition(
                        Rect(
                            surfaceView.left - overlayX,
                            surfaceView.top - overlayY,
                            surfaceView.right - overlayX,
                            surfaceView.bottom - overlayY
                        )
                    )
                }
            }
            view.post {
                updateSurfacePosition()
                applyTargetResolution(currentTargetResolutionPreset)
            }
            surfaceView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                updateSurfacePosition()
                applyTargetResolution(currentTargetResolutionPreset)
            }
        } else {
            view.post { applyTargetResolution(currentTargetResolutionPreset) }
            surfaceView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                applyTargetResolution(currentTargetResolutionPreset)
            }
        }
    }

    fun applyTargetResolution(preset: String) {
        val normalized = TargetResolutionPresets.normalize(preset)
        currentTargetResolutionPreset = normalized
        val localBinding = _binding ?: return
        val surfaceView = localBinding.surfaceEmulation
        val viewW = surfaceView.width
        val viewH = surfaceView.height
        if (viewW <= 0 || viewH <= 0) return

        val shortSide = TargetResolutionPresets.shortSidePx(normalized)
        val viewShort = min(viewW, viewH)
        if (shortSide == null || shortSide >= viewShort) {
            if (lastAppliedFixedSize != null) {
                lastAppliedFixedSize = null
                surfaceView.holder.setSizeFromLayout()
            }
            return
        }

        val scale = shortSide.toFloat() / viewShort.toFloat()
        val targetW = ((viewW * scale).roundToInt() and 1.inv()).coerceAtLeast(160)
        val targetH = ((viewH * scale).roundToInt() and 1.inv()).coerceAtLeast(160)
        val nextSize = targetW to targetH
        if (lastAppliedFixedSize != nextSize) {
            lastAppliedFixedSize = nextSize
            Log.debug("[EmulationFragment] Applying target resolution $normalized -> ${targetW}x${targetH} (view ${viewW}x${viewH})")
            surfaceView.holder.setFixedSize(targetW, targetH)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        lastAppliedFixedSize = null
        _binding = null
    }

    override fun onResume() {
        super.onResume()
        if (NativeLibrary.IsGameMetadataValid()) {
            inputOverlay?.refreshControls()
        }

        AfterDirectoryInitializationRunner().runWithLifecycle(this) {
            run(emulationActivity!!.isActivityRecreated)
        }
    }

    override fun onPause() {
        if (emulationActivity?.isRebootingEmulation != true &&
            NativeLibrary.IsRunningAndUnpaused() &&
            !NativeLibrary.IsShowingAlertMessage()
        ) {
            Log.debug("[EmulationFragment] Pausing emulation.")
            NativeLibrary.PauseEmulation(true)
        }
        super.onPause()
    }

    override fun onDestroy() {
        inputOverlay?.onDestroy()
        super.onDestroy()
    }

    override fun onDetach() {
        NativeLibrary.clearEmulationActivity(emulationActivity)
        super.onDetach()
    }

    fun toggleInputOverlayVisibility(settings: Settings?) {
        BooleanSetting.MAIN_SHOW_INPUT_OVERLAY.setBoolean(
            settings!!, !BooleanSetting.MAIN_SHOW_INPUT_OVERLAY.boolean
        )

        inputOverlay?.refreshControls()
    }

    fun initInputPointer() = inputOverlay?.initTouchPointer()

    fun refreshInputOverlay() {
        val showNativeOverlay = BooleanSetting.MAIN_SHOW_INPUT_OVERLAY.boolean
        inputOverlay?.visibility = if (showNativeOverlay) View.VISIBLE else View.GONE
        inputOverlay?.refreshControls()
        if (!showNativeOverlay && NativeLibrary.IsRunning()) {
            DolphinTriforceBridge.registerInputOverride(force = true)
        }
    }

    fun setInputOverlayVisible(visible: Boolean) {
        val showNativeOverlay = visible && BooleanSetting.MAIN_SHOW_INPUT_OVERLAY.boolean
        inputOverlay?.visibility = if (showNativeOverlay) View.VISIBLE else View.GONE
        if (showNativeOverlay) {
            inputOverlay?.refreshControls()
        }
    }

    fun refreshOverlayPointer() = inputOverlay?.refreshOverlayPointer()

    fun resetInputOverlay() = inputOverlay?.resetButtonPlacement()

    override fun surfaceCreated(holder: SurfaceHolder) {
        // We purposely don't do anything here.
        // All work is done in surfaceChanged, which we are guaranteed to get even for surface creation.
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        Log.debug("[EmulationFragment] Surface changed. Resolution: $width x $height")
        NativeLibrary.SurfaceChanged(holder.surface)
        if (runWhenSurfaceIsValid) {
            runWithValidSurface()
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        Log.debug("[EmulationFragment] Surface destroyed.")
        NativeLibrary.SurfaceDestroyed()
        runWhenSurfaceIsValid = true
    }

    fun resetEmulation() {
        Log.debug("[EmulationFragment] Resetting emulation.")
        NativeLibrary.ResetEmulation()
    }

    fun requestColdReboot() {
        Log.debug("[EmulationFragment] Requesting in-place cold reboot.")
        pendingColdReboot = true
        if (NativeLibrary.IsUninitialized()) {
            completeColdReboot()
        } else {
            stopEmulation()
        }
    }

    fun consumeColdReboot(): Boolean {
        if (!pendingColdReboot) return false
        pendingColdReboot = false
        return true
    }

    fun completeColdReboot() {
        lifecycleScope.launch {
            // Wait until Core::Shutdown finishes completely so we never overlap native threads
            var waitedMs = 0L
            while (!NativeLibrary.IsUninitialized() && waitedMs < 3000L) {
                delay(35L)
                waitedMs += 35L
            }
            if (!isAdded) return@launch
            // Persist previous card progress and load the newly selected card before booting
            emulationActivity?.syncActiveCardBeforeBootBlockingSafe()
            emulationActivity?.markColdRebootCompleted()
            loadPreviousTemporaryState = false
            deleteFile(temporaryStateFilePath)
            DolphinTriforceBridge.registerInputOverride(force = true)
            if (NativeLibrary.HasSurface()) {
                runWithValidSurface()
            } else {
                runWhenSurfaceIsValid = true
            }
        }
    }

    fun stopEmulation() {
        Log.debug("[EmulationFragment] Stopping emulation.")
        NativeLibrary.StopEmulation()
    }

    fun startConfiguringControls() {
        binding.doneControlConfig?.visibility = View.VISIBLE
        inputOverlay?.editMode = true
    }

    fun stopConfiguringControls() {
        binding.doneControlConfig?.visibility = View.GONE
        inputOverlay?.editMode = false
    }

    val isConfiguringControls: Boolean
        get() = inputOverlay != null && inputOverlay!!.isInEditMode

    private fun run(isActivityRecreated: Boolean) {
        if (isActivityRecreated) {
            if (NativeLibrary.IsUninitialized()) {
                loadPreviousTemporaryState = true
            } else {
                loadPreviousTemporaryState = false
                deleteFile(temporaryStateFilePath)
            }
        } else {
            Log.debug("[EmulationFragment] activity resumed or fresh start")
            loadPreviousTemporaryState = false
            // activity resumed without being killed or this is the first run
            deleteFile(temporaryStateFilePath)
        }

        // If the surface is set, run now. Otherwise, wait for it to get set.
        if (NativeLibrary.HasSurface()) {
            runWithValidSurface()
        } else {
            runWhenSurfaceIsValid = true
        }
    }

    private fun runWithValidSurface() {
        runWhenSurfaceIsValid = false
        if (NativeLibrary.IsUninitialized()) {
            NativeLibrary.SetIsBooting()
            val emulationThread = Thread({
                // Don't load temporary saves when launching Netplay, this path can trigger
                // when a game starts due to orientation changes caused by a mismatch in menu
                // vs emulation activity orientations.
                val netplaySession = NetplayManager.activeSession
                if (loadPreviousTemporaryState && netplaySession?.isLaunching != true) {
                    Log.debug("[EmulationFragment] Starting emulation thread from previous state.")
                    val paths = requireNotNull(gamePaths) {
                        "Cannot start emulation without any game paths"
                    }
                    NativeLibrary.Run(paths, riivolution, temporaryStateFilePath, true)
                }
                if (launchSystemMenu) {
                    Log.debug("[EmulationFragment] Starting emulation thread for the Wii Menu.")
                    NativeLibrary.RunSystemMenu()
                } else if (netplaySession?.isLaunching == true) {
                    Log.debug("[EmulationFragment] Starting emulation thread for Netplay.")
                    val paths = requireNotNull(gamePaths) {
                        "Cannot start emulation without any game paths"
                    }
                    lifecycleScope.launch {
                        netplaySession.stopGame.first()
                        stopEmulation()
                    }
                    netplaySession
                        .desyncMessages
                        .onEach { Toast.makeText(requireContext(), it.message(requireContext()), Toast.LENGTH_SHORT).show() }
                        .launchIn(lifecycleScope)
                    NativeLibrary.RunNetPlay(
                        paths,
                        riivolution,
                        netplaySession.consumeBootSessionData()
                    )
                } else {
                    Log.debug("[EmulationFragment] Starting emulation thread.")
                    val paths = requireNotNull(gamePaths) {
                        "Cannot start emulation without any game paths"
                    }
                    NativeLibrary.Run(paths, riivolution)
                }
                EmulationActivity.stopIgnoringLaunchRequests()
            }, "NativeEmulation")
            emulationThread.start()
        } else {
            if (!EmulationActivity.hasUserPausedEmulation && !NativeLibrary.IsShowingAlertMessage()) {
                Log.debug("[EmulationFragment] Resuming emulation.")
                NativeLibrary.UnPauseEmulation()
            }
        }
    }

    fun saveTemporaryState() = NativeLibrary.SaveStateAs(temporaryStateFilePath)

    private val temporaryStateFilePath: String
        get() = "${requireContext().filesDir}${File.separator}temp.sav"

    companion object {
        private const val KEY_GAMEPATHS = "gamepaths"
        private const val KEY_RIIVOLUTION = "riivolution"
        private const val KEY_SYSTEM_MENU = "systemMenu"

        fun newInstance(
            gamePaths: Array<String>?, riivolution: Boolean, systemMenu: Boolean
        ): EmulationFragment {
            val args = Bundle()
            args.apply {
                putStringArray(KEY_GAMEPATHS, gamePaths)
                putBoolean(KEY_RIIVOLUTION, riivolution)
                putBoolean(KEY_SYSTEM_MENU, systemMenu)
            }
            val fragment = EmulationFragment()
            fragment.arguments = args
            return fragment
        }

        private fun deleteFile(path: String) {
            try {
                val file = File(path)
                if (!file.delete()) {
                    Log.error("[EmulationFragment] Failed to delete ${file.absolutePath}")
                }
            } catch (ignored: Exception) {
            }
        }
    }
}
