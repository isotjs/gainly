package com.isotjs.gainly

import android.hardware.usb.UsbManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.isotjs.gainly.data.SettingsStore
import com.isotjs.gainly.usb.DacVolume
import com.isotjs.gainly.usb.deviceKey
import com.isotjs.gainly.usb.isAudioDevice
import com.isotjs.gainly.usb.snapToRange
import com.isotjs.gainly.usb.usbDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Invisible entry point for USB_DEVICE_ATTACHED. Android starts this activity
 * when an audio device is attached, so auto-apply does not need the UI.
 */
class AutoApplyActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val store = SettingsStore(this)
        val settings = store.load()
        if (!settings.autoApply || intent.action != UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            finish()
            return
        }

        val manager = getSystemService(UsbManager::class.java)
        val device = intent.usbDevice()?.takeIf(::isAudioDevice)
        if (device == null) {
            finish()
            return
        }

        val key = device.deviceKey()
        val saved = store.lastAppliedRaw(key)
        if (saved == null) {
            finish()
            return
        }
        val coolingDown = key == store.autoApplyKey() &&
            System.currentTimeMillis() - store.autoApplyStamp() < COOLDOWN_MS
        if (coolingDown || !manager.hasPermission(device)) {
            finish()
            return
        }

        // Stamp before the write. A USB reset can re-enumerate the device and
        // start this activity again while the apply is still running.
        store.setAutoApplyStamp(key)
        if (!settings.applyWithoutNotification) {
            DacNotifications.createChannel(this)
        }

        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    DacVolume.open(manager, device)?.use { it.apply(saved) }
                }.getOrNull()
            }

            if (result != null && result.verified) {
                val value = snapToRange(result.appliedRaw, result.range)
                store.setLastAppliedRaw(key, value)
                if (!settings.applyWithoutNotification) {
                    DacNotifications.notifyApplied(
                        this@AutoApplyActivity,
                        device.productName ?: device.deviceName,
                        value,
                    )
                }
            }
            finish()
        }
    }

    private companion object {
        const val COOLDOWN_MS = 60_000L
    }
}
