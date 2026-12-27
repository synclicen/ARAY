package com.example;
public final class UsbAttachActivity extends android.app.Activity {
    public static final int $stable;

    static UsbAttachActivity()
    {
        com.example.UsbAttachActivity.$stable = 8;
        return;
    }

    public UsbAttachActivity()
    {
        return;
    }

    protected void onCreate(android.os.Bundle p7)
    {
        android.hardware.usb.UsbDevice v0_7;
        super.onCreate(p7);
        android.hardware.usb.UsbDevice v0_4 = this.getIntent();
        if (v0_4 == null) {
            v0_7 = 0;
        } else {
            v0_7 = v0_4.getAction();
        }
        if (kotlin.jvm.internal.Intrinsics.areEqual(v0_7, "android.hardware.usb.action.USB_DEVICE_ATTACHED")) {
            android.hardware.usb.UsbDevice v0_3;
            if (android.os.Build$VERSION.SDK_INT < 33) {
                v0_3 = ((android.hardware.usb.UsbDevice) this.getIntent().getParcelableExtra("device"));
            } else {
                v0_3 = ((android.hardware.usb.UsbDevice) this.getIntent().getParcelableExtra("device", android.hardware.usb.UsbDevice));
            }
            android.content.Intent v2_3 = new android.content.Intent(((android.content.Context) this), com.example.MainActivity);
            android.content.Intent v4_2 = v2_3;
            android.content.Intent vtmp8 = v4_2.setAction("android.hardware.usb.action.USB_DEVICE_ATTACHED");
            if (v0_3 != null) {
                v4_2.putExtra("device", ((android.os.Parcelable) v0_3));
            }
            v4_2.addFlags(872415232);
            this.startActivity(v2_3);
        }
        this.finish();
        return;
    }
}
