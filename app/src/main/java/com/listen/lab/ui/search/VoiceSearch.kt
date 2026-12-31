package com.listen.lab.ui.search

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.listen.lab.data.DebugLog as Log
import com.listen.lab.data.Pills
import com.listen.lab.data.recognize.Recognizer

private const val TAG = "VoiceSearch"
private const val READY_TIMEOUT_MS = 2_500L

/**
 * Coordinates in-app Android [SpeechRecognizer] voice search with automatic
 * fallback to the system [RecognizerIntent.ACTION_RECOGNIZE_SPEECH] sheet when
 * inline recognition is unavailable or rejected by the device's speech service.
 */
@Stable
internal class VoiceSearchController(
    private val onStart: () -> Unit,
    private val onStop: () -> Unit,
) {
    var listening by mutableStateOf(false)
        internal set
    var level by mutableFloatStateOf(0f)
        internal set
    var partial by mutableStateOf("")
        internal set

    fun toggle() {
        if (listening) onStop() else onStart()
    }

    fun stop() {
        if (listening) onStop()
    }
}

private class VoiceSessionState {
    var recognizer: SpeechRecognizer? = null
    var sessionId: Int = 0
    var ready: Boolean = false
    var speechStarted: Boolean = false
    var finished: Boolean = false
    var holdingFocus: Boolean = false
    var readyTimeout: Runnable? = null
}

