package com.budsync.ai.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import androidx.core.content.ContextCompat
import com.budsync.ai.model.AiAudioState
import com.budsync.ai.model.AncProfile
import com.budsync.ai.model.AudioControlMode
import com.budsync.ai.model.MaskSoundType
import com.budsync.ai.model.NoiseEnvironment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Enhanced on-device AI Noise Control & Transparency Engine.
 * Defaults to SILENT mode (zero artificial air/hiss noise!) using live
 * 512-point FFT ambient analysis to drive optional smart media volume
 * adaptation and hiss-gated Transparency Mode.
 *
 * Users who explicitly want sound masking can opt into a gentle Warm Hum
 * or heavily low-passed Soft Blanket (<220 Hz, no harsh white/pink hiss).
 */
object AiAudioEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(AiAudioState())
    val state: StateFlow<AiAudioState> = _state.asStateFlow()

    private var engineJob: Job? = null

    // Smoothed class scores for hysteresis so environment doesn't flicker
    private var envScores = FloatArray(NoiseEnvironment.entries.size) { 0.2f }
    private var rollingNoiseFloorDb = 34f
    private var smoothMaskGain = 0.0f
    private var baselineMediaVolume: Int? = null
    private var appliedBoostSteps = 0

    fun hasMicPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startMode(context: Context, mode: AudioControlMode) {
        val appContext = context.applicationContext
        stopEngineLoopOnly()

        if (mode == AudioControlMode.OFF) {
            restoreBaselineVolume(appContext)
            _state.update {
                it.copy(
                    mode = AudioControlMode.OFF,
                    isEngineRunning = false,
                    isPausedForCall = false,
                    isSimulatedFeed = false,
                    adaptiveVolBoostSteps = 0,
                    ambientDb = 36f,
                    reductionEstimatePercent = 0,
                    spectrumBars = List(20) { 0.10f },
                    statusMessage = "Standard playback — processing off"
                )
            }
            return
        }

        // Capture user's current media volume once so adaptive boost can safely restore it
        if (baselineMediaVolume == null) {
            try {
                val am = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                baselineMediaVolume = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                appliedBoostSteps = 0
            } catch (_: Throwable) {
            }
        }

        val hasPerm = hasMicPermission(appContext)
        _state.update {
            it.copy(
                mode = mode,
                isEngineRunning = true,
                isPausedForCall = false,
                isSimulatedFeed = !hasPerm,
                statusMessage = if (hasPerm) {
                    if (mode == AudioControlMode.TRANSPARENCY) {
                        "Hiss-gated Transparency pass-through active"
                    } else if (it.maskSoundType == MaskSoundType.SILENT) {
                        "Silent AI Monitor active — zero added air noise"
                    } else {
                        "AI Noise Control • ${it.maskSoundType.label}"
                    }
                } else {
                    "Preview analyzer active (allow mic for live FFT audio)"
                }
            )
        }

        engineJob = if (hasPerm) {
            scope.launch(Dispatchers.IO) { runLiveFftAudioLoop(appContext, mode) }
        } else {
            scope.launch(Dispatchers.Default) { runSimulatedAnalyzer(appContext, mode) }
        }
    }

    fun setServiceActive(active: Boolean) {
        _state.update { it.copy(isServiceActive = active) }
    }

    fun setAlwaysOnEnabled(enabled: Boolean) {
        _state.update { it.copy(isAlwaysOnEnabled = enabled) }
    }

    fun setMaskSoundType(type: MaskSoundType) {
        _state.update {
            it.copy(
                maskSoundType = type,
                statusMessage = when {
                    it.mode != AudioControlMode.AI_ANC -> it.statusMessage
                    type == MaskSoundType.SILENT -> "Silent AI Monitor active — zero added air noise"
                    else -> "AI Noise Control • ${type.label}"
                }
            )
        }
    }

    fun setAdaptiveVolumeEnabled(enabled: Boolean) {
        _state.update {
            it.copy(
                adaptiveVolumeEnabled = enabled,
                adaptiveVolBoostSteps = if (!enabled) 0 else it.adaptiveVolBoostSteps
            )
        }
    }

    fun setNoiseGateEnabled(enabled: Boolean) {
        _state.update { it.copy(noiseGateEnabled = enabled) }
    }

    fun setAncProfile(profile: AncProfile) {
        _state.update {
            it.copy(
                ancProfile = profile,
                maskingIntensity = if (profile == AncProfile.AUTO_AI) it.maskingIntensity else profile.baseDepth,
                statusMessage = if (it.mode == AudioControlMode.AI_ANC) {
                    if (it.maskSoundType == MaskSoundType.SILENT) {
                        "Silent AI • ${profile.label} profile"
                    } else {
                        "AI Noise Control • ${profile.label} (${it.maskSoundType.label})"
                    }
                } else {
                    it.statusMessage
                }
            )
        }
    }

    fun setAutoPauseOnCalls(enabled: Boolean) {
        _state.update { it.copy(autoPauseOnCalls = enabled) }
    }

    fun setSpikeProtection(enabled: Boolean) {
        _state.update { it.copy(spikeProtectionEnabled = enabled) }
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

    fun stopAll(context: Context? = null) {
        stopEngineLoopOnly()
        context?.let { restoreBaselineVolume(it) }
        baselineMediaVolume = null
        appliedBoostSteps = 0
        _state.update {
            it.copy(
                mode = AudioControlMode.OFF,
                isEngineRunning = false,
                isServiceActive = false,
                isPausedForCall = false,
                isSimulatedFeed = false,
                adaptiveVolBoostSteps = 0,
                reductionEstimatePercent = 0,
                spectrumBars = List(20) { 0.10f },
                statusMessage = "AI Noise Control paused"
            )
        }
    }

    private fun restoreBaselineVolume(context: Context) {
        val base = baselineMediaVolume ?: return
        if (appliedBoostSteps == 0) return
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.setStreamVolume(AudioManager.STREAM_MUSIC, base, 0)
        } catch (_: Throwable) {
        }
        appliedBoostSteps = 0
    }

    private fun applyAdaptiveMediaVolume(context: Context, estDbSpl: Float) {
        val snap = _state.value
        if (!snap.adaptiveVolumeEnabled || snap.mode != AudioControlMode.AI_ANC) return
        val base = baselineMediaVolume ?: return
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (!am.isMusicActive) return
            val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val safeCap = (maxVol * 0.85f).roundToInt().coerceAtLeast(base)
            val desiredBoost = when {
                estDbSpl >= 76f -> 2
                estDbSpl >= 62f -> 1
                estDbSpl <= 50f -> 0
                else -> appliedBoostSteps
            }
            if (desiredBoost != appliedBoostSteps) {
                val target = (base + desiredBoost).coerceIn(0, safeCap)
                am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                appliedBoostSteps = desiredBoost
                _state.update { it.copy(adaptiveVolBoostSteps = desiredBoost) }
            }
        } catch (_: Throwable) {
        }
    }

    private fun stopEngineLoopOnly() {
        engineJob?.cancel()
        engineJob = null
    }

    private fun isPhoneCallActive(context: Context): Boolean {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.mode == AudioManager.MODE_IN_CALL ||
                am.mode == AudioManager.MODE_IN_COMMUNICATION ||
                am.mode == AudioManager.MODE_RINGTONE
        } catch (_: Throwable) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun runLiveFftAudioLoop(context: Context, mode: AudioControlMode) {
        val sampleRate = 16000
        val fftSize = 512
        val minRecBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(fftSize * 2)

        val minTrackBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(fftSize * 2)

        val audioRecord = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minRecBuf * 2
            )
        } catch (_: Throwable) {
            runSimulatedAnalyzer(context, mode)
            return
        }

        if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
            audioRecord.release()
            runSimulatedAnalyzer(context, mode)
            return
        }

        var noiseSuppressor: NoiseSuppressor? = null
        var agc: AutomaticGainControl? = null
        try {
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(audioRecord.audioSessionId)?.apply {
                    enabled = mode == AudioControlMode.TRANSPARENCY
                }
            }
            if (AutomaticGainControl.isAvailable()) {
                agc = AutomaticGainControl.create(audioRecord.audioSessionId)?.apply {
                    enabled = mode == AudioControlMode.TRANSPARENCY
                }
            }
        } catch (_: Throwable) {
        }

        val audioTrack = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(
                            if (mode == AudioControlMode.TRANSPARENCY) {
                                AudioAttributes.CONTENT_TYPE_SPEECH
                            } else {
                                AudioAttributes.CONTENT_TYPE_MUSIC
                            }
                        )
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
            runSimulatedAnalyzer(context, mode)
            return
        }

        val inputBuf = ShortArray(fftSize)
        val outputBuf = ShortArray(fftSize)
        val fftReal = FloatArray(fftSize)
        val fftImag = FloatArray(fftSize)
        val hannWindow = FloatArray(fftSize) { i ->
            (0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
        }

        // Filter states for Transparency Mode (Voice Focus HPF + Hiss Cut LPF + smooth Noise Gate)
        var prevIn = 0f
        var hpOut = 0f
        var transLp = 0f
        var gateGain = 0f

        // Smooth Warm Hum harmonic phase (zero static / zero air hiss)
        var humPhase = 0.0

        // 3-stage deeply low-passed brown state for Soft Blanket (<220 Hz, no hiss)
        var brownRaw = 0f
        var lp1 = 0f
        var lp2 = 0f
        var lp3 = 0f
        var frameCount = 0

        try {
            audioRecord.startRecording()
            audioTrack.play()

            while (coroutineContext.isActive) {
                val snap = _state.value

                // Auto-pause cleanly during phone/VoIP calls so mic never conflicts
                if (snap.autoPauseOnCalls && isPhoneCallActive(context)) {
                    if (!snap.isPausedForCall) {
                        _state.update {
                            it.copy(
                                isPausedForCall = true,
                                reductionEstimatePercent = 0,
                                statusMessage = "Paused automatically during phone call"
                            )
                        }
                    }
                    delay(350)
                    continue
                } else if (snap.isPausedForCall) {
                    _state.update {
                        it.copy(
                            isPausedForCall = false,
                            statusMessage = if (mode == AudioControlMode.TRANSPARENCY) {
                                "Hiss-gated Transparency resumed"
                            } else if (snap.maskSoundType == MaskSoundType.SILENT) {
                                "Silent AI Monitor resumed — zero air noise"
                            } else {
                                "AI Noise Control resumed"
                            }
                        )
                    }
                }

                val read = audioRecord.read(inputBuf, 0, fftSize)
                if (read <= 0) {
                    delay(12)
                    continue
                }

                var sumSq = 0.0
                for (i in 0 until read) {
                    val x = inputBuf[i] / 32768f
                    sumSq += x * x
                    if (i < fftSize) {
                        fftReal[i] = x * hannWindow[i]
                        fftImag[i] = 0f
                    }
                }

                val frameRms = sqrt(sumSq / read).toFloat().coerceAtLeast(1e-5f)
                val frameDb = (20f * log10(frameRms) + 96f).coerceIn(24f, 102f)

                var wroteAudio = false
                if (mode == AudioControlMode.TRANSPARENCY) {
                    val gateOpen = !snap.noiseGateEnabled || frameDb >= (rollingNoiseFloorDb + 5f)
                    val targetGate = if (gateOpen) 1f else 0f
                    for (i in 0 until read) {
                        val x = inputBuf[i] / 32768f
                        gateGain += (targetGate - gateGain) * (if (gateOpen) 0.008f else 0.0012f)
                        var processed = x
                        if (snap.voiceFocusEnabled) {
                            // High-pass ~260Hz to cut low wind/rumble
                            hpOut = 0.87f * (hpOut + x - prevIn)
                            prevIn = x
                            processed = hpOut
                        }
                        // Gentle low-pass (~3.8kHz) removes harsh mic preamp hiss/air sound
                        transLp = transLp * 0.42f + processed * 0.58f
                        outputBuf[i] = (transLp * gateGain * snap.ambientGain * 32767f)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()
                    }
                    wroteAudio = true
                } else if (snap.maskSoundType == MaskSoundType.SILENT) {
                    // PURE SILENCE: ZERO artificial air/hiss noise played into earbuds!
                    smoothMaskGain = 0f
                    wroteAudio = false
                } else {
                    val profile = snap.ancProfile
                    val targetMask = if (snap.adaptiveAutoMask && profile == AncProfile.AUTO_AI) {
                        snap.environment.recommendedMask * 0.65f + snap.maskingIntensity * 0.35f
                    } else if (profile != AncProfile.AUTO_AI) {
                        profile.baseDepth * 0.55f + snap.maskingIntensity * 0.45f
                    } else {
                        snap.maskingIntensity
                    }

                    for (i in 0 until read) {
                        val isSpike = snap.spikeProtectionEnabled && targetMask > smoothMaskGain
                        val alpha = if (isSpike) 0.00045f else 0.00010f
                        smoothMaskGain += (targetMask - smoothMaskGain) * alpha

                        val sampleFloat = if (snap.maskSoundType == MaskSoundType.WARM_HUM) {
                            // Smooth low harmonic drone (55 Hz + 110 Hz + 165 Hz) — zero hiss/air noise
                            humPhase += 2.0 * PI * 55.0 / sampleRate
                            if (humPhase > 2.0 * PI * 1000.0) humPhase -= 2.0 * PI * 1000.0
                            val breath = 0.78f + 0.22f * sin(humPhase * 0.006).toFloat()
                            val drone = (
                                sin(humPhase).toFloat() * 0.58f +
                                sin(humPhase * 2.0).toFloat() * 0.30f +
                                sin(humPhase * 3.0).toFloat() * 0.12f
                            ) * breath
                            drone * smoothMaskGain * 2800f
                        } else {
                            // Ultra-low-passed Soft Blanket (<220 Hz, 3 cascaded low-pass filters — no hiss)
                            val white = Random.nextFloat() * 2f - 1f
                            brownRaw = (brownRaw + 0.018f * white).coerceIn(-1f, 1f)
                            lp1 = lp1 * 0.90f + brownRaw * 0.10f
                            lp2 = lp2 * 0.88f + lp1 * 0.12f
                            lp3 = lp3 * 0.85f + lp2 * 0.15f
                            lp3 * smoothMaskGain * 4200f
                        }
                        outputBuf[i] = sampleFloat.toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()
                    }
                    wroteAudio = true
                }

                if (wroteAudio) {
                    audioTrack.write(outputBuf, 0, read)
                }

                frameCount++
                if (frameCount % 3 == 0) {
                    val estDbSpl = frameDb

                    // Update minimum-statistics noise floor slowly upward, quickly downward
                    rollingNoiseFloorDb = if (estDbSpl < rollingNoiseFloorDb) {
                        rollingNoiseFloorDb * 0.85f + estDbSpl * 0.15f
                    } else {
                        rollingNoiseFloorDb * 0.992f + estDbSpl * 0.008f
                    }

                    // Run 512-point Cooley-Tukey FFT on windowed mic frame
                    computeRadix2Fft(fftReal, fftImag)

                    // Bin width = 16000 / 512 = 31.25 Hz
                    val subBass = avgBandMagnitude(fftReal, fftImag, 1, 4)    // ~31-125 Hz
                    val lowMid = avgBandMagnitude(fftReal, fftImag, 4, 13)    // ~125-406 Hz
                    val speech = avgBandMagnitude(fftReal, fftImag, 13, 64)   // ~406-2000 Hz
                    val clatter = avgBandMagnitude(fftReal, fftImag, 64, 144) // ~2000-4500 Hz
                    val hiss = avgBandMagnitude(fftReal, fftImag, 144, 240)   // ~4500-7500 Hz

                    val lowEnergy = ((subBass * 0.6f + lowMid * 0.4f) * 3.8f).coerceIn(0f, 1f)
                    val midEnergy = (speech * 4.5f).coerceIn(0f, 1f)
                    val highEnergy = ((clatter * 0.6f + hiss * 0.4f) * 5.2f).coerceIn(0f, 1f)

                    val (env, confidence) = classifyWithHysteresis(
                        db = estDbSpl,
                        subBass = (subBass * 4.2f).coerceIn(0f, 1f),
                        low = lowEnergy,
                        mid = midEnergy,
                        high = highEnergy,
                        hiss = (hiss * 5.8f).coerceIn(0f, 1f)
                    )

                    val bars = buildFftBars(fftReal, fftImag, estDbSpl)
                    val estReduction = when {
                        mode != AudioControlMode.AI_ANC -> 0
                        snap.maskSoundType == MaskSoundType.SILENT -> 0
                        else -> (14 + smoothMaskGain * 46f).roundToInt().coerceIn(0, 62)
                    }

                    // Gently nudge music volume in loud surroundings (~every 1.5s)
                    if (frameCount % 15 == 0) {
                        applyAdaptiveMediaVolume(context, estDbSpl)
                    }

                    _state.update {
                        it.copy(
                            ambientDb = estDbSpl,
                            noiseFloorDb = rollingNoiseFloorDb,
                            reductionEstimatePercent = estReduction,
                            aiConfidencePercent = confidence,
                            lowFreqEnergy = lowEnergy,
                            midFreqEnergy = midEnergy,
                            highFreqEnergy = highEnergy,
                            environment = env,
                            spectrumBars = bars,
                            maskingIntensity = if (
                                mode == AudioControlMode.AI_ANC &&
                                it.maskSoundType != MaskSoundType.SILENT &&
                                it.adaptiveAutoMask &&
                                it.ancProfile == AncProfile.AUTO_AI
                            ) {
                                it.maskingIntensity * 0.90f + env.recommendedMask * 0.10f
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

    private suspend fun runSimulatedAnalyzer(context: Context, mode: AudioControlMode) {
        var step = 0
        while (coroutineContext.isActive) {
            val snap = _state.value
            if (snap.autoPauseOnCalls && isPhoneCallActive(context)) {
                _state.update {
                    it.copy(isPausedForCall = true, statusMessage = "Paused during phone call")
                }
                delay(400)
                continue
            }

            val phase = step * 0.18f
            val cycleEnv = when ((step / 38) % 5) {
                0 -> NoiseEnvironment.OFFICE
                1 -> NoiseEnvironment.TRAFFIC
                2 -> NoiseEnvironment.WIND
                3 -> NoiseEnvironment.CROWD
                else -> NoiseEnvironment.QUIET
            }
            val baseDb = when (cycleEnv) {
                NoiseEnvironment.QUIET -> 35f
                NoiseEnvironment.OFFICE -> 55f
                NoiseEnvironment.WIND -> 64f
                NoiseEnvironment.TRAFFIC -> 72f
                NoiseEnvironment.CROWD -> 81f
            }
            val estDb = (baseDb + sin(phase) * 3.8f).coerceIn(28f, 94f)
            val low = when (cycleEnv) {
                NoiseEnvironment.TRAFFIC -> 0.84f
                NoiseEnvironment.WIND -> 0.72f
                NoiseEnvironment.CROWD -> 0.66f
                NoiseEnvironment.OFFICE -> 0.30f
                NoiseEnvironment.QUIET -> 0.14f
            }
            val mid = when (cycleEnv) {
                NoiseEnvironment.OFFICE -> 0.76f
                NoiseEnvironment.CROWD -> 0.80f
                NoiseEnvironment.TRAFFIC -> 0.44f
                NoiseEnvironment.WIND -> 0.38f
                NoiseEnvironment.QUIET -> 0.16f
            }
            val high = when (cycleEnv) {
                NoiseEnvironment.WIND -> 0.74f
                NoiseEnvironment.CROWD -> 0.68f
                else -> (0.20f + abs(sin(phase * 1.3f)) * 0.35f).coerceIn(0f, 1f)
            }
            val bars = List(20) { idx ->
                val t = idx / 19f
                val band = if (t < 0.33f) low else if (t < 0.68f) mid else high
                val wave = 0.62f + 0.38f * abs(sin(phase + idx * 0.52f))
                (band * wave).coerceIn(0.08f, 1f)
            }

            val targetMask = if (mode == AudioControlMode.AI_ANC) {
                if (snap.ancProfile == AncProfile.AUTO_AI) cycleEnv.recommendedMask
                else snap.ancProfile.baseDepth
            } else 0f

            smoothMaskGain = smoothMaskGain * 0.84f + targetMask * 0.16f
            val estReduction = if (mode == AudioControlMode.AI_ANC) {
                (20 + smoothMaskGain * 52f).roundToInt().coerceIn(0, 74)
            } else 0

            _state.update {
                it.copy(
                    ambientDb = estDb,
                    noiseFloorDb = min(estDb - 6f, 42f).coerceAtLeast(26f),
                    reductionEstimatePercent = estReduction,
                    aiConfidencePercent = (86 + (abs(sin(phase * 0.5f)) * 11).roundToInt()).coerceIn(72, 97),
                    lowFreqEnergy = low,
                    midFreqEnergy = mid,
                    highFreqEnergy = high,
                    environment = cycleEnv,
                    spectrumBars = bars,
                    isSimulatedFeed = true,
                    isPausedForCall = false,
                    maskingIntensity = if (
                        mode == AudioControlMode.AI_ANC &&
                        it.adaptiveAutoMask &&
                        it.ancProfile == AncProfile.AUTO_AI
                    ) {
                        it.maskingIntensity * 0.86f + cycleEnv.recommendedMask * 0.14f
                    } else {
                        it.maskingIntensity
                    }
                )
            }
            step++
            delay(140)
        }
    }

    private fun classifyWithHysteresis(
        db: Float,
        subBass: Float,
        low: Float,
        mid: Float,
        high: Float,
        hiss: Float
    ): Pair<NoiseEnvironment, Int> {
        val raw = floatArrayOf(
            // QUIET
            if (db < 46f) 1.0f else (1f - (db - 46f) / 22f).coerceIn(0f, 1f),
            // OFFICE / VOICE
            (mid * 1.15f + (if (db in 45f..68f) 0.45f else 0.1f) - subBass * 0.35f).coerceIn(0f, 1.4f),
            // TRAFFIC / COMMUTE
            (subBass * 0.9f + low * 0.65f + (if (db >= 56f) 0.3f else 0f)).coerceIn(0f, 1.5f),
            // WIND / OUTDOOR
            (hiss * 0.85f + subBass * 0.55f + (if (db >= 52f) 0.25f else 0f) - mid * 0.25f).coerceIn(0f, 1.4f),
            // CROWD
            (if (db >= 72f) 0.7f + (mid + high) * 0.45f else (mid + high) * 0.3f).coerceIn(0f, 1.6f)
        )

        var bestIdx = 0
        var bestScore = -1f
        var total = 0.001f
        for (i in envScores.indices) {
            envScores[i] = envScores[i] * 0.78f + raw[i] * 0.22f
            total += envScores[i]
            if (envScores[i] > bestScore) {
                bestScore = envScores[i]
                bestIdx = i
            }
        }
        val confidence = (52f + (bestScore / total) * 75f).roundToInt().coerceIn(58, 98)
        return NoiseEnvironment.entries[bestIdx] to confidence
    }

    private fun buildFftBars(real: FloatArray, imag: FloatArray, db: Float): List<Float> {
        val energyScale = ((db - 24f) / 62f).coerceIn(0.20f, 1f)
        // Log-spaced FFT bin buckets from 31Hz up to ~7.5kHz
        val edges = intArrayOf(1, 2, 3, 4, 5, 6, 8, 10, 12, 16, 20, 26, 34, 44, 56, 72, 92, 118, 150, 190, 240)
        return List(20) { i ->
            val mag = avgBandMagnitude(real, imag, edges[i], edges[i + 1])
            (mag * 4.8f * energyScale).coerceIn(0.08f, 1f)
        }
    }

    private fun avgBandMagnitude(real: FloatArray, imag: FloatArray, startBin: Int, endBin: Int): Float {
        val lo = startBin.coerceIn(1, real.size / 2 - 1)
        val hi = endBin.coerceIn(lo + 1, real.size / 2)
        var sum = 0f
        for (k in lo until hi) {
            sum += sqrt(real[k] * real[k] + imag[k] * imag[k])
        }
        return (sum / (hi - lo)) / (real.size / 4f)
    }

    /**
     * In-place iterative Radix-2 Cooley-Tukey FFT.
     */
    private fun computeRadix2Fft(real: FloatArray, imag: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val angle = -2.0 * PI / len
            val wLenR = cos(angle).toFloat()
            val wLenI = sin(angle).toFloat()
            var i = 0
            while (i < n) {
                var wR = 1f
                var wI = 0f
                val half = len / 2
                for (k in 0 until half) {
                    val uR = real[i + k]
                    val uI = imag[i + k]
                    val vR = real[i + k + half] * wR - imag[i + k + half] * wI
                    val vI = real[i + k + half] * wI + imag[i + k + half] * wR
                    real[i + k] = uR + vR
                    imag[i + k] = uI + vI
                    real[i + k + half] = uR - vR
                    imag[i + k + half] = uI - vI
                    val nextWR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextWR
                }
                i += len
            }
            len = len shl 1
        }
    }
}
