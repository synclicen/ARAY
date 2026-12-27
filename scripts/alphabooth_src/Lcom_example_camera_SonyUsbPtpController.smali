package com.example.camera;
public final class SonyUsbPtpController {
    public static final int $stable = 0;
    public static final String ACTION_USB_PERMISSION = "com.aistudio.alphabooth.USB_PERMISSION";
    public static final com.example.camera.SonyUsbPtpController$Companion Companion = None;
    private static final int EVENT_OBJECT_ADDED = 16386;
    private static final int EVENT_SONY_OBJECT_ADDED = 49665;
    private static final int HANDLE_SONY_CAPTURED = 49153;
    private static final int HANDLE_SONY_LIVEVIEW = 49154;
    private static final int OP_CLOSE_SESSION = 4099;
    private static final int OP_GET_DEVICE_INFO = 4097;
    private static final int OP_GET_OBJECT = 4105;
    private static final int OP_GET_OBJECT_HANDLES = 4103;
    private static final int OP_GET_OBJECT_INFO = 4104;
    private static final int OP_INITIATE_CAPTURE = 4110;
    private static final int OP_OPEN_SESSION = 4098;
    private static final int OP_SONY_CONTROL_DEVICE = 37383;
    private static final int OP_SONY_GET_ALL_EXT_DEVICE_INFO = 37385;
    private static final int OP_SONY_GET_EXT_DEVICE_INFO = 37378;
    private static final int OP_SONY_SDIO_CONNECT = 37377;
    private static final int PROP_SONY_SHUTTER_S1 = 53953;
    private static final int PROP_SONY_SHUTTER_S2 = 53954;
    private static final int RESP_DEVICE_BUSY = 8217;
    private static final int RESP_OK = 8193;
    private static final int RESP_OPERATION_NOT_SUPPORTED = 8197;
    private static final int RESP_SESSION_ALREADY_OPEN = 8222;
    public static final int SONY_VENDOR_ID = 1356;
    private static final int TYPE_COMMAND = 1;
    private static final int TYPE_DATA = 2;
    private static final int TYPE_EVENT = 4;
    private final kotlinx.coroutines.flow.MutableStateFlow _detectedDevices;
    private final kotlinx.coroutines.flow.MutableStateFlow _exposure;
    private final kotlinx.coroutines.flow.MutableStateFlow _isStreaming;
    private final kotlinx.coroutines.flow.MutableStateFlow _liveFrame;
    private final kotlinx.coroutines.flow.MutableSharedFlow _physicalShutterEvents;
    private android.hardware.usb.UsbDevice activeDevice;
    private android.hardware.usb.UsbDeviceConnection connection;
    private final android.content.Context context;
    private final kotlinx.coroutines.flow.StateFlow detectedDevices;
    private android.hardware.usb.UsbEndpoint epIn;
    private android.hardware.usb.UsbEndpoint epInt;
    private android.hardware.usb.UsbEndpoint epOut;
    private kotlinx.coroutines.Job eventDrainJob;
    private final kotlinx.coroutines.flow.StateFlow exposure;
    private final kotlinx.coroutines.sync.Mutex ioMutex;
    private volatile boolean isCapturingPhoto;
    private boolean isSonySdioActive;
    private final kotlinx.coroutines.flow.StateFlow isStreaming;
    private final kotlinx.coroutines.flow.StateFlow liveFrame;
    private volatile boolean objectAddedFlag;
    private kotlin.jvm.functions.Function1 onDetachedCallback;
    private kotlin.jvm.functions.Function2 onPermissionCallback;
    private final kotlinx.coroutines.flow.SharedFlow physicalShutterEvents;
    private boolean receiverRegistered;
    private int sdioVersion;
    private kotlinx.coroutines.Job streamJob;
    private int transactionId;
    private android.hardware.usb.UsbInterface usbInterface;
    private final android.hardware.usb.UsbManager usbManager;
    private final com.example.camera.SonyUsbPtpController$usbReceiver$1 usbReceiver;

    static SonyUsbPtpController()
    {
        com.example.camera.SonyUsbPtpController.Companion = new com.example.camera.SonyUsbPtpController$Companion(0);
        com.example.camera.SonyUsbPtpController.$stable = 8;
        return;
    }

    public SonyUsbPtpController(android.content.Context p18)
    {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(p18, "context");
        com.example.camera.SonyUsbPtpController v0_1 = ;
v0_1.context = p18;
        com.example.camera.SonyUsbPtpController$usbReceiver$1 v2_10 = v0_1.context.getSystemService("usb");
        kotlin.jvm.internal.Intrinsics.checkNotNull(v2_10, "null cannot be cast to non-null type android.hardware.usb.UsbManager");
        v0_1.usbManager = ((android.hardware.usb.UsbManager) v2_10);
        v0_1.ioMutex = kotlinx.coroutines.sync.MutexKt.Mutex$default(0, 1, 0);
        v0_1._detectedDevices = kotlinx.coroutines.flow.StateFlowKt.MutableStateFlow(kotlin.collections.CollectionsKt.emptyList());
        v0_1.detectedDevices = kotlinx.coroutines.flow.FlowKt.asStateFlow(v0_1._detectedDevices);
        v0_1._liveFrame = kotlinx.coroutines.flow.StateFlowKt.MutableStateFlow(0);
        v0_1.liveFrame = kotlinx.coroutines.flow.FlowKt.asStateFlow(v0_1._liveFrame);
        v0_1._exposure = kotlinx.coroutines.flow.StateFlowKt.MutableStateFlow(new com.example.data.model.CameraExposureInfo(0, 0, 0, "Sony A7 (USB PTP)", 0, 0, 0, 0, 247, 0));
        v0_1.exposure = kotlinx.coroutines.flow.FlowKt.asStateFlow(v0_1._exposure);
        v0_1._isStreaming = kotlinx.coroutines.flow.StateFlowKt.MutableStateFlow(Boolean.valueOf(0));
        v0_1.isStreaming = kotlinx.coroutines.flow.FlowKt.asStateFlow(v0_1._isStreaming);
        v0_1._physicalShutterEvents = kotlinx.coroutines.flow.SharedFlowKt.MutableSharedFlow$default(0, 4, 0, 5, 0);
        v0_1.physicalShutterEvents = kotlinx.coroutines.flow.FlowKt.asSharedFlow(v0_1._physicalShutterEvents);
        v0_1.transactionId = 1;
        v0_1.sdioVersion = 200;
        v0_1.usbReceiver = new com.example.camera.SonyUsbPtpController$usbReceiver$1(v0_1);
        return;
    }

    public static final synthetic void access$clearEndpointHalt(com.example.camera.SonyUsbPtpController p0, android.hardware.usb.UsbDeviceConnection p1, android.hardware.usb.UsbEndpoint p2)
    {
        p0.clearEndpointHalt(p1, p2);
        return;
    }

    public static final synthetic void access$disconnectInternal(com.example.camera.SonyUsbPtpController p0)
    {
        p0.disconnectInternal();
        return;
    }

    public static final synthetic void access$drainStaleBulkIn(com.example.camera.SonyUsbPtpController p0, android.hardware.usb.UsbDeviceConnection p1, android.hardware.usb.UsbEndpoint p2)
    {
        p0.drainStaleBulkIn(p1, p2);
        return;
    }

    public static final synthetic byte[] access$extractEmbeddedJpeg(com.example.camera.SonyUsbPtpController p1, byte[] p2)
    {
        return p1.extractEmbeddedJpeg(p2);
    }

    public static final synthetic android.hardware.usb.UsbInterface access$findPreferredPtpInterface(com.example.camera.SonyUsbPtpController p1, android.hardware.usb.UsbDevice p2)
    {
        return p1.findPreferredPtpInterface(p2);
    }

    public static final synthetic android.hardware.usb.UsbDevice access$getActiveDevice$p(com.example.camera.SonyUsbPtpController p1)
    {
        return p1.activeDevice;
    }

    public static final synthetic android.hardware.usb.UsbDeviceConnection access$getConnection$p(com.example.camera.SonyUsbPtpController p1)
    {
        return p1.connection;
    }

    public static final synthetic android.hardware.usb.UsbEndpoint access$getEpIn$p(com.example.camera.SonyUsbPtpController p1)
    {
        return p1.epIn;
    }

    public static final synthetic kotlinx.coroutines.sync.Mutex access$getIoMutex$p(com.example.camera.SonyUsbPtpController p1)
    {
        return p1.ioMutex;
    }

    public static final synthetic kotlin.jvm.functions.Function1 access$getOnDetachedCallback$p(com.example.camera.SonyUsbPtpController p1)
    {
        return p1.onDetachedCallback;
    }

    public static final synthetic kotlin.jvm.functions.Function2 access$getOnPermissionCallback$p(com.example.camera.SonyUsbPtpController p1)
    {
        return p1.onPermissionCallback;
    }

    public static final synthetic android.hardware.usb.UsbManager access$getUsbManager$p(com.example.camera.SonyUsbPtpController p1)
    {
        return p1.usbManager;
    }

    public static final synthetic kotlinx.coroutines.flow.MutableStateFlow access$get_exposure$p(com.example.camera.SonyUsbPtpController p1)
    {
        return p1._exposure;
    }

    public static final synthetic kotlinx.coroutines.flow.MutableStateFlow access$get_isStreaming$p(com.example.camera.SonyUsbPtpController p1)
    {
        return p1._isStreaming;
    }

    public static final synthetic kotlinx.coroutines.flow.MutableStateFlow access$get_liveFrame$p(com.example.camera.SonyUsbPtpController p1)
    {
        return p1._liveFrame;
    }

    public static final synthetic kotlinx.coroutines.flow.MutableSharedFlow access$get_physicalShutterEvents$p(com.example.camera.SonyUsbPtpController p1)
    {
        return p1._physicalShutterEvents;
    }

    public static final synthetic Object access$initSonySdioHandshake(com.example.camera.SonyUsbPtpController p1, kotlin.jvm.functions.Function1 p2, kotlin.coroutines.Continuation p3)
    {
        return p1.initSonySdioHandshake(p2, p3);
    }

    public static final synthetic boolean access$isCapturingPhoto$p(com.example.camera.SonyUsbPtpController p1)
    {
        return p1.isCapturingPhoto;
    }

    public static final synthetic boolean access$isSonySdioActive$p(com.example.camera.SonyUsbPtpController p1)
    {
        return p1.isSonySdioActive;
    }

    public static final synthetic Object access$openSessionWithRecovery(com.example.camera.SonyUsbPtpController p1, android.hardware.usb.UsbDeviceConnection p2, android.hardware.usb.UsbInterface p3, android.hardware.usb.UsbEndpoint p4, android.hardware.usb.UsbEndpoint p5, android.hardware.usb.UsbDevice p6, kotlin.jvm.functions.Function1 p7, kotlin.coroutines.Continuation p8)
    {
        return p1.openSessionWithRecovery(p2, p3, p4, p5, p6, p7, p8);
    }

    public static final synthetic Integer access$parseLastObjectHandle(com.example.camera.SonyUsbPtpController p1, byte[] p2)
    {
        return p1.parseLastObjectHandle(p2);
    }

    public static final synthetic Object access$pollSonyCapturedObject(com.example.camera.SonyUsbPtpController p1, long p2, kotlin.jvm.functions.Function1 p4, kotlin.coroutines.Continuation p5)
    {
        return p1.pollSonyCapturedObject(p2, p4, p5);
    }

    public static final synthetic void access$sendControlCommand(com.example.camera.SonyUsbPtpController p0, int p1, int p2)
    {
        p0.sendControlCommand(p1, p2);
        return;
    }

    public static final synthetic void access$setActiveDevice$p(com.example.camera.SonyUsbPtpController p0, android.hardware.usb.UsbDevice p1)
    {
        p0.activeDevice = p1;
        return;
    }

    public static final synthetic void access$setCapturingPhoto$p(com.example.camera.SonyUsbPtpController p0, boolean p1)
    {
        p0.isCapturingPhoto = p1;
        return;
    }

    public static final synthetic void access$setConnection$p(com.example.camera.SonyUsbPtpController p0, android.hardware.usb.UsbDeviceConnection p1)
    {
        p0.connection = p1;
        return;
    }

    public static final synthetic void access$setEpIn$p(com.example.camera.SonyUsbPtpController p0, android.hardware.usb.UsbEndpoint p1)
    {
        p0.epIn = p1;
        return;
    }

    public static final synthetic void access$setEpInt$p(com.example.camera.SonyUsbPtpController p0, android.hardware.usb.UsbEndpoint p1)
    {
        p0.epInt = p1;
        return;
    }

    public static final synthetic void access$setEpOut$p(com.example.camera.SonyUsbPtpController p0, android.hardware.usb.UsbEndpoint p1)
    {
        p0.epOut = p1;
        return;
    }

    public static final synthetic void access$setObjectAddedFlag$p(com.example.camera.SonyUsbPtpController p0, boolean p1)
    {
        p0.objectAddedFlag = p1;
        return;
    }

    public static final synthetic void access$setSonySdioActive$p(com.example.camera.SonyUsbPtpController p0, boolean p1)
    {
        p0.isSonySdioActive = p1;
        return;
    }

    public static final synthetic void access$setTransactionId$p(com.example.camera.SonyUsbPtpController p0, int p1)
    {
        p0.transactionId = p1;
        return;
    }

    public static final synthetic void access$setUsbInterface$p(com.example.camera.SonyUsbPtpController p0, android.hardware.usb.UsbInterface p1)
    {
        p0.usbInterface = p1;
        return;
    }

    public static final synthetic void access$startEventDrainLoop(com.example.camera.SonyUsbPtpController p0, kotlinx.coroutines.CoroutineScope p1)
    {
        p0.startEventDrainLoop(p1);
        return;
    }

    public static final synthetic void access$startLiveviewPolling(com.example.camera.SonyUsbPtpController p0, kotlinx.coroutines.CoroutineScope p1, kotlin.jvm.functions.Function1 p2)
    {
        p0.startLiveviewPolling(p1, p2);
        return;
    }

    private final String buildEndpointSummary(android.hardware.usb.UsbInterface p13)
    {
        if (p13 != null) {
            java.util.List v0_2 = ((java.util.List) new java.util.ArrayList());
            int v1_2 = 0;
            int v2 = p13.getEndpointCount();
            while (v1_2 < v2) {
                String v4_3;
                Iterable v3_0 = p13.getEndpoint(v1_2);
                if (v3_0.getDirection() != 128) {
                    v4_3 = "OUT";
                } else {
                    v4_3 = "IN";
                }
                String v5_3;
                switch (v3_0.getType()) {
                    case 1:
                        v5_3 = "ISOC";
                        break;
                    case 2:
                        v5_3 = "BULK";
                        break;
                    case 3:
                        v5_3 = "INT";
                        break;
                    default:
                        v5_3 = "CTRL";
                }
                v0_2.add(new StringBuilder().append(v5_3).append("-").append(v4_3).toString());
                v1_2++;
            }
            return kotlin.collections.CollectionsKt.joinToString$default(((Iterable) v0_2), ((CharSequence) ", "), 0, 0, 0, 0, 0, 62, 0);
        } else {
            return "0 endpoint";
        }
    }

