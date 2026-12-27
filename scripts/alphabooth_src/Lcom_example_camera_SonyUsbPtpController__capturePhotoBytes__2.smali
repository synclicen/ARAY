package com.example.camera;
final class SonyUsbPtpController$capturePhotoBytes$2 extends kotlin.coroutines.jvm.internal.SuspendLambda implements kotlin.jvm.functions.Function2 {
    final synthetic kotlin.jvm.functions.Function1 $onLog;
    int I$0;
    private synthetic Object L$0;
    Object L$1;
    Object L$2;
    Object L$3;
    Object L$4;
    Object L$5;
    Object L$6;
    Object L$7;
    boolean Z$0;
    int label;
    final synthetic com.example.camera.SonyUsbPtpController this$0;

    SonyUsbPtpController$capturePhotoBytes$2(com.example.camera.SonyUsbPtpController p2, kotlin.jvm.functions.Function1 p3, kotlin.coroutines.Continuation p4)
    {
        this.this$0 = p2;
        this.$onLog = p3;
        super(2, p4);
        return;
    }

    public final kotlin.coroutines.Continuation create(Object p4, kotlin.coroutines.Continuation p5)
    {
        kotlin.coroutines.Continuation v0_1 = new com.example.camera.SonyUsbPtpController$capturePhotoBytes$2(this.this$0, this.$onLog, p5);
        v0_1.L$0 = p4;
        return ((kotlin.coroutines.Continuation) v0_1);
    }

    public bridge synthetic Object invoke(Object p2, Object p3)
    {
        return this.invoke(((kotlinx.coroutines.CoroutineScope) p2), ((kotlin.coroutines.Continuation) p3));
    }

    public final Object invoke(kotlinx.coroutines.CoroutineScope p3, kotlin.coroutines.Continuation p4)
    {
        return ((com.example.camera.SonyUsbPtpController$capturePhotoBytes$2) this.create(p3, p4)).invokeSuspend(kotlin.Unit.INSTANCE);
    }

