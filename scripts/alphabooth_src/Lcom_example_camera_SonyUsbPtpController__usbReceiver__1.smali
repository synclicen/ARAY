package com.example.camera;
public final class SonyUsbPtpController$usbReceiver$1 extends android.content.BroadcastReceiver {
    final synthetic com.example.camera.SonyUsbPtpController this$0;

    SonyUsbPtpController$usbReceiver$1(com.example.camera.SonyUsbPtpController p1)
    {
        this.this$0 = p1;
        return;
    }

    public void onReceive(android.content.Context p5, android.content.Intent p6)
    {
        int v0_1;
        Boolean v3_0 = 0;
        if (android.os.Build$VERSION.SDK_INT < 33) {
            if (p6 == null) {
                v0_1 = 0;
            } else {
                v0_1 = ((android.hardware.usb.UsbDevice) p6.getParcelableExtra("device"));
            }
        } else {
            if (p6 == null) {
                v0_1 = 0;
            } else {
                v0_1 = ((android.hardware.usb.UsbDevice) p6.getParcelableExtra("device", android.hardware.usb.UsbDevice));
            }
        }
        kotlin.jvm.functions.Function1 v1_1;
        if (p6 == null) {
            v1_1 = 0;
        } else {
            v1_1 = p6.getAction();
        }
        if (v1_1 != null) {
            switch (v1_1.hashCode()) {
                case -2114103349:
                    if (v1_1.equals("android.hardware.usb.action.USB_DEVICE_ATTACHED")) {
                        this.this$0.scanDevices();
                    }
                    break;
                case -1608292967:
                    if (v1_1.equals("android.hardware.usb.action.USB_DEVICE_DETACHED")) {
                        this.this$0.scanDevices();
                        if (v0_1 != 0) {
                            kotlin.jvm.functions.Function1 v1_8 = com.example.camera.SonyUsbPtpController.access$getActiveDevice$p(this.this$0);
                            if (v1_8 != null) {
                                v3_0 = v1_8.getDeviceName();
                            }
                            if (kotlin.jvm.internal.Intrinsics.areEqual(v3_0, v0_1.getDeviceName())) {
                                kotlin.jvm.functions.Function1 v1_12 = com.example.camera.SonyUsbPtpController.access$getOnDetachedCallback$p(this.this$0);
                                if (v1_12 != null) {
                                    v1_12.invoke(v0_1);
                                }
                            }
                        }
                    }
                    break;
                case 936960189:
                    if (v1_1.equals("com.aistudio.alphabooth.USB_PERMISSION")) {
                        kotlin.jvm.functions.Function1 v1_4 = p6.getBooleanExtra("permission", 0);
                        this.this$0.scanDevices();
                        if (v0_1 != 0) {
                            kotlin.jvm.functions.Function2 v2_6 = com.example.camera.SonyUsbPtpController.access$getOnPermissionCallback$p(this.this$0);
                            if (v2_6 != null) {
                                v2_6.invoke(v0_1, Boolean.valueOf(v1_4));
                            }
                        }
                    }
                    break;
                default:
            }
        }
        return;
    }
}