    private final void clearEndpointHalt(android.hardware.usb.UsbDeviceConnection p11, android.hardware.usb.UsbEndpoint p12)
    {
        try {
            int v1 = 0;
            int v6 = p12.getAddress();
            try {
                Throwable v11_2 = p11.controlTransfer(2, 1, 0, v6, 0, 0, 500);
                kotlin.Result.constructor-impl(Integer.valueOf(v11_2));
            } catch (Throwable v0_2) {
                Throwable v11_1 = v0_2;
                kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v11_1));
            }
            return;
        } catch (Throwable v0_1) {
            v11_1 = v0_1;
        }
    }

    private final String describeUsbClass(int p4, int p5)
    {
        String v0_0;
        switch (p4) {
            case 0:
                v0_0 = "Composite (0x00)";
                break;
            case 1:
                v0_0 = "USB Audio (0x01)";
                break;
            case 6:
                if (p5 != 1) {
                    v0_0 = "Imaging (0x06)";
                } else {
                    v0_0 = "PTP / PC Remote (0x06)";
                }
                break;
            case 8:
                v0_0 = "Mass Storage (0x08) \u2014 bukan PC Remote";
                break;
            case 14:
                v0_0 = "UVC Webcam (0x0E) \u2014 bukan PTP";
                break;
            case 255:
                v0_0 = "Vendor Specific (0xFF)";
                break;
            default:
                String v0_3 = Integer.toString(p4, kotlin.text.CharsKt.checkRadix(16));
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v0_3, "toString(...)");
                String v0_4 = v0_3.toUpperCase(java.util.Locale.ROOT);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v0_4, "toUpperCase(...)");
                v0_0 = new StringBuilder().append("Class 0x").append(v0_4).toString();
        }
        return v0_0;
    }

    private final void disconnectInternal()
    {
        android.hardware.usb.UsbDeviceConnection v0_0 = this.streamJob;
        if (v0_0 != null) {
            kotlinx.coroutines.Job$DefaultImpls.cancel$default(v0_0, 0, 1, 0);
        }
        android.hardware.usb.UsbDeviceConnection v0_10 = this.eventDrainJob;
        if (v0_10 != null) {
            kotlinx.coroutines.Job$DefaultImpls.cancel$default(v0_10, 0, 1, 0);
        }
        this.streamJob = 0;
        this.eventDrainJob = 0;
        this._isStreaming.setValue(Boolean.valueOf(0));
        this.isSonySdioActive = 0;
        try {
            if (((com.example.camera.SonyUsbPtpController) this).connection == null) {
                kotlin.Result.constructor-impl(kotlin.Unit.INSTANCE);
            } else {
                try {
                    int[] v7 = new int[0];
                    kotlin.Result.constructor-impl(com.example.camera.SonyUsbPtpController.sendCommandAndReceive$default(((com.example.camera.SonyUsbPtpController) this), 4099, v7, 400, 0, 8, 0));
                } catch (android.hardware.usb.UsbDeviceConnection v0_5) {
                    kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_5));
                }
                android.hardware.usb.UsbDeviceConnection v0_7 = ((com.example.camera.SonyUsbPtpController) this).usbInterface;
                if (v0_7 != null) {
                    android.hardware.usb.UsbDeviceConnection v5_1 = ((com.example.camera.SonyUsbPtpController) this).connection;
                    if (v5_1 != null) {
                        v5_1.releaseInterface(v0_7);
                    }
                }
                android.hardware.usb.UsbDeviceConnection v0_8 = ((com.example.camera.SonyUsbPtpController) this).connection;
                if (v0_8 == null) {
                } else {
                    v0_8.close();
                }
            }
        } catch (android.hardware.usb.UsbDeviceConnection v0_9) {
            kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_9));
        }
        this.connection = 0;
        this.usbInterface = 0;
        this.epOut = 0;
        this.epIn = 0;
        this.epInt = 0;
        this.activeDevice = 0;
        this._liveFrame.setValue(0);
        return;
    }

    private final void drainStaleBulkIn(android.hardware.usb.UsbDeviceConnection p9, android.hardware.usb.UsbEndpoint p10)
    {
        byte[] v0_2 = new byte[kotlin.ranges.RangesKt.coerceAtLeast(p10.getMaxPacketSize(), 512)];
        int v1_1 = 0;
        while (v1_1 < 4) {
            int v3 = 0;
            try {
                Integer v5 = 0;
                int v4_2 = kotlin.Result.constructor-impl(Integer.valueOf(p9.bulkTransfer(p10, v0_2, v0_2.length, 120)));
            } catch (int v4_3) {
                v4_2 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v4_3));
            }
            Integer v5_1 = Integer.valueOf(-1);
            if (kotlin.Result.isFailure-impl(v4_2)) {
                v4_2 = v5_1;
            }
            if (((Number) v4_2).intValue() > 0) {
                v1_1++;
            } else {
                return;
            }
        }
        return;
    }

    private final byte[] extractEmbeddedJpeg(byte[] p12)
    {
        if (p12.length >= 16) {
            int v0_1 = -1;
            if (p12.length >= 8) {
                int v5_2;
                int v3_0 = 0;
                java.nio.ByteBuffer v8_1 = java.nio.ByteBuffer.wrap(p12, 0, 8).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                int v9_1 = v8_1.getInt();
                int v10 = v8_1.getInt();
                if ((8 > v9_1) || (v9_1 >= (p12.length - 2))) {
                    v5_2 = 0;
                } else {
                    v5_2 = 1;
                }
                if (v5_2 != 0) {
                    if ((16 <= v10) && (v10 <= (p12.length - v9_1))) {
                        v3_0 = 1;
                    }
                    if ((v3_0 != 0) && (((p12[v9_1] & 255) == 255) && ((p12[(v9_1 + 1)] & 255) == 216))) {
                        return kotlin.collections.ArraysKt.copyOfRange(p12, v9_1, (v9_1 + v10));
                    }
                }
            }
            int v2_8 = 0;
            while (v2_8 < (p12.length - 1)) {
                if (((p12[v2_8] & 255) != 255) || ((p12[(v2_8 + 1)] & 255) != 216)) {
                    v2_8++;
                } else {
                    v0_1 = v2_8;
                    break;
                }
            }
            if (v0_1 >= 0) {
                byte[] v1_1 = p12.length;
                int v2_10 = (p12.length - 2);
                int v3_4 = (v0_1 + 2);
                if (v3_4 <= v2_10) {
                    while (((p12[v2_10] & 255) != 255) || ((p12[(v2_10 + 1)] & 255) != 217)) {
                        if (v2_10 != v3_4) {
                            v2_10--;
                        }
                    }
                    v1_1 = (v2_10 + 2);
                }
                return kotlin.collections.ArraysKt.copyOfRange(p12, v0_1, v1_1);
            } else {
                return 0;
            }
        } else {
            return 0;
        }
    }

    public static synthetic android.hardware.usb.UsbDevice findBestCameraDevice$default(com.example.camera.SonyUsbPtpController p0, String p1, int p2, Object p3)
    {
        if ((p2 & 1) != 0) {
            p1 = 0;
        }
        return p0.findBestCameraDevice(p1);
    }

    private final android.hardware.usb.UsbInterface findPreferredPtpInterface(android.hardware.usb.UsbDevice p13)
    {
        int v0_4 = ((Iterable) kotlin.ranges.RangesKt.until(0, p13.getInterfaceCount()));
        java.util.List v3_1 = ((java.util.Collection) new java.util.ArrayList(kotlin.collections.CollectionsKt.collectionSizeOrDefault(v0_4, 10)));
        int v6_2 = v0_4.iterator();
        while (v6_2.hasNext()) {
            v3_1.add(p13.getInterface(((kotlin.collections.IntIterator) v6_2).nextInt()));
        }
        java.util.List v3_2 = ((java.util.List) v3_1);
        java.util.Iterator v4_2 = ((Iterable) v3_2).iterator();
        while (v4_2.hasNext()) {
            int v9_2;
            android.hardware.usb.UsbInterface v5_2 = v4_2.next();
            int v9_1 = ((android.hardware.usb.UsbInterface) v5_2);
            if ((v9_1.getInterfaceClass() != 6) || ((v9_1.getInterfaceSubclass() != 1) || (v9_1.getInterfaceProtocol() != 1))) {
                v9_2 = 0;
            } else {
                kotlin.jvm.internal.Intrinsics.checkNotNull(v9_1);
                if (!this.hasBulkPair(v9_1)) {
                } else {
                    v9_2 = 1;
                }
            }
            if (v9_2 != 0) {
            }
            android.hardware.usb.UsbInterface v5_3 = ((android.hardware.usb.UsbInterface) v5_2);
            if (v5_3 == null) {
                java.util.Iterator v4_3 = ((Iterable) v3_2).iterator();
                while (v4_3.hasNext()) {
                    int v9_5;
                    android.hardware.usb.UsbInterface v5_5 = v4_3.next();
                    int v9_4 = ((android.hardware.usb.UsbInterface) v5_5);
                    if (v9_4.getInterfaceClass() != 6) {
                        v9_5 = 0;
                    } else {
                        kotlin.jvm.internal.Intrinsics.checkNotNull(v9_4);
                        if (!this.hasBulkPair(v9_4)) {
                        } else {
                            v9_5 = 1;
                        }
                    }
                    if (v9_5 != 0) {
                    }
                    android.hardware.usb.UsbInterface v5_6 = ((android.hardware.usb.UsbInterface) v5_5);
                    if (v5_6 == null) {
                        java.util.Iterator v4_5 = ((Iterable) v3_2).iterator();
                        while (v4_5.hasNext()) {
                            int v6_1;
                            android.hardware.usb.UsbInterface v5_8 = v4_5.next();
                            int v6_0 = ((android.hardware.usb.UsbInterface) v5_8);
                            if ((v6_0.getInterfaceClass() != 255) || (p13.getVendorId() != 1356)) {
                                v6_1 = 0;
                            } else {
                                kotlin.jvm.internal.Intrinsics.checkNotNull(v6_0);
                                if (!this.hasBulkPair(v6_0)) {
                                } else {
                                    v6_1 = 1;
                                }
                            }
                            if (v6_1 != 0) {
                            }
                            android.hardware.usb.UsbInterface v5_0 = ((android.hardware.usb.UsbInterface) v5_8);
                            if (v5_0 == null) {
                                return 0;
                            } else {
                                return v5_0;
                            }
                        }
                        v5_8 = 0;
                    } else {
                        return v5_6;
                    }
                }
                v5_5 = 0;
            } else {
                return v5_3;
            }
        }
        v5_2 = 0;
    }

    private final boolean hasBulkPair(android.hardware.usb.UsbInterface p8)
    {
        int v0 = 0;
        int v1 = 0;
        int v2_0 = 0;
        int v3 = p8.getEndpointCount();
        while (v2_0 < v3) {
            android.hardware.usb.UsbEndpoint v4 = p8.getEndpoint(v2_0);
            if (v4.getType() == 2) {
                if (v4.getDirection() == 128) {
                    v0 = 1;
                }
                if (v4.getDirection() == 0) {
                    v1 = 1;
                }
            }
            v2_0++;
        }
        if ((v0 == 0) || (v1 == 0)) {
            int v2_1 = 0;
        } else {
            v2_1 = 1;
        }
        return v2_1;
    }

    private final Object initSonySdioHandshake(kotlin.jvm.functions.Function1 p33, kotlin.coroutines.Continuation p34)
    {
        Object v0_1;
        com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v1_0 = this;
        Throwable v2_0 = p34;
        if (!(p34 instanceof com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1)) {
            v0_1 = new com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1(this, p34);
        } else {
            v0_1 = ((com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1) p34);
            if ((((com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1) p34).label & -2147483648) == 0) {
            } else {
                ((com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1) p34).label = (((com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1) p34).label - -2147483648);
            }
        }
        try {
            String v7_23;
            String v10_15;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v9_8;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v33_4;
            int v8_1;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v1_31;
            int v8_16;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v9_10;
            int v15_12;
            int v8_3;
            int v15_13;
            StringBuilder v12_15;
            StringBuilder v12_1;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v1_5;
            Throwable v20_2;
            int v15_0;
            String v7_0;
            String v21_0;
            int v8_6;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v5_1;
            String v7_2;
            String v23_1;
            String v21_1;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v1_14;
            int v15_3;
            String v27_3;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v14_1;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v9_2;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v5_3;
            int v15_4;
            int v18;
            String v23_3;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v9_17;
            Object v0_41;
            String v23_4;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v9_18;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v34_1;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v14_4;
            StringBuilder v12_8;
            String v7_6;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v5_6;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v1_13;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v9_6;
            String v7_7;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v9_20;
            kotlinx.coroutines.sync.Mutex v28_3;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v1_28;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v33_2;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v3_2 = v0_1;
            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v4_0 = v3_2.result;
            Object v0_3 = kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED();
            switch (v3_2.label) {
                case 0:
                    kotlin.ResultKt.throwOnFailure(v4_0);
                    try {
                        v1_14 = 0;
                        v9_8 = ((com.example.camera.SonyUsbPtpController) this).ioMutex;
                        int v8_9 = v3_2;
                        v7_7 = 0;
                        v14_1 = p33;
                        try {
                            v3_2.L$0 = p33;
                            v3_2.L$1 = ((com.example.camera.SonyUsbPtpController) this);
                            v3_2.L$2 = v9_8;
                            v3_2.L$3 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v8_9);
                            v3_2.label = 1;
                        } catch (Object v0_2) {
                            Throwable v20 = p34;
                            v0_41 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_2));
                            v1_31 = v14_1;
                        }
                        if (v9_8.lock(0, v8_9) != v0_3) {
                            v23_4 = ((com.example.camera.SonyUsbPtpController) this);
                            String v10_3 = com.example.camera.SonyUsbPtpController.sendCommandAndReceive$default(v23_4, 37377, new int[] {1, 0, 0}), 2500, 0, 8, 0);
                            int v15_9 = v23_4;
                            v9_8.unlock(v7_7);
                            v5_6 = v10_3;
                            String v7_10 = Integer.toString(v5_6.getResponseCode(), kotlin.text.CharsKt.checkRadix(16));
                            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v7_10, "toString(...)");
                            String v7_11 = v7_10.toUpperCase(java.util.Locale.ROOT);
                            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v7_11, "toUpperCase(...)");
                            v14_1.invoke(new StringBuilder().append("SDIO phase 1: 0x").append(v7_11).toString());
                            v3_2.L$0 = v14_1;
                            v3_2.L$1 = v15_9;
                            v3_2.L$2 = v5_6;
                            v3_2.L$3 = 0;
                            v3_2.label = 2;
                            if (kotlinx.coroutines.DelayKt.delay(60, v3_2) != v0_3) {
                                v7_6 = v15_9;
                                v8_6 = v7_6.ioMutex;
                                StringBuilder v12_6 = v3_2;
                                v15_4 = 0;
                                v3_2.L$0 = v14_1;
                                v3_2.L$1 = v7_6;
                                v3_2.L$2 = v8_6;
                                v3_2.L$3 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v12_6);
                                v3_2.L$4 = v5_6;
                                v3_2.label = 3;
                                if (v8_6.lock(0, v12_6) != v0_3) {
                                    v9_6 = v5_6;
                                    v23_3 = v7_6;
                                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v33_5 = v1_14;
                                    try {
                                        com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v1_18 = com.example.camera.SonyUsbPtpController.sendCommandAndReceive$default(v23_3, 37377, new int[] {2, 0, 0}), 2500, 0, 8, 0);
                                        String v10_9 = v23_3;
                                    } catch (Object v0_7) {
                                        v8_6.unlock(v15_4);
                                        throw v0_7;
                                    }
                                    v8_6.unlock(v15_4);
                                    v7_2 = v1_18;
                                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v1_20 = Integer.toString(v7_2.getResponseCode(), kotlin.text.CharsKt.checkRadix(16));
                                    kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v1_20, "toString(...)");
                                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v1_21 = v1_20.toUpperCase(java.util.Locale.ROOT);
                                    kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v1_21, "toUpperCase(...)");
                                    v14_1.invoke(new StringBuilder().append("SDIO phase 2: 0x").append(v1_21).toString());
                                    v3_2.L$0 = v14_1;
                                    v3_2.L$1 = v10_9;
                                    v3_2.L$2 = v7_2;
                                    v3_2.L$3 = v9_6;
                                    v3_2.L$4 = 0;
                                    v3_2.label = 4;
                                    if (kotlinx.coroutines.DelayKt.delay(60, v3_2) != v0_3) {
                                        v1_13 = v33_5;
                                        v5_3 = v9_6;
                                        v8_3 = v10_9;
                                        com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v9_14 = new Integer[2];
                                        v9_14[0] = kotlin.coroutines.jvm.internal.Boxing.boxInt(200);
                                        v18 = 1;
                                        v9_14[1] = kotlin.coroutines.jvm.internal.Boxing.boxInt(300);
                                        v10_15 = v5_3;
                                        v15_12 = kotlin.collections.CollectionsKt.listOf(v9_14).iterator();
                                        v9_17 = this;
                                        v5_1 = 0;
                                        v2_0 = v1_13;
                                        v1_28 = p34;
                                        try {
                                            if (!v15_12.hasNext()) {
                                                String v23 = v4_0;
                                                v2_0 = v5_1;
                                                if (v2_0 == null) {
                                                    try {
                                                        v14_1.invoke("SDIO GetExtDeviceInfo tidak OK, lanjut phase 3...");
                                                    } catch (Object v0_2) {
                                                    }
                                                    StringBuilder v12_14 = v8_3.ioMutex;
                                                    int v15_16 = v3_2;
                                                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v33_10 = v1_28;
                                                    v1_5 = 0;
                                                    try {
                                                        v3_2.L$0 = v14_1;
                                                        v3_2.L$1 = v8_3;
                                                        v3_2.L$2 = v7_2;
                                                        v3_2.L$3 = v12_14;
                                                        com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v34_4 = v4_0;
                                                        try {
                                                            v3_2.L$4 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v15_16);
                                                            v3_2.L$5 = v10_15;
                                                            v3_2.L$6 = 0;
                                                            v3_2.I$0 = v2_0;
                                                            v3_2.label = 6;
                                                        } catch (Object v0_2) {
                                                            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v4 = v34_4;
                                                        }
                                                        if (v12_14.lock(0, v15_16) != v0_3) {
                                                            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v4_8 = v2_0;
                                                            v2_0 = v33_10;
                                                            v33_2 = v9_17;
                                                            v9_18 = v12_14;
                                                            v15_0 = v7_2;
                                                            v21_0 = v8_3;
                                                            v8_16 = v4_8;
                                                            v4_0 = v34_4;
                                                            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v34_5 = v2_0;
                                                            int v19 = v4_0;
                                                            try {
                                                                Throwable v2_4 = com.example.camera.SonyUsbPtpController.sendCommandAndReceive$default(v21_0, 37377, new int[] {3, 0, 0}), 2500, 0, 8, 0);
                                                                com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v4_10 = v21_0;
                                                            } catch (Object v0_26) {
                                                                v9_18.unlock(v1_5);
                                                                throw v0_26;
                                                            } catch (Object v0_2) {
                                                                v20 = v34_5;
                                                            }
                                                            v9_18.unlock(v1_5);
                                                            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v1_33 = Integer.toString(v2_4.getResponseCode(), kotlin.text.CharsKt.checkRadix(16));
                                                            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v1_33, "toString(...)");
                                                            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v1_34 = v1_33.toUpperCase(java.util.Locale.ROOT);
                                                            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v1_34, "toUpperCase(...)");
                                                            v14_1.invoke(new StringBuilder().append("SDIO phase 3: 0x").append(v1_34).toString());
                                                            v3_2.L$0 = v14_1;
                                                            v3_2.L$1 = v4_10;
                                                            v3_2.L$2 = v15_0;
                                                            v3_2.L$3 = v2_4;
                                                            v3_2.L$4 = v10_15;
                                                            v3_2.L$5 = 0;
                                                            v3_2.I$0 = v8_16;
                                                            v3_2.label = 7;
                                                            v7_23 = v2_4;
                                                            if (kotlinx.coroutines.DelayKt.delay(150, v3_2) != v0_3) {
                                                                v1_0 = v33_2;
                                                                v2_0 = v34_5;
                                                                v12_15 = v4_10;
                                                                v9_20 = v14_1;
                                                                v4_0 = v19;
                                                                v14_1 = v10_15;
                                                                try {
                                                                    String v10_19 = v12_15;
                                                                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v33_9 = v1_0;
                                                                    try {
                                                                        com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v1_41 = v10_19.ioMutex;
                                                                        com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v34_6 = v3_2;
                                                                        Throwable v20_3 = v2_0;
                                                                        try {
                                                                            v3_2.L$0 = v9_20;
                                                                            v3_2.L$1 = v12_15;
                                                                            v3_2.L$2 = v15_0;
                                                                            v3_2.L$3 = v7_23;
                                                                            v3_2.L$4 = v10_19;
                                                                            v3_2.L$5 = v1_41;
                                                                            v3_2.L$6 = v14_1;
                                                                            Throwable v22_4 = v4_0;
                                                                            try {
                                                                                v3_2.L$7 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v34_6);
                                                                                v3_2.I$0 = v8_16;
                                                                                v3_2.label = 8;
                                                                                try {
                                                                                    if (v1_41.lock(0, v34_6) != v0_3) {
                                                                                        v28_3 = v12_15;
                                                                                        v27_3 = v15_0;
                                                                                        v12_8 = v1_41;
                                                                                        v15_13 = v7_23;
                                                                                        v1_31 = v9_20;
                                                                                        v9_10 = 0;
                                                                                        v2_0 = v20_3;
                                                                                        v20_2 = v10_19;
                                                                                        v4 = v22_4;
                                                                                        com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v34_8 = v2_0;
                                                                                        try {
                                                                                            Object v0_28 = new int[0];
                                                                                            Object v0_29 = com.example.camera.SonyUsbPtpController.sendCommandAndReceive$default(v20_2, 37385, v0_28, 3000, 0, 8, 0);
                                                                                        } catch (Object v0_25) {
                                                                                            v20 = v34_8;
                                                                                            String v21_4 = v27_3;
                                                                                            Throwable v22_2 = v28_3;
                                                                                            Object v0_32 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_25));
                                                                                            v27_3 = v21_4;
                                                                                            Throwable v2_15 = v22_2;
                                                                                            Object v0_34 = kotlin.Result.exceptionOrNull-impl(v0_32);
                                                                                            if (v0_34 != null) {
                                                                                                v1_31.invoke(new StringBuilder().append("GetAllExtDeviceInfo opsional dilewati: ").append(v0_34.getMessage()).toString());
                                                                                            }
                                                                                            Object v0_39;
                                                                                            if ((v14_1.getResponseCode() != 8193) && (v14_1.getResponseCode() != 8222)) {
                                                                                                v0_39 = 0;
                                                                                            } else {
                                                                                                if (v27_3.getResponseCode() != 8193) {
                                                                                                    if (v15_13.getResponseCode() != 8193) {
                                                                                                    } else {
                                                                                                    }
                                                                                                }
                                                                                                v0_39 = v18;
                                                                                            }
                                                                                            if (v0_39 == null) {
                                                                                                v1_31.invoke("SDIO ditolak (pastikan dial/menu Sony A7 di mode pemotretan & USB = PC Remote).");
                                                                                            } else {
                                                                                                v1_31.invoke(new StringBuilder().append("Sony PC Remote (SDIO v").append((v2_15.sdioVersion / 100)).append(") siap untuk Live View.").toString());
                                                                                            }
                                                                                            int v15_18;
                                                                                            if (v0_39 == null) {
                                                                                                v15_18 = 0;
                                                                                            } else {
                                                                                                v15_18 = v18;
                                                                                            }
                                                                                            v0_41 = kotlin.Result.constructor-impl(kotlin.coroutines.jvm.internal.Boxing.boxBoolean(v15_18));
                                                                                        }
                                                                                        v12_8.unlock(v9_10);
                                                                                        Throwable v2_8 = Integer.toString(v0_29.getResponseCode(), kotlin.text.CharsKt.checkRadix(16));
                                                                                        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v2_8, "toString(...)");
                                                                                        Throwable v2_9 = v2_8.toUpperCase(java.util.Locale.ROOT);
                                                                                        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v2_9, "toUpperCase(...)");
                                                                                        v1_31.invoke(new StringBuilder().append("SDIO GetAllExtDeviceInfo: 0x").append(v2_9).append(" (").append(v0_29.getData().length).append("B)").toString());
                                                                                        v0_32 = kotlin.Result.constructor-impl(kotlin.Unit.INSTANCE);
                                                                                        v20 = v34_8;
                                                                                        v2_15 = v28_3;
                                                                                    } else {
                                                                                        return v0_3;
                                                                                    }
                                                                                } catch (Object v0_25) {
                                                                                    v1_31 = v9_20;
                                                                                    v21_4 = v15_0;
                                                                                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v9 = v33_9;
                                                                                    v15_13 = v7_23;
                                                                                    v22_2 = v12_15;
                                                                                }
                                                                            } catch (Object v0_25) {
                                                                                v1_31 = v9_20;
                                                                                v21_4 = v15_0;
                                                                                v9 = v33_9;
                                                                                v15_13 = v7_23;
                                                                                v22_2 = v12_15;
                                                                            }
                                                                        } catch (Object v0_25) {
                                                                            Throwable v22 = v4_0;
                                                                            v1_31 = v9_20;
                                                                            v21_4 = v15_0;
                                                                            v15_13 = v7_23;
                                                                            v22_2 = v12_15;
                                                                        }
                                                                    } catch (Object v0_25) {
                                                                        p34 = v3_2;
                                                                        v1_31 = v9_20;
                                                                        v21_4 = v15_0;
                                                                        v15_13 = v7_23;
                                                                        v22_2 = v12_15;
                                                                    }
                                                                } catch (Object v0_25) {
                                                                    p34 = v3_2;
                                                                    v1_31 = v9_20;
                                                                    v21_4 = v15_0;
                                                                    v15_13 = v7_23;
                                                                    v22_2 = v12_15;
                                                                }
                                                            } else {
                                                                return v0_3;
                                                            }
                                                        } else {
                                                            return v0_3;
                                                        }
                                                    } catch (Object v0_2) {
                                                        v20 = v33_10;
                                                    }
                                                }
                                                try {
                                                } catch (Object v0_2) {
                                                    v20 = 0;
                                                }
                                            } else {
                                                StringBuilder v12_12 = ((Number) v15_12.next()).intValue();
                                                com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v33_7 = v1_28;
                                                try {
                                                    v1_5 = v8_3.ioMutex;
                                                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v34_2 = v3_2;
                                                    v21_1 = v2_0;
                                                    v3_2.L$0 = v14_1;
                                                    v3_2.L$1 = v8_3;
                                                    v3_2.L$2 = v7_2;
                                                    v3_2.L$3 = v15_12;
                                                    v3_2.L$4 = v1_5;
                                                    v3_2.L$5 = v10_15;
                                                    String v23_6 = v4_0;
                                                    try {
                                                        v3_2.L$6 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v34_2);
                                                        v3_2.I$0 = v5_1;
                                                        v3_2.I$1 = v12_12;
                                                        v3_2.label = 5;
                                                        com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v34_3 = v3_2;
                                                        try {
                                                            if (v1_5.lock(0, v34_2) != v0_3) {
                                                                v15_3 = 0;
                                                                v2_0 = v14_1;
                                                                v14_4 = v10_15;
                                                                v4_0 = v23_6;
                                                                v23_1 = v15_12;
                                                                v8_1 = v7_2;
                                                                v7_0 = v12_12;
                                                                v12_1 = v9_17;
                                                                v9_2 = v8_3;
                                                                v3_2 = v34_3;
                                                                v34_1 = v33_7;
                                                                v33_4 = v0_3;
                                                                try {
                                                                    Object v0_13 = kotlin.Result.constructor-impl(com.example.camera.SonyUsbPtpController.sendCommandAndReceive$default(v9_2, 37378, new int[] {v7_0}), 2500, 0, 8, 0));
                                                                } catch (Object v0_14) {
                                                                    v0_13 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_14));
                                                                } catch (Object v0_2) {
                                                                    v14_1 = v2_0;
                                                                }
                                                                if (kotlin.Result.isFailure-impl(v0_13)) {
                                                                    v0_13 = 0;
                                                                }
                                                                Object v0_17 = ((com.example.camera.SonyUsbPtpController$PtpResult) v0_13);
                                                                v1_5.unlock(v15_3);
                                                                if ((v0_17 == null) || (v0_17.getResponseCode() != 8193)) {
                                                                    v0_3 = v33_4;
                                                                    v7_2 = v8_1;
                                                                    v8_3 = v9_2;
                                                                    v9_17 = v12_1;
                                                                    v10_15 = v14_4;
                                                                    v15_12 = v23_1;
                                                                    v14_1 = v2_0;
                                                                    v2_0 = v21_1;
                                                                    v1_28 = v34_1;
                                                                } else {
                                                                    v9_2.sdioVersion = v7_0;
                                                                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v5_14 = Integer.toString(v7_0, kotlin.text.CharsKt.checkRadix(16));
                                                                    kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v5_14, "toString(...)");
                                                                    v2_0.invoke(new StringBuilder().append("SDIO GetExtDeviceInfo(0x").append(v5_14).append("): OK (").append(v0_17.getData().length).append("B)").toString());
                                                                    v0_3 = v33_4;
                                                                    v7_2 = v8_1;
                                                                    v8_3 = v9_2;
                                                                    v9_17 = v12_1;
                                                                    v10_15 = v14_4;
                                                                    v14_1 = v2_0;
                                                                    v2_0 = 1;
                                                                    v1_28 = v34_1;
                                                                }
                                                            } else {
                                                                return v0_3;
                                                            }
                                                        } catch (Object v0_2) {
                                                            com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v3 = v34_3;
                                                        }
                                                    } catch (Object v0_2) {
                                                        v20 = v33_7;
                                                    }
                                                } catch (Object v0_2) {
                                                    v23 = v4_0;
                                                }
                                            }
                                        } catch (Object v0_2) {
                                            v23 = v4_0;
                                        }
                                    } else {
                                        return v0_3;
                                    }
                                } else {
                                    return v0_3;
                                }
                            } else {
                                return v0_3;
                            }
                        } else {
                            return v0_3;
                        }
                    } catch (Object v0_2) {
                        v14_1 = p33;
                        v20 = p34;
                    }
                case 1:
                    v1_14 = 0;
                    v7_7 = 0;
                    v9_8 = ((kotlinx.coroutines.sync.Mutex) v3_2.L$2);
                    StringBuilder v12_4 = ((com.example.camera.SonyUsbPtpController) v3_2.L$1);
                    v14_1 = ((kotlin.jvm.functions.Function1) v3_2.L$0);
                    try {
                        kotlin.ResultKt.throwOnFailure(v4_0);
                        v23_4 = v12_4;
                    } catch (Object v0_2) {
                        v20 = p34;
                    }
                    break;
                case 2:
                    v1_14 = 0;
                    v5_6 = ((com.example.camera.SonyUsbPtpController$PtpResult) v3_2.L$2);
                    v7_6 = ((com.example.camera.SonyUsbPtpController) v3_2.L$1);
                    v8_6 = ((kotlin.jvm.functions.Function1) v3_2.L$0);
                    kotlin.ResultKt.throwOnFailure(v4_0);
                    v14_1 = v8_6;
                    break;
                case 3:
                    v1_14 = 0;
                    v9_6 = ((com.example.camera.SonyUsbPtpController$PtpResult) v3_2.L$4);
                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v14_6 = ((kotlinx.coroutines.sync.Mutex) v3_2.L$2);
                    v15_4 = 0;
                    String v7_4 = ((com.example.camera.SonyUsbPtpController) v3_2.L$1);
                    int v8_5 = ((kotlin.jvm.functions.Function1) v3_2.L$0);
                    kotlin.ResultKt.throwOnFailure(v4_0);
                    v14_1 = v8_5;
                    v8_6 = v14_6;
                    v23_3 = v7_4;
                    break;
                case 4:
                    v1_13 = 0;
                    v5_3 = ((com.example.camera.SonyUsbPtpController$PtpResult) v3_2.L$3);
                    v7_2 = ((com.example.camera.SonyUsbPtpController$PtpResult) v3_2.L$2);
                    v8_3 = ((com.example.camera.SonyUsbPtpController) v3_2.L$1);
                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v9_4 = ((kotlin.jvm.functions.Function1) v3_2.L$0);
                    try {
                        kotlin.ResultKt.throwOnFailure(v4_0);
                        v14_1 = v9_4;
                    } catch (Object v0_2) {
                        v14_1 = v9_4;
                    }
                    break;
                case 5:
                    v7_0 = v3_2.I$1;
                    int v8_0 = v3_2.I$0;
                    String v10_1 = ((com.example.camera.SonyUsbPtpController$PtpResult) v3_2.L$5);
                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v14_3 = ((kotlinx.coroutines.sync.Mutex) v3_2.L$4);
                    int v15_2 = ((java.util.Iterator) v3_2.L$3);
                    v21_1 = 0;
                    Throwable v22_0 = ((com.example.camera.SonyUsbPtpController$PtpResult) v3_2.L$2);
                    String v23_0 = ((com.example.camera.SonyUsbPtpController) v3_2.L$1);
                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v1_12 = ((kotlin.jvm.functions.Function1) v3_2.L$0);
                    kotlin.ResultKt.throwOnFailure(v4_0);
                    v5_1 = v8_0;
                    v8_1 = v22_0;
                    v34_1 = p34;
                    v18 = 1;
                    v2_0 = v1_12;
                    v1_5 = v14_3;
                    v14_4 = v10_1;
                    v9_2 = v23_0;
                    v23_1 = v15_2;
                    v15_3 = 0;
                    v12_1 = this;
                    v33_4 = v0_3;
                    break;
                case 6:
                    String v7 = 0;
                    v8_16 = v3_2.I$0;
                    v10_15 = ((com.example.camera.SonyUsbPtpController$PtpResult) v3_2.L$5);
                    v9_18 = ((kotlinx.coroutines.sync.Mutex) v3_2.L$3);
                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v14_0 = ((com.example.camera.SonyUsbPtpController$PtpResult) v3_2.L$2);
                    v21_0 = ((com.example.camera.SonyUsbPtpController) v3_2.L$1);
                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v1_4 = ((kotlin.jvm.functions.Function1) v3_2.L$0);
                    kotlin.ResultKt.throwOnFailure(v4_0);
                    v14_1 = v1_4;
                    v1_5 = 0;
                    v15_0 = v14_0;
                    v33_2 = this;
                    v18 = 1;
                    break;
                case 7:
                    String v7_22 = v3_2.I$0;
                    int v8_18 = ((com.example.camera.SonyUsbPtpController$PtpResult) v3_2.L$4);
                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v9_22 = ((com.example.camera.SonyUsbPtpController$PtpResult) v3_2.L$3);
                    String v10_21 = ((com.example.camera.SonyUsbPtpController$PtpResult) v3_2.L$2);
                    v12_15 = ((com.example.camera.SonyUsbPtpController) v3_2.L$1);
                    com.example.camera.SonyUsbPtpController$initSonySdioHandshake$1 v14_10 = ((kotlin.jvm.functions.Function1) v3_2.L$0);
                    try {
                        kotlin.ResultKt.throwOnFailure(v4_0);
                        v8_16 = v7_22;
                        v7_23 = v9_22;
                        v9_20 = v14_10;
                        v14_1 = v8_18;
                        v15_0 = v10_21;
                        v18 = 1;
                    } catch (Object v0_2) {
                        v20 = p34;
                    }
                    break;
                case 8:
                    int v8 = v3_2.I$0;
                    v9_10 = 0;
                    v14_1 = ((com.example.camera.SonyUsbPtpController$PtpResult) v3_2.L$6);
                    v12_8 = ((kotlinx.coroutines.sync.Mutex) v3_2.L$5);
                    int v15_11 = ((com.example.camera.SonyUsbPtpController) v3_2.L$4);
                    Throwable v20_1 = ((com.example.camera.SonyUsbPtpController$PtpResult) v3_2.L$3);
                    v21_4 = ((com.example.camera.SonyUsbPtpController$PtpResult) v3_2.L$2);
                    v22_2 = ((com.example.camera.SonyUsbPtpController) v3_2.L$1);
                    String v23_8 = ((kotlin.jvm.functions.Function1) v3_2.L$0);
                    try {
                        kotlin.ResultKt.throwOnFailure(v4_0);
                        v20_2 = v15_11;
                        v15_13 = v20_1;
                        v27_3 = v21_4;
                        v28_3 = v22_2;
                        v1_31 = v23_8;
                        v18 = 1;
                    } catch (Object v0_25) {
                        v15_13 = v20_2;
                        v1_31 = v23_8;
                        v18 = 1;
                    }
                    break;
                default:
                    throw new IllegalStateException("call to \'resume\' before \'invoke\' with coroutine");
            }
        } catch (Object v0_2) {
            v20 = p34;
            v14_1 = v8_6;
        } catch (Object v0_2) {
            v14_1 = v1_5;
        } catch (Object v0_2) {
            v14_1 = v1_31;
        }
        Throwable v2_16 = kotlin.Result.exceptionOrNull-impl(v0_41);
        if (v2_16 != null) {
            v1_31.invoke(new StringBuilder().append("Handshake SDIO gagal: ").append(v2_16.getMessage()).toString());
        }
        Throwable v2_17 = kotlin.coroutines.jvm.internal.Boxing.boxBoolean(0);
        if (kotlin.Result.isFailure-impl(v0_41)) {
            v0_41 = v2_17;
        }
        return v0_41;
    }

    private final Object openSessionWithRecovery(android.hardware.usb.UsbDeviceConnection p31, android.hardware.usb.UsbInterface p32, android.hardware.usb.UsbEndpoint p33, android.hardware.usb.UsbEndpoint p34, android.hardware.usb.UsbDevice p35, kotlin.jvm.functions.Function1 p36, kotlin.coroutines.Continuation p37)
    {
        Exception v0_17;
        int v1_0 = this;
        int v2_0 = p37;
        int v3_0 = "toUpperCase(...)";
        int v4_3 = "toString(...)";
        if (!(p37 instanceof com.example.camera.SonyUsbPtpController$openSessionWithRecovery$1)) {
            v0_17 = new com.example.camera.SonyUsbPtpController$openSessionWithRecovery$1(this, p37);
        } else {
            v0_17 = ((com.example.camera.SonyUsbPtpController$openSessionWithRecovery$1) p37);
            if ((((com.example.camera.SonyUsbPtpController$openSessionWithRecovery$1) p37).label & -2147483648) == 0) {
            } else {
                ((com.example.camera.SonyUsbPtpController$openSessionWithRecovery$1) p37).label = (((com.example.camera.SonyUsbPtpController$openSessionWithRecovery$1) p37).label - -2147483648);
            }
        }
        try {
            int v10_0;
            int v32_4;
            int v6_2;
            int v32_5;
            int v22_0;
            int v6_3;
            int v9_11;
            Throwable v25_0;
            int v2_4;
            int v6_4;
            int v12_7;
            int v22_3;
            int v10_5;
            Throwable v13_0;
            long v33_4;
            int v9_16;
            Throwable v13_2;
            int v9_17;
            Throwable v13_3;
            Throwable v25_7;
            int v9_20;
            int v10_12;
            int v26_0;
            int v22_13;
            int v7_1;
            int v4_0;
            Throwable v13_10;
            int v14_0;
            int v14_1;
            int v27_0;
            int v10_20;
            int v14_3;
            int v23_0;
            int v10_22;
            int v7_9;
            int v14_6;
            long v28_0;
            int v36_2;
            int v37_2;
            int v4_1;
            int v14_11;
            Exception v0_79;
            int v3_2;
            long v15_0;
            Exception v0_39;
            int v4_6;
            long v15_1;
            int v23_12;
            int v11_0;
            long v15_2;
            int v8_0;
            int v24_0;
            int v11_3;
            long v15_5;
            int v5_3;
            int v24_1;
            int v11_4;
            int v8_3;
            int v3_11;
            int v24_3;
            long v15_10;
            int v8_7;
            int v11_9;
            int v20_1;
            int v20_2;
            int v16_0;
            long v31_4;
            int v9_1;
            int v11_15;
            long v31_6;
            int v24_13;
            int v21_2;
            long v31_9;
            int v9_5;
            int v19_0;
            int v12_0;
            int v9_6;
            int v21_5;
            int v12_1;
            int v6_0;
            v5_3 = v0_17;
            v6_0 = v5_3.result;
            v7_1 = kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED();
            switch (v5_3.label) {
                case 0:
                    kotlin.ResultKt.throwOnFailure(v6_0);
                    v13_10 = new kotlin.jvm.internal.Ref$ObjectRef();
                    try {
                        v12_7 = ((com.example.camera.SonyUsbPtpController) this);
                        v11_15 = ((com.example.camera.SonyUsbPtpController) this).ioMutex;
                        int v10_24 = v5_3;
                        v9_20 = 0;
                        int v14_13 = p31;
                        try {
                            v5_3.L$0 = p31;
                            long v15_12 = p32;
                            try {
                                v5_3.L$1 = p32;
                                v5_3.L$2 = p33;
                                v5_3.L$3 = p34;
                                v5_3.L$4 = p35;
                                v5_3.L$5 = p36;
                                v5_3.L$6 = v13_10;
                                v5_3.L$7 = ((com.example.camera.SonyUsbPtpController) this);
                                v5_3.L$8 = v11_15;
                                v5_3.L$9 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v10_24);
                                v5_3.label = 1;
                            } catch (Exception v0_85) {
                                int v26_4 = v5_3;
                                int v27_3 = v6_0;
                                v23_12 = p33;
                                v22_13 = p34;
                                v25_7 = v14_13;
                                v24_13 = v15_12;
                                v15_10 = p35;
                                v14_11 = p36;
                                Exception v0_101 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_85));
                                int v2_25 = v22_13;
                                int v5_19 = v23_12;
                                int v6_8 = v25_7;
                                Exception v0_104 = kotlin.Result.exceptionOrNull-impl(v0_101);
                                if (v0_104 != null) {
                                    v14_11.invoke(new StringBuilder().append("Info pra-sesi dilewati (").append(v0_104.getMessage()).append("), lanjut OpenSession...").toString());
                                    v1_0 = this.clearEndpointHalt(v6_8, v5_19).clearEndpointHalt(v6_8, v2_25).drainStaleBulkIn(v6_8, v2_25);
                                }
                                v8_3 = 1;
                                v31_6 = p37;
                                v11_4 = 0;
                                v9_11 = v5_19;
                                v12_0 = v13_10;
                                v13_2 = v14_11;
                                v14_0 = v15_10;
                                v10_12 = v24_13;
                                v5_3 = v26_4;
                                v15_0 = v2_25;
                                v2_4 = v1_0;
                                v1_0 = v6_8;
                                v6_2 = v27_3;
                                int v32_6 = v6_2;
                                if (v8_3 >= 4) {
                                    v16_0 = 0;
                                    v20_1 = 1;
                                    v21_2 = v1_0;
                                    v1_0 = v2_4;
                                    v19_0 = v9_11;
                                    v24_3 = v10_12;
                                    v4_3 = v12_0;
                                    v12_1 = v14_0;
                                    v10_5 = v15_0;
                                    v15_0 = v13_2;
                                    v13_2 = v11_4;
                                    if (v13_2 != null) {
                                        throw new IllegalStateException(new StringBuilder().append("Gagal mengirim perintah PTP 0x1002 setelah 3 percobaan (").append(v13_2.getMessage()).append("). Pastikan mode USB Sony A7 = \'PC Remote\', gunakan kabel data USB-C OTG (bukan kabel cas), dan tutup aplikasi galeri/kamera lain di ponsel.").toString());
                                    } else {
                                        int v11_2;
                                        Exception v0_21 = ((CharSequence) v4_3.element);
                                        if ((v0_21 != null) && (!kotlin.text.StringsKt.isBlank(v0_21))) {
                                            v11_2 = 0;
                                        } else {
                                            v11_2 = v20_1;
                                        }
                                        if (v11_2 == 0) {
                                            Exception v0_42 = ((String) v4_3.element);
                                            if (v0_42 == null) {
                                                v0_42 = v12_1.getProductName();
                                                if (v0_42 == null) {
                                                    v0_42 = "Sony Alpha (USB)";
                                                }
                                            }
                                            return v0_42;
                                        } else {
                                            try {
                                                v11_3 = ((com.example.camera.SonyUsbPtpController) v1_0);
                                                int v8_5 = v5_3;
                                                v9_6 = v11_3.ioMutex;
                                                v5_3.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v21_2);
                                                v5_3.L$1 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v24_3);
                                                v5_3.L$2 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v19_0);
                                                v5_3.L$3 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v10_5);
                                                v5_3.L$4 = v12_1;
                                                v5_3.L$5 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v15_0);
                                                v5_3.L$6 = v4_3;
                                                v5_3.L$7 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v13_2);
                                                v5_3.L$8 = v11_3;
                                                v5_3.L$9 = v9_6;
                                                v5_3.L$10 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v8_5);
                                                v5_3.L$11 = v4_3;
                                                v5_3.label = 8;
                                            } catch (Exception v0_35) {
                                                v14_3 = v4_3;
                                                v0_39 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_35));
                                                if (kotlin.Result.isFailure-impl(v0_39)) {
                                                    v0_39 = v16_0;
                                                }
                                                v4_3.element = v0_39;
                                                v4_3 = v14_3;
                                            }
                                            if (v9_6.lock(0, v8_5) != v7_1) {
                                                v7_9 = 0;
                                                v20_2 = v24_3;
                                                v14_3 = v4_3;
                                                try {
                                                    int v1_12 = new int[0];
                                                } catch (Exception v0_35) {
                                                }
                                                int v1_13 = com.example.camera.SonyUsbPtpController.sendCommandAndReceive$default(v11_3, 4097, v1_12, 2500, 0, 8, 0);
                                                v9_6.unlock(v7_9);
                                                v0_39 = kotlin.Result.constructor-impl(v11_3.parseModelFromDeviceInfo(v1_13.getData()));
                                                int v24 = v20_2;
                                            } else {
                                                return v7_1;
                                            }
                                        }
                                    }
                                } else {
                                    try {
                                        int v2_26;
                                        switch (v8_3) {
                                            case 2:
                                                v6_4 = v3_0;
                                                v21_5 = v4_3;
                                                v13_2.invoke("Percobaan #2: Clear HALT endpoint & tunggu 300ms...");
                                                v2_26 = v2_4.clearEndpointHalt(v1_0, v9_11).clearEndpointHalt(v1_0, v15_0).drainStaleBulkIn(v1_0, v15_0);
                                                v5_3.L$0 = v1_0;
                                                v5_3.L$1 = v10_12;
                                                v5_3.L$2 = v9_11;
                                                v5_3.L$3 = v15_0;
                                                v5_3.L$4 = v14_0;
                                                v5_3.L$5 = v13_2;
                                                v5_3.L$6 = v12_0;
                                                v5_3.L$7 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v11_4);
                                                v5_3.L$8 = 0;
                                                v5_3.L$9 = 0;
                                                v5_3.L$10 = 0;
                                                v5_3.L$11 = 0;
                                                v5_3.I$0 = v8_3;
                                                v5_3.label = 2;
                                                if (kotlinx.coroutines.DelayKt.delay(300, v5_3) != v7_1) {
                                                    v0_79 = v32_6;
                                                    v24_1 = v1_0;
                                                    v1_0 = v2_26;
                                                    v22_3 = v9_11;
                                                    v23_0 = v10_12;
                                                    v2_0 = v31_6;
                                                    v3_0 = v0_79;
                                                    v9_11 = v22_3;
                                                    v10_12 = v23_0;
                                                    v4_3 = v24_1;
                                                    try {
                                                        Exception v0_116 = v1_0.ioMutex;
                                                        int v22_14 = v1_0;
                                                        try {
                                                            v5_3.L$0 = v4_3;
                                                            v5_3.L$1 = v10_12;
                                                            v5_3.L$2 = v9_11;
                                                            v5_3.L$3 = v15_0;
                                                            v5_3.L$4 = v14_0;
                                                            v5_3.L$5 = v13_2;
                                                            v5_3.L$6 = v12_0;
                                                            v31_9 = v2_0;
                                                            try {
                                                                v5_3.L$7 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v11_4);
                                                                v5_3.L$8 = v0_116;
                                                                try {
                                                                    v5_3.L$9 = 0;
                                                                    v5_3.L$10 = 0;
                                                                    v5_3.L$11 = 0;
                                                                } catch (Exception v0_14) {
                                                                    int v1_22 = v5_3;
                                                                    int v5_2 = v6_4;
                                                                    v25_0 = v21_5;
                                                                    v2_0 = v31_9;
                                                                    v6_0 = v1_22;
                                                                    v24_1 = v4_3;
                                                                    v23_0 = v10_12;
                                                                    v1_0 = v22_14;
                                                                    v22_3 = v9_11;
                                                                    int v4_5 = ((Throwable) v0_14);
                                                                    v13_2.invoke(new StringBuilder().append("OpenSession #").append(v8_3).append(" gagal: ").append(v0_14.getMessage()).toString());
                                                                    Exception v0_46 = v1_0;
                                                                    v11_4 = v4_5;
                                                                    v4_3 = v12_0;
                                                                    v9_11 = v22_3;
                                                                    v10_12 = v23_0;
                                                                    v1_0 = v24_1;
                                                                    v12_0 = v8_3;
                                                                    v8_3 = (v12_0 + 1);
                                                                    v6_2 = v3_0;
                                                                    v3_0 = v5_2;
                                                                    v5_3 = v6_0;
                                                                    v31_6 = v2_0;
                                                                    v12_0 = v4_3;
                                                                    v4_3 = v25_0;
                                                                    v2_4 = v0_46;
                                                                }
                                                                v5_3.I$0 = v8_3;
                                                                v5_3.label = 4;
                                                                if (v0_116.lock(0, v5_3) != v7_1) {
                                                                    v32_5 = v3_0;
                                                                    v3_0 = v4_3;
                                                                    v2_0 = v10_12;
                                                                    v4_3 = v12_0;
                                                                    v10_22 = v0_116;
                                                                    v12_0 = v8_3;
                                                                    v8_3 = v9_11;
                                                                    v9_17 = 0;
                                                                    v1_0 = v22_14;
                                                                    try {
                                                                        int v34_5 = v6_4;
                                                                        try {
                                                                            int v35_3 = v11_4;
                                                                            int v22_18 = v7_1;
                                                                            try {
                                                                                Exception v0_122 = v1_0.sendCommandAndReceive(4098, new int[] {1, 1}), 3000, kotlin.coroutines.jvm.internal.Boxing.boxInt(0));
                                                                                try {
                                                                                    v10_22.unlock(v9_17);
                                                                                    int v6_12 = v0_122;
                                                                                    Exception v0_125 = Integer.toString(v6_12.getResponseCode(), kotlin.text.CharsKt.checkRadix(16));
                                                                                    v11_9 = v21_5;
                                                                                    try {
                                                                                        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v0_125, v11_9);
                                                                                        Exception v0_126 = v0_125.toUpperCase(java.util.Locale.ROOT);
                                                                                        v9_16 = v34_5;
                                                                                        try {
                                                                                            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v0_126, v9_16);
                                                                                            v13_2.invoke(new StringBuilder().append("PTP OpenSession (#").append(v12_0).append("): 0x").append(v0_126).toString());
                                                                                            switch (v6_12.getResponseCode()) {
                                                                                                case 8193:
                                                                                                    v24_3 = v2_0;
                                                                                                    v25_0 = v11_9;
                                                                                                    int v2_2 = v22_18;
                                                                                                    int v6_1 = v5_3;
                                                                                                    int v22_4 = v9_16;
                                                                                                    try {
                                                                                                        v1_0.transactionId = 1;
                                                                                                        v7_1 = v2_2;
                                                                                                        v21_2 = v3_0;
                                                                                                        v5_3 = v6_1;
                                                                                                        v19_0 = v8_3;
                                                                                                        v12_1 = v14_0;
                                                                                                        v10_5 = v15_0;
                                                                                                        v16_0 = 0;
                                                                                                        v20_1 = 1;
                                                                                                        int v2_3 = v31_9;
                                                                                                        v6_0 = v32_5;
                                                                                                        v15_0 = v13_2;
                                                                                                        v13_2 = 0;
                                                                                                    } catch (Exception v0_14) {
                                                                                                        v7_1 = v2_3;
                                                                                                        v5_2 = v22_4;
                                                                                                        v23_0 = v24_3;
                                                                                                        v2_0 = v31_9;
                                                                                                        v24_1 = v3_0;
                                                                                                        v22_3 = v8_3;
                                                                                                        v8_3 = v12_1;
                                                                                                        v3_0 = v32_5;
                                                                                                        v12_0 = v4_3;
                                                                                                    }
                                                                                                case 8222:
                                                                                                    try {
                                                                                                        v13_2.invoke("Sesi sebelumnya masih terbuka (0x201E). Mencoba tutup & buka ulang...");
                                                                                                        try {
                                                                                                            Exception v0_134 = ((com.example.camera.SonyUsbPtpController) v1_0);
                                                                                                            int v10_33 = v0_134.ioMutex;
                                                                                                            long v33_6 = v5_3;
                                                                                                            int v34_6 = v6_12;
                                                                                                            try {
                                                                                                                v5_3.L$0 = v3_0;
                                                                                                                v5_3.L$1 = v2_0;
                                                                                                                v5_3.L$2 = v8_3;
                                                                                                                v5_3.L$3 = v15_0;
                                                                                                                v5_3.L$4 = v14_0;
                                                                                                                v5_3.L$5 = v13_2;
                                                                                                                v5_3.L$6 = v4_3;
                                                                                                                int v24_19 = v2_0;
                                                                                                                try {
                                                                                                                    v5_3.L$7 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v35_3);
                                                                                                                    v5_3.L$8 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v34_6);
                                                                                                                    v5_3.L$9 = v0_134;
                                                                                                                    v5_3.L$10 = v10_33;
                                                                                                                    v5_3.L$11 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v33_6);
                                                                                                                    v5_3.I$0 = v12_0;
                                                                                                                    v5_3.label = 5;
                                                                                                                    int v2_42 = v33_6;
                                                                                                                    int v2_43 = v22_18;
                                                                                                                } catch (Exception v0_1) {
                                                                                                                    v6_0 = v5_3;
                                                                                                                    v25_0 = v11_9;
                                                                                                                    v22_0 = v9_16;
                                                                                                                    v7_1 = v22_18;
                                                                                                                    v28_0 = v3_0;
                                                                                                                    v26_0 = v8_3;
                                                                                                                    v23_0 = v13_2;
                                                                                                                    v27_0 = v24_19;
                                                                                                                    v2_0 = v31_9;
                                                                                                                    v3_0 = v32_5;
                                                                                                                    v24_0 = v4_3;
                                                                                                                    try {
                                                                                                                        kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_1));
                                                                                                                        Throwable v13_1 = v23_0;
                                                                                                                        v23_0 = v27_0;
                                                                                                                        try {
                                                                                                                            v1_0.transactionId = 1;
                                                                                                                            v5_3 = v6_0;
                                                                                                                            v12_1 = v14_0;
                                                                                                                            v10_5 = v15_0;
                                                                                                                            v4_3 = v24_0;
                                                                                                                            v19_0 = v26_0;
                                                                                                                            v21_2 = v28_0;
                                                                                                                            v16_0 = 0;
                                                                                                                            v20_1 = 1;
                                                                                                                            v6_0 = v3_0;
                                                                                                                            v15_0 = v13_1;
                                                                                                                            v24_3 = v23_0;
                                                                                                                            v13_2 = 0;
                                                                                                                        } catch (Exception v0_14) {
                                                                                                                            v8_3 = v12_1;
                                                                                                                            v5_2 = v22_0;
                                                                                                                            v12_0 = v24_3;
                                                                                                                            v22_3 = v26_0;
                                                                                                                            v24_1 = v28_0;
                                                                                                                        }
                                                                                                                    } catch (Exception v0_14) {
                                                                                                                        v8_3 = v12_0;
                                                                                                                        v5_2 = v22_0;
                                                                                                                        v13_2 = v23_0;
                                                                                                                        v12_0 = v24_0;
                                                                                                                        v22_3 = v26_0;
                                                                                                                        v23_0 = v27_0;
                                                                                                                        v24_1 = v28_0;
                                                                                                                    }
                                                                                                                }
                                                                                                                if (v10_33.lock(0, v2_42) != v2_43) {
                                                                                                                    v36_2 = v34_6;
                                                                                                                    v37_2 = v35_3;
                                                                                                                    p35 = v2_42;
                                                                                                                    v7_1 = v2_43;
                                                                                                                    v2_0 = v13_2;
                                                                                                                    v13_3 = v0_134;
                                                                                                                    v33_4 = v32_5;
                                                                                                                    v32_4 = v31_9;
                                                                                                                    v31_4 = v1_0;
                                                                                                                    v1_0 = v4_3;
                                                                                                                    v4_6 = v10_33;
                                                                                                                    v10_20 = v8_3;
                                                                                                                    v8_7 = v15_0;
                                                                                                                    v15_5 = v3_0;
                                                                                                                    v3_11 = 0;
                                                                                                                    v6_3 = v14_0;
                                                                                                                    v14_6 = v24_19;
                                                                                                                    v22_0 = v9_16;
                                                                                                                    try {
                                                                                                                        Exception v0_139 = new int[0];
                                                                                                                        v25_0 = v11_9;
                                                                                                                        int v24_21 = v7_1;
                                                                                                                        try {
                                                                                                                            v13_3.sendCommandAndReceive(4099, v0_139, 1500, kotlin.coroutines.jvm.internal.Boxing.boxInt(1));
                                                                                                                            try {
                                                                                                                                v4_6.unlock(v3_11);
                                                                                                                                v5_3.L$0 = v15_5;
                                                                                                                                v5_3.L$1 = v14_6;
                                                                                                                                v5_3.L$2 = v10_20;
                                                                                                                                v5_3.L$3 = v8_7;
                                                                                                                                v5_3.L$4 = v6_3;
                                                                                                                                v5_3.L$5 = v2_0;
                                                                                                                                v5_3.L$6 = v1_0;
                                                                                                                                v5_3.L$7 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v37_2);
                                                                                                                                v5_3.L$8 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v36_2);
                                                                                                                                v5_3.L$9 = v13_3;
                                                                                                                                v5_3.L$10 = 0;
                                                                                                                                v5_3.L$11 = 0;
                                                                                                                                v5_3.I$0 = v12_0;
                                                                                                                                v5_3.label = 6;
                                                                                                                                v9_1 = v24_21;
                                                                                                                            } catch (Exception v0_1) {
                                                                                                                                v3_0 = v33_4;
                                                                                                                                v24_0 = v1_0;
                                                                                                                                v23_0 = v2_0;
                                                                                                                                v26_0 = v10_20;
                                                                                                                                v27_0 = v14_6;
                                                                                                                                v28_0 = v15_5;
                                                                                                                                v1_0 = v31_4;
                                                                                                                                v2_0 = v32_4;
                                                                                                                                v14_0 = v6_3;
                                                                                                                                v6_0 = v5_3;
                                                                                                                                v15_0 = v8_7;
                                                                                                                                v7_1 = v24_21;
                                                                                                                            }
                                                                                                                            if (kotlinx.coroutines.DelayKt.delay(150, v5_3) != v9_1) {
                                                                                                                                v11_0 = v37_2;
                                                                                                                                v3_2 = v1_0;
                                                                                                                                v4_1 = v2_0;
                                                                                                                                v7_1 = v14_6;
                                                                                                                                v1_0 = v15_5;
                                                                                                                                v2_0 = v32_4;
                                                                                                                                v14_1 = v8_7;
                                                                                                                                v15_1 = v10_20;
                                                                                                                                v8_0 = v36_2;
                                                                                                                                v10_0 = v6_3;
                                                                                                                                v6_0 = v33_4;
                                                                                                                                try {
                                                                                                                                    Exception v0_7 = v13_3.ioMutex;
                                                                                                                                    long v33_1 = v5_3;
                                                                                                                                    int v34_1 = v2_0;
                                                                                                                                    v2_0 = 0;
                                                                                                                                    try {
                                                                                                                                        v5_3.L$0 = v1_0;
                                                                                                                                        v5_3.L$1 = v7_1;
                                                                                                                                        v5_3.L$2 = v15_1;
                                                                                                                                        v5_3.L$3 = v14_1;
                                                                                                                                        v5_3.L$4 = v10_0;
                                                                                                                                        v5_3.L$5 = v4_1;
                                                                                                                                        v5_3.L$6 = v3_2;
                                                                                                                                        int v23_2 = v1_0;
                                                                                                                                        try {
                                                                                                                                            v5_3.L$7 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v11_0);
                                                                                                                                            v5_3.L$8 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v8_0);
                                                                                                                                            v5_3.L$9 = v13_3;
                                                                                                                                            v5_3.L$10 = v0_7;
                                                                                                                                            v5_3.L$11 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v33_1);
                                                                                                                                            v5_3.I$0 = v12_0;
                                                                                                                                            v5_3.label = 7;
                                                                                                                                            v24_0 = v3_2;
                                                                                                                                            try {
                                                                                                                                                if (v0_7.lock(0, v33_1) != v9_1) {
                                                                                                                                                    v27_0 = v7_1;
                                                                                                                                                    v7_1 = v9_1;
                                                                                                                                                    v3_0 = v10_0;
                                                                                                                                                    v9_5 = v13_3;
                                                                                                                                                    v26_0 = v15_1;
                                                                                                                                                    v28_0 = v23_2;
                                                                                                                                                    v15_2 = v0_7;
                                                                                                                                                    v13_0 = 0;
                                                                                                                                                    v23_0 = v4_1;
                                                                                                                                                    v4_0 = v14_1;
                                                                                                                                                    v2_0 = v34_1;
                                                                                                                                                    v1_0 = v31_4;
                                                                                                                                                    try {
                                                                                                                                                        int v32_2 = v1_0;
                                                                                                                                                    } catch (Exception v0_1) {
                                                                                                                                                        v1_0 = v32_2;
                                                                                                                                                        v2_0 = long v33_2;
                                                                                                                                                        v14_0 = v3_0;
                                                                                                                                                        v15_0 = v4_0;
                                                                                                                                                        v3_0 = v6_0;
                                                                                                                                                        v6_0 = int v34_2;
                                                                                                                                                    }
                                                                                                                                                    v33_2 = v2_0;
                                                                                                                                                    v34_2 = v5_3;
                                                                                                                                                    Exception v0_12 = v9_5.sendCommandAndReceive(4098, new int[] {1, 1}), 2500, kotlin.coroutines.jvm.internal.Boxing.boxInt(0));
                                                                                                                                                    v15_2.unlock(v13_0);
                                                                                                                                                    kotlin.Result.constructor-impl(v0_12);
                                                                                                                                                    v1_0 = v32_2;
                                                                                                                                                    v2_0 = v33_2;
                                                                                                                                                    v14_0 = v3_0;
                                                                                                                                                    v15_0 = v4_0;
                                                                                                                                                    v3_0 = v6_0;
                                                                                                                                                    v6_0 = v34_2;
                                                                                                                                                    v13_1 = v23_0;
                                                                                                                                                    v23_0 = v27_0;
                                                                                                                                                } else {
                                                                                                                                                    return v9_1;
                                                                                                                                                }
                                                                                                                                            } catch (Exception v0_1) {
                                                                                                                                                v2_0 = v34_1;
                                                                                                                                                v3_0 = v6_0;
                                                                                                                                                v27_0 = v7_1;
                                                                                                                                                v7_1 = v9_1;
                                                                                                                                                v26_0 = v15_1;
                                                                                                                                                v28_0 = v23_2;
                                                                                                                                                v6_0 = v5_3;
                                                                                                                                                v23_0 = v4_1;
                                                                                                                                                v15_0 = v14_1;
                                                                                                                                                v1_0 = v31_4;
                                                                                                                                                v14_0 = v10_0;
                                                                                                                                            }
                                                                                                                                        } catch (Exception v0_1) {
                                                                                                                                            v24_0 = v3_2;
                                                                                                                                            v2_0 = v34_1;
                                                                                                                                            v3_0 = v6_0;
                                                                                                                                            v27_0 = v7_1;
                                                                                                                                            v7_1 = v9_1;
                                                                                                                                            v26_0 = v15_1;
                                                                                                                                            v28_0 = v23_2;
                                                                                                                                            v6_0 = v5_3;
                                                                                                                                            v23_0 = v4_1;
                                                                                                                                            v15_0 = v14_1;
                                                                                                                                            v1_0 = v31_4;
                                                                                                                                            v14_0 = v10_0;
                                                                                                                                        }
                                                                                                                                    } catch (Exception v0_1) {
                                                                                                                                        v24_0 = v3_2;
                                                                                                                                        v2_0 = v34_1;
                                                                                                                                        v3_0 = v6_0;
                                                                                                                                        v27_0 = v7_1;
                                                                                                                                        v7_1 = v9_1;
                                                                                                                                        v26_0 = v15_1;
                                                                                                                                        v28_0 = v1_0;
                                                                                                                                        v6_0 = v5_3;
                                                                                                                                        v23_0 = v4_1;
                                                                                                                                        v15_0 = v14_1;
                                                                                                                                        v1_0 = v31_4;
                                                                                                                                        v14_0 = v10_0;
                                                                                                                                    }
                                                                                                                                } catch (Exception v0_1) {
                                                                                                                                    v24_0 = v3_2;
                                                                                                                                    v3_0 = v6_0;
                                                                                                                                    v27_0 = v7_1;
                                                                                                                                    v7_1 = v9_1;
                                                                                                                                    v26_0 = v15_1;
                                                                                                                                    v28_0 = v1_0;
                                                                                                                                    v6_0 = v5_3;
                                                                                                                                    v23_0 = v4_1;
                                                                                                                                    v15_0 = v14_1;
                                                                                                                                    v1_0 = v31_4;
                                                                                                                                    v14_0 = v10_0;
                                                                                                                                }
                                                                                                                            } else {
                                                                                                                                return v9_1;
                                                                                                                            }
                                                                                                                        } catch (Exception v0_0) {
                                                                                                                            int v7_0 = v5_3;
                                                                                                                            int v9_0 = v24_21;
                                                                                                                            try {
                                                                                                                                v4_6.unlock(v3_11);
                                                                                                                                throw v0_0;
                                                                                                                            } catch (Exception v0_1) {
                                                                                                                                v3_0 = v33_4;
                                                                                                                                v24_0 = v1_0;
                                                                                                                                v23_0 = v2_0;
                                                                                                                                v26_0 = v10_20;
                                                                                                                                v27_0 = v14_6;
                                                                                                                                v28_0 = v15_5;
                                                                                                                                v1_0 = v31_4;
                                                                                                                                v2_0 = v32_4;
                                                                                                                                v14_0 = v6_3;
                                                                                                                                v6_0 = v7_0;
                                                                                                                                v15_0 = v8_7;
                                                                                                                                v7_1 = v9_0;
                                                                                                                            }
                                                                                                                        }
                                                                                                                    } catch (Exception v0_0) {
                                                                                                                        v9_0 = 1500;
                                                                                                                        v25_0 = 4099;
                                                                                                                        v7_0 = v5_3;
                                                                                                                    }
                                                                                                                } else {
                                                                                                                    return v2_43;
                                                                                                                }
                                                                                                            } catch (Exception v0_1) {
                                                                                                                v6_0 = v5_3;
                                                                                                                v25_0 = v11_9;
                                                                                                                v22_0 = v9_16;
                                                                                                                v7_1 = v22_18;
                                                                                                                v28_0 = v3_0;
                                                                                                                v26_0 = v8_3;
                                                                                                                v23_0 = v13_2;
                                                                                                                v27_0 = v2_0;
                                                                                                                v2_0 = v31_9;
                                                                                                                v3_0 = v32_5;
                                                                                                                v24_0 = v4_3;
                                                                                                            }
                                                                                                        } catch (Exception v0_1) {
                                                                                                            v25_0 = v11_9;
                                                                                                            v6_0 = v5_3;
                                                                                                            v22_0 = v9_16;
                                                                                                            int v11 = v35_3;
                                                                                                            v7_1 = v22_18;
                                                                                                            v28_0 = v3_0;
                                                                                                            v26_0 = v8_3;
                                                                                                            v23_0 = v13_2;
                                                                                                            v27_0 = v2_0;
                                                                                                            v2_0 = v31_9;
                                                                                                            v3_0 = v32_5;
                                                                                                            v24_0 = v4_3;
                                                                                                        }
                                                                                                    } catch (Exception v0_14) {
                                                                                                        v6_0 = v5_3;
                                                                                                        v25_0 = v11_9;
                                                                                                        v7_1 = v22_18;
                                                                                                        v5_2 = v9_16;
                                                                                                        v23_0 = v2_0;
                                                                                                        v2_0 = v31_9;
                                                                                                        v24_1 = v3_0;
                                                                                                        v22_3 = v8_3;
                                                                                                        v8_3 = v12_0;
                                                                                                        v3_0 = v32_5;
                                                                                                        v12_0 = v4_3;
                                                                                                    }
                                                                                                default:
                                                                                                    int v24_6 = v2_0;
                                                                                                    v25_0 = v11_9;
                                                                                                    v2_0 = v22_18;
                                                                                                    v6_0 = v5_3;
                                                                                                    int v22_6 = v9_16;
                                                                                                    try {
                                                                                                    } catch (Exception v0_14) {
                                                                                                        v7_1 = v2_0;
                                                                                                        v22_3 = v8_3;
                                                                                                        v5_2 = v22_6;
                                                                                                        v8_3 = v12_0;
                                                                                                        v23_0 = v24_6;
                                                                                                        v2_0 = v31_9;
                                                                                                        v24_1 = v3_0;
                                                                                                        v12_0 = v4_3;
                                                                                                        v3_0 = v32_5;
                                                                                                    }
                                                                                                    int v7_11 = Integer.toString(v6_12.getResponseCode(), kotlin.text.CharsKt.checkRadix(16));
                                                                                                    v11_4 = v25_0;
                                                                                                    try {
                                                                                                        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v7_11, v11_4);
                                                                                                        int v7_12 = v7_11.toUpperCase(java.util.Locale.ROOT);
                                                                                                        int v9_10 = v22_6;
                                                                                                        try {
                                                                                                            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v7_12, v9_10);
                                                                                                            v7_1 = v2_0;
                                                                                                            v5_2 = v9_10;
                                                                                                            v25_0 = v11_4;
                                                                                                            v10_12 = v24_6;
                                                                                                            v2_0 = v31_9;
                                                                                                            v11_4 = ((Throwable) new IllegalStateException(new StringBuilder().append("Kamera menolak OpenSession (kode 0x").append(v7_12).append(").").toString()));
                                                                                                            v0_46 = v1_0;
                                                                                                            v1_0 = v3_0;
                                                                                                            v9_11 = v8_3;
                                                                                                            v3_0 = v32_5;
                                                                                                        } catch (Exception v0_14) {
                                                                                                            v7_1 = v2_0;
                                                                                                            v22_3 = v8_3;
                                                                                                            v5_2 = v9_11;
                                                                                                            v25_0 = v11_4;
                                                                                                        }
                                                                                                    } catch (Exception v0_14) {
                                                                                                        v9_11 = v22_6;
                                                                                                    }
                                                                                            }
                                                                                        } catch (Exception v0_14) {
                                                                                            int v24_15 = v2_0;
                                                                                            v6_0 = v5_3;
                                                                                            v7_1 = v22_18;
                                                                                            v22_3 = v8_3;
                                                                                            v5_2 = v9_16;
                                                                                            v25_0 = v11_9;
                                                                                            v8_3 = v12_0;
                                                                                            v23_0 = v24_15;
                                                                                            v2_0 = v31_9;
                                                                                            v24_1 = v3_0;
                                                                                            v12_0 = v4_3;
                                                                                            v3_0 = v32_5;
                                                                                        }
                                                                                    } catch (Exception v0_14) {
                                                                                        v9_16 = v34_5;
                                                                                    }
                                                                                } catch (Exception v0_14) {
                                                                                    v9_16 = v34_5;
                                                                                    v24_15 = v2_0;
                                                                                    v6_0 = v5_3;
                                                                                    v11_9 = v21_5;
                                                                                }
                                                                            } catch (Exception v0_120) {
                                                                                v24_6 = v2_0;
                                                                                v6_0 = v5_3;
                                                                                v11_4 = v21_5;
                                                                                int v2_33 = v22_18;
                                                                                v5_2 = v34_5;
                                                                                try {
                                                                                    v10_22.unlock(v9_17);
                                                                                    throw v0_120;
                                                                                } catch (Exception v0_14) {
                                                                                    v7_1 = v2_33;
                                                                                    v22_3 = v8_3;
                                                                                }
                                                                            }
                                                                        } catch (Exception v0_120) {
                                                                            v24_6 = v2_0;
                                                                            v6_0 = v5_3;
                                                                            v2_33 = 4098;
                                                                            v11_4 = v21_5;
                                                                            v5_2 = v34_5;
                                                                        }
                                                                    } catch (Exception v0_120) {
                                                                        v6_0 = v5_3;
                                                                        v5_2 = v6_4;
                                                                        v24_6 = v2_0;
                                                                        v2_33 = v7_1;
                                                                        v11_4 = v21_5;
                                                                    }
                                                                } else {
                                                                    return v7_1;
                                                                }
                                                            } catch (Exception v0_14) {
                                                                v1_22 = v5_3;
                                                                v5_2 = v6_4;
                                                                v25_0 = v21_5;
                                                            }
                                                        } catch (Exception v0_14) {
                                                            v5_2 = v6_4;
                                                            v25_0 = v21_5;
                                                            v6_0 = v5_3;
                                                            v24_1 = v4_3;
                                                            v23_0 = v10_12;
                                                            v1_0 = v22_14;
                                                            v22_3 = v9_11;
                                                        }
                                                    } catch (Exception v0_14) {
                                                        v5_2 = v6_4;
                                                        v25_0 = v21_5;
                                                        v6_0 = v5_3;
                                                        v24_1 = v4_3;
                                                        v23_0 = v10_12;
                                                        v1_0 = 0;
                                                        v22_3 = v9_11;
                                                    }
                                                } else {
                                                    return v7_1;
                                                }
                                            case 3:
                                                try {
                                                    v13_2.invoke("Percobaan #3: PTP DeviceReset (0x21/0x66) & ulangi...");
                                                    v2_26 = v2_4.sendPtpDeviceReset(v1_0, v10_12);
                                                    v5_3.L$0 = v1_0;
                                                    v5_3.L$1 = v10_12;
                                                    v5_3.L$2 = v9_11;
                                                    v5_3.L$3 = v15_0;
                                                    v5_3.L$4 = v14_0;
                                                    v5_3.L$5 = v13_2;
                                                    v5_3.L$6 = v12_0;
                                                    v5_3.L$7 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v11_4);
                                                    v5_3.L$8 = 0;
                                                    v5_3.L$9 = 0;
                                                    v5_3.L$10 = 0;
                                                    v5_3.L$11 = 0;
                                                    v5_3.I$0 = v8_3;
                                                    v5_3.label = 3;
                                                    v6_4 = v3_0;
                                                    v21_5 = v4_3;
                                                    int v3_12 = 450;
                                                } catch (Exception v0_14) {
                                                    v21_5 = v4_3;
                                                }
                                                if (kotlinx.coroutines.DelayKt.delay(450, v5_3) != v7_1) {
                                                    v3_0 = v32_6;
                                                    v4_3 = v1_0;
                                                    v1_0 = v2_26;
                                                    v23_0 = v10_12;
                                                    v2_0 = v31_6;
                                                    try {
                                                        v1_0 = v1_0.clearEndpointHalt(v4_3, v9_11).clearEndpointHalt(v4_3, v15_0).drainStaleBulkIn(v4_3, v15_0);
                                                        v10_12 = v23_0;
                                                    } catch (Exception v0_14) {
                                                        v6_0 = v5_3;
                                                        v5_2 = v6_4;
                                                        v24_1 = v4_3;
                                                        v22_3 = v9_11;
                                                        v25_0 = v21_5;
                                                    }
                                                } else {
                                                    return v7_1;
                                                }
                                            default:
                                                v6_4 = v3_0;
                                                v21_5 = v4_3;
                                                v3_0 = v32_6;
                                                v4_3 = v1_0;
                                                v1_0 = v2_4;
                                                v2_0 = v31_6;
                                        }
                                    } catch (Exception v0_14) {
                                        v3_12 = v6_4;
                                    }
                                    v6_0 = v5_3;
                                    v5_2 = v3_12;
                                    v3_0 = v32_6;
                                    v24_1 = v1_0;
                                    v1_0 = v2_26;
                                    v22_3 = v9_11;
                                    v23_0 = v10_12;
                                    v25_0 = v21_5;
                                    v2_0 = v31_6;
                                }
                            }
                            if (v11_15.lock(0, v10_24) != v7_1) {
                                v23_12 = p33;
                                v22_13 = p34;
                                v25_7 = p31;
                                v24_13 = p32;
                                v15_10 = p35;
                                v14_11 = p36;
                                try {
                                    Exception v0_95 = new int[0];
                                    v26_4 = v5_3;
                                    v27_3 = v6_0;
                                } catch (Exception v0_85) {
                                }
                                Exception v0_97 = v12_7.sendCommandAndReceive(4097, v0_95, 2000, kotlin.coroutines.jvm.internal.Boxing.boxInt(0));
                                int v2_14;
                                v11_15.unlock(v9_20);
                                if (v0_97.getData().length != 0) {
                                    v2_14 = 0;
                                } else {
                                    v2_14 = 1;
                                }
                                if (v2_14 == 0) {
                                    v13_10.element = v12_7.parseModelFromDeviceInfo(v0_97.getData());
                                    int v2_18 = ((String) v13_10.element);
                                    if (v2_18 == 0) {
                                        v2_18 = new StringBuilder().append("terbaca (").append(v0_97.getData().length).append("B)").toString();
                                    }
                                    v14_11.invoke(new StringBuilder().append("GetDeviceInfo OK: ").append(v2_18).toString());
                                }
                                v0_101 = kotlin.Result.constructor-impl(kotlin.Unit.INSTANCE);
                            } else {
                                return v7_1;
                            }
                        } catch (Exception v0_85) {
                            v15_12 = p32;
                        }
                    } catch (Exception v0_85) {
                        v14_13 = p31;
                    }
                case 1:
                    v9_20 = 0;
                    v11_15 = ((kotlinx.coroutines.sync.Mutex) v5_3.L$8);
                    v12_7 = ((com.example.camera.SonyUsbPtpController) v5_3.L$7);
                    v13_10 = ((kotlin.jvm.internal.Ref$ObjectRef) v5_3.L$6);
                    v14_11 = ((kotlin.jvm.functions.Function1) v5_3.L$5);
                    v15_10 = ((android.hardware.usb.UsbDevice) v5_3.L$4);
                    v22_13 = ((android.hardware.usb.UsbEndpoint) v5_3.L$3);
                    v23_12 = ((android.hardware.usb.UsbEndpoint) v5_3.L$2);
                    v24_13 = ((android.hardware.usb.UsbInterface) v5_3.L$1);
                    v25_7 = ((android.hardware.usb.UsbDeviceConnection) v5_3.L$0);
                    try {
                        kotlin.ResultKt.throwOnFailure(v6_0);
                    } catch (Exception v0_85) {
                        v26_4 = v5_3;
                        v27_3 = v6_0;
                    }
                    break;
                case 2:
                    v8_3 = v5_3.I$0;
                    v11_4 = ((Throwable) v5_3.L$7);
                    v12_0 = ((kotlin.jvm.internal.Ref$ObjectRef) v5_3.L$6);
                    v13_2 = ((kotlin.jvm.functions.Function1) v5_3.L$5);
                    v14_0 = ((android.hardware.usb.UsbDevice) v5_3.L$4);
                    v15_0 = ((android.hardware.usb.UsbEndpoint) v5_3.L$3);
                    v22_3 = ((android.hardware.usb.UsbEndpoint) v5_3.L$2);
                    v23_0 = ((android.hardware.usb.UsbInterface) v5_3.L$1);
                    v24_1 = ((android.hardware.usb.UsbDeviceConnection) v5_3.L$0);
                    kotlin.ResultKt.throwOnFailure(v6_0);
                    v21_5 = "toString(...)";
                    v0_79 = v6_0;
                    v6_4 = "toUpperCase(...)";
                    break;
                case 3:
                    v8_3 = v5_3.I$0;
                    v11_4 = ((Throwable) v5_3.L$7);
                    v12_0 = ((kotlin.jvm.internal.Ref$ObjectRef) v5_3.L$6);
                    v13_2 = ((kotlin.jvm.functions.Function1) v5_3.L$5);
                    v14_0 = ((android.hardware.usb.UsbDevice) v5_3.L$4);
                    v15_0 = ((android.hardware.usb.UsbEndpoint) v5_3.L$3);
                    v22_3 = ((android.hardware.usb.UsbEndpoint) v5_3.L$2);
                    v23_0 = ((android.hardware.usb.UsbInterface) v5_3.L$1);
                    v24_1 = ((android.hardware.usb.UsbDeviceConnection) v5_3.L$0);
                    kotlin.ResultKt.throwOnFailure(v6_0);
                    v6_4 = "toUpperCase(...)";
                    v3_0 = v6_0;
                    v21_5 = "toString(...)";
                    v9_11 = v22_3;
                    v4_3 = v24_1;
                    break;
                case 4:
                    int v8_8 = v5_3.I$0;
                    v9_17 = 0;
                    v10_22 = ((kotlinx.coroutines.sync.Mutex) v5_3.L$8);
                    v11_4 = ((Throwable) v5_3.L$7);
                    int v12_3 = ((kotlin.jvm.internal.Ref$ObjectRef) v5_3.L$6);
                    v13_2 = ((kotlin.jvm.functions.Function1) v5_3.L$5);
                    v14_0 = ((android.hardware.usb.UsbDevice) v5_3.L$4);
                    v15_0 = ((android.hardware.usb.UsbEndpoint) v5_3.L$3);
                    v22_3 = ((android.hardware.usb.UsbEndpoint) v5_3.L$2);
                    int v23_8 = ((android.hardware.usb.UsbInterface) v5_3.L$1);
                    v24_1 = ((android.hardware.usb.UsbDeviceConnection) v5_3.L$0);
                    kotlin.ResultKt.throwOnFailure(v6_0);
                    v31_9 = p37;
                    v32_5 = v6_0;
                    v2_0 = v23_8;
                    v6_4 = "toUpperCase(...)";
                    v23_0 = 0;
                    v3_0 = v24_1;
                    v21_5 = "toString(...)";
                    v4_3 = v12_3;
                    v12_0 = v8_8;
                    v8_3 = v22_3;
                    break;
                case 5:
                    v12_0 = v5_3.I$0;
                    int v10_19 = ((com.example.camera.SonyUsbPtpController$openSessionWithRecovery$1) v5_3.L$11);
                    int v11_8 = ((kotlinx.coroutines.sync.Mutex) v5_3.L$10);
                    v13_3 = ((com.example.camera.SonyUsbPtpController) v5_3.L$9);
                    int v14_5 = ((com.example.camera.SonyUsbPtpController$PtpResult) v5_3.L$8);
                    long v15_4 = ((Throwable) v5_3.L$7);
                    int v22_8 = ((kotlin.jvm.internal.Ref$ObjectRef) v5_3.L$6);
                    v23_0 = ((kotlin.jvm.functions.Function1) v5_3.L$5);
                    int v24_8 = ((android.hardware.usb.UsbDevice) v5_3.L$4);
                    Throwable v25_5 = ((android.hardware.usb.UsbEndpoint) v5_3.L$3);
                    v26_0 = ((android.hardware.usb.UsbEndpoint) v5_3.L$2);
                    v27_0 = ((android.hardware.usb.UsbInterface) v5_3.L$1);
                    v28_0 = ((android.hardware.usb.UsbDeviceConnection) v5_3.L$0);
                    try {
                        kotlin.ResultKt.throwOnFailure(v6_0);
                        v9_16 = "toUpperCase(...)";
                        v3_11 = 0;
                        v11_9 = "toString(...)";
                        v4_6 = v11_8;
                        v31_4 = this;
                        v32_4 = p37;
                        v33_4 = v6_0;
                        p35 = v10_19;
                        v36_2 = v14_5;
                        v37_2 = v15_4;
                        v1_0 = v22_8;
                        v2_0 = v23_0;
                        v6_3 = v24_8;
                        v8_7 = v25_5;
                        v10_20 = v26_0;
                        v14_6 = v27_0;
                        v15_5 = v28_0;
                    } catch (Exception v0_1) {
                        v11 = v15_5;
                        v14_0 = v24_8;
                        v15_0 = v25_5;
                        v25_0 = v4_6;
                        v24_0 = v22_8;
                        v22_0 = 0;
                        v3_0 = v6_3;
                        v6_0 = v5_3;
                    }
                    break;
                case 6:
                    v12_0 = v5_3.I$0;
                    int v8_2 = ((com.example.camera.SonyUsbPtpController) v5_3.L$9);
                    int v9_4 = ((com.example.camera.SonyUsbPtpController$PtpResult) v5_3.L$8);
                    v11_0 = ((Throwable) v5_3.L$7);
                    int v22_2 = ((kotlin.jvm.internal.Ref$ObjectRef) v5_3.L$6);
                    v23_0 = ((kotlin.jvm.functions.Function1) v5_3.L$5);
                    int v24_4 = ((android.hardware.usb.UsbDevice) v5_3.L$4);
                    Throwable v25_2 = ((android.hardware.usb.UsbEndpoint) v5_3.L$3);
                    v26_0 = ((android.hardware.usb.UsbEndpoint) v5_3.L$2);
                    v27_0 = ((android.hardware.usb.UsbInterface) v5_3.L$1);
                    v28_0 = ((android.hardware.usb.UsbDeviceConnection) v5_3.L$0);
                    try {
                        kotlin.ResultKt.throwOnFailure(v6_0);
                        v22_0 = "toUpperCase(...)";
                        v3_2 = v22_2;
                        v31_4 = this;
                        v13_3 = v8_2;
                        v8_0 = v9_4;
                        v10_0 = v24_4;
                        v14_1 = v25_2;
                        v15_1 = v26_0;
                        v1_0 = v28_0;
                        v25_0 = "toString(...)";
                        v9_1 = v7_1;
                        v4_1 = v23_0;
                        v7_1 = v27_0;
                    } catch (Exception v0_1) {
                        v14_0 = v24_4;
                        v15_0 = "toString(...)";
                        v25_0 = v4_1;
                        v24_0 = "toUpperCase(...)";
                        v22_0 = v3_2;
                        v3_0 = v6_0;
                        v6_0 = v5_3;
                    }
                    break;
                case 7:
                    v12_0 = v5_3.I$0;
                    v13_0 = 0;
                    v15_2 = ((kotlinx.coroutines.sync.Mutex) v5_3.L$10);
                    v9_5 = ((com.example.camera.SonyUsbPtpController) v5_3.L$9);
                    v11 = ((Throwable) v5_3.L$7);
                    int v22_17 = ((kotlin.jvm.internal.Ref$ObjectRef) v5_3.L$6);
                    v23_0 = ((kotlin.jvm.functions.Function1) v5_3.L$5);
                    int v24_16 = ((android.hardware.usb.UsbDevice) v5_3.L$4);
                    Throwable v25_9 = ((android.hardware.usb.UsbEndpoint) v5_3.L$3);
                    v26_0 = ((android.hardware.usb.UsbEndpoint) v5_3.L$2);
                    v27_0 = ((android.hardware.usb.UsbInterface) v5_3.L$1);
                    v28_0 = ((android.hardware.usb.UsbDeviceConnection) v5_3.L$0);
                    try {
                        kotlin.ResultKt.throwOnFailure(v6_0);
                        v22_0 = "toUpperCase(...)";
                        v3_0 = v24_16;
                        v24_0 = v22_17;
                        v25_0 = "toString(...)";
                        v4_0 = v25_9;
                    } catch (Exception v0_1) {
                        v14_0 = v24_0;
                        v15_0 = "toString(...)";
                        v25_0 = v4_0;
                        v24_0 = "toUpperCase(...)";
                        v22_0 = v3_0;
                        v3_0 = v6_0;
                        v6_0 = v5_3;
                    }
                    break;
                case 8:
                    v4_3 = ((kotlin.jvm.internal.Ref$ObjectRef) v5_3.L$11);
                    v7_9 = 0;
                    v9_6 = ((kotlinx.coroutines.sync.Mutex) v5_3.L$9);
                    v11_3 = ((com.example.camera.SonyUsbPtpController) v5_3.L$8);
                    v14_3 = ((kotlin.jvm.internal.Ref$ObjectRef) v5_3.L$6);
                    v12_1 = ((android.hardware.usb.UsbDevice) v5_3.L$4);
                    int v18 = 0;
                    v20_2 = ((android.hardware.usb.UsbInterface) v5_3.L$1);
                    try {
                        kotlin.ResultKt.throwOnFailure(v6_0);
                        v16_0 = 0;
                    } catch (Exception v0_35) {
                        v16_0 = 0;
                    }
                    break;
                default:
                    throw new IllegalStateException("call to \'resume\' before \'invoke\' with coroutine");
            }
        } catch (Exception v0_14) {
            v5_2 = v3_0;
            v3_0 = v6_4;
            v6_0 = v5_3;
            v25_0 = v4_3;
        }
    }

    private final Integer parseLastObjectHandle(byte[] p6)
    {
        if (p6.length >= 8) {
            java.nio.ByteBuffer v0_2 = java.nio.ByteBuffer.wrap(p6).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            int v1_1 = v0_2.getInt();
            if ((v1_1 > 0) && (p6.length >= ((v1_1 * 4) + 4))) {
                v0_2.position((((v1_1 - 1) * 4) + 4));
                return Integer.valueOf(v0_2.getInt());
            } else {
                return 0;
            }
        } else {
            return 0;
        }
    }

    private final String parseModelFromDeviceInfo(byte[] p9)
    {
        String v2_0 = 0;
        if (p9.length >= 20) {
            try {
                java.nio.ByteBuffer v3_0 = java.nio.ByteBuffer.wrap(p9).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                v3_0.position(8);
                kotlin.jvm.internal.Intrinsics.checkNotNull(v3_0);
                Object v0_1 = ((com.example.camera.SonyUsbPtpController) this).skipPtpString(v3_0);
                v3_0.getShort();
                int v4_2 = v0_1.skipPtpUInt16Array(v3_0).skipPtpUInt16Array(v3_0).skipPtpUInt16Array(v3_0).skipPtpUInt16Array(v3_0).skipPtpUInt16Array(v3_0).skipPtpString(v3_0).readPtpString(v3_0);
            } catch (Object v0_8) {
                Object v0_10 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_8));
                if (!kotlin.Result.isFailure-impl(v0_10)) {
                    v2_0 = v0_10;
                }
                return ((String) v2_0);
            }
            if (kotlin.text.StringsKt.isBlank(((CharSequence) v4_2))) {
                v4_2 = 0;
            } else {
            }
            v0_10 = kotlin.Result.constructor-impl(v4_2);
        } else {
            return 0;
        }
    }

    private final Object pollSonyCapturedObject(long p33, kotlin.jvm.functions.Function1 p35, kotlin.coroutines.Continuation p36)
    {
        IllegalStateException v1_1;
        IllegalStateException v2_0;
        if (!(p36 instanceof com.example.camera.SonyUsbPtpController$pollSonyCapturedObject$1)) {
            v2_0 = this;
            v1_1 = new com.example.camera.SonyUsbPtpController$pollSonyCapturedObject$1(this, p36);
        } else {
            v1_1 = ((com.example.camera.SonyUsbPtpController$pollSonyCapturedObject$1) p36);
            if ((((com.example.camera.SonyUsbPtpController$pollSonyCapturedObject$1) p36).label & -2147483648) == 0) {
            } else {
                ((com.example.camera.SonyUsbPtpController$pollSonyCapturedObject$1) p36).label = (((com.example.camera.SonyUsbPtpController$pollSonyCapturedObject$1) p36).label - -2147483648);
                v2_0 = this;
            }
        }
        kotlin.jvm.internal.Ref$LongRef v14_1;
        IllegalStateException v2_6;
        Object v6_3;
        IllegalStateException v2_5;
        kotlin.jvm.internal.Ref$LongRef v9_2;
        byte[] v3_20;
        kotlin.jvm.functions.Function1 v7_1;
        kotlin.jvm.internal.Ref$LongRef v9_0;
        Object v0_33;
        int v5_3;
        kotlin.jvm.internal.Ref$IntRef v12_2;
        long v10_0;
        int v4_9;
        int v15_0;
        StringBuilder v8_6;
        int v17;
        kotlin.jvm.functions.Function1 v13_2;
        byte[] v3_0 = v1_1.result;
        int v4_0 = kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED();
        Object v6_4 = 1;
        switch (v1_1.label) {
            case 0:
                kotlin.ResultKt.throwOnFailure(v3_0);
                kotlin.jvm.functions.Function1 v7_3 = android.os.SystemClock.elapsedRealtime();
                int v5_5 = new kotlin.jvm.internal.Ref$LongRef();
                kotlin.jvm.internal.Ref$LongRef v9_5 = new kotlin.jvm.internal.Ref$IntRef();
                v9_5.element = -1;
                v13_2 = v2_0;
                v10_0 = v7_3;
                v12_2 = v9_5;
                v7_1 = v3_0;
                v8_6 = v4_0;
                v9_2 = v5_5;
                v3_20 = p35;
                v4_9 = p36;
                v5_3 = v1_1;
                v0_33 = p33;
                if ((android.os.SystemClock.elapsedRealtime() - v10_0) >= v0_33) {
                    kotlin.jvm.internal.Ref$LongRef v14_6 = v9_2.element;
                    Object v6_0 = Integer.toString(v12_2.element, kotlin.text.CharsKt.checkRadix(16));
                    kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v6_0, "toString(...)");
                    Object v6_1 = v6_0.toUpperCase(java.util.Locale.ROOT);
                    kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v6_1, "toUpperCase(...)");
                    throw new IllegalStateException(new StringBuilder().append("Waktu tunggu habis saat mengambil foto dari Sony A7 (info=").append(v14_6).append("B, kode=0x").append(v6_1).append("). Pastikan di kamera: Menu \u2192 PC Remote Settings \u2192 Still Img. Save Dest. = \'PC+Camera\' atau \'PC Only\', dan format = JPEG.").toString());
                } else {
                    kotlin.jvm.internal.Ref$LongRef v14_0 = v13_2.ioMutex;
                    v15_0 = 0;
                    v5_3.L$0 = v3_20;
                    v5_3.L$1 = v9_2;
                    v5_3.L$2 = v12_2;
                    v5_3.L$3 = v14_0;
                    v5_3.J$0 = v0_33;
                    v5_3.J$1 = v10_0;
                    v5_3.label = v6_4;
                    v17 = v6_4;
                    if (v14_0.lock(0, v5_3) != v8_6) {
                        v14_1 = v9_2;
                        v9_0 = v14_0;
                        v2_5 = v3_20;
                        v3_0 = v7_1;
                        v6_3 = v0_33;
                        v1_1 = v5_3;
                        try {
                            com.example.camera.SonyUsbPtpController$PtpResult vtmp15 = com.example.camera.SonyUsbPtpController.sendCommandAndReceive$default(((com.example.camera.SonyUsbPtpController) v13_2), 4104, new int[] {-16383, -16383}), 1500, 0, 8, 0);
                            Object v0_10 = kotlin.Result.constructor-impl(vtmp15);
                        } catch (Object v0_11) {
                            v0_10 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_11));
                        } catch (Object v0_13) {
                            p35 = v4_9;
                            v9_0.unlock(v15_0);
                            throw v0_13;
                        }
                        byte[] v20_2 = 0;
                        if (kotlin.Result.isFailure-impl(v0_10)) {
                            v0_10 = 0;
                        }
                        long v35_1;
                        com.example.camera.SonyUsbPtpController$PtpResult v19_2 = ((com.example.camera.SonyUsbPtpController$PtpResult) v0_10);
                        kotlin.jvm.functions.Function1 v33_1 = v3_0;
                        try {
                            if ((v19_2 == null) || ((v19_2.getResponseCode() != 8193) || (v19_2.getData().length < 12))) {
                                v35_1 = v4_9;
                                try {
                                    com.example.camera.SonyUsbPtpController$PtpResult vtmp23 = com.example.camera.SonyUsbPtpController.sendCommandAndReceive$default(((com.example.camera.SonyUsbPtpController) v13_2), 4105, new int[] {-16383, -16383}), 15000, 0, 8, 0);
                                    Object v0_26 = kotlin.Result.constructor-impl(vtmp23);
                                } catch (Object v0_27) {
                                    v0_26 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_27));
                                }
                                if (kotlin.Result.isFailure-impl(v0_26)) {
                                    v0_26 = 0;
                                }
                                Object v0_29 = ((com.example.camera.SonyUsbPtpController$PtpResult) v0_26);
                                if (v0_29 != null) {
                                    v12_2.element = v0_29.getResponseCode();
                                    if ((v0_29.getResponseCode() == 8193) && (v0_29.getData().length > 4096)) {
                                        int v4_7;
                                        int v4_5 = 255;
                                        if (((v0_29.getData()[0] & v4_5) != v4_5) || ((v0_29.getData()[v17] & 255) != 216)) {
                                            v4_7 = 0;
                                        } else {
                                            v4_7 = v17;
                                        }
                                        if (v4_7 == 0) {
                                            v20_2 = v13_2.extractEmbeddedJpeg(v0_29.getData());
                                            if (v20_2 != null) {
                                            } else {
                                                v20_2 = v0_29.getData();
                                            }
                                        } else {
                                            v20_2 = v0_29.getData();
                                        }
                                    }
                                }
                            } else {
                                v35_1 = v4_9;
                                byte[] v3_6 = (((long) java.nio.ByteBuffer.wrap(v19_2.getData(), 8, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).getInt()) & 4294967295);
                                v14_1.element = v3_6;
                                if ((v3_6 != 0) || (v13_2.objectAddedFlag)) {
                                }
                            }
                        } catch (Object v0_13) {
                        } catch (Object v0_13) {
                        }
                        v9_0.unlock(v15_0);
                        int v5_2 = v20_2;
                        if (v5_2 == 0) {
                            v1_1.L$0 = v2_5;
                            v1_1.L$1 = v14_1;
                            v1_1.L$2 = v12_2;
                            v1_1.L$3 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v5_2);
                            v1_1.J$0 = v6_3;
                            v1_1.J$1 = v10_0;
                            v1_1.label = 2;
                            if (kotlinx.coroutines.DelayKt.delay(220, v1_1) != v8_6) {
                                v4_9 = v35_1;
                                v3_20 = v2_5;
                                v9_2 = v14_1;
                                v2_6 = v1_1;
                                v0_33 = v6_3;
                                v7_1 = v33_1;
                            } else {
                                return v8_6;
                            }
                        } else {
                            Object v0_35 = String.format(java.util.Locale.US, "%.2f", java.util.Arrays.copyOf(new Object[] {kotlin.coroutines.jvm.internal.Boxing.boxFloat((((float) v5_2.length) / 1233125376))}), v17));
                            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v0_35, "format(...)");
                            v2_5.invoke(new StringBuilder().append("Foto asli penuh diterima dari Sony A7 (").append(v0_35).append(" MB).").toString());
                            return v5_2;
                        }
                    } else {
                        return v8_6;
                    }
                }
            case 1:
                kotlin.jvm.functions.Function1 v7_2 = v1_1.J$1;
                kotlin.jvm.internal.Ref$LongRef v9_3 = v1_1.J$0;
                kotlin.jvm.internal.Ref$IntRef v12_4 = ((kotlinx.coroutines.sync.Mutex) v1_1.L$3);
                kotlin.jvm.functions.Function1 v13_4 = ((kotlin.jvm.internal.Ref$IntRef) v1_1.L$2);
                v14_1 = ((kotlin.jvm.internal.Ref$LongRef) v1_1.L$1);
                int v15_2 = ((kotlin.jvm.functions.Function1) v1_1.L$0);
                kotlin.ResultKt.throwOnFailure(v3_0);
                v17 = 1;
                v4_9 = p36;
                v13_2 = v2_0;
                v2_5 = v15_2;
                v15_0 = 0;
                v8_6 = v4_0;
                v6_3 = v9_3;
                v9_0 = v12_4;
                v12_2 = v13_4;
                v10_0 = v7_2;
                break;
            case 2:
                kotlin.jvm.functions.Function1 v7_0 = v1_1.J$1;
                kotlin.jvm.internal.Ref$LongRef v9_1 = v1_1.J$0;
                kotlin.jvm.internal.Ref$IntRef v11_1 = ((kotlin.jvm.internal.Ref$IntRef) v1_1.L$2);
                kotlin.jvm.internal.Ref$IntRef v12_1 = ((kotlin.jvm.internal.Ref$LongRef) v1_1.L$1);
                kotlin.jvm.functions.Function1 v13_1 = ((kotlin.jvm.functions.Function1) v1_1.L$0);
                kotlin.ResultKt.throwOnFailure(v3_0);
                v4_9 = p36;
                v2_6 = v1_1;
                v0_33 = v9_1;
                v9_2 = v12_1;
                v12_2 = v11_1;
                v10_0 = v7_0;
                v7_1 = v3_0;
                v8_6 = v4_0;
                v3_20 = v13_1;
                v13_2 = v2_0;
                break;
            default:
                throw new IllegalStateException("call to \'resume\' before \'invoke\' with coroutine");
        }
        v5_3 = v2_6;
        v6_4 = 1;
    }

    private final String readPtpString(java.nio.ByteBuffer p7)
    {
        int v0_1 = (p7.get() & 255);
        if (v0_1 > 1) {
            StringBuilder v1_3 = new StringBuilder();
            int v2_4 = 0;
            while (v2_4 < v0_1) {
                int v4 = 0;
                char v5_1 = ((char) p7.getShort());
                if (v5_1 != 0) {
                    v1_3.append(v5_1);
                }
                v2_4++;
            }
            int v2_0 = v1_3.toString();
            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v2_0, "toString(...)");
            return kotlin.text.StringsKt.trim(((CharSequence) v2_0)).toString();
        } else {
            return "";
        }
    }

    private final kotlin.Pair readResponseContainer(android.hardware.usb.UsbDeviceConnection p29, android.hardware.usb.UsbEndpoint p30, int p31)
    {
        int v3_1 = kotlin.ranges.RangesKt.coerceAtLeast(p30.getMaxPacketSize(), 512);
        byte[] v5_1 = new byte[Math.max(v3_1, 16384)];
        int v6 = 0;
        byte[] v7_2 = 0;
        while (v7_2 < 5) {
            v6 = p29.bulkTransfer(p30, v5_1, v5_1.length, p31);
            if (v6 != 0) {
                break;
            }
            v7_2++;
        }
        if (v6 < 12) {
            throw new IllegalStateException(new StringBuilder().append("Respons PTP tidak lengkap (").append(v6).append(" byte).").toString());
        } else {
            int v13_2;
            Boolean v10_7 = java.nio.ByteBuffer.wrap(v5_1, 0, 12).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            String v11_7 = (((long) v10_7.getInt()) & 4294967295);
            int v15_1 = (v10_7.getShort() & 65535);
            IllegalStateException v4_3 = (v10_7.getShort() & 65535);
            v10_7.getInt();
            if (v11_7 != 4294967295) {
                v13_2 = 0;
            } else {
                v13_2 = 1;
            }
            kotlin.Pair v8_15;
            if (v13_2 != 0) {
                v8_15 = 16384;
            } else {
                if ((12 > v11_7) || (v11_7 >= 16777217)) {
                    int v17_3 = 0;
                } else {
                    v17_3 = 1;
                }
                if (v17_3 == 0) {
                } else {
                    v8_15 = ((int) (v11_7 - 12));
                }
            }
            long v22;
            java.io.ByteArrayOutputStream v14_1 = new java.io.ByteArrayOutputStream(v8_15);
            kotlin.Pair v8_18 = kotlin.ranges.RangesKt.coerceAtLeast((v6 - 12), 0);
            long v9_2 = 0;
            if (v8_18 <= null) {
                int v25 = v8_18;
                v22 = v11_7;
            } else {
                byte[] v7_12;
                if (v13_2 == 0) {
                    v22 = v11_7;
                    v25 = v8_18;
                    v7_12 = ((int) Math.min(((long) v8_18), kotlin.ranges.RangesKt.coerceAtLeast((v22 - 12), 0)));
                } else {
                    v7_12 = v8_18;
                    v22 = v11_7;
                }
                if (v7_12 > null) {
                    v14_1.write(v5_1, 12, v7_12);
                }
            }
            byte[] v7_1 = new byte[32768];
            if (v13_2 == 0) {
                String v11_1 = (v22 - ((long) v6));
                while (v11_1 > v9_2) {
                    long v9_1 = p29.bulkTransfer(p30, v7_1, ((int) Math.min(((long) v7_1.length), v11_1)), p31);
                    if (v9_1 < 0) {
                        break;
                    }
                    if (v9_1 == 0) {
                        v9_2 = 0;
                    } else {
                        v14_1.write(v7_1, 0, v9_1);
                        v11_1 -= ((long) v9_1);
                        v9_2 = 0;
                    }
                }
            } else {
                kotlin.Pair v8_5 = v6;
                while ((v8_5 == v5_1.length) || ((v8_5 % v3_1) == 0)) {
                    long v9_6 = p29.bulkTransfer(p30, v7_1, v7_1.length, p31);
                    if (v9_6 <= 0) {
                        break;
                    }
                    v14_1.write(v7_1, 0, v9_6);
                    v8_5 = v9_6;
                    if (v14_1.size() > 25165824) {
                        break;
                    }
                }
            }
            long v9_7;
            if (v15_1 != 2) {
                v9_7 = 0;
            } else {
                v9_7 = 1;
            }
            Boolean v10_4 = v14_1.toByteArray();
            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v10_4, "toByteArray(...)");
            return kotlin.TuplesKt.to(new com.example.camera.SonyUsbPtpController$PtpResult(v4_3, v10_4), Boolean.valueOf(v9_7));
        }
    }

    private final com.example.camera.SonyUsbPtpController$PtpResult sendCommandAndReceive(int p20, int[] p21, int p22, Integer p23)
    {
        com.example.camera.SonyUsbPtpController$PtpResult v0_0 = this;
        android.hardware.usb.UsbDeviceConnection v3 = this.connection;
        if (v3 == null) {
            throw new IllegalStateException("USB tidak terhubung");
        } else {
            String v4_0 = this.epOut;
            if (v4_0 == null) {
                throw new IllegalStateException("Endpoint OUT null");
            } else {
                android.hardware.usb.UsbEndpoint v5 = this.epIn;
                if (v5 == null) {
                    throw new IllegalStateException("Endpoint IN null");
                } else {
                    int v6;
                    if (p23 == null) {
                        v6 = this.transactionId;
                        this.transactionId = (v6 + 1);
                    } else {
                        v6 = p23.intValue();
                    }
                    int v8_2 = ((p21.length * 4) + 12);
                    java.nio.ByteBuffer v9_1 = java.nio.ByteBuffer.allocate(v8_2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                    v9_1.putInt(v8_2);
                    v9_1.putShort(1);
                    v9_1.putShort(((short) p20));
                    v9_1.putInt(v6);
                    int v12_2 = p21.length;
                    byte[] v13_1 = 0;
                    while (v13_1 < v12_2) {
                        java.nio.ByteBuffer vtmp8 = v9_1.putInt(p21[v13_1]);
                        v13_1++;
                    }
                    int v11 = v3.bulkTransfer(v4_0, v9_1.array(), v8_2, p22);
                    if (v11 != v8_2) {
                        String v2_10 = Integer.toString(p20, kotlin.text.CharsKt.checkRadix(16));
                        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v2_10, "toString(...)");
                        String v2_11 = v2_10.toUpperCase(java.util.Locale.ROOT);
                        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v2_11, "toUpperCase(...)");
                        throw new IllegalStateException(new StringBuilder().append("Gagal mengirim perintah PTP 0x").append(v2_11).append(" (bulkTransfer=").append(v11).append("/").append(v8_2).append(")").toString());
                    } else {
                        java.io.ByteArrayOutputStream v15_2 = new java.io.ByteArrayOutputStream();
                        int v14_0 = 0;
                        while(true) {
                            String v16_1 = v4_0;
                            if (v14_0 >= 8) {
                                String v2_1 = Integer.toString(p20, kotlin.text.CharsKt.checkRadix(16));
                                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v2_1, "toString(...)");
                                String v2_2 = v2_1.toUpperCase(java.util.Locale.ROOT);
                                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v2_2, "toUpperCase(...)");
                                throw new IllegalStateException(new StringBuilder().append("Melebihi batas kontainer PTP untuk 0x").append(v2_2).toString());
                            } else {
                                v14_0++;
                                String v4_5 = v0_0.readResponseContainer(v3, v5, p22);
                                com.example.camera.SonyUsbPtpController$PtpResult v18_1 = ((com.example.camera.SonyUsbPtpController$PtpResult) v4_5.component1());
                                if (!((Boolean) v4_5.component2()).booleanValue()) {
                                    break;
                                }
                                v15_2.write(v18_1.getData());
                                v0_0 = this;
                                v4_0 = v16_1;
                            }
                        }
                        int v12_1 = v18_1.getResponseCode();
                        byte[] v13_0 = v15_2.toByteArray();
                        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v13_0, "toByteArray(...)");
                        return new com.example.camera.SonyUsbPtpController$PtpResult(v12_1, v13_0);
                    }
                }
            }
        }
    }

    static synthetic com.example.camera.SonyUsbPtpController$PtpResult sendCommandAndReceive$default(com.example.camera.SonyUsbPtpController p0, int p1, int[] p2, int p3, Integer p4, int p5, Object p6)
    {
        if ((p5 & 4) != 0) {
            p3 = 2500;
        }
        if ((p5 & 8) != 0) {
            p4 = 0;
        }
        return p0.sendCommandAndReceive(p1, p2, p3, p4);
    }

    private final com.example.camera.SonyUsbPtpController$PtpResult sendCommandWithData(int p22, int[] p23, byte[] p24)
    {
        android.hardware.usb.UsbDeviceConnection v3 = this.connection;
        if (v3 == null) {
            throw new IllegalStateException("USB tidak terhubung");
        } else {
            android.hardware.usb.UsbEndpoint v4 = this.epOut;
            if (v4 == null) {
                throw new IllegalStateException("Endpoint OUT null");
            } else {
                android.hardware.usb.UsbEndpoint v5 = this.epIn;
                if (v5 == null) {
                    throw new IllegalStateException("Endpoint IN null");
                } else {
                    StringBuilder v6_1 = this.transactionId;
                    this.transactionId = (v6_1 + 1);
                    java.nio.ByteBuffer v8_2 = ((p23.length * 4) + 12);
                    int v9_1 = java.nio.ByteBuffer.allocate(v8_2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                    v9_1.putInt(v8_2);
                    v9_1.putShort(1);
                    v9_1.putShort(((short) p22));
                    v9_1.putInt(v6_1);
                    int v12_0 = p23.length;
                    String v13_0 = 0;
                    while (v13_0 < v12_0) {
                        java.nio.ByteBuffer vtmp7 = v9_1.putInt(p23[v13_0]);
                        v13_0++;
                    }
                    int v12_1 = v3.bulkTransfer(v4, v9_1.array(), v8_2, 2500);
                    if (v12_1 != v8_2) {
                        IllegalStateException v2_11 = Integer.toString(p22, kotlin.text.CharsKt.checkRadix(16));
                        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v2_11, "toString(...)");
                        IllegalStateException v2_12 = v2_11.toUpperCase(java.util.Locale.ROOT);
                        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v2_12, "toUpperCase(...)");
                        throw new IllegalStateException(new StringBuilder().append("Gagal mengirim perintah 0x").append(v2_12).append(" (sent=").append(v12_1).append("/").append(v8_2).append(")").toString());
                    } else {
                        int v9_3 = (p24.length + 12);
                        java.nio.ByteBuffer v8_4 = java.nio.ByteBuffer.allocate(v9_3).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                        v8_4.putInt(v9_3);
                        v8_4.putShort(2);
                        v8_4.putShort(((short) p22));
                        v8_4.putInt(v6_1);
                        v8_4.put(p24);
                        StringBuilder v6_0 = v3.bulkTransfer(v4, v8_4.array(), v9_3, 2500);
                        if (v6_0 != v9_3) {
                            String v0_3 = Integer.toString(p22, kotlin.text.CharsKt.checkRadix(16));
                            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v0_3, "toString(...)");
                            String v0_4 = v0_3.toUpperCase(java.util.Locale.ROOT);
                            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v0_4, "toUpperCase(...)");
                            throw new IllegalStateException(new StringBuilder().append("Gagal mengirim payload 0x").append(v0_4).append(" (sent=").append(v6_0).append("/").append(v9_3).append(")").toString());
                        } else {
                            return ((com.example.camera.SonyUsbPtpController$PtpResult) this.readResponseContainer(v3, v5, 2500).getFirst());
                        }
                    }
                }
            }
        }
    }

    private final void sendControlCommand(int p4, int p5)
    {
        byte[] v0_1 = java.nio.ByteBuffer.allocate(2).order(java.nio.ByteOrder.LITTLE_ENDIAN).putShort(((short) p5)).array();
        int[] v1_0 = new int[] {p4});
        kotlin.jvm.internal.Intrinsics.checkNotNull(v0_1);
        this.sendCommandWithData(37383, v1_0, v0_1);
        return;
    }

    private final void sendPtpDeviceReset(android.hardware.usb.UsbDeviceConnection p11, android.hardware.usb.UsbInterface p12)
    {
        try {
            int v1 = 0;
            int v6 = p12.getId();
            try {
                Throwable v11_2 = p11.controlTransfer(33, 102, 0, v6, 0, 0, 1000);
                kotlin.Result.constructor-impl(Integer.valueOf(v11_2));
            } catch (Throwable v0_2) {
                Throwable v11_1 = v0_2;
                kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v11_1));
            }
            return;
        } catch (Throwable v0_1) {
            v11_1 = v0_1;
        }
    }

    private final void skipPtpString(java.nio.ByteBuffer p4)
    {
        p4.position((p4.position() + ((p4.get() & 255) * 2)));
        return;
    }

    private final void skipPtpUInt16Array(java.nio.ByteBuffer p4)
    {
        p4.position((p4.position() + (p4.getInt() * 2)));
        return;
    }

    private final void startEventDrainLoop(kotlinx.coroutines.CoroutineScope p11)
    {
        android.hardware.usb.UsbEndpoint v0_0 = this.eventDrainJob;
        if (v0_0 != null) {
            kotlinx.coroutines.Job$DefaultImpls.cancel$default(v0_0, 0, 1, 0);
        }
        android.hardware.usb.UsbEndpoint v0_1 = this.epInt;
        if (v0_1 != null) {
            android.hardware.usb.UsbDeviceConnection v2_1 = this.connection;
            if (v2_1 != null) {
                this.eventDrainJob = kotlinx.coroutines.BuildersKt.launch$default(p11, ((kotlin.coroutines.CoroutineContext) kotlinx.coroutines.Dispatchers.getIO()), 0, ((kotlin.jvm.functions.Function2) new com.example.camera.SonyUsbPtpController$startEventDrainLoop$1(v0_1, this, v2_1, 0)), 2, 0);
                return;
            } else {
                return;
            }
        } else {
            return;
        }
    }

    private final void startLiveviewPolling(kotlinx.coroutines.CoroutineScope p9, kotlin.jvm.functions.Function1 p10)
    {
        com.example.camera.SonyUsbPtpController$startLiveviewPolling$1 v0_0 = this.streamJob;
        if (v0_0 != null) {
            kotlinx.coroutines.Job$DefaultImpls.cancel$default(v0_0, 0, 1, 0);
        }
        this.streamJob = kotlinx.coroutines.BuildersKt.launch$default(p9, ((kotlin.coroutines.CoroutineContext) kotlinx.coroutines.Dispatchers.getIO()), 0, ((kotlin.jvm.functions.Function2) new com.example.camera.SonyUsbPtpController$startLiveviewPolling$1(this, p10, 0)), 2, 0);
        return;
    }

    public final Object capturePhotoBytes-gIAlu-s(kotlin.jvm.functions.Function1 p7, kotlin.coroutines.Continuation p8)
    {
        IllegalStateException v0_2;
        if (!(p8 instanceof com.example.camera.SonyUsbPtpController$capturePhotoBytes$1)) {
            v0_2 = new com.example.camera.SonyUsbPtpController$capturePhotoBytes$1(this, p8);
        } else {
            v0_2 = ((com.example.camera.SonyUsbPtpController$capturePhotoBytes$1) p8);
            if ((((com.example.camera.SonyUsbPtpController$capturePhotoBytes$1) p8).label & -2147483648) == 0) {
            } else {
                ((com.example.camera.SonyUsbPtpController$capturePhotoBytes$1) p8).label = (((com.example.camera.SonyUsbPtpController$capturePhotoBytes$1) p8).label - -2147483648);
            }
        }
        kotlin.Result v3_1;
        String v1_2 = v0_2.result;
        Object v2_0 = kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED();
        switch (v0_2.label) {
            case 0:
                kotlin.ResultKt.throwOnFailure(v1_2);
                kotlin.jvm.functions.Function2 v4_2 = ((kotlin.jvm.functions.Function2) new com.example.camera.SonyUsbPtpController$capturePhotoBytes$2(this, p7, 0));
                v0_2.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(p7);
                v0_2.label = 1;
                v3_1 = kotlinx.coroutines.BuildersKt.withContext(((kotlin.coroutines.CoroutineContext) kotlinx.coroutines.Dispatchers.getIO()), v4_2, v0_2);
                if (v3_1 != v2_0) {
                } else {
                    return v2_0;
                }
            case 1:
                kotlin.ResultKt.throwOnFailure(v1_2);
                v3_1 = v1_2;
                break;
            default:
                throw new IllegalStateException("call to \'resume\' before \'invoke\' with coroutine");
        }
        return ((kotlin.Result) v3_1).unbox-impl();
    }

    public final Object disconnect(kotlin.jvm.functions.Function1 p4, kotlin.coroutines.Continuation p5)
    {
        kotlin.Unit v0_3 = kotlinx.coroutines.BuildersKt.withContext(((kotlin.coroutines.CoroutineContext) kotlinx.coroutines.Dispatchers.getIO()), ((kotlin.jvm.functions.Function2) new com.example.camera.SonyUsbPtpController$disconnect$2(this, p4, 0)), p5);
        if (v0_3 != kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED()) {
            return kotlin.Unit.INSTANCE;
        } else {
            return v0_3;
        }
    }

    public final Object downloadPendingPhysicalPhoto-gIAlu-s(kotlin.jvm.functions.Function1 p7, kotlin.coroutines.Continuation p8)
    {
        IllegalStateException v0_2;
        if (!(p8 instanceof com.example.camera.SonyUsbPtpController$downloadPendingPhysicalPhoto$1)) {
            v0_2 = new com.example.camera.SonyUsbPtpController$downloadPendingPhysicalPhoto$1(this, p8);
        } else {
            v0_2 = ((com.example.camera.SonyUsbPtpController$downloadPendingPhysicalPhoto$1) p8);
            if ((((com.example.camera.SonyUsbPtpController$downloadPendingPhysicalPhoto$1) p8).label & -2147483648) == 0) {
            } else {
                ((com.example.camera.SonyUsbPtpController$downloadPendingPhysicalPhoto$1) p8).label = (((com.example.camera.SonyUsbPtpController$downloadPendingPhysicalPhoto$1) p8).label - -2147483648);
            }
        }
        kotlin.Result v3_1;
        String v1_2 = v0_2.result;
        Object v2_0 = kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED();
        switch (v0_2.label) {
            case 0:
                kotlin.ResultKt.throwOnFailure(v1_2);
                kotlin.jvm.functions.Function2 v4_2 = ((kotlin.jvm.functions.Function2) new com.example.camera.SonyUsbPtpController$downloadPendingPhysicalPhoto$2(this, p7, 0));
                v0_2.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(p7);
                v0_2.label = 1;
                v3_1 = kotlinx.coroutines.BuildersKt.withContext(((kotlin.coroutines.CoroutineContext) kotlinx.coroutines.Dispatchers.getIO()), v4_2, v0_2);
                if (v3_1 != v2_0) {
                } else {
                    return v2_0;
                }
            case 1:
                kotlin.ResultKt.throwOnFailure(v1_2);
                v3_1 = v1_2;
                break;
            default:
                throw new IllegalStateException("call to \'resume\' before \'invoke\' with coroutine");
        }
        return ((kotlin.Result) v3_1).unbox-impl();
    }

    public final android.hardware.usb.UsbDevice findBestCameraDevice(String p13)
    {
        java.util.Collection v0_2 = this.usbManager.getDeviceList().values();
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v0_2, "<get-values>(...)");
        android.hardware.usb.UsbDevice v1_1 = 0;
        if (p13 != null) {
            java.util.Iterator v4_0 = ((Iterable) v0_2).iterator();
            while (v4_0.hasNext()) {
                android.hardware.usb.UsbDevice v5_1 = v4_0.next();
                if (kotlin.jvm.internal.Intrinsics.areEqual(((android.hardware.usb.UsbDevice) v5_1).getDeviceName(), p13)) {
                }
                android.hardware.usb.UsbDevice v5_2 = ((android.hardware.usb.UsbDevice) v5_1);
                if (v5_2 != null) {
                    return v5_2;
                }
            }
            v5_1 = 0;
        }
        java.util.Iterator v4_1 = ((Iterable) v0_2).iterator();
        while (v4_1.hasNext()) {
            int v8_3;
            android.hardware.usb.UsbDevice v5_4 = v4_1.next();
            if (((android.hardware.usb.UsbDevice) v5_4).getVendorId() != 1356) {
                v8_3 = 0;
            } else {
                v8_3 = 1;
            }
            if (v8_3 != 0) {
            }
            android.hardware.usb.UsbDevice v5_5 = ((android.hardware.usb.UsbDevice) v5_4);
            if (v5_5 == null) {
                java.util.Iterator v4_2 = ((Iterable) v0_2).iterator();
                while (v4_2.hasNext()) {
                    int v8_6;
                    android.hardware.usb.UsbDevice v5_7 = v4_2.next();
                    int v8_5 = ((android.hardware.usb.UsbDevice) v5_7);
                    kotlin.jvm.internal.Intrinsics.checkNotNull(v8_5);
                    if (this.findPreferredPtpInterface(v8_5) == null) {
                        v8_6 = 0;
                    } else {
                        v8_6 = 1;
                    }
                    if (v8_6 != 0) {
                        v1_1 = v5_7;
                    }
                    v5_5 = ((android.hardware.usb.UsbDevice) v1_1);
                }
            }
            return v5_5;
        }
        v5_4 = 0;
    }

    public final kotlinx.coroutines.flow.StateFlow getDetectedDevices()
    {
        return this.detectedDevices;
    }

    public final kotlinx.coroutines.flow.StateFlow getExposure()
    {
        return this.exposure;
    }

    public final kotlinx.coroutines.flow.StateFlow getLiveFrame()
    {
        return this.liveFrame;
    }

    public final kotlinx.coroutines.flow.SharedFlow getPhysicalShutterEvents()
    {
        return this.physicalShutterEvents;
    }

    public final boolean hasPermission(android.hardware.usb.UsbDevice p2)
    {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(p2, "device");
        return this.usbManager.hasPermission(p2);
    }

    public final kotlinx.coroutines.flow.StateFlow isStreaming()
    {
        return this.isStreaming;
    }

    public final Object openAndConnect-BWLJW6A(android.hardware.usb.UsbDevice p11, kotlinx.coroutines.CoroutineScope p12, kotlin.jvm.functions.Function1 p13, kotlin.coroutines.Continuation p14)
    {
        com.example.camera.SonyUsbPtpController$openAndConnect$1 v0_2;
        if (!(p14 instanceof com.example.camera.SonyUsbPtpController$openAndConnect$1)) {
            v0_2 = new com.example.camera.SonyUsbPtpController$openAndConnect$1(this, p14);
        } else {
            v0_2 = ((com.example.camera.SonyUsbPtpController$openAndConnect$1) p14);
            if ((((com.example.camera.SonyUsbPtpController$openAndConnect$1) p14).label & -2147483648) == 0) {
            } else {
                ((com.example.camera.SonyUsbPtpController$openAndConnect$1) p14).label = (((com.example.camera.SonyUsbPtpController$openAndConnect$1) p14).label - -2147483648);
            }
        }
        Object v11_3;
        Object v1_2 = v0_2.result;
        Object v2_0 = kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED();
        switch (v0_2.label) {
            case 0:
                kotlin.ResultKt.throwOnFailure(v1_2);
                kotlin.jvm.functions.Function2 v4_2 = ((kotlin.jvm.functions.Function2) new com.example.camera.SonyUsbPtpController$openAndConnect$2(this, p11, p13, p12, 0));
                v0_2.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(p11);
                v0_2.L$1 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(p12);
                v0_2.L$2 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(p13);
                v0_2.label = 1;
                v11_3 = kotlinx.coroutines.BuildersKt.withContext(((kotlin.coroutines.CoroutineContext) kotlinx.coroutines.Dispatchers.getIO()), v4_2, v0_2);
                if (v11_3 != v2_0) {
                } else {
                    return v2_0;
                }
            case 1:
                p12 = ((kotlinx.coroutines.CoroutineScope) v0_2.L$1);
                kotlin.ResultKt.throwOnFailure(v1_2);
                v11_3 = v1_2;
                break;
            default:
                String v8 = p12;
                throw new IllegalStateException("call to \'resume\' before \'invoke\' with coroutine");
        }
        return ((kotlin.Result) v11_3).unbox-impl();
    }

    public final void registerReceiver(kotlin.jvm.functions.Function2 p5, kotlin.jvm.functions.Function1 p6)
    {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(p5, "onPermission");
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(p6, "onDetached");
        this.onPermissionCallback = p5;
        this.onDetachedCallback = p6;
        if (!this.receiverRegistered) {
            android.content.IntentFilter v0_4 = new android.content.IntentFilter();
            int v1_0 = v0_4;
            v1_0.addAction("com.aistudio.alphabooth.USB_PERMISSION");
            v1_0.addAction("android.hardware.usb.action.USB_DEVICE_ATTACHED");
            v1_0.addAction("android.hardware.usb.action.USB_DEVICE_DETACHED");
            androidx.core.content.ContextCompat.registerReceiver(this.context, ((android.content.BroadcastReceiver) this.usbReceiver), v0_4, 4);
            this.receiverRegistered = 1;
        }
        this.scanDevices();
        return;
    }

    public final void requestPermission(android.hardware.usb.UsbDevice p5)
    {
        int v0_2;
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(p5, "device");
        if (android.os.Build$VERSION.SDK_INT < 31) {
            v0_2 = 0;
        } else {
            v0_2 = 33554432;
        }
        android.content.Intent v1_1 = new android.content.Intent("com.aistudio.alphabooth.USB_PERMISSION").setPackage(this.context.getPackageName());
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v1_1, "setPackage(...)");
        this.usbManager.requestPermission(p5, android.app.PendingIntent.getBroadcast(this.context, 0, v1_1, v0_2));
        return;
    }

    public final void restartLiveView(kotlinx.coroutines.CoroutineScope p14, kotlin.jvm.functions.Function1 p15)
    {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(p14, "scope");
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(p15, "onLog");
        if (this.connection != null) {
            if (this.isSonySdioActive) {
                this._exposure.setValue(com.example.data.model.CameraExposureInfo.copy$default(((com.example.data.model.CameraExposureInfo) this._exposure.getValue()), 0, 0, 0, 0, 0, 0, 0, "Menyambungkan ulang Live View...", 127, 0));
                this.startLiveviewPolling(p14, p15);
            } else {
                kotlinx.coroutines.BuildersKt.launch$default(p14, ((kotlin.coroutines.CoroutineContext) kotlinx.coroutines.Dispatchers.getIO()), 0, ((kotlin.jvm.functions.Function2) new com.example.camera.SonyUsbPtpController$restartLiveView$1(this, p15, p14, 0)), 2, 0);
            }
            return;
        } else {
            return;
        }
    }

    public final java.util.List scanDevices()
    {
        int v1_8 = this.usbManager.getDeviceList().values();
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v1_8, "<get-values>(...)");
        int v1_2 = ((Iterable) v1_8);
        java.util.Comparator v3_2 = ((java.util.Collection) new java.util.ArrayList(kotlin.collections.CollectionsKt.collectionSizeOrDefault(v1_2, 10)));
        java.util.Iterator v6 = v1_2.iterator();
        while (v6.hasNext()) {
            int v12_0;
            android.hardware.usb.UsbDevice v8_1 = ((android.hardware.usb.UsbDevice) v6.next());
            kotlin.jvm.internal.Intrinsics.checkNotNull(v8_1);
            android.hardware.usb.UsbInterface v10 = this.findPreferredPtpInterface(v8_1);
            if (v10 != null) {
                v12_0 = v10;
            } else {
                if (v8_1.getInterfaceCount() <= 0) {
                    v12_0 = 0;
                } else {
                    v12_0 = v8_1.getInterface(0);
                }
            }
            int v13;
            if (v12_0 == 0) {
                v13 = v8_1.getDeviceClass();
            } else {
                v13 = v12_0.getInterfaceClass();
            }
            int v21;
            if (v10 == null) {
                v21 = 0;
            } else {
                v21 = 1;
            }
            int v20;
            if (v8_1.getVendorId() != 1356) {
                v20 = 0;
            } else {
                v20 = 1;
            }
            String v25 = this.buildEndpointSummary(v12_0);
            String v15_1 = v8_1.getDeviceName();
            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v15_1, "getDeviceName(...)");
            int v16 = v8_1.getVendorId();
            int v17 = v8_1.getProductId();
            String v18 = v8_1.getManufacturerName();
            if (v18 == null) {
                if (v20 == 0) {
                    v18 = "Perangkat USB";
                } else {
                    v18 = "Sony";
                }
            }
            String v19 = v8_1.getProductName();
            if (v19 == null) {
                v19 = "Kamera USB";
            }
            int v1_1;
            int v26;
            boolean v11_4 = this.usbManager.hasPermission(v8_1);
            if (v12_0 == 0) {
                v26 = v1_2;
                v1_1 = 0;
            } else {
                v26 = v1_2;
                v1_1 = v12_0.getInterfaceSubclass();
            }
            String v24 = this.describeUsbClass(v13, v1_1);
            com.example.data.model.UsbCameraDeviceInfo v14_0 = new com.example.data.model.UsbCameraDeviceInfo(v15_1, v16, v17, v18, v19, v20, v21, v11_4, v13, v24, v25);
            v3_2.add(v14_0);
            v1_2 = v26;
        }
        int v1_7 = kotlin.collections.CollectionsKt.sortedWith(((Iterable) ((java.util.List) v3_2)), ((java.util.Comparator) new com.example.camera.SonyUsbPtpController$scanDevices$$inlined$sortedByDescending$1()));
        this._detectedDevices.setValue(v1_7);
        return v1_7;
    }

    public final void unregisterReceiver()
    {
        if (this.receiverRegistered) {
            try {
                ((com.example.camera.SonyUsbPtpController) this).context.unregisterReceiver(((android.content.BroadcastReceiver) ((com.example.camera.SonyUsbPtpController) this).usbReceiver));
                kotlin.Result.constructor-impl(kotlin.Unit.INSTANCE);
            } catch (int v0_2) {
                kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_2));
            }
            this.receiverRegistered = 0;
        }
        return;
    }
}
