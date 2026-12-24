package com.budsync.ai.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import androidx.core.content.ContextCompat
import com.budsync.ai.model.AiAudioState
import com.budsync.ai.model.AudioControlMode
import com.budsync.ai.model.NoiseEnvironment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Software-based Transparency Mode (live mic pass-through) and
 * AI Adaptive Noise Control (on-device ambient noise classification + adaptive masking).
 * Works with any generic Bluetooth earbuds over standard Android audio routing.
 */
class AiAudioEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(AiAudioState())
    val state: StateFlow<AiAudioState> = _state.asStateFlow()

    private var engineJob: Job? = null

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun setMode(mode: AudioControlMode) {
        stopEngine()
        if (mode == AudioControlMode.OFF) {
            _state.update {
                it.copy(
                    mode = AudioControlMode.OFF,
                    isEngineRunning = false,
                    isSimulatedFeed = false,
                    ambientDb = 36f,
                    spectrumBars = List(20) { 0.12f },
                    statusMessage = "Standard playback — processing off"
                )
            }
            return
        }

        val hasPerm = hasMicPermission()
        _state.update {
            it.copy(
                mode = mode,
                isEngineRunning = true,
                isSimulatedFeed = !hasPerm,
                statusMessage = if (hasPerm) {
                    if (mode == AudioControlMode.TRANSPARENCY) {
                        "Live mic pass-through active"
                    } else {
                        "On-device AI noise analysis & adaptive masking active"
                    }
                } else {
                    "Preview analyzer active (grant mic permission for live audio)"
                }
            )
        }

        engineJob = if (hasPerm) {
            scope.launch(Dispatchers.IO) { runLiveAudioLoop(mode) }
        } else {
            scope.launch(Dispatchers.Default) { runSimulatedAnalyzer(mode) }
        }
    }

    fun setAmbientGain(gain: Float) {
        _state.update { it.copy(ambientGain = gain.coerceIn(0.2f, 2.0f)) }
    }

    fun setMaskingIntensity(intensity: Float) {
        _state.update { it.copy(maskingIntensity = intensity.coerceIn(0f, 1f)) }
    }

    fun setVoiceFocus(enabled: Boolean) {
        _state.update { it.copy(voiceFocusEnabled = enabled) }
    }

    fun setAdaptiveAutoMask(enabled: Boolean) {
        _state.update { it.copy(adaptiveAutoMask = enabled) }
    }

    @SuppressLint("MissingPermission")
    private suspend fun runLiveAudioLoop(mode: AudioControlMode) {
        val sampleRate = 16000
        val minRecBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(1024)

        val minTrackBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(1024)

        val audioRecord = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minRecBuf * 2
            )
        } catch (_: Throwable) {
            runSimulatedAnalyzer(mode)
            return
        }

        if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
            audioRecord.release()
            runSimulatedAnalyzer(mode)
            return
        }

        var noiseSuppressor: NoiseSuppressor? = null
        var agc: AutomaticGainControl? = null
        if (mode == AudioControlMode.TRANSPARENCY) {
            try {
                if (NoiseSuppressor.isAvailable()) {
                    noiseSuppressor = NoiseSuppressor.create(audioRecord.audioSessionId)?.apply {
                        enabled = true
                    }
                }
                if (AutomaticGainControl.isAvailable()) {
                    agc = AutomaticGainControl.create(audioRecord.audioSessionId)?.apply {
                        enabled = true
                    }
                }
            } catch (_: Throwable) {
            }
        }

        val audioTrack = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minTrackBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            audioRecord.release()
            runSimulatedAnalyzer(mode)
            return
        }

        val frameSize = 512
        val inputBuf = ShortArray(frameSize)
        val outputBuf = ShortArray(frameSize)

        // Filter state for Voice Focus (simple 1st-order high-pass + smoothing)
        var prevIn = 0f
        var hpOut = 0f
        var lpState = 0f

        // Pink / Brown noise generator state for adaptive masking
        var brownState = 0f
        var b0 = 0f; var b1 = 0f; var b2 = 0f
        var frameCount = 0

        try {
            audioRecord.startRecording()
            audioTrack.play()

            while (coroutineContext.isActive) {
                val read = audioRecord.read(inputBuf, 0, frameSize)
                if (read <= 0) {
                    delay(10)
                    continue
                }

                val snap = _state.value
                var sumSq = 0.0
                var lowSum = 0.0
                var midSum = 0.0
                var zeroCrossings = 0

                for (i in 0 until read) {
                    val x = inputBuf[i] / 32768f
                    sumSq += x * x

                    // Simple low-pass splits low rumble vs mid/speech energy
                    lpState = lpState * 0.92f + x * 0.08f
                    val high = x - lpState
                    lowSum += lpState * lpState
                    midSum += high * high

                    if (i > 0 && ((inputBuf[i] >= 0) != (inputBuf[i - 1] >= 0))) {
                        zeroCrossings++
                    }

                    if (mode == AudioControlMode.TRANSPARENCY) {
                        var processed = x
                        if (snap.voiceFocusEnabled) {
                            // High-pass ~250 Hz to cut wind/traffic hum and emphasize speech
                            hpOut = 0.88f * (hpOut + x - prevIn)
                            prevIn = x
                            processed = hpOut * 1.15f
                        }
                        val outSample = (processed * snap.ambientGain * 32767f)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        outputBuf[i] = outSample.toShort()
                    } else {
                        // AI Noise Control: generate adaptive masking noise matched to environment
                        val white = Random.nextFloat() * 2f - 1f
                        brownState = (brownState + 0.03f * white).coerceIn(-1f, 1f)
                        b0 = 0.997f * b0 + white * 0.029f
                        b1 = 0.985f * b1 + white * 0.032f
                        b2 = 0.950f * b2 + white * 0.048f
                        val pink = (b0 + b1 + b2 + white * 0.08f).coerceIn(-1f, 1f)

                        val envMask = if (snap.adaptiveAutoMask) {
                            (snap.environment.recommendedMask * 0.65f + snap.maskingIntensity * 0.35f)
                        } else {
                            snap.maskingIntensity
                        }

                        // Traffic gets deeper brown noise; voices/crowd get fuller pink noise
                        val noiseMix = when (snap.environment) {
                            NoiseEnvironment.TRAFFIC -> brownState * 0.85f + pink * 0.15f
                            NoiseEnvironment.OFFICE -> pink * 0.80f + brownState * 0.20f
                            NoiseEnvironment.CROWD -> pink * 0.70f + brownState * 0.30f
                            NoiseEnvironment.QUIET -> brownState * 0.95f
                        }

                        val maskSample = (noiseMix * envMask * 5200f)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        outputBuf[i] = maskSample.toShort()
                    }
                }

                audioTrack.write(outputBuf, 0, read)

                frameCount++
                if (frameCount % 3 == 0) {
                    val rms = sqrt(sumSq / read).toFloat().coerceAtLeast(1e-5f)
                    val dbFs = 20f * log10(rms)
                    val estDbSpl = (dbFs + 96f).coerceIn(24f, 102f)

                    val lowEnergy = sqrt(lowSum / read).toFloat().times(3.5f).coerceIn(0f, 1f)
                    val midEnergy = sqrt(midSum / read).toFloat().times(3.5f).coerceIn(0f, 1f)
                    val zcrRatio = (zeroCrossings.toFloat() / read).coerceIn(0f, 1f)
                    val highEnergy = (zcrRatio * 2.2f).coerceIn(0f, 1f)

                    val env = classifyEnvironment(estDbSpl, lowEnergy, midEnergy, zcrRatio)
                    val bars = buildSpectrumBars(lowEnergy, midEnergy, highEnergy, estDbSpl)

                    _state.update {
                        it.copy(
                            ambientDb = estDbSpl,
                            lowFreqEnergy = lowEnergy,
                            midFreqEnergy = midEnergy,
                            highFreqEnergy = highEnergy,
                            environment = env,
                            spectrumBars = bars,
                            maskingIntensity = if (mode == AudioControlMode.AI_ANC && it.adaptiveAutoMask) {
                                it.maskingIntensity * 0.88f + env.recommendedMask * 0.12f
                            } else {
                                it.maskingIntensity
                            }
                        )
                    }
                }
            }
        } catch (_: Throwable) {
        } finally {
            try {
                noiseSuppressor?.release()
                agc?.release()
                audioRecord.stop()
                audioRecord.release()
                audioTrack.stop()
                audioTrack.release()
            } catch (_: Throwable) {
            }
        }
    }

    private suspend fun runSimulatedAnalyzer(mode: AudioControlMode) {
        var step = 0
        while (coroutineContext.isActive) {
            val phase = step * 0.18f
            val cycleEnv = when ((step / 45) % 4) {
                0 -> NoiseEnvironment.OFFICE
                1 -> NoiseEnvironment.TRAFFIC
                2 -> NoiseEnvironment.CROWD
                else -> NoiseEnvironment.QUIET
            }
            val baseDb = when (cycleEnv) {
                NoiseEnvironment.QUIET -> 36f
                NoiseEnvironment.OFFICE -> 54f
                NoiseEnvironment.TRAFFIC -> 71f
                NoiseEnvironment.CROWD -> 79f
            }
            val estDb = (baseDb + sin(phase) * 4f).coerceIn(28f, 95f)
            val low = when (cycleEnv) {
                NoiseEnvironment.TRAFFIC -> 0.78f
                NoiseEnvironment.CROWD -> 0.65f
                NoiseEnvironment.OFFICE -> 0.30f
                NoiseEnvironment.QUIET -> 0.16f
            }
            val mid = when (cycleEnv) {
                NoiseEnvironment.OFFICE -> 0.72f
                NoiseEnvironment.CROWD -> 0.76f
                NoiseEnvironment.TRAFFIC -> 0.45f
                NoiseEnvironment.QUIET -> 0.18f
            }
            val high = (0.18f + abs(sin(phase * 1.4f)) * 0.42f).coerceIn(0f, 1f)
            val bars = List(20) { idx ->
                val t = idx / 19f
                val band = if (t < 0.35f) low else if (t < 0.7f) mid else high
                val wave = 0.65f + 0.35f * abs(sin(phase + idx * 0.55f))
                (band * wave).coerceIn(0.08f, 1f)
            }

            _state.update {
                it.copy(
                    ambientDb = estDb,
                    lowFreqEnergy = low,
                    midFreqEnergy = mid,
                    highFreqEnergy = high,
                    environment = cycleEnv,
                    spectrumBars = bars,
                    isSimulatedFeed = true,
                    maskingIntensity = if (mode == AudioControlMode.AI_ANC && it.adaptiveAutoMask) {
                        it.maskingIntensity * 0.85f + cycleEnv.recommendedMask * 0.15f
                    } else {
                        it.maskingIntensity
                    }
                )
            }
            step++
            delay(140)
        }
    }

    private fun classifyEnvironment(
        db: Float,
        low: Float,
        mid: Float,
        zcr: Float
    ): NoiseEnvironment {
        return when {
            db < 46f -> NoiseEnvironment.QUIET
            db >= 74f -> NoiseEnvironment.CROWD
            low > mid * 1.15f && db >= 58f -> NoiseEnvironment.TRAFFIC
            zcr > 0.14f || mid >= low -> NoiseEnvironment.OFFICE
            else -> NoiseEnvironment.TRAFFIC
        }
    }

    private fun buildSpectrumBars(
        low: Float,
        mid: Float,
        high: Float,
        db: Float
    ): List<Float> {
        val energyScale = ((db - 25f) / 65f).coerceIn(0.18f, 1f)
        return List(20) { idx ->
            val pos = idx / 19f
            val base = when {
                pos < 0.33f -> low
                pos < 0.68f -> mid
                else -> high
            }
            val jitter = 0.72f + Random.nextFloat() * 0.45f
            (base * energyScale * jitter).coerceIn(0.08f, 1f)
        }
    }

    fun stopEngine() {
        engineJob?.cancel()
        engineJob = null
    }

    fun release() {
        stopEngine()
    }
}
