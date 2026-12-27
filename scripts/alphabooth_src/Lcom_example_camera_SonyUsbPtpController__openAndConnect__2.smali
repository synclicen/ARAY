package com.example.camera;
final class SonyUsbPtpController$openAndConnect$2 extends kotlin.coroutines.jvm.internal.SuspendLambda implements kotlin.jvm.functions.Function2 {
    final synthetic android.hardware.usb.UsbDevice $device;
    final synthetic kotlin.jvm.functions.Function1 $onLog;
    final synthetic kotlinx.coroutines.CoroutineScope $scope;
    private synthetic Object L$0;
    Object L$1;
    Object L$10;
    Object L$11;
    Object L$12;
    Object L$13;
    Object L$2;
    Object L$3;
    Object L$4;
    Object L$5;
    Object L$6;
    Object L$7;
    Object L$8;
    Object L$9;
    int label;
    final synthetic com.example.camera.SonyUsbPtpController this$0;

    public static synthetic CharSequence $r8$lambda$PNV8X-nK1L32EH-W93H6LE5dHlM(android.hardware.usb.UsbDevice p0, int p1)
    {
        return com.example.camera.SonyUsbPtpController$openAndConnect$2.invokeSuspend$lambda$0$0(p0, p1);
    }

    SonyUsbPtpController$openAndConnect$2(com.example.camera.SonyUsbPtpController p2, android.hardware.usb.UsbDevice p3, kotlin.jvm.functions.Function1 p4, kotlinx.coroutines.CoroutineScope p5, kotlin.coroutines.Continuation p6)
    {
        this.this$0 = p2;
        this.$device = p3;
        this.$onLog = p4;
        this.$scope = p5;
        super(2, p6);
        return;
    }

