package com.budsync.ai.ai

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import com.budsync.ai.model.AiChatMessage
import com.budsync.ai.model.AiVoiceState
import com.budsync.ai.model.ChatRole
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

class AiVoiceAssistantManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onLocalCommand: (String) -> String?
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val messageId = AtomicLong(1L)

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<AiVoiceState> = _state.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var suppressNextClientError = false
    private var isRestarting = false

    init {
        initTts()
    }

    private fun loadInitialState(): AiVoiceState {
        val apiKey = prefs.getString(KEY_API_KEY, "") ?: ""
        val baseUrl = prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL
        val savedModel = prefs.getString(KEY_MODEL, DEFAULT_MODEL) ?: DEFAULT_MODEL
        // Automatically migrate retired/EOL model IDs to the active fast Lightning model
        val model = if (savedModel in RETIRED_MODELS) {
            prefs.edit().putString(KEY_MODEL, DEFAULT_MODEL).apply()
            DEFAULT_MODEL
        } else {
            savedModel
        }
        val welcome = if (apiKey.isNotBlank()) {
            "Nemotron (${model.substringAfterLast('/')}) is ready. Tap the mic to talk or give earbuds commands."
        } else {
            "Tap the mic for instant earbuds voice commands, or add your Nemotron API key in Settings for full AI conversations."
        }
        return AiVoiceState(
            hasApiKey = apiKey.isNotBlank(),
            apiBaseUrl = baseUrl,
            modelName = model,
            messages = listOf(
                AiChatMessage(
                    id = messageId.getAndIncrement(),
                    role = ChatRole.SYSTEM,
                    text = welcome
                )
            )
        )
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    tts?.language = Locale.getDefault()
                    tts?.setSpeechRate(1.02f)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _state.update {
                                it.copy(isSpeaking = true, statusText = "Speaking in earbuds...")
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            mainHandler.post {
                                _state.update {
                                    it.copy(
                                        isSpeaking = false,
                                        statusText = "Tap the mic to talk"
                                    )
                                }
                                if (_state.value.continuousMode && _state.value.isOpen && !_state.value.isThinking) {
                                    mainHandler.postDelayed({ startListening() }, 550)
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _state.update { it.copy(isSpeaking = false, statusText = "Tap the mic to talk") }
                        }
                    })
                }
            }
        } catch (_: Throwable) {
            ttsReady = false
        }
    }

    fun openSheet() {
        _state.update { it.copy(isOpen = true, errorMessage = null) }
    }

    fun closeSheet() {
        stopListening()
        stopSpeaking()
        _state.update { it.copy(isOpen = false) }
    }

    fun getSavedApiKey(): String = prefs.getString(KEY_API_KEY, "") ?: ""

    fun saveApiSettings(apiKey: String, baseUrl: String, model: String) {
        val cleanKey = apiKey.trim()
        val cleanUrl = baseUrl.trim().ifBlank { DEFAULT_BASE_URL }
        val cleanModel = model.trim().ifBlank { DEFAULT_MODEL }
        prefs.edit()
            .putString(KEY_API_KEY, cleanKey)
            .putString(KEY_BASE_URL, cleanUrl)
            .putString(KEY_MODEL, cleanModel)
            .apply()
        _state.update {
            it.copy(
                hasApiKey = cleanKey.isNotBlank(),
                apiBaseUrl = cleanUrl,
                modelName = cleanModel,
                errorMessage = null,
                statusText = if (cleanKey.isNotBlank()) "Nemotron connected" else "Using offline earbud commands"
            )
        }
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_API_KEY).apply()
        _state.update {
            it.copy(
                hasApiKey = false,
                statusText = "API key cleared — offline commands still work"
            )
        }
    }

    fun setSpeakReplies(enabled: Boolean) {
        if (!enabled) stopSpeaking()
        _state.update { it.copy(speakReplies = enabled) }
    }

    fun setContinuousMode(enabled: Boolean) {
        _state.update { it.copy(continuousMode = enabled) }
    }

    fun setUseEarbudsMic(enabled: Boolean) {
        _state.update { it.copy(useEarbudsMic = enabled) }
    }

    fun clearConversation() {
        stopSpeaking()
        val welcome = if (_state.value.hasApiKey) {
            "Conversation cleared. Ask Nemotron anything through your earbuds!"
        } else {
            "Conversation cleared. Try saying 'what's my battery' or 'turn on bass boost'."
        }
        _state.update {
            it.copy(
                messages = listOf(AiChatMessage(messageId.getAndIncrement(), ChatRole.SYSTEM, welcome)),
                errorMessage = null
            )
        }
    }

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun toggleListening() {
        if (_state.value.isListening) {
            stopListening()
        } else {
            stopSpeaking()
            startListening()
        }
    }

    fun startListening() {
        if (!hasMicPermission()) {
            _state.update { it.copy(errorMessage = "Allow microphone permission to talk.") }
            return
        }
        if (isRestarting) return
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _state.update {
                    it.copy(
                        isListening = false,
                        errorMessage = "Speech recognition isn't available on this phone. You can still type below!"
                    )
                }
                return@post
            }

            // Safely tear down any previous recognizer before creating a fresh one to avoid ERROR_CLIENT (code 5)
            val hadExisting = speechRecognizer != null
            if (hadExisting) {
                isRestarting = true
                suppressNextClientError = true
                try {
                    speechRecognizer?.cancel()
                    speechRecognizer?.destroy()
                } catch (_: Throwable) {
                }
                speechRecognizer = null
                mainHandler.postDelayed({
                    isRestarting = false
                    createAndStartRecognizer()
                }, 220)
            } else {
                createAndStartRecognizer()
            }
        }
    }

    private fun createAndStartRecognizer() {
        if (!_state.value.isOpen) return
        suppressNextClientError = false

        if (_state.value.useEarbudsMic) {
            routeBluetoothMic(true)
        }

        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.update {
                        it.copy(
                            isListening = true,
                            partialTranscript = "",
                            errorMessage = null,
                            statusText = "Listening..."
                        )
                    }
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _state.update { it.copy(statusText = "Processing...") }
                }

                override fun onError(error: Int) {
                    routeBluetoothMic(false)
                    if (error == SpeechRecognizer.ERROR_CLIENT && suppressNextClientError) {
                        suppressNextClientError = false
                        return
                    }
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — tap mic to try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard — tap mic to talk."
                        SpeechRecognizer.ERROR_AUDIO -> "Mic audio issue — check earbuds connection."
                        SpeechRecognizer.ERROR_NETWORK -> "Network needed for speech-to-text."
                        SpeechRecognizer.ERROR_CLIENT -> "Mic paused — tap to talk again."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Mic busy — wait a moment and tap again."
                        else -> "Tap the mic to talk again."
                    }
                    _state.update {
                        it.copy(
                            isListening = false,
                            partialTranscript = "",
                            statusText = msg
                        )
                    }
                }

                override fun onResults(results: Bundle?) {
                    routeBluetoothMic(false)
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    _state.update { it.copy(isListening = false, partialTranscript = "") }
                    if (spoken.isNotBlank()) {
                        submitUserText(spoken)
                    } else {
                        _state.update { it.copy(statusText = "Tap the mic to talk") }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _state.update { it.copy(partialTranscript = partial) }
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(intent)
        } catch (t: Throwable) {
            routeBluetoothMic(false)
            _state.update {
                it.copy(
                    isListening = false,
                    errorMessage = "Could not start mic: ${t.localizedMessage}"
                )
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            suppressNextClientError = true
            try {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            } catch (_: Throwable) {
            }
            speechRecognizer = null
            routeBluetoothMic(false)
            _state.update {
                it.copy(
                    isListening = false,
                    partialTranscript = "",
                    statusText = "Tap the mic to talk"
                )
            }
        }
    }

    fun submitUserText(rawText: String) {
        val text = rawText.trim()
        if (text.isBlank()) return

        appendMessage(ChatRole.USER, text)

        // Check fast local earbuds commands first (works offline, zero tokens!)
        val localReply = onLocalCommand(text)
        if (localReply != null) {
            appendMessage(ChatRole.ASSISTANT, localReply, isCommand = true)
            speakIfEnabled(localReply)
            return
        }

        val apiKey = getSavedApiKey()
        if (apiKey.isBlank()) {
            val fallback = "Add your Nemotron API key in Settings (gear icon) for full AI chat. For now, try commands like 'battery', 'bass boost', 'volume up', 'transparency', or 'find my earbuds'."
            appendMessage(ChatRole.ASSISTANT, fallback)
            speakIfEnabled(fallback)
            return
        }

        callNemotronApi(apiKey)
    }

    private fun callNemotronApi(apiKey: String) {
        val current = _state.value
        _state.update { it.copy(isThinking = true, errorMessage = null, statusText = "Asking Nemotron...") }

        val historySnapshot = current.messages
            .filter { it.role == ChatRole.USER || it.role == ChatRole.ASSISTANT }
            .takeLast(8)

        scope.launch {
            var result = withContext(Dispatchers.IO) {
                requestChatCompletion(
                    endpoint = current.apiBaseUrl,
                    apiKey = apiKey,
                    model = current.modelName,
                    history = historySnapshot
                )
            }

            // If user's saved model is retired (410) or missing (404), auto-retry with live Lightning model
            val errMsg = result.exceptionOrNull()?.message.orEmpty()
            if (result.isFailure &&
                current.modelName != DEFAULT_MODEL &&
                (errMsg.contains("HTTP 410") || errMsg.contains("HTTP 404") || errMsg.contains("end of life"))
            ) {
                saveApiSettings(apiKey, current.apiBaseUrl, DEFAULT_MODEL)
                result = withContext(Dispatchers.IO) {
                    requestChatCompletion(
                        endpoint = current.apiBaseUrl,
                        apiKey = apiKey,
                        model = DEFAULT_MODEL,
                        history = historySnapshot
                    )
                }
            }

            result.onSuccess { reply ->
                val clean = cleanForSpeech(reply)
                _state.update {
                    it.copy(isThinking = false, statusText = "Tap the mic to talk")
                }
                appendMessage(ChatRole.ASSISTANT, clean)
                speakIfEnabled(clean)
            }.onFailure { err ->
                val message = err.localizedMessage ?: "Failed to reach Nemotron API"
                _state.update {
                    it.copy(
                        isThinking = false,
                        errorMessage = message,
                        statusText = "API error — check key or model"
                    )
                }
                appendMessage(ChatRole.SYSTEM, "Could not reply: $message")
            }
        }
    }

    private fun requestChatCompletion(
        endpoint: String,
        apiKey: String,
        model: String,
        history: List<AiChatMessage>
    ): Result<String> {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(endpoint)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 30000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $apiKey")
            }

            val messagesArr = JSONArray().apply {
                put(
                    JSONObject().apply {
                        put("role", "system")
                        put(
                            "content",
                            "You are BudSync AI, a friendly voice assistant inside the user's Bluetooth earbuds. Reply concisely in 1 to 3 short spoken sentences. Avoid markdown symbols, bullet lists, or code blocks."
                        )
                    }
                )
                history.forEach { msg ->
                    put(
                        JSONObject().apply {
                            put("role", if (msg.role == ChatRole.USER) "user" else "assistant")
                            put("content", msg.text)
                        }
                    )
                }
            }

            val payload = JSONObject().apply {
                put("model", model)
                put("messages", messagesArr)
                put("temperature", 0.6)
                put("max_tokens", 320)
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
            }.orEmpty()

            if (code !in 200..299) {
                val parsedErr = runCatching {
                    val obj = JSONObject(body)
                    obj.optJSONObject("error")?.optString("message")
                        ?: obj.optString("detail")
                        ?: obj.optString("message")
                }.getOrNull().orEmpty().ifBlank { body.take(180) }
                return Result.failure(IllegalStateException("HTTP $code: $parsedErr"))
            }

            val json = JSONObject(body)
            val msgObj = json.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
            val rawContent = msgObj?.optString("content")?.trim().orEmpty()
            val clean = rawContent.replace(Regex("<think>[\\s\\S]*?</think>"), "").trim()

            if (clean.isBlank()) {
                Result.failure(IllegalStateException("Empty reply from model"))
            } else {
                Result.success(clean)
            }
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            conn?.disconnect()
        }
    }

    private fun appendMessage(role: ChatRole, text: String, isCommand: Boolean = false) {
        _state.update {
            it.copy(
                messages = it.messages + AiChatMessage(
                    id = messageId.getAndIncrement(),
                    role = role,
                    text = text,
                    isCommand = isCommand
                )
            )
        }
    }

    private fun speakIfEnabled(text: String) {
        if (!_state.value.speakReplies || !ttsReady) return
        val spoken = text.replace("*", "").replace("#", "").replace("`", "")
        tts?.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "budsync_ai_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Throwable) {
        }
        _state.update { it.copy(isSpeaking = false) }
    }

    private fun routeBluetoothMic(enable: Boolean) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (enable) {
                    val scoDevice = audioManager.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                    }
                    if (scoDevice != null) {
                        audioManager.setCommunicationDevice(scoDevice)
                    }
                } else {
                    audioManager.clearCommunicationDevice()
                }
            } else {
                @Suppress("DEPRECATION")
                if (enable) {
                    audioManager.startBluetoothSco()
                    audioManager.isBluetoothScoOn = true
                } else {
                    audioManager.isBluetoothScoOn = false
                    audioManager.stopBluetoothSco()
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun cleanForSpeech(raw: String): String {
        return raw.replace(Regex("<think>[\\s\\S]*?</think>"), "")
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .trim()
    }

    fun release() {
        mainHandler.post {
            suppressNextClientError = true
            try {
                speechRecognizer?.destroy()
            } catch (_: Throwable) {
            }
            speechRecognizer = null
        }
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {
        }
        tts = null
        routeBluetoothMic(false)
    }

    companion object {
        private const val PREFS_NAME = "budsync_ai_voice_prefs"
        private const val KEY_API_KEY = "nemotron_api_key"
        private const val KEY_BASE_URL = "nemotron_base_url"
        private const val KEY_MODEL = "nemotron_model"
        const val DEFAULT_BASE_URL = "https://integrate.api.nvidia.com/v1/chat/completions"
        const val DEFAULT_MODEL = "nvidia/nemotron-3.5-lightning-30b-a3b"
        private val RETIRED_MODELS = setOf(
            "nvidia/llama-3.1-nemotron-nano-8b-v1",
            "nvidia/nemotron-mini-4b-instruct",
            "nvidia/llama-3.3-nemotron-super-49b-v1"
        )
    }
}