@Composable
internal fun rememberVoiceSearch(onResult: (String) -> Unit): VoiceSearchController {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val latestOnResult by rememberUpdatedState(onResult)
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val session = remember { VoiceSessionState() }
    val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }
    val focusRequest = remember {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setOnAudioFocusChangeListener { }
            .build()
    }

    lateinit var controller: VoiceSearchController

    fun acquireFocus() {
        if (session.holdingFocus) return
        val granted = runCatching { audioManager?.requestAudioFocus(focusRequest) }.getOrNull() ==
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        session.holdingFocus = granted
    }

    fun releaseFocus() {
        if (!session.holdingFocus) return
        session.holdingFocus = false
        runCatching { audioManager?.abandonAudioFocusRequest(focusRequest) }
    }

    fun cancelReadyTimeout() {
        session.readyTimeout?.let { mainHandler.removeCallbacks(it) }
        session.readyTimeout = null
    }

    fun teardown(resetUi: Boolean) {
        cancelReadyTimeout()
        val current = session.recognizer
        session.recognizer = null
        if (current != null) {
            runCatching { current.cancel() }
            runCatching { current.destroy() }
        }
        releaseFocus()
        if (resetUi) {
            controller.listening = false
            controller.level = 0f
            controller.partial = ""
        }
    }

    val sheetLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        releaseFocus()
        Log.d(TAG, "System voice sheet finished: resultCode=${result.resultCode}")
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = extractBestSpeechResult(result.data?.extras)
            if (spoken != null) latestOnResult(spoken)
        }
    }

    fun launchSystemSheet() {
        Recognizer.cancel()
        teardown(resetUi = true)
        keyboard?.hide()
        val intent = buildVoiceRecognitionIntent(
            action = RecognizerIntent.ACTION_RECOGNIZE_SPEECH,
            packageName = context.packageName,
            prompt = "Say a song, artist, or album",
        )
        acquireFocus()
        Log.d(TAG, "Launching system RECOGNIZE_SPEECH sheet")
        val launched = runCatching { sheetLauncher.launch(intent) }
            .onFailure { Log.w(TAG, "System RECOGNIZE_SPEECH sheet failed", it) }
            .isSuccess
        if (!launched) {
            releaseFocus()
            Pills.error("Voice search isn't available on this device", context)
        }
    }

    fun startInline() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            Log.w(TAG, "Inline SpeechRecognizer unavailable; using system sheet")
            launchSystemSheet()
            return
        }
        Recognizer.cancel()
        teardown(resetUi = false)
        val token = ++session.sessionId
        session.ready = false
        session.speechStarted = false
        session.finished = false
        keyboard?.hide()
        acquireFocus()

        controller.listening = true
        controller.level = 0f
        controller.partial = ""

        val recognizer = runCatching {
            SpeechRecognizer.createSpeechRecognizer(context)
        }.onFailure { Log.w(TAG, "createSpeechRecognizer failed", it) }.getOrNull()
        if (recognizer == null) {
            session.finished = true
            teardown(resetUi = true)
            launchSystemSheet()
            return
        }
        session.recognizer = recognizer
        Log.d(TAG, "Starting inline SpeechRecognizer (session=$token)")

        recognizer.setRecognitionListener(object : RecognitionListener {
            private fun active() = session.sessionId == token && !session.finished

            override fun onReadyForSpeech(params: Bundle?) {
                if (!active()) return
                cancelReadyTimeout()
                session.ready = true
                Log.d(TAG, "onReadyForSpeech (session=$token)")
            }

            override fun onBeginningOfSpeech() {
                if (!active()) return
                cancelReadyTimeout()
                session.speechStarted = true
                Log.d(TAG, "onBeginningOfSpeech (session=$token)")
            }

            override fun onRmsChanged(rmsdB: Float) {
                if (!active()) return
                controller.level = normalizeRmsLevel(rmsdB)
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                if (!active()) return
                controller.level = 0f
                Log.d(TAG, "onEndOfSpeech (session=$token)")
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (!active()) return
                val text = extractBestSpeechResult(partialResults) ?: return
                controller.partial = text
            }

            override fun onResults(results: Bundle?) {
                if (!active()) return
                val spoken = extractBestSpeechResult(results) ?: controller.partial.trim().takeIf { it.isNotEmpty() }
                Log.d(TAG, "onResults (session=$token, hasResult=${spoken != null})")
                session.finished = true
                teardown(resetUi = true)
                if (spoken != null) {
                    latestOnResult(spoken)
                } else {
                    Pills.info("Didn't catch that. Try again.", context)
                }
            }

            override fun onError(error: Int) {
                if (!active()) return
                session.finished = true
                val partialText = controller.partial.trim()
                val hadSpeech = session.speechStarted
                val wasReady = session.ready
                Log.w(TAG, "onError=$error (session=$token, ready=$wasReady, hadSpeech=$hadSpeech, hasPartial=${partialText.isNotEmpty()})")
                teardown(resetUi = true)

                if (partialText.isNotEmpty() && isNoMatchOrTimeout(error)) {
                    latestOnResult(partialText)
                    return
                }
                if (shouldFallbackToSystemSheet(error, hadSpeech = hadSpeech, wasReady = wasReady)) {
                    launchSystemSheet()
                    return
                }
                when {
                    isNoMatchOrTimeout(error) -> Pills.info("Didn't catch that. Try again.", context)
                    error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        Pills.error("Voice search needs a network connection", context)
                    else -> Pills.error("Voice search couldn't finish. Try again.", context)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val timeout = Runnable {
            if (session.sessionId == token && !session.finished && !session.ready && !session.speechStarted) {
                Log.w(TAG, "SpeechRecognizer ready timeout after ${READY_TIMEOUT_MS}ms; falling back to system sheet")
                session.finished = true
                teardown(resetUi = true)
                launchSystemSheet()
            }
        }
        session.readyTimeout = timeout
        mainHandler.postDelayed(timeout, READY_TIMEOUT_MS)

        val intent = buildVoiceRecognitionIntent(
            action = RecognizerIntent.ACTION_RECOGNIZE_SPEECH,
            packageName = context.packageName,
        )
        runCatching { recognizer.startListening(intent) }.onFailure {
            Log.w(TAG, "startListening failed", it)
            if (session.sessionId == token && !session.finished) {
                session.finished = true
                teardown(resetUi = true)
                launchSystemSheet()
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        Log.d(TAG, "RECORD_AUDIO permission result: granted=$granted")
        if (granted) {
            startInline()
        } else {
            val activity = context.findActivity()
            val permanentlyDenied = activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)
            if (permanentlyDenied) {
                Pills.withAction("Microphone permission is off", "Settings", Pills.Kind.INFO) {
                    openAppSettings(context)
                }
            } else {
                Pills.info("Listen Lab needs the microphone to listen", context)
            }
        }
    }

    fun startVoice() {
        val start = {
            val available = SpeechRecognizer.isRecognitionAvailable(context)
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            Log.d(TAG, "startVoice: recognitionAvailable=$available, recordAudioGranted=$granted")
            if (!available) {
                launchSystemSheet()
            } else if (granted) {
                startInline()
            } else {
                keyboard?.hide()
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) start() else mainHandler.post(start)
    }

    fun stopVoice() {
        val stop = {
            session.finished = true
            session.sessionId++
            teardown(resetUi = true)
        }
        if (Looper.myLooper() == Looper.getMainLooper()) stop() else mainHandler.post(stop)
    }

    val latestStart by rememberUpdatedState(::startVoice)
    val latestStop by rememberUpdatedState(::stopVoice)
    controller = remember {
        VoiceSearchController(
            onStart = { latestStart() },
            onStop = { latestStop() },
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            session.finished = true
            session.sessionId++
            teardown(resetUi = true)
        }
    }

    return controller
}

internal fun buildVoiceRecognitionIntent(
    action: String,
    packageName: String,
    prompt: String? = null,
): Intent = Intent(action).apply {
    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
    if (prompt != null) putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
}

internal fun extractBestSpeechResult(bundle: Bundle?): String? =
    bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        ?.firstOrNull { it.isNotBlank() }
        ?.trim()

internal fun normalizeRmsLevel(rmsdB: Float): Float =
    ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)

internal fun isNoMatchOrTimeout(error: Int): Boolean =
    error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT

internal fun shouldFallbackToSystemSheet(error: Int, hadSpeech: Boolean, wasReady: Boolean): Boolean {
    if (error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) return false
    if (isNoMatchOrTimeout(error)) return !wasReady && !hadSpeech
    return !hadSpeech
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
