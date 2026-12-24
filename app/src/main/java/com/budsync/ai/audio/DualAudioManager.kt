package com.budsync.ai.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import com.budsync.ai.model.DualPlayState
import com.budsync.ai.model.DualTrackState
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
import kotlin.math.sin

/**
 * Plays two independent audio tracks simultaneously — one panned hard Left
 * and one panned hard Right — over any standard stereo Bluetooth earbuds.
 */
class DualAudioManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(DualPlayState())
    val state: StateFlow<DualPlayState> = _state.asStateFlow()

    private var leftPlayer: MediaPlayer? = null
    private var rightPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var demoJob: Job? = null

    private var swapped = false

    fun loadTrack(isLeft: Boolean, uri: Uri) {
        stopDemoTone()
        val displayName = resolveDisplayName(uri)
        val sideLabel = if (isLeft) "Left" else "Right"

        val newPlayer = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
        }

        try {
            newPlayer.setDataSource(context, uri)
            newPlayer.prepare()
            newPlayer.isLooping = true
            val duration = newPlayer.duration.coerceAtLeast(0)

            newPlayer.setOnCompletionListener { mp ->
                val completedLeft = (mp === leftPlayer)
                updateTrack(completedLeft) { it.copy(isPlaying = false, positionMs = 0) }
            }

            if (isLeft) {
                releasePlayer(leftPlayer)
                leftPlayer = newPlayer
            } else {
                releasePlayer(rightPlayer)
                rightPlayer = newPlayer
            }

            applyChannelGains()
            updateTrack(isLeft) {
                it.copy(
                    title = displayName,
                    uriString = uri.toString(),
                    isLoaded = true,
                    isPlaying = false,
                    positionMs = 0,
                    durationMs = duration,
                    errorMessage = null
                )
            }
        } catch (t: Throwable) {
            releasePlayer(newPlayer)
            updateTrack(isLeft) {
                it.copy(
                    isLoaded = false,
                    isPlaying = false,
                    errorMessage = "Could not load $sideLabel song: ${t.localizedMessage ?: "unsupported file"}"
                )
            }
        }
    }

    fun togglePlay(isLeft: Boolean) {
        stopDemoTone()
        val player = if (isLeft) leftPlayer else rightPlayer
        val track = if (isLeft) _state.value.left else _state.value.right
        if (player == null || !track.isLoaded) return

        try {
            if (player.isPlaying) {
                player.pause()
                updateTrack(isLeft) { it.copy(isPlaying = false) }
            } else {
                applyChannelGains()
                player.start()
                updateTrack(isLeft) { it.copy(isPlaying = true, errorMessage = null) }
                ensureProgressLoop()
            }
        } catch (_: Throwable) {
            updateTrack(isLeft) { it.copy(isPlaying = false, errorMessage = "Playback error") }
        }
    }

    fun playOrPauseBoth() {
        stopDemoTone()
        val anyPlaying = _state.value.left.isPlaying || _state.value.right.isPlaying
        if (anyPlaying) {
            pauseAll()
        } else {
            applyChannelGains()
            if (_state.value.left.isLoaded) {
                try {
                    leftPlayer?.start()
                    updateTrack(true) { it.copy(isPlaying = true) }
                } catch (_: Throwable) {
                }
            }
            if (_state.value.right.isLoaded) {
                try {
                    rightPlayer?.start()
                    updateTrack(false) { it.copy(isPlaying = true) }
                } catch (_: Throwable) {
                }
            }
            ensureProgressLoop()
        }
    }

    fun pauseAll() {
        try {
            if (leftPlayer?.isPlaying == true) leftPlayer?.pause()
        } catch (_: Throwable) {
        }
        try {
            if (rightPlayer?.isPlaying == true) rightPlayer?.pause()
        } catch (_: Throwable) {
        }
        stopDemoTone()
        _state.update {
            it.copy(
                left = it.left.copy(isPlaying = false),
                right = it.right.copy(isPlaying = false)
            )
        }
    }

    fun stopAll() {
        stopDemoTone()
        listOf(leftPlayer to true, rightPlayer to false).forEach { (player, isLeft) ->
            try {
                player?.pause()
                player?.seekTo(0)
            } catch (_: Throwable) {
            }
            updateTrack(isLeft) { it.copy(isPlaying = false, positionMs = 0) }
        }
    }

    fun seekTo(isLeft: Boolean, positionMs: Int) {
        val player = if (isLeft) leftPlayer else rightPlayer
        val track = if (isLeft) _state.value.left else _state.value.right
        if (player == null || !track.isLoaded) return
        val clamped = positionMs.coerceIn(0, track.durationMs.coerceAtLeast(0))
        try {
            player.seekTo(clamped)
            updateTrack(isLeft) { it.copy(positionMs = clamped) }
        } catch (_: Throwable) {
        }
    }

    fun setVolume(isLeft: Boolean, volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        updateTrack(isLeft) { it.copy(volume = clamped) }
        applyChannelGains()
    }

    fun setPureIsolation(pure: Boolean) {
        _state.update { it.copy(pureIsolation = pure) }
        applyChannelGains()
    }

    fun swapChannels() {
        swapped = !swapped
        val oldLeftPlayer = leftPlayer
        leftPlayer = rightPlayer
        rightPlayer = oldLeftPlayer

        _state.update {
            it.copy(
                left = it.right,
                right = it.left
            )
        }
        applyChannelGains()
    }

    /**
     * Plays two distinct looping musical patterns simultaneously —
     * Left: Warm low lo-fi chord pad (C-E-G); Right: Bright arpeggio melody.
     * Lets users immediately hear real Left/Right split separation with zero files needed.
     */
    fun toggleDemoTone() {
        if (_state.value.isDemoTonePlaying) {
            stopDemoTone()
            return
        }
        pauseAll()
        _state.update { it.copy(isDemoTonePlaying = true) }

        demoJob = scope.launch(Dispatchers.IO) {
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
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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
                _state.update { it.copy(isDemoTonePlaying = false) }
                return@launch
            }

            try {
                track.play()
                val frames = 1024
                val buf = ShortArray(frames * 2)
                var sampleIdx = 0L

                val leftNotes = doubleArrayOf(130.81, 164.81, 196.00) // C3, E3, G3 warm pad
                val rightNotes = doubleArrayOf(523.25, 659.25, 783.99, 659.25, 587.33, 698.46, 880.00, 783.99)

                while (isActive && _state.value.isDemoTonePlaying) {
                    val snap = _state.value
                    val bleed = if (snap.pureIsolation) 0f else 0.14f
                    val lv = snap.left.volume
                    val rv = snap.right.volume

                    for (i in 0 until frames) {
                        val t = sampleIdx.toDouble() / sampleRate

                        // Left melody: slow breathing warm chord pad
                        val padEnv = 0.55 + 0.45 * sin(2.0 * PI * 0.45 * t)
                        val leftRaw = (
                            sin(2.0 * PI * leftNotes[0] * t) * 0.45 +
                            sin(2.0 * PI * leftNotes[1] * t) * 0.30 +
                            sin(2.0 * PI * leftNotes[2] * t) * 0.25
                        ) * padEnv * 0.42

                        // Right melody: upbeat bright pluck arpeggio
                        val stepPos = (t * 3.0)
                        val noteIdx = stepPos.toInt() % rightNotes.size
                        val frac = stepPos - stepPos.toInt()
                        val pluckEnv = (1.0 - frac).coerceIn(0.0, 1.0)
                        val rightRaw = sin(2.0 * PI * rightNotes[noteIdx] * t) * pluckEnv * pluckEnv * 0.45

                        val lMix = if (!swapped) leftRaw * lv + rightRaw * rv * bleed else rightRaw * lv + leftRaw * rv * bleed
                        val rMix = if (!swapped) rightRaw * rv + leftRaw * lv * bleed else leftRaw * rv + rightRaw * lv * bleed

                        buf[i * 2] = (lMix * 26000.0).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        buf[i * 2 + 1] = (rMix * 26000.0).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        sampleIdx++
                    }
                    track.write(buf, 0, buf.size)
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

    fun stopDemoTone() {
        demoJob?.cancel()
        demoJob = null
        if (_state.value.isDemoTonePlaying) {
            _state.update { it.copy(isDemoTonePlaying = false) }
        }
    }

    private fun applyChannelGains() {
        val snap = _state.value
        val bleed = if (snap.pureIsolation) 0f else 0.14f
        try {
            val lv = snap.left.volume
            leftPlayer?.setVolume(lv, lv * bleed)
        } catch (_: Throwable) {
        }
        try {
            val rv = snap.right.volume
            rightPlayer?.setVolume(rv * bleed, rv)
        } catch (_: Throwable) {
        }
    }

    private fun ensureProgressLoop() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch(Dispatchers.Main) {
            while (isActive && (_state.value.left.isPlaying || _state.value.right.isPlaying)) {
                try {
                    val lPos = leftPlayer?.takeIf { _state.value.left.isLoaded }?.currentPosition
                    val rPos = rightPlayer?.takeIf { _state.value.right.isLoaded }?.currentPosition
                    _state.update { current ->
                        current.copy(
                            left = if (lPos != null) current.left.copy(positionMs = lPos) else current.left,
                            right = if (rPos != null) current.right.copy(positionMs = rPos) else current.right
                        )
                    }
                } catch (_: Throwable) {
                }
                delay(400)
            }
        }
    }

    private fun updateTrack(isLeft: Boolean, transform: (DualTrackState) -> DualTrackState) {
        _state.update {
            if (isLeft) it.copy(left = transform(it.left))
            else it.copy(right = transform(it.right))
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    cursor.getString(idx)?.substringBeforeLast('.') ?: "Audio Track"
                } else {
                    "Audio Track"
                }
            } ?: "Audio Track"
        } catch (_: Throwable) {
            uri.lastPathSegment?.substringAfterLast('/') ?: "Audio Track"
        }
    }

    private fun releasePlayer(player: MediaPlayer?) {
        try {
            player?.stop()
        } catch (_: Throwable) {
        }
        try {
            player?.release()
        } catch (_: Throwable) {
        }
    }

    fun release() {
        stopDemoTone()
        progressJob?.cancel()
        releasePlayer(leftPlayer)
        releasePlayer(rightPlayer)
        leftPlayer = null
        rightPlayer = null
    }
}
