package com.budsync.ai.model

enum class AppTab(val label: String) {
    HOME("Home"),
    AI_SOUND("AI Sound"),
    DUAL("Dual"),
    EQUALIZER("EQ"),
    FIND("Find")
}

enum class AudioControlMode(val label: String, val subtitle: String) {
    OFF("Standard", "Normal earbuds playback"),
    TRANSPARENCY("Transparency", "Live mic pass-through"),
    AI_ANC("AI Noise Control", "Adaptive noise masking")
}

enum class NoiseEnvironment(val label: String, val suggestion: String, val recommendedMask: Float) {
    QUIET("Quiet Room", "Low background noise detected. Zero hiss needed.", 0.0f),
    OFFICE("Office / Voice", "Speech frequencies active. Smart volume ready.", 0.28f),
    TRAFFIC("Traffic / Commute", "Sub-bass engine rumble detected.", 0.45f),
    WIND("Wind / Outdoor", "Buffeting air noise detected. Hiss cut recommended.", 0.35f),
    CROWD("Loud Crowd", "High multi-band noise. Volume assist active.", 0.55f)
}

enum class MaskSoundType(val label: String, val description: String) {
    SILENT("Silent (No Air Noise)", "Zero added sound • AI monitor & auto-volume only"),
    WARM_HUM("Warm Hum", "Smooth low harmonic drone (no static/air hiss)"),
    SOFT_BLANKET("Soft Blanket", "Deeply filtered warm rumble (<220 Hz, no hiss)")
}

enum class AncProfile(val label: String, val description: String, val baseDepth: Float) {
    AUTO_AI("Auto AI", "Continuously adapts via live FFT analysis", 0.35f),
    COMMUTE("Commute", "Tunes detection for traffic & engine rumble", 0.50f),
    OFFICE("Office", "Monitors nearby voices & office chatter", 0.38f),
    WIND("Wind", "Cuts outdoor wind hiss & gust spikes", 0.40f),
    DEEP_FOCUS("Deep Focus", "Consistent calm focus monitoring", 0.58f)
}

enum class FindSide(val label: String) {
    LEFT("Left"),
    BOTH("Both"),
    RIGHT("Right")
}

data class PairedEarbuds(
    val name: String,
    val address: String,
    val isConnected: Boolean,
    val batteryLevel: Int?
)

data class EarbudsState(
    val isBluetoothEnabled: Boolean = true,
    val isConnected: Boolean = false,
    val isDemoMode: Boolean = false,
    val deviceName: String = "No earbuds connected",
    val deviceAddress: String = "",
    val batteryLevel: Int? = null,
    val connectionNote: String = "Tap below to pair or enable Demo Preview",
    val pairedDevices: List<PairedEarbuds> = emptyList(),
    val showConnectionPopup: Boolean = false,
    val lastUpdatedLabel: String = "Just now"
)

data class EqBandUi(
    val index: Int,
    val label: String,
    val frequencyHz: Int,
    val levelDb: Float // normalized -12f .. +12f
)

enum class EqPreset(val label: String, val bandsDb: List<Float>, val bassBoost: Float) {
    BALANCED("Balanced", listOf(0f, 0f, 0f, 0f, 0f), 0.15f),
    DEEP_BASS("Deep Bass", listOf(7f, 5f, -1f, 1f, 2f), 0.85f),
    VOCAL("Vocal Boost", listOf(-2f, 1f, 6f, 4f, 1f), 0.10f),
    PODCAST("Podcast", listOf(-4f, 0f, 5f, 5f, -1f), 0.05f),
    TREBLE("Treble Crisp", listOf(-1f, 0f, 2f, 5f, 7f), 0.20f),
    CUSTOM("Custom", listOf(0f, 0f, 0f, 0f, 0f), 0.30f)
}

