package com.paisen.koe.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import com.paisen.koe.KoeApplication
import com.paisen.koe.MainActivity
import com.paisen.koe.audio.AudioCaptureResult
import com.paisen.koe.domain.model.BubbleState
import com.paisen.koe.domain.model.BubbleVisibilityMode
import com.paisen.koe.domain.model.ProcessingStage
import com.paisen.koe.domain.model.UserSettings
import com.paisen.koe.domain.pipeline.DictationContext
import com.paisen.koe.domain.provider.KoeFailure
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Foreground microphone service hosting the floating dictation bubble overlay. */
class KoeForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var bubbleController: FloatingBubbleController
    private var paused = false
    private var isRecording = false
    private var isProcessing = false
    private var activeSelectionContext = CommandSelectionContext(null, null, null)
    private var transientResetJob: Job? = null
    private var recorderObserveJob: Job? = null

    private val appContainer by lazy { (application as KoeApplication).container }

    override fun onCreate() {
        super.onCreate()
        KoeNotificationFactory.ensureChannel(this)
        bubbleController = FloatingBubbleController(
            context = this,
            callbacks = createCallbacks(),
            onPositionCommitted = { dockLeft, yFraction ->
                serviceScope.launch {
                    appContainer.repository.setBubbleDockPosition(dockLeft, yFraction)
                }
            },
        )
        observeVisibilityAndSettings()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            KoeNotificationFactory.ACTION_PAUSE_TOGGLE -> {
                paused = !paused
                KoeNotificationFactory.update(this, paused)
                refreshIdleVisibility()
            }
            KoeNotificationFactory.ACTION_STOP -> {
                serviceScope.launch { appContainer.repository.setBubbleEnabled(false) }
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                paused = false
                startForeground(
                    KoeNotificationFactory.NOTIFICATION_ID,
                    KoeNotificationFactory.build(this, paused),
                )
                serviceScope.launch {
                    val settings = appContainer.repository.currentSettings()
                    bubbleController.show(
                        dockLeft = settings.bubbleDockLeft,
                        yFraction = settings.bubbleDockYFraction,
                        edgeSnap = settings.bubbleEdgeSnap,
                    )
                    refreshIdleVisibility()
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        recorderObserveJob?.cancel()
        transientResetJob?.cancel()
        appContainer.audioCaptureManager.cancel()
        bubbleController.hide()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        serviceScope.launch {
            val settings = appContainer.repository.currentSettings()
            bubbleController.repositionForScreen(
                dockLeft = settings.bubbleDockLeft,
                yFraction = settings.bubbleDockYFraction,
            )
        }
    }

    private fun observeVisibilityAndSettings() {
        serviceScope.launch {
            combine(
                appContainer.repository.settingsFlow,
                appContainer.repository.stylesFlow,
                AccessibilityNodeBridge.snapshot,
            ) { settings, styles, a11y ->
                Triple(settings, styles, a11y)
            }.collect { (settings, styles, a11y) ->
                if (!settings.bubbleEnabled) {
                    bubbleController.hide()
                    stopSelf()
                    return@collect
                }
                bubbleController.updateEdgeSnap(settings.bubbleEdgeSnap)
                bubbleController.show(
                    dockLeft = settings.bubbleDockLeft,
                    yFraction = settings.bubbleDockYFraction,
                    edgeSnap = settings.bubbleEdgeSnap,
                )
                if (!isRecording && !isProcessing && transientResetJob?.isActive != true) {
                    val activeStyleName = styles.firstOrNull { it.id == settings.activeStyleId }?.name
                        ?: "Clean"
                    val showOrb = !paused && (
                        settings.bubbleVisibilityMode == BubbleVisibilityMode.ALWAYS_DOCKED ||
                            a11y.hasFocusedEditable
                        )
                    bubbleController.updateState(
                        if (showOrb) BubbleState.DockedIdle(activeStyleName) else BubbleState.Hidden,
                    )
                }
            }
        }
    }

    private fun refreshIdleVisibility() {
        if (isRecording || isProcessing) return
        serviceScope.launch {
            val settings = appContainer.repository.currentSettings()
            val styles = appContainer.repository.currentStyles()
            val a11y = AccessibilityNodeBridge.snapshot.value
            val activeStyleName = styles.firstOrNull { it.id == settings.activeStyleId }?.name ?: "Clean"
            val showOrb = !paused && (
                settings.bubbleVisibilityMode == BubbleVisibilityMode.ALWAYS_DOCKED ||
                    a11y.hasFocusedEditable
                )
            bubbleController.updateState(
                if (showOrb) BubbleState.DockedIdle(activeStyleName) else BubbleState.Hidden,
            )
        }
    }

    private fun startDictation(handsFree: Boolean) {
        if (isRecording || isProcessing) return
        transientResetJob?.cancel()
        activeSelectionContext = AccessibilityNodeBridge.capturePreRecordingContext()

        val startResult = appContainer.audioCaptureManager.start(serviceScope)
        if (startResult.isFailure) {
            showTransientError("Allow microphone permission")
            return
        }

        isRecording = true
        triggerHaptic()
        val isCmd = !activeSelectionContext.selectedText.isNullOrBlank()
        val selLen = activeSelectionContext.selectedText?.length ?: 0

        recorderObserveJob?.cancel()
        recorderObserveJob = serviceScope.launch {
            combine(
                appContainer.audioCaptureManager.amplitude,
                appContainer.audioCaptureManager.elapsedMs,
            ) { amp, elapsed -> amp to elapsed }.collect { (amp, elapsed) ->
                if (isRecording) {
                    bubbleController.updateState(
                        BubbleState.Recording(
                            amplitude = amp,
                            elapsedMs = elapsed,
                            isCommandMode = isCmd,
                            selectedCharCount = selLen,
                            isHandsFree = handsFree,
                        ),
                    )
                }
            }
        }
    }

    private fun finishDictation() {
        if (!isRecording) return
        isRecording = false
        recorderObserveJob?.cancel()
        isProcessing = true
        triggerHaptic()

        serviceScope.launch {
            val settings = appContainer.repository.currentSettings()
            val capture = appContainer.audioCaptureManager.stopAndEncode(settings.audioFormat)
            when (capture) {
                AudioCaptureResult.TooShort -> {
                    isProcessing = false
                    refreshIdleVisibility()
                }
                is AudioCaptureResult.Failed -> {
                    isProcessing = false
                    showTransientError(capture.message)
                }
                is AudioCaptureResult.Recorded -> runPipelineAndInsert(capture, settings)
            }
        }
    }

    private suspend fun runPipelineAndInsert(
        capture: AudioCaptureResult.Recorded,
        settings: UserSettings,
    ) {
        bubbleController.updateState(BubbleState.Processing(ProcessingStage.TRANSCRIBING))
        val result = appContainer.dictationPipeline.execute(
            context = DictationContext(
                audioBytes = capture.bytes,
                fileName = capture.fileName,
                mimeType = capture.mimeType,
                sttModel = settings.sttModel,
                cleanupModel = settings.cleanupModel,
                languageCode = settings.languageCode,
                activeStyleId = settings.activeStyleId,
                appPackage = activeSelectionContext.packageName,
                appLabel = activeSelectionContext.appLabel,
                selectedText = activeSelectionContext.selectedText,
                dictionary = appContainer.repository.currentDictionary(),
                snippets = appContainer.repository.currentSnippets(),
                styles = appContainer.repository.currentStyles(),
                appMappings = appContainer.repository.currentAppMappings(),
            ),
            onStageChanged = { stage -> bubbleController.updateState(BubbleState.Processing(stage)) },
        )
        isProcessing = false

        result.onSuccess { output ->
            appContainer.repository.saveDictation(output.entry)
            val inserted = AccessibilityNodeBridge.insertText(output.entry.finalText)
            if (inserted) {
                triggerHaptic()
                showTransientInserted(output.entry.wordCount)
            } else {
                showTransientError("Tap an input field to paste")
            }
        }.onFailure { err ->
            val msg = (err as? KoeFailure)?.userMessage ?: (err.message ?: "Dictation failed")
            showTransientError(msg)
        }
    }

    private fun cancelRecording() {
        isRecording = false
        recorderObserveJob?.cancel()
        appContainer.audioCaptureManager.cancel()
        refreshIdleVisibility()
    }

    private fun showTransientInserted(wordCount: Int) {
        transientResetJob?.cancel()
        transientResetJob = serviceScope.launch {
            bubbleController.updateState(
                BubbleState.Inserted(
                    wordCount = wordCount,
                    canUndo = AccessibilityNodeBridge.snapshot.value.canUndo,
                ),
            )
            delay(3000L)
            refreshIdleVisibility()
        }
    }

    private fun showTransientError(message: String) {
        transientResetJob?.cancel()
        transientResetJob = serviceScope.launch {
            bubbleController.updateState(BubbleState.Error(message))
            delay(2500L)
            refreshIdleVisibility()
        }
    }

    private fun createCallbacks(): BubbleCallbacks = BubbleCallbacks(
        onTapHandsFree = { if (isRecording) finishDictation() else startDictation(handsFree = true) },
        onPushToTalkStart = { startDictation(handsFree = false) },
        onPushToTalkRelease = { finishDictation() },
        onCancelRecording = { cancelRecording() },
        onFinishRecording = { finishDictation() },
        onDragMove = { dx, dy -> bubbleController.moveBy(dx, dy) },
        onDragEnd = { bubbleController.snapToEdgeAndCommit() },
        onSwipeInward = { openQuickMenu() },
        onCycleStyle = { cycleStyleInQuickMenu() },
        onUndo = {
            AccessibilityNodeBridge.undoLastInsertion()
            refreshIdleVisibility()
        },
        onOpenKoe = {
            val openIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(openIntent)
            refreshIdleVisibility()
        },
        onPauseBubble = {
            paused = true
            KoeNotificationFactory.update(this, paused)
            refreshIdleVisibility()
        },
        onDismissQuickMenu = { refreshIdleVisibility() },
    )

    private fun openQuickMenu() {
        serviceScope.launch {
            val settings = appContainer.repository.currentSettings()
            val styles = appContainer.repository.currentStyles()
            val styleName = styles.firstOrNull { it.id == settings.activeStyleId }?.name ?: "Clean"
            bubbleController.updateState(
                BubbleState.QuickMenu(
                    activeStyleName = styleName,
                    canUndo = AccessibilityNodeBridge.snapshot.value.canUndo,
                ),
            )
        }
    }

    private fun cycleStyleInQuickMenu() {
        serviceScope.launch {
            val settings = appContainer.repository.currentSettings()
            val styles = appContainer.repository.currentStyles()
            if (styles.isNotEmpty()) {
                val idx = styles.indexOfFirst { it.id == settings.activeStyleId }
                val next = styles[(idx + 1) % styles.size]
                appContainer.repository.setActiveStyle(next.id)
                bubbleController.updateState(
                    BubbleState.QuickMenu(
                        activeStyleName = next.name,
                        canUndo = AccessibilityNodeBridge.snapshot.value.canUndo,
                    ),
                )
            }
        }
    }

    private fun triggerHaptic() {
        serviceScope.launch {
            if (!appContainer.repository.currentSettings().hapticsEnabled) return@launch
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                ContextCompat.getSystemService(this@KoeForegroundService, Vibrator::class.java)
            }
            vibrator?.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    companion object {
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, KoeForegroundService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, KoeForegroundService::class.java))
        }
    }
}
