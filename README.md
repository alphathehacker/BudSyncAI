# BudSync AI

Universal Bluetooth earbuds companion Android app built with **Kotlin** and **Jetpack Compose (Material 3)**.

## Download & Install on Your Phone
1. Open the **Releases** section of this repository.
2. Tap **`BudSyncAI-debug.apk`** to download it directly (no unzipping needed).
3. Open the downloaded file on Android and allow installing from your browser if prompted.

> Every push to `main` automatically rebuilds and updates the APK via GitHub Actions.

## Features
- **Home Dashboard & Connection Popup:** Detects connected/paired Bluetooth audio devices, displays the overall battery level reported over Bluetooth, includes a slide-up connection popup card (plus **Demo Mode**), and provides quick media/volume controls.
- **Dual Play (Two Different Songs in L & R Earbuds):** Load two separate audio files (`MP3`, `M4A`, `WAV`, `OGG`) using Android's file picker—one panned hard Left and one hard Right. Includes independent play/pause, seeking, volume sliders, **Swap L ⇄ R**, **Pure Channel Split vs. Comfort Blend**, and built-in **Split Test Melodies**.
  - *Tip:* Make sure **Mono audio** is turned OFF in Android Accessibility settings.
- **AI Sound Studio:**
  - *Transparency Mode (Software Pass-Through):* Live mic pass-through with `NoiseSuppressor`, `AutomaticGainControl`, mic gain, and **Voice Focus** filter.
  - *AI Adaptive Noise Control:* Real-time ambient dB & spectrum analyzer that classifies surroundings (*Quiet Room*, *Office / Voice*, *Traffic / Commute*, *Loud Crowd*) and blends adaptive brown/pink noise masking.
- **Sound Equalizer:** 5-band vertical EQ sliders, smooth live frequency response curve, presets (*Balanced*, *Deep Bass*, *Vocal Boost*, *Podcast*, *Treble Crisp*), Bass Boost, and 3D Spatial Virtualizer.
- **Find My Earbuds:** Hearing safety banner, radar pulse animation, and **Left / Both / Right** stereo panning for the 2.6–3.6 kHz locating chime.

## Tech Stack
- Kotlin 2.0.21 + Jetpack Compose (Material 3, Compose BOM `2024.10.01`)
- Android Gradle Plugin 8.6.1, Gradle 8.8
- `minSdk` 26 (Android 8.0) • `targetSdk` 35 (Android 15)