data class AiAudioState(
    val mode: AudioControlMode = AudioControlMode.OFF,
    val ancProfile: AncProfile = AncProfile.AUTO_AI,
    val maskSoundType: MaskSoundType = MaskSoundType.SILENT,
    val isEngineRunning: Boolean = false,
    val isAlwaysOnEnabled: Boolean = true,
    val isServiceActive: Boolean = false,
    val isPausedForCall: Boolean = false,
    val autoPauseOnCalls: Boolean = true,
    val spikeProtectionEnabled: Boolean = true,
    val adaptiveVolumeEnabled: Boolean = true,
    val noiseGateEnabled: Boolean = true,
    val isSimulatedFeed: Boolean = false,
    val ambientGain: Float = 0.85f,         // 0.2f .. 1.8f (lower default cuts hiss)
    val maskingIntensity: Float = 0.32f,    // 0.0f .. 1.0f (used only if user enables sound)
    val voiceFocusEnabled: Boolean = true,
    val adaptiveAutoMask: Boolean = true,
    val adaptiveVolBoostSteps: Int = 0,
    val ambientDb: Float = 38f,
    val noiseFloorDb: Float = 32f,
    val reductionEstimatePercent: Int = 0,
    val aiConfidencePercent: Int = 88,
    val lowFreqEnergy: Float = 0.2f,
    val midFreqEnergy: Float = 0.15f,
    val highFreqEnergy: Float = 0.1f,
    val environment: NoiseEnvironment = NoiseEnvironment.QUIET,
    val spectrumBars: List<Float> = List(20) { 0.12f },
    val statusMessage: String = "Select AI Noise Control (Silent) or Transparency"
)

data class MediaState(
    val volumeFraction: Float = 0.6f,
    val volumePercent: Int = 60,
    val isMuted: Boolean = false,
    val isPlaying: Boolean = false,
    val lastActionHint: String = "Ready for media controls"
)

data class EqualizerState(
    val isHardwareSupported: Boolean = false,
    val activePreset: EqPreset = EqPreset.BALANCED,
    val bands: List<EqBandUi> = listOf(
        EqBandUi(0, "60Hz", 60, 0f),
        EqBandUi(1, "230Hz", 230, 0f),
        EqBandUi(2, "910Hz", 910, 0f),
        EqBandUi(3, "3.6k", 3600, 0f),
        EqBandUi(4, "14k", 14000, 0f)
    ),
    val bassBoost: Float = 0.2f,
    val virtualizer: Float = 0.15f,
    val statusMessage: String = "System EQ ready"
)

data class FindBudsState(
    val isPlaying: Boolean = false,
    val selectedSide: FindSide = FindSide.BOTH,
    val toneVolume: Float = 0.75f,
    val elapsedSeconds: Int = 0
)

data class DualTrackState(
    val title: String = "No song selected",
    val uriString: String? = null,
    val isLoaded: Boolean = false,
    val isPlaying: Boolean = false,
    val volume: Float = 0.85f,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val errorMessage: String? = null
)

data class DualPlayState(
    val left: DualTrackState = DualTrackState(),
    val right: DualTrackState = DualTrackState(),
    val pureIsolation: Boolean = true,
    val isDemoTonePlaying: Boolean = false
)

enum class ChatRole { USER, ASSISTANT, SYSTEM }

data class AiChatMessage(
    val id: Long,
    val role: ChatRole,
    val text: String,
    val isCommand: Boolean = false
)

data class AiVoiceState(
    val isOpen: Boolean = false,
    val isListening: Boolean = false,
    val isThinking: Boolean = false,
    val isSpeaking: Boolean = false,
    val partialTranscript: String = "",
    val speakReplies: Boolean = true,
    val continuousMode: Boolean = false,
    val useEarbudsMic: Boolean = true,
    val hasApiKey: Boolean = false,
    val apiBaseUrl: String = "https://integrate.api.nvidia.com/v1/chat/completions",
    val modelName: String = "nvidia/nemotron-3.5-lightning-30b-a3b",
    val statusText: String = "Tap the mic to talk with your earbuds",
    val errorMessage: String? = null,
    val messages: List<AiChatMessage> = emptyList()
)
