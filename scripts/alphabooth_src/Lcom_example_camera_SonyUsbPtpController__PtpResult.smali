package com.example.camera;
final class SonyUsbPtpController$PtpResult {
    private final byte[] data;
    private final int responseCode;

    public SonyUsbPtpController$PtpResult(int p2, byte[] p3)
    {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(p3, "data");
        this.responseCode = p2;
        this.data = p3;
        return;
    }

    public static synthetic com.example.camera.SonyUsbPtpController$PtpResult copy$default(com.example.camera.SonyUsbPtpController$PtpResult p0, int p1, byte[] p2, int p3, Object p4)
    {
        if ((p3 & 1) != 0) {
            p1 = p0.responseCode;
        }
        if ((p3 & 2) != 0) {
            p2 = p0.data;
        }
        return p0.copy(p1, p2);
    }

    public final int component1()
    {
        return this.responseCode;
    }

    public final byte[] component2()
    {
        return this.data;
    }

    public final com.example.camera.SonyUsbPtpController$PtpResult copy(int p2, byte[] p3)
    {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(p3, "data");
        return new com.example.camera.SonyUsbPtpController$PtpResult(p2, p3);
    }

    public boolean equals(Object p6)
    {
        if (this != p6) {
            if ((p6 instanceof com.example.camera.SonyUsbPtpController$PtpResult)) {
                if (this.responseCode == ((com.example.camera.SonyUsbPtpController$PtpResult) p6).responseCode) {
                    if (kotlin.jvm.internal.Intrinsics.areEqual(this.data, ((com.example.camera.SonyUsbPtpController$PtpResult) p6).data)) {
                        return 1;
                    } else {
                        return 0;
                    }
                } else {
                    return 0;
                }
            } else {
                return 0;
            }
        } else {
            return 1;
        }
    }

    public final byte[] getData()
    {
        return this.data;
    }

    public final int getResponseCode()
    {
        return this.responseCode;
    }

    public int hashCode()
    {
        return ((Integer.hashCode(this.responseCode) * 31) + java.util.Arrays.hashCode(this.data));
    }

    public String toString()
    {
        return new StringBuilder().append("PtpResult(responseCode=").append(this.responseCode).append(", data=").append(java.util.Arrays.toString(this.data)).append(")").toString();
    }
}
