package com.isotjs.gainly

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.isotjs.gainly.data.AppSettings
import com.isotjs.gainly.data.SettingsStore
import com.isotjs.gainly.data.ThemeMode
import com.isotjs.gainly.ui.AboutScreen
import com.isotjs.gainly.ui.DisclaimerScreen
import com.isotjs.gainly.ui.GainlyScreen
import com.isotjs.gainly.ui.OnboardingScreen
import com.isotjs.gainly.ui.SettingsScreen
import com.isotjs.gainly.ui.UiState
import com.isotjs.gainly.ui.expressivePageTransition
import com.isotjs.gainly.ui.theme.GainlyTheme
import com.isotjs.gainly.usb.DacVolume
import com.isotjs.gainly.usb.VolumeRange
import com.isotjs.gainly.usb.deviceKey
import com.isotjs.gainly.usb.defaultVolumeRange
import com.isotjs.gainly.usb.firstAudioDevice
import com.isotjs.gainly.usb.formatHex
import com.isotjs.gainly.usb.initialVolumeValue
import com.isotjs.gainly.usb.parseHex
import com.isotjs.gainly.usb.snapToRange
import com.isotjs.gainly.usb.usbDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val usbManager: UsbManager by lazy {
        getSystemService(UsbManager::class.java)
    }

    private var state by mutableStateOf(UiState())
    private lateinit var settingsStore: SettingsStore
    private var settings by mutableStateOf(AppSettings())
    private var screen by mutableStateOf(Screen.Main)
    private var activeDevice: UsbDevice? = null
    private var confirmedRaw: Int? = null
    private var eventsRegistered = false
    private var ignoreUsbEventsUntil = 0L

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val permissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != ACTION_USB_PERMISSION) return
            val device = intent.usbDevice()
            val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
            if (granted && device != null) {
                probe(device)
            } else {
                state = state.copy(busy = false, status = "USB permission was denied.")
            }
        }
    }

    private val attachReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.action
            if (action == UsbManager.ACTION_USB_DEVICE_ATTACHED ||
                action == UsbManager.ACTION_USB_DEVICE_DETACHED
            ) {
                refresh()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        settingsStore = SettingsStore(this)
        settings = settingsStore.load()

        ContextCompat.registerReceiver(
            this,
            permissionReceiver,
            IntentFilter(ACTION_USB_PERMISSION),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        setContent {
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            // System bar icons follow the theme setting, not the system theme.
            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        NAV_LIGHT_SCRIM,
                        NAV_DARK_SCRIM,
                    ) { darkTheme },
                )
            }

            GainlyTheme(darkTheme = darkTheme, dynamicColor = settings.dynamicColor) {
                val destination =
                    if (settings.disclaimerAccepted) screen else Screen.Onboarding

                BackHandler(
                    enabled = settings.disclaimerAccepted && screen != Screen.Main,
                ) {
                    screen = if (screen == Screen.Settings) Screen.Main else Screen.Settings
                }

                val motionScheme = MaterialTheme.motionScheme
                AnimatedContent(
                    targetState = destination,
                    transitionSpec = {
                        expressivePageTransition(
                            forward = targetState.order > initialState.order,
                            motionScheme = motionScheme,
                        )
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "gainlyScreen",
                ) { target ->
                    when (target) {
                        Screen.Onboarding -> OnboardingScreen(
                            onAccept = {
                                settingsStore.setDisclaimerAccepted()
                                settings = settings.copy(disclaimerAccepted = true)
                            },
                        )

                        Screen.Main -> GainlyScreen(
                            state = state,
                            onValueChange = { raw ->
                                state = state.copy(value = raw, hex = formatHex(raw))
                            },
                            onApply = { applyRaw(state.value) },
                            onMaximum = { applyRaw(0) },
                            confirmMaximum = settings.confirmMaximum,
                            onDisableMaximumConfirm = {
                                settingsStore.setConfirmMaximum(false)
                                settings = settings.copy(confirmMaximum = false)
                            },
                            onHexChange = { text ->
                                val filtered = text
                                    .filter { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }
                                    .take(4)
                                    .uppercase()
                                state = state.copy(hex = filtered)
                            },
                            onHexApply = {
                                val raw = parseHex(state.hex)
                                if (raw == null) {
                                    state = state.copy(
                                        status = "Enter 4 hex digits, for example 00F6 for -10.00 dB.",
                                    )
                                } else {
                                    applyRaw(raw)
                                }
                            },
                            onRescan = { refresh(force = true) },
                            onOpenSettings = { screen = Screen.Settings },
                        )

                        Screen.Settings -> SettingsScreen(
                            settings = settings,
                            onThemeModeChange = { mode ->
                                settingsStore.setThemeMode(mode)
                                settings = settings.copy(themeMode = mode)
                            },
                            onDynamicColorChange = { enabled ->
                                settingsStore.setDynamicColor(enabled)
                                settings = settings.copy(dynamicColor = enabled)
                            },
                            onAutoApplyChange = { enabled ->
                                settingsStore.setAutoApply(enabled)
                                settings = settings.copy(autoApply = enabled)
                                if (enabled && !settings.applyWithoutNotification) {
                                    requestNotificationPermission()
                                }
                            },
                            onApplyWithoutNotificationChange = { enabled ->
                                settingsStore.setApplyWithoutNotification(enabled)
                                settings = settings.copy(applyWithoutNotification = enabled)
                            },
                            onBack = { screen = Screen.Main },
                            onOpenDisclaimer = { screen = Screen.Disclaimer },
                            onOpenAbout = { screen = Screen.About },
                        )

                        Screen.Disclaimer -> DisclaimerScreen(onBack = { screen = Screen.Settings })
                        Screen.About -> AboutScreen(onBack = { screen = Screen.Settings })
                    }
                }
            }
        }

        refresh()
    }

    override fun onStart() {
        super.onStart()
        if (!eventsRegistered) {
            val filter = IntentFilter().apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            }
            ContextCompat.registerReceiver(
                this,
                attachReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            eventsRegistered = true
        }
    }

    override fun onStop() {
        if (eventsRegistered) {
            unregisterReceiver(attachReceiver)
            eventsRegistered = false
        }
        super.onStop()
    }

    override fun onDestroy() {
        unregisterReceiver(permissionReceiver)
        super.onDestroy()
    }

    private fun refresh(force: Boolean = false) {
        if (!force && SystemClock.elapsedRealtime() < ignoreUsbEventsUntil) return

        val device = usbManager.firstAudioDevice()
        if (device == null) {
            activeDevice = null
            confirmedRaw = null
            state = UiState(status = "No USB audio device. Connect a DAC.")
            return
        }

        if (device != activeDevice) confirmedRaw = null
        activeDevice = device
        val name = device.productName ?: device.deviceName
        if (!usbManager.hasPermission(device)) {
            state = UiState(
                deviceName = name,
                status = "Waiting for USB permission...",
                busy = true,
            )
            requestPermission(device)
        } else {
            probe(device)
        }
    }

    private fun requestPermission(device: UsbDevice) {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else {
            0
        }
        val intent = Intent(ACTION_USB_PERMISSION).setPackage(packageName)
        val pending = PendingIntent.getBroadcast(
            this,
            0,
            intent,
            flags or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        usbManager.requestPermission(device, pending)
    }

    private fun probe(device: UsbDevice) {
        val name = device.productName ?: device.deviceName
        state = state.copy(deviceName = name, busy = true, status = "Reading the DAC...")

        lifecycleScope.launch {
            val info = withContext(Dispatchers.IO) {
                runCatching {
                    DacVolume.open(usbManager, device)?.use { it.probe() }
                }.getOrNull()
            }

            if (info == null) {
                state = state.copy(
                    busy = false,
                    status = "Could not open the USB audio device.",
                )
                return@launch
            }

            if (info.targets.isEmpty()) {
                state = state.copy(
                    deviceName = name,
                    detail = "UAC " + (if (info.uac2) "2.0" else "1.0") +
                            ", AudioControl #" + info.acInterface,
                    range = VolumeRange(0, 0, 1),
                    value = 0,
                    hex = "0000",
                    busy = false,
                    playbackControl = false,
                    status = "This audio device exposes no playback volume control.",
                )
                return@launch
            }

            val freshRange = info.range
            val freshCurrent = info.currentRaw
            val recovered = freshRange != null && freshCurrent != null
            val known = confirmedRaw
            val range = when {
                freshRange != null -> freshRange
                known != null -> state.range
                else -> defaultVolumeRange()
            }
            val value = initialVolumeValue(range, freshCurrent, known)
            if (freshRange != null && freshCurrent != null && range.hasNonPositiveValue) {
                confirmedRaw = value
            }
            val units = info.targets.joinToString(", ") { "unit ${it.unit} ch ${it.channel}" }
            state = state.copy(
                deviceName = name,
                detail = buildString {
                    append("UAC ").append(if (info.uac2) "2.0" else "1.0")
                    append(", AudioControl #").append(info.acInterface)
                    append(", ").append(units)
                    if (info.fallbackTargets) append(", fallback unit 2")
                },
                range = range,
                value = value,
                hex = formatHex(value),
                busy = false,
                playbackControl = true,
                status = when {
                    !range.hasNonPositiveValue ->
                        "This DAC reports no volume setting at or below 0 dB. Gainly will not change it."

                    recovered -> "Ready."
                    known != null -> "The DAC does not report its level here. Showing the last verified value."
                    else -> "Range not readable. Showing -60.00 dB to 0.00 dB."
                },
            )
        }
    }

    private fun applyRaw(desiredRaw: Int) {
        val device = activeDevice ?: return
        if (state.busy) return
        if (!usbManager.hasPermission(device)) {
            state = state.copy(status = "USB permission is required again. Grant it to continue.")
            requestPermission(device)
            return
        }
        state = state.copy(busy = true, status = "Applying...")

        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    DacVolume.open(usbManager, device)?.use { it.apply(desiredRaw) }
                }.getOrNull()
            }

            if (result == null) {
                state = state.copy(
                    busy = false,
                    status = "Could not open the USB audio device.",
                )
                return@launch
            }

            if (result.reset) {
                // A USB reset re-enumerates the DAC and fires an attach event.
                // Ignore attach events during the reset so the activity does
                // not probe. The verified value stays on screen.
                ignoreUsbEventsUntil = SystemClock.elapsedRealtime() + 4_000
            }

            if (!result.verified) {
                val known = confirmedRaw
                state = state.copy(
                    busy = false,
                    value = known ?: state.value,
                    hex = known?.let(::formatHex) ?: state.hex,
                    status = result.message,
                )
                return@launch
            }

            val value = snapToRange(result.appliedRaw, result.range)
            confirmedRaw = value
            settingsStore.setLastAppliedRaw(device.deviceKey(), value)
            state = state.copy(
                range = result.range,
                value = value,
                hex = formatHex(value),
                busy = false,
                status = result.message,
            )
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private enum class Screen(val order: Int) {
        Onboarding(0),
        Main(1),
        Settings(2),
        Disclaimer(3),
        About(3),
    }

    private companion object {
        const val ACTION_USB_PERMISSION = "com.isotjs.gainly.USB_PERMISSION"
        val NAV_LIGHT_SCRIM = android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val NAV_DARK_SCRIM = android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
