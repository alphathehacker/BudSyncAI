package com.budsync.ai

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.budsync.ai.model.AppTab
import com.budsync.ai.ui.BudSyncViewModel
import com.budsync.ai.ui.components.AiTalkDialog
import com.budsync.ai.ui.components.ConnectionPopupDialog
import com.budsync.ai.ui.screens.AiSoundScreen
import com.budsync.ai.ui.screens.DualPlayScreen
import com.budsync.ai.ui.screens.EqualizerScreen
import com.budsync.ai.ui.screens.FindScreen
import com.budsync.ai.ui.screens.HomeScreen
import com.budsync.ai.ui.theme.AccentCyan
import com.budsync.ai.ui.theme.BgDeep
import com.budsync.ai.ui.theme.BgNav
import com.budsync.ai.ui.theme.BudSyncTheme
import com.budsync.ai.ui.theme.TextMuted

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BudSyncTheme {
                BudSyncApp()
            }
        }
    }
}

@Composable
private fun BudSyncApp(viewModel: BudSyncViewModel = viewModel()) {
    val context = LocalContext.current
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val earbudsState by viewModel.earbudsState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiAudioState.collectAsStateWithLifecycle()
    val mediaState by viewModel.mediaState.collectAsStateWithLifecycle()
    val eqState by viewModel.eqState.collectAsStateWithLifecycle()
    val findState by viewModel.findState.collectAsStateWithLifecycle()
    val dualState by viewModel.dualPlayState.collectAsStateWithLifecycle()
    val aiVoiceState by viewModel.aiVoiceState.collectAsStateWithLifecycle()
    var hasMicPermission by remember { mutableStateOf(viewModel.hasMicPermission()) }

    val btPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onPermissionsUpdated()
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted || viewModel.hasMicPermission()
        viewModel.onPermissionsUpdated()
    }

    val pickLeftSongLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.loadDualTrack(isLeft = true, uri = uri)
    }

    val pickRightSongLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.loadDualTrack(isLeft = false, uri = uri)
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val startAiModeWithNotifCheck: (com.budsync.ai.model.AudioControlMode) -> Unit = { mode ->
        if (mode != com.budsync.ai.model.AudioControlMode.OFF &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        viewModel.setAudioMode(mode)
    }

    val requestBluetoothPermissions = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            btPermissionsLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN
                )
            )
        } else {
            viewModel.refreshDevices()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            requestBluetoothPermissions()
        } else {
            viewModel.refreshDevices()
        }
    }

    Scaffold(
        containerColor = BgDeep,
        bottomBar = {
            NavigationBar(containerColor = BgNav) {
                AppTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        AppTab.HOME -> Icons.Rounded.Headphones
                        AppTab.AI_SOUND -> Icons.Rounded.AutoAwesome
                        AppTab.DUAL -> Icons.Rounded.LibraryMusic
                        AppTab.EQUALIZER -> Icons.Rounded.GraphicEq
                        AppTab.FIND -> Icons.Rounded.Radar
                    }
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        icon = { Icon(imageVector = icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF042029),
                            selectedTextColor = AccentCyan,
                            indicatorColor = AccentCyan,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(targetState = selectedTab, label = "tabCrossfade") { tab ->
                when (tab) {
                    AppTab.HOME -> HomeScreen(
                        earbudsState = earbudsState,
                        aiState = aiState,
                        mediaState = mediaState,
                        onRefresh = { viewModel.refreshDevices() },
                        onEnableDemo = { viewModel.enableDemoMode() },
                        onDisableDemo = { viewModel.disableDemoMode() },
                        onShowPopup = { viewModel.showConnectionPopup() },
                        onSelectMode = startAiModeWithNotifCheck,
                        onVolumeChange = { viewModel.setVolume(it) },
                        onToggleMute = { viewModel.toggleMute() },
                        onPrev = { viewModel.previousTrack() },
                        onPlayPause = { viewModel.playPause() },
                        onNext = { viewModel.nextTrack() },
                        onOpenSettings = {
                            try {
                                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                            } catch (_: Throwable) {
                            }
                        },
                        onRequestBtPermission = requestBluetoothPermissions,
                        aiHasKey = aiVoiceState.hasApiKey,
                        onOpenAiTalk = { viewModel.openAiTalk() }
                    )

                    AppTab.AI_SOUND -> AiSoundScreen(
                        state = aiState,
                        hasMicPermission = hasMicPermission,
                        onRequestMicPermission = {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onSelectMode = startAiModeWithNotifCheck,
                        onSelectProfile = { viewModel.setAncProfile(it) },
                        onSelectMaskSound = { viewModel.setMaskSoundType(it) },
                        onAlwaysOnChange = { viewModel.setAlwaysOnEnabled(it) },
                        onAdaptiveVolumeChange = { viewModel.setAdaptiveVolumeEnabled(it) },
                        onNoiseGateChange = { viewModel.setNoiseGateEnabled(it) },
                        onAutoPauseCallsChange = { viewModel.setAutoPauseOnCalls(it) },
                        onSpikeProtectionChange = { viewModel.setSpikeProtection(it) },
                        onAmbientGainChange = { viewModel.setAmbientGain(it) },
                        onMaskingIntensityChange = { viewModel.setMaskingIntensity(it) },
                        onVoiceFocusChange = { viewModel.setVoiceFocus(it) },
                        onAdaptiveAutoMaskChange = { viewModel.setAdaptiveAutoMask(it) }
                    )

                    AppTab.DUAL -> DualPlayScreen(
                        state = dualState,
                        onPickLeft = { pickLeftSongLauncher.launch(arrayOf("audio/*")) },
                        onPickRight = { pickRightSongLauncher.launch(arrayOf("audio/*")) },
                        onToggleLeft = { viewModel.toggleDualPlay(true) },
                        onToggleRight = { viewModel.toggleDualPlay(false) },
                        onSeekLeft = { viewModel.seekDual(true, it) },
                        onSeekRight = { viewModel.seekDual(false, it) },
                        onVolumeLeft = { viewModel.setDualVolume(true, it) },
                        onVolumeRight = { viewModel.setDualVolume(false, it) },
                        onPlayPauseBoth = { viewModel.playOrPauseBothDual() },
                        onStopAll = { viewModel.stopAllDual() },
                        onSwapChannels = { viewModel.swapDualChannels() },
                        onToggleIsolation = { viewModel.setDualPureIsolation(it) },
                        onToggleDemoTone = { viewModel.toggleDualDemoTone() }
                    )

                    AppTab.EQUALIZER -> EqualizerScreen(
                        state = eqState,
                        onSelectPreset = { viewModel.applyEqPreset(it) },
                        onBandChange = { idx, db -> viewModel.setEqBand(idx, db) },
                        onBassBoostChange = { viewModel.setBassBoost(it) },
                        onVirtualizerChange = { viewModel.setVirtualizer(it) }
                    )

                    AppTab.FIND -> FindScreen(
                        state = findState,
                        onSelectSide = { viewModel.setFindSide(it) },
                        onVolumeChange = { viewModel.setFindVolume(it) },
                        onTogglePlay = { viewModel.toggleFindChime() }
                    )
                }
            }
        }
    }

    ConnectionPopupDialog(
        state = earbudsState,
        onDismiss = { viewModel.dismissConnectionPopup() },
        onOpenAiSound = {
            viewModel.dismissConnectionPopup()
            viewModel.selectTab(AppTab.AI_SOUND)
        },
        onOpenEq = {
            viewModel.dismissConnectionPopup()
            viewModel.selectTab(AppTab.EQUALIZER)
        }
    )

    AiTalkDialog(
        state = aiVoiceState,
        initialApiKey = viewModel.getSavedNemotronKey(),
        onDismiss = { viewModel.closeAiTalk() },
        onToggleListen = {
            if (!hasMicPermission) {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                viewModel.toggleAiListening()
            }
        },
        onSendText = { viewModel.sendAiText(it) },
        onClearChat = { viewModel.clearAiChat() },
        onSpeakRepliesChange = { viewModel.setAiSpeakReplies(it) },
        onContinuousModeChange = { viewModel.setAiContinuousMode(it) },
        onUseEarbudsMicChange = { viewModel.setAiUseEarbudsMic(it) },
        onSaveApiSettings = { key, url, model ->
            viewModel.saveNemotronSettings(key, url, model)
        },
        onClearApiKey = { viewModel.clearNemotronKey() }
    )
}
