package com.budsync.ai.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.budsync.ai.audio.AiAudioEngine
import com.budsync.ai.audio.DualAudioManager
import com.budsync.ai.audio.SoundControlManager
import com.budsync.ai.bluetooth.BluetoothEarbudsManager
import com.budsync.ai.model.AiAudioState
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

class BudSyncViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val bluetoothManager = BluetoothEarbudsManager(application)
    private val soundManager = SoundControlManager(application, viewModelScope)
    private val dualAudioManager = DualAudioManager(application, viewModelScope)

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    val earbudsState: StateFlow<EarbudsState> = bluetoothManager.state
    val mediaState: StateFlow<MediaState> = soundManager.mediaState
    val eqState: StateFlow<EqualizerState> = soundManager.eqState
    val findState: StateFlow<FindBudsState> = soundManager.findState
    val aiAudioState: StateFlow<AiAudioState> = AiAudioEngine.state
    val dualPlayState: StateFlow<DualPlayState> = dualAudioManager.state

    init {
        bluetoothManager.start()
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun onPermissionsUpdated() {
        bluetoothManager.refreshDevices(triggerPopupOnNewConnection = false)
        // Restart AI engine if active so it seamlessly switches from preview to live FFT mic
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
                AiAudioEngine.stopAll()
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

    override fun onCleared() {
        super.onCleared()
        bluetoothManager.stop()
        soundManager.release()
        dualAudioManager.release()
        // Keep AiAudioEngine alive if the always-on foreground service is running!
        if (!aiAudioState.value.isServiceActive) {
            AiAudioEngine.stopAll()
        }
    }
}
