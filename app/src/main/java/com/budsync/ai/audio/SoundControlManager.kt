package com.budsync.ai.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.view.KeyEvent
import com.budsync.ai.model.EqBandUi
import com.budsync.ai.model.EqPreset
import com.budsync.ai.model.EqualizerState
import com.budsync.ai.model.FindBudsState
import com.budsync.ai.model.FindSide
import com.budsync.ai.model.MediaState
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
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

class SoundControlManager(
    context: Context,
    private val scope: CoroutineScope
) {
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _mediaState = MutableStateFlow(readCurrentMediaState())
    val mediaState: StateFlow<MediaState> = _mediaState.asStateFlow()

    private val _eqState = MutableStateFlow(EqualizerState())
    val eqState: StateFlow<EqualizerState> = _eqState.asStateFlow()

    private val _findState = MutableStateFlow(FindBudsState())
    val findState: StateFlow<FindBudsState> = _findState.asStateFlow()

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    private var chimeJob: Job? = null
    private var timerJob: Job? = null

    init {
        initAudioEffects()
    }

    private fun initAudioEffects() {
        try {
            // Attach to global output mix session 0; gracefully falls back if restricted by OEM
            val eq = Equalizer(0, 0).apply { enabled = true }
            equalizer = eq

            val numBands = eq.numberOfBands.toInt().coerceAtLeast(1)
            val range = eq.bandLevelRange // [minMb, maxMb]
            val bands = (0 until minOf(numBands, 5)).map { idx ->
                val centerHz = eq.getCenterFreq(idx.toShort()) / 1000
                val currentMb = eq.getBandLevel(idx.toShort())
                val normDb = if (range[1] > range[0]) {
                    ((currentMb - range[0]).toFloat() / (range[1] - range[0]) * 24f) - 12f
                } else {
                    0f
                }
                EqBandUi(
                    index = idx,
                    label = formatFreq(centerHz),
                    frequencyHz = centerHz,
                    levelDb = normDb.coerceIn(-12f, 12f)
                )
            }

            try {
                bassBoost = BassBoost(0, 0).apply { enabled = true }
            } catch (_: Throwable) {
            }
            try {
                virtualizer = Virtualizer(0, 0).apply { enabled = true }
            } catch (_: Throwable) {
            }

            _eqState.update {
                it.copy(
                    isHardwareSupported = true,
                    bands = bands.ifEmpty { it.bands },
                    statusMessage = "System Equalizer active (${bands.size} bands)"
                )
            }
        } catch (_: Throwable) {
            _eqState.update {
                it.copy(
                    isHardwareSupported = false,
                    statusMessage = "UI EQ profile ready (OEM limits global session 0)"
                )
            }
        }
    }

    fun refreshMediaState() {
        _mediaState.value = readCurrentMediaState()
    }

    private fun readCurrentMediaState(): MediaState {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val fraction = curVol.toFloat() / maxVol.toFloat()
        return MediaState(
            volumeFraction = fraction,
            volumePercent = (fraction * 100).roundToInt(),
            isMuted = curVol == 0,
            isPlaying = audioManager.isMusicActive,
            lastActionHint = _mediaStateSafeHint()
        )
    }

    private fun _mediaStateSafeHint(): String = try {
        if (audioManager.isMusicActive) "Audio playing on earbuds" else "Ready for media controls"
    } catch (_: Throwable) {
        "Ready for media controls"
    }

    fun setVolumeFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (clamped * maxVol).roundToInt()
        try {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        } catch (_: SecurityException) {
        }
        _mediaState.update {
            it.copy(
                volumeFraction = clamped,
                volumePercent = (clamped * 100).roundToInt(),
                isMuted = target == 0,
                lastActionHint = "Media volume set to ${(clamped * 100).roundToInt()}%"
            )
        }
    }

    fun toggleMute() {
        val currentlyMuted = _mediaState.value.isMuted
        val target = if (currentlyMuted) 0.5f else 0f
        setVolumeFraction(target)
    }

    fun sendMediaPlayPause() {
        dispatchKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        _mediaState.update {
            val next = !it.isPlaying
            it.copy(isPlaying = next, lastActionHint = if (next) "Sent Play command" else "Sent Pause command")
        }
    }

    fun sendMediaNext() {
        dispatchKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        _mediaState.update { it.copy(lastActionHint = "Skipped to next track") }
    }

    fun sendMediaPrevious() {
        dispatchKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        _mediaState.update { it.copy(lastActionHint = "Went to previous track") }
    }

    private fun dispatchKey(keyCode: Int) {
        try {
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        } catch (_: Throwable) {
        }
    }

    fun applyPreset(preset: EqPreset) {
        val updatedBands = _eqState.value.bands.mapIndexed { idx, band ->
            val targetDb = preset.bandsDb.getOrElse(idx) { 0f }
            applyBandToHardware(band.index, targetDb)
            band.copy(levelDb = targetDb)
        }
        setBassBoost(preset.bassBoost)
        _eqState.update {
            it.copy(
                activePreset = preset,
                bands = updatedBands,
                statusMessage = if (it.isHardwareSupported) {
                    "${preset.label} preset applied to audio output"
                } else {
                    "${preset.label} profile preview selected"
                }
            )
        }
    }

    fun setBandLevel(bandIndex: Int, levelDb: Float) {
        val clamped = levelDb.coerceIn(-12f, 12f)
        applyBandToHardware(bandIndex, clamped)
        _eqState.update { current ->
            current.copy(
                activePreset = EqPreset.CUSTOM,
                bands = current.bands.map { band ->
                    if (band.index == bandIndex) band.copy(levelDb = clamped) else band
                }
            )
        }
    }

    private fun applyBandToHardware(bandIndex: Int, levelDb: Float) {
        val eq = equalizer ?: return
        try {
            if (bandIndex < eq.numberOfBands) {
                val range = eq.bandLevelRange
                val norm = (levelDb + 12f) / 24f
                val targetMb = (range[0] + norm * (range[1] - range[0])).roundToInt().toShort()
                eq.setBandLevel(bandIndex.toShort(), targetMb)
            }
        } catch (_: Throwable) {
        }
    }

    fun setBassBoost(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        try {
            bassBoost?.setStrength((clamped * 1000).roundToInt().toShort())
        } catch (_: Throwable) {
        }
        _eqState.update { it.copy(bassBoost = clamped) }
    }

    fun setVirtualizer(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        try {
            virtualizer?.setStrength((clamped * 1000).roundToInt().toShort())
        } catch (_: Throwable) {
        }
        _eqState.update { it.copy(virtualizer = clamped) }
    }

    fun setFindSide(side: FindSide) {
        _findState.update { it.copy(selectedSide = side) }
    }

    fun setFindVolume(volume: Float) {
        _findState.update { it.copy(toneVolume = volume.coerceIn(0.15f, 1f)) }
    }

    fun toggleFindChime() {
        if (_findState.value.isPlaying) {
            stopFindChime()
        } else {
            startFindChime()
        }
    }

    private fun startFindChime() {
        stopFindChime()
        _findState.update { it.copy(isPlaying = true, elapsedSeconds = 0) }

        timerJob = scope.launch(Dispatchers.Default) {
            var secs = 0
            while (isActive && _findState.value.isPlaying) {
                delay(1000)
                secs++
                _findState.update { it.copy(elapsedSeconds = secs) }
            }
        }

        chimeJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 44100
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Throwable) {
                _findState.update { it.copy(isPlaying = false) }
                return@launch
            }

            try {
                track.play()
                val chunkFrames = 2205 // 50ms stereo frames
                val buffer = ShortArray(chunkFrames * 2)
                var phase = 0.0
                var tick = 0

                while (isActive && _findState.value.isPlaying) {
                    val side = _findState.value.selectedSide
                    val amp = _findState.value.toneVolume * 28000f
                    val leftGain = if (side == FindSide.RIGHT) 0f else 1f
                    val rightGain = if (side == FindSide.LEFT) 0f else 1f

                    // Pulse pattern: 3 quick high chirps then brief pause
                    val slot = tick % 20
                    val isBeep = slot in listOf(0, 1, 2, 4, 5, 6, 8, 9, 10)
                    val freq = when {
                        slot < 4 -> 2600.0
                        slot < 8 -> 3100.0
                        else -> 3600.0
                    }

                    for (i in 0 until chunkFrames) {
                        val env = if (isBeep) {
                            val fade = minOf(i, chunkFrames - i, 180) / 180f
                            fade
                        } else {
                            0f
                        }
                        val sample = (sin(phase) * amp * env).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        buffer[i * 2] = (sample * leftGain).toInt().toShort()
                        buffer[i * 2 + 1] = (sample * rightGain).toInt().toShort()
                        phase += 2.0 * PI * freq / sampleRate
                        if (phase > 2.0 * PI) phase -= 2.0 * PI
                    }
                    track.write(buffer, 0, buffer.size)
                    tick++
                }
            } catch (_: Throwable) {
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun stopFindChime() {
        chimeJob?.cancel()
        timerJob?.cancel()
        chimeJob = null
        timerJob = null
        _findState.update { it.copy(isPlaying = false, elapsedSeconds = 0) }
    }

    fun release() {
        stopFindChime()
        try {
            equalizer?.release()
            bassBoost?.release()
            virtualizer?.release()
        } catch (_: Throwable) {
        }
        equalizer = null
        bassBoost = null
        virtualizer = null
    }

    private fun formatFreq(hz: Int): String {
        return if (hz >= 1000) {
            val k = hz / 1000f
            if (k % 1f == 0f) "${k.toInt()}k" else String.format("%.1fk", k)
        } else {
            "${hz}Hz"
        }
    }
}