    public final Object invokeSuspend(Object p31)
    {
        try {
            kotlin.Result$Companion v14_10;
            kotlin.Result$Companion v9_17;
            int v8_2;
            kotlinx.coroutines.sync.Mutex v7_9;
            kotlin.Result$Companion v15_6;
            com.example.camera.SonyUsbPtpController$capturePhotoBytes$2 v13_1;
            kotlinx.coroutines.sync.Mutex v12_5;
            kotlin.Result$Companion v9_5;
            kotlinx.coroutines.sync.Mutex v7_11;
            IllegalStateException v0_37;
            kotlinx.coroutines.sync.Mutex v12_7;
            int v8_5;
            IllegalStateException v0_1;
            String v6_14;
            kotlin.Result$Companion v15_9;
            com.example.camera.SonyUsbPtpController$capturePhotoBytes$2 v13_4;
            Object v5_10;
            Object v4_5;
            kotlinx.coroutines.sync.Mutex v7_13;
            com.example.camera.SonyUsbPtpController$capturePhotoBytes$2 v13_13;
            String v6_1;
            IllegalStateException v0_12;
            Object v5_11;
            int v22_1;
            kotlin.Result$Companion v14_3;
            String v6_3;
            kotlinx.coroutines.sync.Mutex v12_11;
            kotlinx.coroutines.sync.Mutex v7_3;
            kotlin.Result$Companion v14_6;
            String v6_35;
            kotlin.Result$Companion v9_14;
            kotlinx.coroutines.sync.Mutex v12_1;
            kotlin.Result$Companion v15_3;
            String v6_36;
            kotlin.Result$Companion v9_15;
            com.example.camera.SonyUsbPtpController$capturePhotoBytes$2 v13_12;
            kotlin.Result$Companion v9_1;
            int v8_0;
            String v6_9;
            kotlinx.coroutines.CoroutineScope v2_1 = ((kotlinx.coroutines.CoroutineScope) this.L$0);
            String v3_8 = kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED();
            switch (this.label) {
                case 0:
                    kotlin.ResultKt.throwOnFailure(p31);
                    com.example.camera.SonyUsbPtpController.access$setCapturingPhoto$p(this.this$0, 1);
                    com.example.camera.SonyUsbPtpController.access$setObjectAddedFlag$p(this.this$0, 0);
                    v13_1 = this.this$0;
                    v0_12 = this.$onLog;
                    v9_14 = v2_1;
                    if (com.example.camera.SonyUsbPtpController.access$getConnection$p(v13_1) == null) {
                        throw new IllegalStateException("Kamera USB belum terhubung.");
                    } else {
                        if (!com.example.camera.SonyUsbPtpController.access$isSonySdioActive$p(v13_1)) {
                            v0_12.invoke("Memicu InitiateCapture PTP standar...");
                            Object v5_9 = com.example.camera.SonyUsbPtpController.access$getIoMutex$p(v13_1);
                            this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v2_1);
                            this.L$1 = v13_1;
                            this.L$2 = v0_12;
                            this.L$3 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v9_14);
                            this.L$4 = v5_9;
                            this.L$5 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(this);
                            this.label = 10;
                            if (v5_9.lock(0, this) != v3_8) {
                                v7_9 = v5_9;
                                v5_10 = v9_14;
                                v9_15 = 0;
                                v22_1 = v13_1;
                                Object v11_1 = com.example.camera.SonyUsbPtpController.sendCommandAndReceive$default(v22_1, 4110, new int[] {0, 0}), 4000, 0, 8, 0);
                                v13_13 = v22_1;
                                v7_9.unlock(v9_15);
                                if (v11_1.getResponseCode() != 8193) {
                                    String v3_2 = Integer.toString(v11_1.getResponseCode(), kotlin.text.CharsKt.checkRadix(16));
                                    kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v3_2, "toString(...)");
                                    String v3_3 = v3_2.toUpperCase(java.util.Locale.ROOT);
                                    kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v3_3, "toUpperCase(...)");
                                    throw new IllegalStateException(new StringBuilder().append("InitiateCapture ditolak (0x").append(v3_3).append("). Aktifkan mode PC Remote di Sony A7.").toString());
                                } else {
                                    this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v2_1);
                                    this.L$1 = v13_13;
                                    this.L$2 = v0_12;
                                    this.L$3 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v5_10);
                                    this.L$4 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v11_1);
                                    this.L$5 = 0;
                                    this.label = 11;
                                    if (kotlinx.coroutines.DelayKt.delay(1200, this) != v3_8) {
                                        v6_35 = v0_12;
                                        v4_5 = v11_1;
                                        v7_13 = com.example.camera.SonyUsbPtpController.access$getIoMutex$p(v13_13);
                                        this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v2_1);
                                        this.L$1 = v13_13;
                                        this.L$2 = v6_35;
                                        this.L$3 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v5_10);
                                        this.L$4 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v4_5);
                                        this.L$5 = v7_13;
                                        this.L$6 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(this);
                                        this.label = 12;
                                        if (v7_13.lock(0, this) != v3_8) {
                                            v12_11 = v5_10;
                                            v15_9 = v13_13;
                                            v13_12 = v6_35;
                                            v6_36 = 0;
                                            v9_17 = v4_5;
                                            int v8_8 = com.example.camera.SonyUsbPtpController.sendCommandAndReceive$default(v15_9, 4103, new int[] {-1, 14337, 0}), 5000, 0, 8, 0);
                                            v7_13.unlock(v6_36);
                                            IllegalStateException v0_22 = com.example.camera.SonyUsbPtpController.access$parseLastObjectHandle(v15_9, v8_8.getData());
                                            if (v0_22 == null) {
                                                throw new IllegalStateException("Foto baru tidak ditemukan di memori kamera.");
                                            } else {
                                                IllegalStateException v0_25 = v0_22.intValue();
                                                kotlinx.coroutines.sync.Mutex v7_15 = com.example.camera.SonyUsbPtpController.access$getIoMutex$p(v15_9);
                                                this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v2_1);
                                                this.L$1 = v15_9;
                                                this.L$2 = v13_12;
                                                this.L$3 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v12_11);
                                                this.L$4 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v9_17);
                                                this.L$5 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v8_8);
                                                this.L$6 = v7_15;
                                                this.L$7 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(this);
                                                this.I$0 = v0_25;
                                                this.label = 13;
                                                if (v7_15.lock(0, this) != v3_8) {
                                                    v14_10 = v15_9;
                                                    kotlin.Result$Companion v9 = v8_8;
                                                    v8_5 = v7_15;
                                                    v7_11 = 0;
                                                    v5_11 = v0_25;
                                                    Object v11_16 = com.example.camera.SonyUsbPtpController.sendCommandAndReceive$default(v14_10, 4105, new int[] {v5_11}), 15000, 0, 8, 0);
                                                    int v22_2;
                                                    v8_5.unlock(v7_11);
                                                    if (v11_16.getData().length != 0) {
                                                        v22_2 = 0;
                                                    } else {
                                                        v22_2 = 1;
                                                    }
                                                    if (v22_2 != 0) {
                                                        throw new IllegalStateException("Gagal membaca berkas JPEG via PTP.");
                                                    } else {
                                                        v13_12.invoke(new StringBuilder().append("Foto asli diterima (").append((v11_16.getData().length / 1024)).append(" KB).").toString());
                                                        v0_37 = v11_16.getData();
                                                        IllegalStateException v0_70 = kotlin.Result.constructor-impl(v0_37);
                                                    }
                                                } else {
                                                    return v3_8;
                                                }
                                            }
                                        } else {
                                            return v3_8;
                                        }
                                    } else {
                                        return v3_8;
                                    }
                                }
                            } else {
                                return v3_8;
                            }
                        } else {
                            v0_12.invoke("Memicu shutter Sony A7 (USB SDIO)...");
                            Object v5_16 = com.example.camera.SonyUsbPtpController.access$getIoMutex$p(v13_1);
                            this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v2_1);
                            this.L$1 = v13_1;
                            this.L$2 = v0_12;
                            this.L$3 = v9_14;
                            this.L$4 = v5_16;
                            this.L$5 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(this);
                            this.label = 1;
                            if (v5_16.lock(0, this) != v3_8) {
                                v14_6 = v5_16;
                                v12_7 = 0;
                                v7_3 = v13_1;
                                v13_1 = this;
                                v6_14 = v0_12;
                                v15_6 = v9_14;
                                try {
                                    IllegalStateException v0 = v15_6;
                                    com.example.camera.SonyUsbPtpController.access$sendControlCommand(v7_3, 53954, 1);
                                    kotlin.Result.constructor-impl(kotlin.Unit.INSTANCE);
                                    try {
                                        v0 = v15_6;
                                        com.example.camera.SonyUsbPtpController.access$sendControlCommand(v7_3, 53953, 1);
                                        kotlin.Result.constructor-impl(kotlin.Unit.INSTANCE);
                                    } catch (IllegalStateException v0_43) {
                                        kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_43));
                                    }
                                    this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v2_1);
                                    this.L$1 = v7_3;
                                    this.L$2 = v6_14;
                                    this.L$3 = v15_6;
                                    this.L$4 = v14_6;
                                    this.L$5 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v13_1);
                                    this.label = 2;
                                    kotlinx.coroutines.sync.Mutex v21_1 = v12_7;
                                    try {
                                        if (kotlinx.coroutines.DelayKt.delay(60, this) != v3_8) {
                                            v12_7 = v21_1;
                                            try {
                                                v0 = v15_6;
                                                com.example.camera.SonyUsbPtpController.access$sendControlCommand(v7_3, 53953, 2);
                                                IllegalStateException v0_50 = kotlin.Result.constructor-impl(kotlin.Unit.INSTANCE);
                                            } catch (IllegalStateException v0_51) {
                                                v0_50 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_51));
                                            }
                                            int v8_12;
                                            IllegalStateException v0_53 = kotlin.Result.isSuccess-impl(v0_50);
                                            if (v0_53 == null) {
                                                v8_12 = "S1 dilewati (mode fokus manual?), lanjut S2...";
                                            } else {
                                                v8_12 = "AF S1 ditekan...";
                                            }
                                            v6_14.invoke(v8_12);
                                            this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v2_1);
                                            this.L$1 = v7_3;
                                            this.L$2 = v6_14;
                                            this.L$3 = v15_6;
                                            this.L$4 = v14_6;
                                            this.L$5 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v13_1);
                                            this.Z$0 = v0_53;
                                            this.label = 3;
                                            if (kotlinx.coroutines.DelayKt.delay(350, this) != v3_8) {
                                                v6_9 = v0_53;
                                                v9_5 = v6_14;
                                                com.example.camera.SonyUsbPtpController.access$sendControlCommand(v7_3, 53954, 2);
                                                this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v2_1);
                                                this.L$1 = v7_3;
                                                this.L$2 = v9_5;
                                                this.L$3 = v15_6;
                                                this.L$4 = v14_6;
                                                this.L$5 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v13_1);
                                                this.Z$0 = v6_9;
                                                this.label = 4;
                                                if (kotlinx.coroutines.DelayKt.delay(220, this) != v3_8) {
                                                    v14_6.unlock(v12_7);
                                                    IllegalStateException v0_54 = com.example.camera.SonyUsbPtpController.access$getIoMutex$p(v7_3);
                                                    v6_3 = 0;
                                                    this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v2_1);
                                                    this.L$1 = v7_3;
                                                    this.L$2 = v9_5;
                                                    this.L$3 = v15_6;
                                                    this.L$4 = v0_54;
                                                    this.L$5 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(this);
                                                    this.label = 5;
                                                    if (v0_54.lock(0, this) != v3_8) {
                                                        v8_2 = this;
                                                        v12_5 = v0_54;
                                                        v14_3 = v9_5;
                                                        v13_4 = v15_6;
                                                        v15_3 = v7_3;
                                                        try {
                                                            v0 = v13_4;
                                                            com.example.camera.SonyUsbPtpController.access$sendControlCommand(v15_3, 53954, 1);
                                                            kotlin.Result.constructor-impl(kotlin.Unit.INSTANCE);
                                                        } catch (IllegalStateException v0_57) {
                                                            kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_57));
                                                        }
                                                        this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v2_1);
                                                        this.L$1 = v15_3;
                                                        this.L$2 = v14_3;
                                                        this.L$3 = v13_4;
                                                        this.L$4 = v12_5;
                                                        this.L$5 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v8_2);
                                                        this.label = 6;
                                                        if (kotlinx.coroutines.DelayKt.delay(40, this) != v3_8) {
                                                            try {
                                                                v0 = v13_4;
                                                                com.example.camera.SonyUsbPtpController.access$sendControlCommand(v15_3, 53953, 1);
                                                                kotlin.Result.constructor-impl(kotlin.Unit.INSTANCE);
                                                            } catch (IllegalStateException v0_64) {
                                                                kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_64));
                                                            }
                                                            v12_5.unlock(v6_3);
                                                            this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v2_1);
                                                            this.L$1 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v13_4);
                                                            this.L$2 = 0;
                                                            this.L$3 = 0;
                                                            this.L$4 = 0;
                                                            this.L$5 = 0;
                                                            this.label = 9;
                                                            v0_1 = com.example.camera.SonyUsbPtpController.access$pollSonyCapturedObject(v15_3, 20000, v14_3, this);
                                                            if (v0_1 != v3_8) {
                                                                v0_37 = ((byte[]) v0_1);
                                                            } else {
                                                                return v3_8;
                                                            }
                                                        } else {
                                                            return v3_8;
                                                        }
                                                    } else {
                                                        return v3_8;
                                                    }
                                                } else {
                                                    return v3_8;
                                                }
                                            } else {
                                                return v3_8;
                                            }
                                        } else {
                                            return v3_8;
                                        }
                                    } catch (IllegalStateException v0_7) {
                                        v12_7 = v21_1;
                                        v14_6.unlock(v12_7);
                                        throw v0_7;
                                    }
                                } catch (IllegalStateException v0_40) {
                                    kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_40));
                                } catch (IllegalStateException v0_7) {
                                }
                            } else {
                                return v3_8;
                            }
                        }
                    }
                case 1:
                    String v6_16 = ((com.example.camera.SonyUsbPtpController$capturePhotoBytes$2) this.L$5);
                    kotlinx.coroutines.sync.Mutex v7_7 = ((kotlinx.coroutines.sync.Mutex) this.L$4);
                    v9_14 = ((kotlinx.coroutines.CoroutineScope) this.L$3);
                    kotlinx.coroutines.sync.Mutex v12_10 = ((kotlin.jvm.functions.Function1) this.L$2);
                    com.example.camera.SonyUsbPtpController$capturePhotoBytes$2 v13_10 = ((com.example.camera.SonyUsbPtpController) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p31);
                    v14_6 = v7_7;
                    v7_3 = v13_10;
                    v13_1 = v6_16;
                    v6_14 = v12_10;
                    v12_7 = 0;
                    v15_6 = v9_14;
                    break;
                case 2:
                    v12_7 = 0;
                    v13_1 = ((com.example.camera.SonyUsbPtpController$capturePhotoBytes$2) this.L$5);
                    v14_6 = ((kotlinx.coroutines.sync.Mutex) this.L$4);
                    v15_6 = ((kotlinx.coroutines.CoroutineScope) this.L$3);
                    v6_14 = ((kotlin.jvm.functions.Function1) this.L$2);
                    v7_3 = ((com.example.camera.SonyUsbPtpController) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p31);
                    break;
                case 3:
                    v0 = 0;
                    kotlinx.coroutines.sync.Mutex v7_4 = this.Z$0;
                    v12_7 = 0;
                    v13_1 = ((com.example.camera.SonyUsbPtpController$capturePhotoBytes$2) this.L$5);
                    v14_6 = ((kotlinx.coroutines.sync.Mutex) this.L$4);
                    v15_6 = ((kotlinx.coroutines.CoroutineScope) this.L$3);
                    v9_5 = ((kotlin.jvm.functions.Function1) this.L$2);
                    String v6_8 = ((com.example.camera.SonyUsbPtpController) this.L$1);
                    try {
                        kotlin.ResultKt.throwOnFailure(p31);
                        v7_3 = v6_8;
                        v6_9 = v7_4;
                    } catch (IllegalStateException v0_7) {
                        v7_3 = v6_9;
                    }
                    break;
                case 4:
                    v0 = 0;
                    v12_7 = 0;
                    v14_6 = ((kotlinx.coroutines.sync.Mutex) this.L$4);
                    v15_6 = ((kotlinx.coroutines.CoroutineScope) this.L$3);
                    v9_5 = ((kotlin.jvm.functions.Function1) this.L$2);
                    v7_3 = ((com.example.camera.SonyUsbPtpController) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p31);
                    break;
                case 5:
                    String v6_5 = ((com.example.camera.SonyUsbPtpController$capturePhotoBytes$2) this.L$5);
                    v12_5 = ((kotlinx.coroutines.sync.Mutex) this.L$4);
                    v13_4 = ((kotlinx.coroutines.CoroutineScope) this.L$3);
                    v14_3 = ((kotlin.jvm.functions.Function1) this.L$2);
                    v15_3 = ((com.example.camera.SonyUsbPtpController) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p31);
                    v8_2 = v6_5;
                    v6_3 = 0;
                    Object v4 = 0;
                    break;
                case 6:
                    Object v5 = 0;
                    v6_3 = 0;
                    v12_5 = ((kotlinx.coroutines.sync.Mutex) this.L$4);
                    v13_4 = ((kotlinx.coroutines.CoroutineScope) this.L$3);
                    v14_3 = ((kotlin.jvm.functions.Function1) this.L$2);
                    v15_3 = ((com.example.camera.SonyUsbPtpController) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p31);
                    break;
                case 7:
                    String v6_2 = 0;
                    kotlin.Result$Companion v9_3 = ((com.example.camera.SonyUsbPtpController$capturePhotoBytes$2) this.L$5);
                    kotlinx.coroutines.sync.Mutex v12_3 = ((kotlinx.coroutines.sync.Mutex) this.L$4);
                    kotlin.Result$Companion v14_1 = ((Throwable) this.L$3);
                    kotlin.Result$Companion v15_1 = ((kotlinx.coroutines.CoroutineScope) this.L$2);
                    Object v4_1 = ((com.example.camera.SonyUsbPtpController) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p31);
                    Object v5_1 = v9_3;
                    v8_0 = 0;
                    v9_1 = v14_1;
                    v13_1 = v4_1;
                    try {
                        v0 = v15_1;
                        com.example.camera.SonyUsbPtpController.access$sendControlCommand(v13_1, 53954, 1);
                        kotlin.Result.constructor-impl(kotlin.Unit.INSTANCE);
                    } catch (IllegalStateException v0_72) {
                        kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_72));
                    }
                    this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v2_1);
                    this.L$1 = v13_1;
                    this.L$2 = v15_1;
                    this.L$3 = v9_1;
                    this.L$4 = v12_3;
                    this.L$5 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v5_1);
                    this.label = 8;
                    if (kotlinx.coroutines.DelayKt.delay(40, this) != v3_8) {
                        v4 = v6_2;
                        v6_1 = v12_3;
                        v12_1 = v15_1;
                        try {
                            v0 = v12_1;
                            com.example.camera.SonyUsbPtpController.access$sendControlCommand(v13_1, 53953, 1);
                            kotlin.Result.constructor-impl(kotlin.Unit.INSTANCE);
                        } catch (IllegalStateException v0_80) {
                            kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_80));
                        }
                        v6_1.unlock(v8_0);
                        throw v9_1;
                    } else {
                        return v3_8;
                    }
                case 8:
                    v4 = 0;
                    v6_1 = ((kotlinx.coroutines.sync.Mutex) this.L$4);
                    v8_0 = 0;
                    v9_1 = ((Throwable) this.L$3);
                    v12_1 = ((kotlinx.coroutines.CoroutineScope) this.L$2);
                    v13_1 = ((com.example.camera.SonyUsbPtpController) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p31);
                    break;
                case 9:
                    kotlin.ResultKt.throwOnFailure(p31);
                    v0_1 = p31;
                    break;
                case 10:
                    String v6_42 = ((kotlinx.coroutines.sync.Mutex) this.L$4);
                    int v8_25 = ((kotlinx.coroutines.CoroutineScope) this.L$3);
                    kotlinx.coroutines.sync.Mutex v12_17 = ((kotlin.jvm.functions.Function1) this.L$2);
                    com.example.camera.SonyUsbPtpController$capturePhotoBytes$2 v13_17 = ((com.example.camera.SonyUsbPtpController) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p31);
                    v9_15 = 0;
                    v7_9 = v6_42;
                    v5_10 = v8_25;
                    v0_12 = v12_17;
                    v22_1 = v13_17;
                    break;
                case 11:
                    v4_5 = ((com.example.camera.SonyUsbPtpController$PtpResult) this.L$4);
                    v5_10 = ((kotlinx.coroutines.CoroutineScope) this.L$3);
                    v6_35 = ((kotlin.jvm.functions.Function1) this.L$2);
                    kotlinx.coroutines.sync.Mutex v7_18 = ((com.example.camera.SonyUsbPtpController) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p31);
                    v13_13 = v7_18;
                    break;
                case 12:
                    v6_36 = 0;
                    v7_13 = ((kotlinx.coroutines.sync.Mutex) this.L$5);
                    int v8_10 = ((com.example.camera.SonyUsbPtpController$PtpResult) this.L$4);
                    kotlin.Result$Companion v9_19 = ((kotlinx.coroutines.CoroutineScope) this.L$3);
                    kotlinx.coroutines.sync.Mutex v12_13 = ((kotlin.jvm.functions.Function1) this.L$2);
                    com.example.camera.SonyUsbPtpController$capturePhotoBytes$2 v13_15 = ((com.example.camera.SonyUsbPtpController) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p31);
                    kotlin.Result$Companion v14 = 1;
                    v15_9 = v13_15;
                    v13_12 = v12_13;
                    v12_11 = v9_19;
                    v9_17 = v8_10;
                    break;
                case 13:
                    Object v4_2 = this.I$0;
                    kotlinx.coroutines.sync.Mutex v7_1 = ((kotlinx.coroutines.sync.Mutex) this.L$6);
                    int v8_4 = ((com.example.camera.SonyUsbPtpController$PtpResult) this.L$5);
                    v13_12 = ((kotlin.jvm.functions.Function1) this.L$2);
                    v14_10 = ((com.example.camera.SonyUsbPtpController) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p31);
                    v9 = v8_4;
                    v8_5 = v7_1;
                    v7_11 = 0;
                    v5_11 = v4_2;
                    break;
                default:
                    throw new IllegalStateException("call to \'resume\' before \'invoke\' with coroutine");
            }
        } catch (IllegalStateException v0_84) {
            com.example.camera.SonyUsbPtpController.access$setCapturingPhoto$p(this.this$0, 0);
            throw v0_84;
        } catch (IllegalStateException v0_38) {
            Object v5_23 = com.example.camera.SonyUsbPtpController.access$getIoMutex$p(v13_1);
            this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v2_1);
            this.L$1 = v13_1;
            this.L$2 = v9_14;
            this.L$3 = v0_38;
            this.L$4 = v5_23;
            this.L$5 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(this);
            this.label = 7;
            if (v5_23.lock(0, this) != v3_8) {
                v12_3 = v5_23;
                v5_1 = this;
                v6_2 = 0;
                v15_1 = v9_14;
                v9_1 = v0_38;
                v8_0 = 0;
            } else {
                return v3_8;
            }
        } catch (IllegalStateException v0_7) {
        } catch (IllegalStateException v0_82) {
            v0_70 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_82));
        } catch (IllegalStateException v0_66) {
            v12_5.unlock(v6_3);
            throw v0_66;
        } catch (IllegalStateException v0_74) {
            v6_1.unlock(v8_0);
            throw v0_74;
        } catch (IllegalStateException v0_38) {
            v13_1 = v7_3;
            v9_14 = v15_6;
        }
        com.example.camera.SonyUsbPtpController.access$setCapturingPhoto$p(this.this$0, 0);
        return kotlin.Result.box-impl(v0_70);
    }
}
