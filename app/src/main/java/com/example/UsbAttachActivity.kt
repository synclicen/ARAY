package com.example

import android.app.Activity
import android.content.Intent
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle

/**
 * Lightweight trampoline activity for USB_DEVICE_ATTACHED so MainActivity stays a pure
 * MAIN/LAUNCHER entry point across all Android OEM launchers (matching synclicen2/Aray2).
 */
class UsbAttachActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.action == UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            val device: UsbDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
            }
            val launchIntent = Intent(this, MainActivity::class.java).apply {
                action = UsbManager.ACTION_USB_DEVICE_ATTACHED
                if (device != null) putExtra(UsbManager.EXTRA_DEVICE, device)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            startActivity(launchIntent)
        }
        finish()
    }
}
