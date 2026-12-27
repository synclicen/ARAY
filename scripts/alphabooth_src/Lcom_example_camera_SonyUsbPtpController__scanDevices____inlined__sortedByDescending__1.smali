package com.example.camera;
public final class SonyUsbPtpController$scanDevices$$inlined$sortedByDescending$1 implements java.util.Comparator {

    public SonyUsbPtpController$scanDevices$$inlined$sortedByDescending$1()
    {
        return;
    }

    public final int compare(Object p8, Object p9)
    {
        int v2_2;
        int v3_0 = 4;
        int v4 = 0;
        if (!((com.example.data.model.UsbCameraDeviceInfo) p9).isSony()) {
            v2_2 = 0;
        } else {
            v2_2 = 4;
        }
        boolean v5_1;
        if (!((com.example.data.model.UsbCameraDeviceInfo) p9).isPtpImaging()) {
            v5_1 = 0;
        } else {
            v5_1 = 2;
        }
        if (!((com.example.data.model.UsbCameraDeviceInfo) p8).isSony()) {
            v3_0 = 0;
        }
        if (((com.example.data.model.UsbCameraDeviceInfo) p8).isPtpImaging()) {
            v4 = 2;
        }
        return kotlin.comparisons.ComparisonsKt.compareValues(((Comparable) Integer.valueOf((v2_2 + v5_1))), ((Comparable) Integer.valueOf((v3_0 + v4))));
    }
}
