package com.budsync.ai.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.budsync.ai.ai.AiVoiceAssistantManager
import com.budsync.ai.audio.AiAudioEngine
import com.budsync.ai.audio.DualAudioManager
import com.budsync.ai.audio.SoundControlManager
import com.budsync.ai.bluetooth.BluetoothEarbudsManager
import com.budsync.ai.model.AiAudioState
import com.budsync.ai.model.AiVoiceState
import com.budsync.ai.model.AncProfile
import com.budsync.ai.model.AppTab
import com.budsync.ai.model.AudioControlMode
import com.budsync.ai.model.DualPlayState
import com.budsync.ai.model.EarbudsState
import com.budsync.ai.model.EqPreset
import com.budsync.ai.model.EqualizerState
import com.budsync.ai.model.FindBudsState
import com.budsync.ai.model.FindSide
import com.budsync.ai.model.MaskSoundType
import com.budsync.ai.model.MediaState
import com.budsync.ai.service.AiNoiseService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BudSyncViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val bluetoothManager = BluetoothEarbudsManager(application)
    private val soundManager = SoundControlManager(application, viewModelScope)
    private val dualAudioManager = DualAudioManager(application, viewModelScope)
    private val aiVoiceManager = AiVoiceAssistantManager(
        context = application,
        scope = viewModelScope,
        onLocalCommand = { query -> handleLocalVoiceCommand(query) }
    )

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    val earbudsState: StateFlow<EarbudsState> = bluetoothManager.state
    val mediaState: StateFlow<MediaState> = soundManager.mediaState
    val eqState: StateFlow<EqualizerState> = soundManager.eqState
    val findState: StateFlow<FindBudsState> = soundManager.findState
    val aiAudioState: StateFlow<AiAudioState> = AiAudioEngine.state
    val dualPlayState: StateFlow<DualPlayState> = dualAudioManager.state
    val aiVoiceState: StateFlow<AiVoiceState> = aiVoiceManager.state

    init {
        bluetoothManager.start()
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun onPermissionsUpdated() {
        bluetoothManager.refreshDevices(triggerPopupOnNewConnection = false)
        val current = aiAudioState.value
        if (current.mode != AudioControlMode.OFF && AiAudioEngine.hasMicPermission(appContext)) {
            if (current.isAlwaysOnEnabled) {
                AiNoiseService.start(appContext, current.mode)
            } else {
                AiAudioEngine.startMode(appContext, current.mode)
            }
        }
    }

    fun refreshDevices() {
        bluetoothManager.refreshDevices(triggerPopupOnNewConnection = false)
        soundManager.refreshMediaState()
    }

    fun enableDemoMode() = bluetoothManager.enableDemoMode()
    fun disableDemoMode() = bluetoothManager.disableDemoMode()
    fun showConnectionPopup() = bluetoothManager.triggerConnectionPopup()
    fun dismissConnectionPopup() = bluetoothManager.dismissConnectionPopup()

    fun setAudioMode(mode: AudioControlMode) {
        if (mode == AudioControlMode.OFF) {
            AiNoiseService.stop(appContext)
            AiAudioEngine.stopAll(appContext)
            return
        }
        if (findState.value.isPlaying) {
            soundManager.stopFindChime()
        }
        if (aiAudioState.value.isAlwaysOnEnabled) {
            AiNoiseService.start(appContext, mode)
        } else {
            AiNoiseService.stop(appContext)
            AiAudioEngine.startMode(appContext, mode)
        }
    }

    fun setAlwaysOnEnabled(enabled: Boolean) {
        AiAudioEngine.setAlwaysOnEnabled(enabled)
        val currentMode = aiAudioState.value.mode
        if (currentMode != AudioControlMode.OFF) {
            if (enabled) {
                AiNoiseService.start(appContext, currentMode)
            } else {
                AiNoiseService.stop(appContext)
                AiAudioEngine.startMode(appContext, currentMode)
            }
        }
    }

    fun hasMicPermission(): Boolean = AiAudioEngine.hasMicPermission(appContext)
    fun setAncProfile(profile: AncProfile) = AiAudioEngine.setAncProfile(profile)
    fun setMaskSoundType(type: MaskSoundType) = AiAudioEngine.setMaskSoundType(type)
    fun setAdaptiveVolumeEnabled(enabled: Boolean) = AiAudioEngine.setAdaptiveVolumeEnabled(enabled)
    fun setNoiseGateEnabled(enabled: Boolean) = AiAudioEngine.setNoiseGateEnabled(enabled)
    fun setAutoPauseOnCalls(enabled: Boolean) = AiAudioEngine.setAutoPauseOnCalls(enabled)
    fun setSpikeProtection(enabled: Boolean) = AiAudioEngine.setSpikeProtection(enabled)
    fun setAmbientGain(gain: Float) = AiAudioEngine.setAmbientGain(gain)
    fun setMaskingIntensity(intensity: Float) = AiAudioEngine.setMaskingIntensity(intensity)
    fun setVoiceFocus(enabled: Boolean) = AiAudioEngine.setVoiceFocus(enabled)
    fun setAdaptiveAutoMask(enabled: Boolean) = AiAudioEngine.setAdaptiveAutoMask(enabled)

    fun setVolume(fraction: Float) = soundManager.setVolumeFraction(fraction)
    fun toggleMute() = soundManager.toggleMute()
    fun playPause() = soundManager.sendMediaPlayPause()
    fun nextTrack() = soundManager.sendMediaNext()
    fun previousTrack() = soundManager.sendMediaPrevious()

    fun applyEqPreset(preset: EqPreset) = soundManager.applyPreset(preset)
    fun setEqBand(index: Int, db: Float) = soundManager.setBandLevel(index, db)
    fun setBassBoost(value: Float) = soundManager.setBassBoost(value)
    fun setVirtualizer(value: Float) = soundManager.setVirtualizer(value)

    fun setFindSide(side: FindSide) = soundManager.setFindSide(side)
    fun setFindVolume(volume: Float) = soundManager.setFindVolume(volume)
    fun toggleFindChime() {
        if (!findState.value.isPlaying) {
            if (aiAudioState.value.mode != AudioControlMode.OFF) {
                AiNoiseService.stop(appContext)
                AiAudioEngine.stopAll(appContext)
            }
            dualAudioManager.pauseAll()
        }
        soundManager.toggleFindChime()
    }

    fun loadDualTrack(isLeft: Boolean, uri: Uri) = dualAudioManager.loadTrack(isLeft, uri)
    fun toggleDualPlay(isLeft: Boolean) {
        if (findState.value.isPlaying) soundManager.stopFindChime()
        dualAudioManager.togglePlay(isLeft)
    }
    fun playOrPauseBothDual() {
        if (findState.value.isPlaying) soundManager.stopFindChime()
        dualAudioManager.playOrPauseBoth()
    }
    fun stopAllDual() = dualAudioManager.stopAll()
    fun seekDual(isLeft: Boolean, positionMs: Int) = dualAudioManager.seekTo(isLeft, positionMs)
    fun setDualVolume(isLeft: Boolean, volume: Float) = dualAudioManager.setVolume(isLeft, volume)
    fun swapDualChannels() = dualAudioManager.swapChannels()
    fun setDualPureIsolation(pure: Boolean) = dualAudioManager.setPureIsolation(pure)
    fun toggleDualDemoTone() {
        if (findState.value.isPlaying) soundManager.stopFindChime()
        dualAudioManager.toggleDemoTone()
    }

    // AI Talk Voice Assistant controls
    fun openAiTalk() = aiVoiceManager.openSheet()
    fun closeAiTalk() = aiVoiceManager.closeSheet()
    fun toggleAiListening() = aiVoiceManager.toggleListening()
    fun sendAiText(text: String) = aiVoiceManager.submitUserText(text)
    fun clearAiChat() = aiVoiceManager.clearConversation()
    fun setAiSpeakReplies(enabled: Boolean) = aiVoiceManager.setSpeakReplies(enabled)
    fun setAiContinuousMode(enabled: Boolean) = aiVoiceManager.setContinuousMode(enabled)
    fun setAiUseEarbudsMic(enabled: Boolean) = aiVoiceManager.setUseEarbudsMic(enabled)
    fun getSavedNemotronKey(): String = aiVoiceManager.getSavedApiKey()
    fun saveNemotronSettings(apiKey: String, baseUrl: String, model: String) =
        aiVoiceManager.saveApiSettings(apiKey, baseUrl, model)
    fun clearNemotronKey() = aiVoiceManager.clearApiKey()

    private fun handleLocalVoiceCommand(raw: String): String? {
        val q = raw.lowercase(Locale.getDefault())
        return when {
            q.contains("battery") || q.contains("charge") -> {
                val bat = earbudsState.value.batteryLevel
                if (bat != null) {
                    "Your earbuds battery is at $bat percent."
                } else {
                    "Your earbuds are not reporting a battery level over Bluetooth right now."
                }
            }
            q.contains("transparency") || q.contains("ambient") -> {
                setAudioMode(AudioControlMode.TRANSPARENCY)
                "Switched to hiss-gated Transparency Mode."
            }
            q.contains("noise") && (q.contains("on") || q.contains("cancel") || q.contains("control") || q.contains("silent")) -> {
                setMaskSoundType(MaskSoundType.SILENT)
                setAudioMode(AudioControlMode.AI_ANC)
                "AI Noise Control is active in Silent mode with smart auto-volume."
            }
            q.contains("standard") || (q.contains("noise") && q.contains("off")) -> {
                setAudioMode(AudioControlMode.OFF)
                "Switched back to standard playback."
            }
            q.contains("bass boost") || q.contains("deep bass") -> {
                applyEqPreset(EqPreset.DEEP_BASS)
                "Deep Bass equalizer preset is now on."
            }
            q.contains("vocal") -> {
                applyEqPreset(EqPreset.VOCAL)
                "Vocal Boost preset is now on."
            }
            q.contains("podcast") -> {
                applyEqPreset(EqPreset.PODCAST)
                "Podcast preset is now on."
            }
            q.contains("treble") -> {
                applyEqPreset(EqPreset.TREBLE)
                "Treble Crisp preset is now on."
            }
            q.contains("balanced") || q.contains("flat eq") -> {
                applyEqPreset(EqPreset.BALANCED)
                "Equalizer reset to Balanced."
            }
            q.contains("volume up") || q.contains("louder") -> {
                val next = (mediaState.value.volumeFraction + 0.12f).coerceAtMost(1f)
                setVolume(next)
                "Volume raised to ${(next * 100).toInt()} percent."
            }
            q.contains("volume down") || q.contains("quieter") || q.contains("lower volume") -> {
                val next = (mediaState.value.volumeFraction - 0.12f).coerceAtLeast(0f)
                setVolume(next)
                "Volume lowered to ${(next * 100).toInt()} percent."
            }
            q.contains("mute") -> {
                setVolume(0f)
                "Audio muted."
            }
            q.contains("next song") || q.contains("next track") || q == "skip" -> {
                nextTrack()
                "Skipped to the next track."
            }
            q.contains("previous song") || q.contains("previous track") -> {
                previousTrack()
                "Went back to the previous track."
            }
            (q.contains("stop") || q.startsWith("top ") || q.contains("off") || q.contains("cancel") || q.contains("quiet")) &&
                (q.contains("find") || q.contains("chime") || q.contains("beep") || q.contains("ring") ||
                    q.contains("airbud") || q.contains("air bud") || q.contains("airbor") || q.contains("earbud") || q.contains("earpod")) -> {
                if (findState.value.isPlaying) toggleFindChime()
                "Stopped the locating chime."
            }
            (q.contains("find") || q.contains("locate") || q.contains("where are my")) &&
                (q.contains("earbud") || q.contains("earpod") || q.contains("airbud") ||
                    q.contains("air bud") || q.contains("airpod") || q.contains("bud") || q.contains("pod") || q.contains("headphone")) -> {
                selectTab(AppTab.FIND)
                if (!findState.value.isPlaying) toggleFindChime()
                "Please remove your earbuds first. Playing the locating chime now."
            }
            q.contains("pause") || q.contains("resume") || q.contains("play music") || q.contains("play song") -> {
                playPause()
                "Toggled playback."
            }
            q.contains("swap") && (q.contains("left") || q.contains("right") || q.contains("dual") || q.contains("earbud")) -> {
                swapDualChannels()
                "Swapped Left and Right Dual Play channels."
            }
            q.contains("what time") -> {
                val now = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                "It is $now."
            }
            else -> null
        }
    }

    override fun onCleared() {
        super.onCleared()
        bluetoothManager.stop()
        soundManager.release()
        dualAudioManager.release()
        aiVoiceManager.release()
        if (!aiAudioState.value.isServiceActive) {
            AiAudioEngine.stopAll()
        }
    }
}