    private static final CharSequence invokeSuspend$lambda$0$0(android.hardware.usb.UsbDevice p7, int p8)
    {
        android.hardware.usb.UsbInterface v0 = p7.getInterface(p8);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v0, "getInterface(...)");
        CharSequence v1_0 = Integer.toString(v0.getInterfaceClass(), kotlin.text.CharsKt.checkRadix(16));
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v1_0, "toString(...)");
        return ((CharSequence) new StringBuilder().append("IF").append(p8).append(":0x").append(v1_0).append("/").append(v0.getInterfaceSubclass()).append("/").append(v0.getInterfaceProtocol()).append("(").append(v0.getEndpointCount()).append("ep)").toString());
    }

    public final kotlin.coroutines.Continuation create(Object p7, kotlin.coroutines.Continuation p8)
    {
        kotlin.coroutines.Continuation v0_1 = new com.example.camera.SonyUsbPtpController$openAndConnect$2(this.this$0, this.$device, this.$onLog, this.$scope, p8);
        v0_1.L$0 = p7;
        return ((kotlin.coroutines.Continuation) v0_1);
    }

    public bridge synthetic Object invoke(Object p2, Object p3)
    {
        return this.invoke(((kotlinx.coroutines.CoroutineScope) p2), ((kotlin.coroutines.Continuation) p3));
    }

    public final Object invoke(kotlinx.coroutines.CoroutineScope p3, kotlin.coroutines.Continuation p4)
    {
        return ((com.example.camera.SonyUsbPtpController$openAndConnect$2) this.create(p3, p4)).invokeSuspend(kotlin.Unit.INSTANCE);
    }

    public final Object invokeSuspend(Object p29)
    {
        try {
            int v11_7;
            boolean v16;
            int v3_3;
            int v6_0;
            int v5_6;
            int v24_0;
            android.hardware.usb.UsbEndpoint v12_5;
            boolean v8_0;
            boolean v4_0;
            int v1_3;
            int v10_5;
            int v15_2;
            int v1_1;
            java.util.Iterator v0_0;
            int v15_3;
            String v21_0;
            java.util.Iterator v0_54;
            int v5_0;
            String v2_0;
            int v14_2;
            int v10_8;
            int v3_0;
            android.hardware.usb.UsbEndpoint v12_6;
            int v6_10;
            String v2_2;
            int v13_0;
            boolean v4_9;
            v8_0 = ((kotlinx.coroutines.CoroutineScope) this.L$0);
            int v9_5 = kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED();
            switch (this.label) {
                case 0:
                    kotlin.ResultKt.throwOnFailure(p29);
                    int v3_1 = this.this$0;
                    int v15_0 = this.$device;
                    int v14_0 = this.$onLog;
                    v13_0 = this.$scope;
                    try {
                        android.hardware.usb.UsbEndpoint v12_0 = v8_0;
                        com.example.camera.SonyUsbPtpController.access$disconnectInternal(v3_1);
                        int v10_0 = kotlin.collections.CollectionsKt.joinToString$default(((Iterable) kotlin.ranges.RangesKt.until(0, v15_0.getInterfaceCount())), ((CharSequence) " | "), 0, 0, 0, 0, new com.example.camera.SonyUsbPtpController$openAndConnect$2$$ExternalSyntheticLambda0(v15_0), 30, 0);
                        java.util.Iterator v0_8 = v15_0.getProductName();
                    } catch (java.util.Iterator v0_21) {
                        java.util.Iterator v0_71 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_21));
                    }
                    if (v0_8 == null) {
                        v0_8 = "Kamera";
                    }
                    int v5_2 = Integer.toString(v15_0.getVendorId(), kotlin.text.CharsKt.checkRadix(16));
                    kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v5_2, "toString(...)");
                    int v6_3 = Integer.toString(v15_0.getProductId(), kotlin.text.CharsKt.checkRadix(16));
                    kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v6_3, "toString(...)");
                    v14_0.invoke(new StringBuilder().append("USB ").append(v0_8).append(" VID:0x").append(v5_2).append(" PID:0x").append(v6_3).append(" [").append(v10_0).append("]").toString());
                    int v6_4 = com.example.camera.SonyUsbPtpController.access$findPreferredPtpInterface(v3_1, v15_0);
                    if (v6_4 != 0) {
                        int v11_3 = 0;
                        boolean v4_10 = v6_4.getEndpointCount();
                        int v5_4 = 0;
                        java.util.Iterator v0_20 = 0;
                        v21_0 = v8_0;
                        v8_0 = 0;
                        while (v0_20 < v4_10) {
                            int v23_3 = v6_4.getEndpoint(v0_20);
                            if ((v23_3.getType() != 2) || (v23_3.getDirection() != 0)) {
                                if ((v23_3.getType() != 2) || (v23_3.getDirection() != 128)) {
                                    if ((v23_3.getType() == 3) && (v23_3.getDirection() == 128)) {
                                        v11_3 = v23_3;
                                    }
                                } else {
                                    v8_0 = v23_3;
                                }
                            } else {
                                v5_4 = v23_3;
                            }
                            v0_20++;
                        }
                        if ((v5_4 == 0) || (!v8_0)) {
                            int v23 = v10_0;
                            android.hardware.usb.UsbEndpoint v25 = v12_0;
                            throw new IllegalStateException("Endpoint bulk IN/OUT PTP tidak lengkap pada antarmuka kamera.");
                        } else {
                            java.util.Iterator v0_25 = com.example.camera.SonyUsbPtpController.access$getUsbManager$p(v3_1).openDevice(v15_0);
                            if (v0_25 == null) {
                                v23 = v10_0;
                                v25 = v12_0;
                                throw new IllegalStateException("Gagal membuka koneksi USB. Pastikan izin akses diberikan & kabel OTG mendukung data.");
                            } else {
                                boolean v4_11 = v0_25;
                                int v23_1 = v10_0;
                                if (!v4_11.claimInterface(v6_4, 1)) {
                                    int v24 = v11_3;
                                    v4_11.close();
                                    throw new IllegalStateException("Tidak dapat mengklaim antarmuka PTP. Tutup aplikasi kamera/MTP lain lalu coba lagi.");
                                } else {
                                    try {
                                        java.util.Iterator v0 = v12_0;
                                        kotlin.Result.constructor-impl(kotlin.coroutines.jvm.internal.Boxing.boxBoolean(v4_11.setInterface(v6_4)));
                                    } catch (java.util.Iterator v0_32) {
                                        kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_32));
                                    }
                                    com.example.camera.SonyUsbPtpController.access$setConnection$p(v3_1, v4_11);
                                    com.example.camera.SonyUsbPtpController.access$setUsbInterface$p(v3_1, v6_4);
                                    com.example.camera.SonyUsbPtpController.access$setEpOut$p(v3_1, v5_4);
                                    com.example.camera.SonyUsbPtpController.access$setEpIn$p(v3_1, v8_0);
                                    com.example.camera.SonyUsbPtpController.access$setEpInt$p(v3_1, v11_3);
                                    com.example.camera.SonyUsbPtpController.access$setActiveDevice$p(v3_1, v15_0);
                                    com.example.camera.SonyUsbPtpController.access$setTransactionId$p(v3_1, 1);
                                    java.util.Iterator v0_34 = v6_4.getId();
                                    v24_0 = v11_3;
                                    int v10_6 = Integer.toString(v5_4.getAddress(), kotlin.text.CharsKt.checkRadix(16));
                                    kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v10_6, "toString(...)");
                                    int v11_5 = v5_4.getMaxPacketSize();
                                    android.hardware.usb.UsbEndpoint v25_1 = v12_0;
                                    int v26_1 = v9_5;
                                    int v9_3 = Integer.toString(v8_0.getAddress(), kotlin.text.CharsKt.checkRadix(16));
                                    kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v9_3, "toString(...)");
                                    String v18_3 = v6_4;
                                    v14_0.invoke(new StringBuilder().append("Klaim IF").append(v0_34).append(" (OUT:0x").append(v10_6).append("/").append(v11_5).append("B, IN:0x").append(v9_3).append("/").append(v8_0.getMaxPacketSize()).append("B)").toString());
                                    com.example.camera.SonyUsbPtpController.access$clearEndpointHalt(v3_1, v4_11, v5_4);
                                    com.example.camera.SonyUsbPtpController.access$clearEndpointHalt(v3_1, v4_11, v8_0);
                                    if (v24_0 != 0) {
                                        com.example.camera.SonyUsbPtpController.access$clearEndpointHalt(v3_1, v4_11, v24_0);
                                    }
                                    this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v21_0);
                                    this.L$1 = v3_1;
                                    this.L$2 = v15_0;
                                    this.L$3 = v14_0;
                                    this.L$4 = v13_0;
                                    this.L$5 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v25_1);
                                    this.L$6 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v23_1);
                                    int v1_5 = v18_3;
                                    this.L$7 = v1_5;
                                    this.L$8 = v8_0;
                                    this.L$9 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v24_0);
                                    this.L$10 = v4_11;
                                    this.L$11 = v5_4;
                                    this.label = 1;
                                    v9_5 = v26_1;
                                    if (kotlinx.coroutines.DelayKt.delay(200, this) != v9_5) {
                                        v2_0 = v1_5;
                                        v0_0 = v3_1;
                                        v1_1 = v4_11;
                                        v3_0 = v5_4;
                                        v4_0 = v8_0;
                                        v10_8 = v23_1;
                                        v12_5 = v25_1;
                                        v6_0 = v14_0;
                                        v5_0 = v15_0;
                                        com.example.camera.SonyUsbPtpController.access$drainStaleBulkIn(v0_0, v1_1, v4_0);
                                        this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v21_0);
                                        this.L$1 = v0_0;
                                        this.L$2 = v5_0;
                                        this.L$3 = v6_0;
                                        this.L$4 = v13_0;
                                        this.L$5 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v12_5);
                                        this.L$6 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v10_8);
                                        this.L$7 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v2_0);
                                        this.L$8 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v4_0);
                                        this.L$9 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v24_0);
                                        this.L$10 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v1_1);
                                        this.L$11 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v3_0);
                                        this.label = 2;
                                        v8_0 = com.example.camera.SonyUsbPtpController.access$openSessionWithRecovery(v0_0, v1_1, v2_0, v3_0, v4_0, v5_0, v6_0, this);
                                        if (v8_0 != v9_5) {
                                            v15_3 = v5_0;
                                            v14_2 = v6_0;
                                            v11_7 = v10_8;
                                            v6_10 = v24_0;
                                            v5_6 = v1_1;
                                            v10_5 = v2_0;
                                            v2_2 = v3_0;
                                            v1_3 = v0_0;
                                            boolean v8_11 = ((String) v8_0);
                                            com.example.camera.SonyUsbPtpController.access$setSonySdioActive$p(v1_3, 0);
                                            v3_3 = "Menyiapkan aliran Live View...";
                                            if (v15_3.getVendorId() != 1356) {
                                                v16 = "Kamera PTP non-Sony terhubung (Live View SDIO hanya untuk Sony Alpha).";
                                                com.example.camera.SonyUsbPtpController v19 = v11_7;
                                                v12_6 = v8_11;
                                                java.util.Iterator v0_70 = v14_2;
                                                String v2_10 = v13_0;
                                                boolean v8_13 = new com.example.data.model.CameraExposureInfo(0, 0, 0, v12_6, 0, 0, 0, v16, 119, 0);
                                                int v9_7 = v16;
                                                com.example.camera.SonyUsbPtpController.access$get_exposure$p(v1_3).setValue(v8_13);
                                                if (!com.example.camera.SonyUsbPtpController.access$isSonySdioActive$p(v1_3)) {
                                                    v0_70.invoke(v9_7);
                                                } else {
                                                    com.example.camera.SonyUsbPtpController.access$startEventDrainLoop(v1_3, v2_10);
                                                    com.example.camera.SonyUsbPtpController.access$startLiveviewPolling(v1_3, v2_10, v0_70);
                                                }
                                                v0_71 = kotlin.Result.constructor-impl(v8_13);
                                            } else {
                                                this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v21_0);
                                                this.L$1 = v1_3;
                                                this.L$2 = v14_2;
                                                this.L$3 = v13_0;
                                                this.L$4 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v12_5);
                                                this.L$5 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v11_7);
                                                this.L$6 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v10_5);
                                                this.L$7 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v4_0);
                                                this.L$8 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v6_10);
                                                this.L$9 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v5_6);
                                                this.L$10 = v8_11;
                                                this.L$11 = "Menyiapkan aliran Live View...";
                                                this.L$12 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v2_2);
                                                this.L$13 = v1_3;
                                                this.label = 3;
                                                v0_54 = com.example.camera.SonyUsbPtpController.access$initSonySdioHandshake(v1_3, v14_2, this);
                                                if (v0_54 != v9_5) {
                                                    v15_2 = v1_3;
                                                    v4_9 = v8_11;
                                                    com.example.camera.SonyUsbPtpController.access$setSonySdioActive$p(v1_3, ((Boolean) v0_54).booleanValue());
                                                    if (com.example.camera.SonyUsbPtpController.access$isSonySdioActive$p(v15_2)) {
                                                        v16 = v3_3;
                                                        v19 = v11_7;
                                                        v1_3 = v15_2;
                                                        v12_6 = v4_9;
                                                    } else {
                                                        v16 = "Mode PTP standar aktif. Pastikan USB Connection = \'PC Remote\' & USB LUN = \'Single\' di Sony A7.";
                                                        v19 = v11_7;
                                                        v1_3 = v15_2;
                                                        v12_6 = v4_9;
                                                    }
                                                } else {
                                                    return v9_5;
                                                }
                                            }
                                        } else {
                                            return v9_5;
                                        }
                                    } else {
                                        return v9_5;
                                    }
                                }
                            }
                        }
                    } else {
                        java.util.Iterator v0_81;
                        java.util.Iterator v0_80 = ((Iterable) kotlin.ranges.RangesKt.until(0, v15_0.getInterfaceCount()));
                        if ((!(v0_80 instanceof java.util.Collection)) || (!((java.util.Collection) v0_80).isEmpty())) {
                            String v2_15 = v0_80.iterator();
                            while (v2_15.hasNext()) {
                                int v5_10;
                                if (v15_0.getInterface(((kotlin.collections.IntIterator) v2_15).nextInt()).getInterfaceClass() != 8) {
                                    v5_10 = 0;
                                } else {
                                    v5_10 = 1;
                                }
                                if (v5_10 != 0) {
                                    v0_81 = 1;
                                }
                            }
                            v0_81 = 0;
                        } else {
                            v0_81 = 0;
                        }
                        int v11_11;
                        int v1_11 = ((Iterable) kotlin.ranges.RangesKt.until(0, v15_0.getInterfaceCount()));
                        if ((!(v1_11 instanceof java.util.Collection)) || (!((java.util.Collection) v1_11).isEmpty())) {
                            int v3_17 = v1_11.iterator();
                            while (v3_17.hasNext()) {
                                int v9_9;
                                if (v15_0.getInterface(((kotlin.collections.IntIterator) v3_17).nextInt()).getInterfaceClass() != 14) {
                                    v9_9 = 0;
                                } else {
                                    v9_9 = 1;
                                }
                                if (v9_9 != 0) {
                                    v11_11 = 1;
                                }
                            }
                            v11_11 = 0;
                        } else {
                            v11_11 = 0;
                        }
                        int v1_12;
                        if (v0_81 != null) {
                            v1_12 = "Kamera Sony terdeteksi dalam mode Mass Storage (MSC), bukan PC Remote. Di kamera buka: Menu \u2192 Setup/Network \u2192 USB Connection \u2192 pilih \'PC Remote\', lalu cabut & colok ulang kabel.";
                        } else {
                            if (v11_11 == 0) {
                                v1_12 = new StringBuilder().append("Antarmuka PTP Still Image (Class 0x06) tidak ditemukan pada perangkat (").append(v10_0).append("). Pastikan USB Connection kamera diset ke \'PC Remote\'.").toString();
                            } else {
                                v1_12 = "Kamera Sony terdeteksi dalam mode USB Streaming (UVC Webcam), bukan PTP PC Remote. Ubah mode USB kamera ke \'PC Remote\'.";
                            }
                        }
                        throw new IllegalStateException(v1_12);
                    }
                case 1:
                    int v1_24 = ((android.hardware.usb.UsbEndpoint) this.L$11);
                    String v2_23 = ((android.hardware.usb.UsbDeviceConnection) this.L$10);
                    boolean v4_19 = ((android.hardware.usb.UsbEndpoint) this.L$9);
                    int v5_19 = ((android.hardware.usb.UsbEndpoint) this.L$8);
                    int v6_15 = ((android.hardware.usb.UsbInterface) this.L$7);
                    v10_8 = ((String) this.L$6);
                    v12_5 = ((kotlinx.coroutines.CoroutineScope) this.L$5);
                    v13_0 = ((kotlinx.coroutines.CoroutineScope) this.L$4);
                    int v14_7 = ((kotlin.jvm.functions.Function1) this.L$3);
                    int v15_10 = ((android.hardware.usb.UsbDevice) this.L$2);
                    int v3_20 = ((com.example.camera.SonyUsbPtpController) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p29);
                    v0_0 = v3_20;
                    v24_0 = v4_19;
                    v4_0 = v5_19;
                    v21_0 = v8_0;
                    v3_0 = v1_24;
                    v1_1 = v2_23;
                    v2_0 = v6_15;
                    v5_0 = v15_10;
                    v6_0 = v14_7;
                    break;
                case 2:
                    int v1_7 = ((android.hardware.usb.UsbEndpoint) this.L$11);
                    String v2_9 = ((android.hardware.usb.UsbDeviceConnection) this.L$10);
                    int v3_8 = ((android.hardware.usb.UsbEndpoint) this.L$9);
                    v4_0 = ((android.hardware.usb.UsbEndpoint) this.L$8);
                    int v5_8 = ((android.hardware.usb.UsbInterface) this.L$7);
                    int v6_12 = ((String) this.L$6);
                    v12_5 = ((kotlinx.coroutines.CoroutineScope) this.L$5);
                    v13_0 = ((kotlinx.coroutines.CoroutineScope) this.L$4);
                    v14_2 = ((kotlin.jvm.functions.Function1) this.L$3);
                    v15_3 = ((android.hardware.usb.UsbDevice) this.L$2);
                    int v10_13 = ((com.example.camera.SonyUsbPtpController) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p29);
                    v2_2 = v1_7;
                    v1_3 = v10_13;
                    v10_5 = v5_8;
                    v5_6 = v2_9;
                    v11_7 = v6_12;
                    v21_0 = v8_0;
                    v8_0 = p29;
                    v6_10 = v3_8;
                    break;
                case 3:
                    v1_3 = ((com.example.camera.SonyUsbPtpController) this.L$13);
                    v3_3 = ((String) this.L$11);
                    v4_9 = ((String) this.L$10);
                    int v6 = ((android.hardware.usb.UsbEndpoint) this.L$8);
                    v11_7 = ((String) this.L$5);
                    v13_0 = ((kotlinx.coroutines.CoroutineScope) this.L$3);
                    v14_2 = ((kotlin.jvm.functions.Function1) this.L$2);
                    v15_2 = ((com.example.camera.SonyUsbPtpController) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p29);
                    v0_54 = p29;
                    break;
                default:
                    throw new IllegalStateException("call to \'resume\' before \'invoke\' with coroutine");
            }
        } catch (java.util.Iterator v0_21) {
        }
        int v1_18 = this.this$0;
        String v2_21 = this.$onLog;
        int v3_18 = kotlin.Result.exceptionOrNull-impl(v0_71);
        if (v3_18 != 0) {
            com.example.camera.SonyUsbPtpController.access$disconnectInternal(v1_18);
            v2_21.invoke(new StringBuilder().append("Gagal USB PTP: ").append(v3_18.getMessage()).toString());
        }
        return kotlin.Result.box-impl(v0_71);
    }
}
