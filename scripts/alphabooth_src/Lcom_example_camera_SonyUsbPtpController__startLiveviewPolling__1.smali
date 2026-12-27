package com.example.camera;
final class SonyUsbPtpController$startLiveviewPolling$1 extends kotlin.coroutines.jvm.internal.SuspendLambda implements kotlin.jvm.functions.Function2 {
    final synthetic kotlin.jvm.functions.Function1 $onLog;
    int I$0;
    int I$1;
    int I$2;
    int I$3;
    long J$0;
    private synthetic Object L$0;
    Object L$1;
    Object L$2;
    Object L$3;
    Object L$4;
    int label;
    final synthetic com.example.camera.SonyUsbPtpController this$0;

    SonyUsbPtpController$startLiveviewPolling$1(com.example.camera.SonyUsbPtpController p2, kotlin.jvm.functions.Function1 p3, kotlin.coroutines.Continuation p4)
    {
        this.this$0 = p2;
        this.$onLog = p3;
        super(2, p4);
        return;
    }

    public final kotlin.coroutines.Continuation create(Object p4, kotlin.coroutines.Continuation p5)
    {
        kotlin.coroutines.Continuation v0_1 = new com.example.camera.SonyUsbPtpController$startLiveviewPolling$1(this.this$0, this.$onLog, p5);
        v0_1.L$0 = p4;
        return ((kotlin.coroutines.Continuation) v0_1);
    }

    public bridge synthetic Object invoke(Object p2, Object p3)
    {
        return this.invoke(((kotlinx.coroutines.CoroutineScope) p2), ((kotlin.coroutines.Continuation) p3));
    }

    public final Object invoke(kotlinx.coroutines.CoroutineScope p3, kotlin.coroutines.Continuation p4)
    {
        return ((com.example.camera.SonyUsbPtpController$startLiveviewPolling$1) this.create(p3, p4)).invokeSuspend(kotlin.Unit.INSTANCE);
    }

    public final Object invokeSuspend(Object p36)
    {
        try {
            kotlinx.coroutines.flow.MutableStateFlow v1_0;
            int v0_2;
            long v14_4;
            kotlinx.coroutines.flow.MutableStateFlow v1_13;
            int v13_1;
            int v10_1;
            Throwable v4_0;
            long v14_6;
            int v0_7;
            int v13_3;
            kotlinx.coroutines.flow.MutableStateFlow v1_7;
            int v5_1;
            int v0_23;
            int v0_24;
            long v11_0;
            int v6_1;
            int v10_0;
            long v19_0;
            int v7_8;
            long v9_0;
            long v8_0;
            int v3_14;
            Throwable v4_4;
            int v3_1;
            long v8_3;
            Throwable v4_5;
            int v3_2;
            int v0_3;
            Throwable v4_6;
            Throwable v12_0;
            kotlinx.coroutines.flow.MutableStateFlow v2_0;
            int v7_0;
            kotlinx.coroutines.flow.MutableStateFlow v1_14;
            v1_0 = this;
            v2_0 = ((kotlinx.coroutines.CoroutineScope) this.L$0);
            v0_3 = kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED();
            Throwable v4_1 = 0;
            int v6_0 = 1;
            switch (this.label) {
                case 0:
                    kotlin.ResultKt.throwOnFailure(p36);
                    com.example.camera.SonyUsbPtpController.access$get_isStreaming$p(this.this$0).setValue(kotlin.coroutines.jvm.internal.Boxing.boxBoolean(1));
                    com.example.camera.SonyUsbPtpController.access$get_exposure$p(this.this$0).setValue(com.example.data.model.CameraExposureInfo.copy$default(((com.example.data.model.CameraExposureInfo) com.example.camera.SonyUsbPtpController.access$get_exposure$p(this.this$0).getValue()), 0, 0, 0, 0, 0, 0, 0, "Meminta frame Live View dari Sony A7...", 127, 0));
                    int v7_7 = android.os.SystemClock.elapsedRealtime();
                    v10_0 = -1;
                    long v11_7 = new kotlin.jvm.internal.Ref$BooleanRef();
                    v11_7.element = 1;
                    v7_0 = 0;
                    v8_0 = v7_7;
                    v12_0 = this;
                    v13_3 = v11_7;
                    v11_0 = 0;
                    v3_2 = v2_0;
                    v2_0 = p36;
                    if (!kotlinx.coroutines.JobKt.isActive(v12_0.getContext())) {
                        com.example.camera.SonyUsbPtpController.access$get_isStreaming$p(v12_0.this$0).setValue(kotlin.coroutines.jvm.internal.Boxing.boxBoolean(0));
                        return kotlin.Unit.INSTANCE;
                    } else {
                        if (!com.example.camera.SonyUsbPtpController.access$isCapturingPhoto$p(v12_0.this$0)) {
                            int v5_2 = v12_0.this$0;
                            v14_6 = com.example.camera.SonyUsbPtpController.access$getIoMutex$p(v12_0.this$0);
                            int v6_3 = ((kotlin.coroutines.Continuation) v12_0);
                            v12_0.L$0 = v3_2;
                            v12_0.L$1 = v13_3;
                            v12_0.L$2 = v14_6;
                            v12_0.L$3 = v5_2;
                            v12_0.I$0 = v11_0;
                            v12_0.J$0 = v8_0;
                            v12_0.I$1 = v7_0;
                            v12_0.I$2 = v10_0;
                            v12_0.label = 2;
                            if (v14_6.lock(0, v6_3) != v0_3) {
                                long v33_0 = v8_0;
                                v8_0 = v7_0;
                                v7_0 = v10_0;
                                v9_0 = v33_0;
                                v19_0 = v5_2;
                                v5_1 = 0;
                                v4_5 = v3_2;
                                v3_1 = v0_3;
                                try {
                                    int v0_22;
                                    if (!com.example.camera.SonyUsbPtpController.access$isCapturingPhoto$p(v19_0)) {
                                        try {
                                            if (!v13_3.element) {
                                                int v0_21 = com.example.camera.SonyUsbPtpController.sendCommandAndReceive$default(v19_0, 4105, new int[] {-16382, -16382}), 1800, 0, 8, 0);
                                                int v0_19 = kotlin.Result.constructor-impl(v0_21);
                                            } else {
                                                try {
                                                    int v0 = v4_5;
                                                    int v20_1 = com.example.camera.SonyUsbPtpController.sendCommandAndReceive$default(v19_0, 4104, new int[] {-16382, -16382}), 1000, 0, 8, 0);
                                                    int v0_13 = kotlin.Result.constructor-impl(v20_1);
                                                } catch (int v0_14) {
                                                    v0_13 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_14));
                                                }
                                                if (kotlin.Result.isFailure-impl(v0_13)) {
                                                    v0_13 = 0;
                                                }
                                                int v0_16 = ((com.example.camera.SonyUsbPtpController$PtpResult) v0_13);
                                                if ((v0_16 != 0) && (v0_16.getResponseCode() != 8197)) {
                                                } else {
                                                    v13_3.element = 0;
                                                }
                                            }
                                        } catch (int v0_17) {
                                            v0_19 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v0_17));
                                        }
                                        v0_22 = kotlin.Result.box-impl(v0_19);
                                    } else {
                                        v0_22 = 0;
                                    }
                                } catch (int v0_20) {
                                    v14_6.unlock(v5_1);
                                    throw v0_20;
                                }
                                try {
                                    kotlinx.coroutines.flow.MutableStateFlow v1_10;
                                    v14_6.unlock(v5_1);
                                } catch (int v0_1) {
                                    int v3 = v7_0;
                                    long v8 = v9_0;
                                    try {
                                        throw v0_1;
                                    } catch (int v0_4) {
                                    }
                                } catch (int v0_4) {
                                    v3 = v7_0;
                                    v8 = v9_0;
                                }
                                if (v0_22 == 0) {
                                    v1_10 = 0;
                                } else {
                                    try {
                                        kotlinx.coroutines.flow.MutableStateFlow v1_11 = v0_22.unbox-impl();
                                    } catch (int v0_1) {
                                        int v7 = v8_0;
                                        int v10 = v11_0;
                                    } catch (int v0_4) {
                                        v7 = v8_0;
                                        v10 = v11_0;
                                    }
                                    if (kotlin.Result.isFailure-impl(v1_11)) {
                                        v1_11 = 0;
                                    }
                                    v1_10 = ((com.example.camera.SonyUsbPtpController$PtpResult) v1_11);
                                }
                                if (v0_22 != 0) {
                                    v14_4 = v1_10;
                                    p36 = v2_0;
                                    if ((v14_4 != 0) && (v14_4.getResponseCode() == 8193)) {
                                        kotlinx.coroutines.flow.MutableStateFlow v2_5;
                                        if (v14_4.getData().length != 0) {
                                            v2_5 = 0;
                                        } else {
                                            v2_5 = 1;
                                        }
                                        if (v2_5 == null) {
                                            kotlinx.coroutines.flow.MutableStateFlow v2_11 = com.example.camera.SonyUsbPtpController.access$extractEmbeddedJpeg(v12_0.this$0, v14_4.getData());
                                            if (v2_11 != null) {
                                                int v5_12;
                                                if (v2_11.length != 0) {
                                                    v5_12 = 0;
                                                } else {
                                                    v5_12 = 1;
                                                }
                                                if (v5_12 == 0) {
                                                    kotlinx.coroutines.flow.MutableStateFlow v1_29 = android.graphics.BitmapFactory.decodeByteArray(v2_11, 0, v2_11.length);
                                                    if (v1_29 == null) {
                                                        kotlinx.coroutines.flow.MutableStateFlow v17 = v2_11;
                                                        v1_14 = p36;
                                                        v2_0 = v4_5;
                                                        v4_4 = v13_3;
                                                        v13_1 = v0_22;
                                                        v0_3 = v3_1;
                                                        v3_14 = v7_0;
                                                        v7_0 = v8_0;
                                                        v8_0 = v9_0;
                                                        v10_1 = v11_0;
                                                        v11_0 = v14_4;
                                                        try {
                                                            int v5_28 = ((kotlin.coroutines.Continuation) v12_0);
                                                            v12_0.L$0 = v2_0;
                                                            v12_0.L$1 = v4_4;
                                                            v12_0.L$2 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v13_1);
                                                            v12_0.L$3 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v11_0);
                                                            v6_1 = 0;
                                                            v12_0.L$4 = 0;
                                                            v12_0.I$0 = v10_1;
                                                            v12_0.J$0 = v8_0;
                                                            v12_0.I$1 = v7_0;
                                                            v12_0.I$2 = v3_14;
                                                            v12_0.label = 8;
                                                        } catch (int v0_1) {
                                                            Throwable v4 = v2_0;
                                                        } catch (int v0_4) {
                                                            v4 = v2_0;
                                                        }
                                                        if (kotlinx.coroutines.DelayKt.delay(25, v5_28) != v0_3) {
                                                            long v33_1 = v2_0;
                                                            v2_0 = v1_14;
                                                            v1_0 = v10_1;
                                                            v10_0 = v3_14;
                                                            v3_2 = v33_1;
                                                            v13_3 = v4_4;
                                                            v4_6 = v12_0;
                                                            v11_0 = v1_0;
                                                            v12_0 = v4_6;
                                                            v4_1 = v6_1;
                                                            v6_0 = 1;
                                                        } else {
                                                            return v0_3;
                                                        }
                                                    } else {
                                                        try {
                                                            com.example.camera.SonyUsbPtpController.access$get_liveFrame$p(v12_0.this$0).setValue(v1_29);
                                                            v7_0 = (v11_0 + 1);
                                                            try {
                                                                long v19_5 = android.os.SystemClock.elapsedRealtime();
                                                            } catch (int v0_1) {
                                                                v3 = -1;
                                                                v10 = v7_0;
                                                            } catch (int v0_4) {
                                                                v3 = -1;
                                                                v10 = v7_0;
                                                            }
                                                            if ((v19_5 - v9_0) < 1000) {
                                                                StringBuilder v15_12;
                                                                long v21_5 = v1_29;
                                                                if (((CharSequence) ((com.example.data.model.CameraExposureInfo) com.example.camera.SonyUsbPtpController.access$get_exposure$p(v12_0.this$0).getValue()).getLiveViewHint()).length() <= 0) {
                                                                    v15_12 = 0;
                                                                } else {
                                                                    v15_12 = 1;
                                                                }
                                                                if (v15_12 != null) {
                                                                    com.example.camera.SonyUsbPtpController.access$get_exposure$p(v12_0.this$0).setValue(com.example.data.model.CameraExposureInfo.copy$default(((com.example.data.model.CameraExposureInfo) com.example.camera.SonyUsbPtpController.access$get_exposure$p(v12_0.this$0).getValue()), 0, 0, 0, 0, 0, 0, new StringBuilder().append(v21_5.getWidth()).append("\u00d7").append(v21_5.getHeight()).toString(), "", 63, 0));
                                                                }
                                                                v1_14 = p36;
                                                                v2_0 = v4_5;
                                                                v8_0 = v9_0;
                                                                v4_4 = v13_3;
                                                                v11_0 = v14_4;
                                                                v13_1 = v0_22;
                                                                v0_3 = v3_1;
                                                                v3_14 = -1;
                                                                v10_1 = v7_0;
                                                                v7_0 = 0;
                                                            } else {
                                                                long v21_6 = v1_29;
                                                                kotlinx.coroutines.flow.MutableStateFlow v1_42 = ((int) ((((long) v7_0) * 1000) / (v19_5 - v9_0)));
                                                                kotlinx.coroutines.flow.MutableStateFlow v2_22 = com.example.camera.SonyUsbPtpController.access$get_exposure$p(v12_0.this$0);
                                                                v2_22.setValue(com.example.data.model.CameraExposureInfo.copy$default(((com.example.data.model.CameraExposureInfo) com.example.camera.SonyUsbPtpController.access$get_exposure$p(v12_0.this$0).getValue()), 0, 0, 0, 0, 0, v1_42, new StringBuilder().append(v21_6.getWidth()).append("\u00d7").append(v21_6.getHeight()).toString(), "", 31, 0));
                                                                v10_1 = 0;
                                                                v2_0 = v4_5;
                                                                v8_0 = v19_5;
                                                                v4_4 = v13_3;
                                                                v11_0 = v14_4;
                                                                v1_14 = p36;
                                                                v13_1 = v0_22;
                                                                v0_3 = v3_1;
                                                                v7_0 = 0;
                                                                v3_14 = -1;
                                                            }
                                                        } catch (int v0_1) {
                                                            v7 = 0;
                                                            v8 = v9_0;
                                                        } catch (int v0_4) {
                                                            v7 = 0;
                                                            v8 = v9_0;
                                                        }
                                                    }
                                                }
                                            }
                                            kotlinx.coroutines.flow.MutableStateFlow v17_1 = v2_11;
                                            kotlinx.coroutines.flow.MutableStateFlow v2_12 = (v8_0 + 1);
                                            try {
                                                if ((v2_12 == 5) || ((v2_12 % 25) == 0)) {
                                                    int v27_1 = new StringBuilder().append("Frame diterima (").append(v14_4.getData().length).append("B) namun marker JPEG tidak ditemukan.").toString();
                                                    int v6_32 = v27_1;
                                                    com.example.camera.SonyUsbPtpController.access$get_exposure$p(v12_0.this$0).setValue(com.example.data.model.CameraExposureInfo.copy$default(((com.example.data.model.CameraExposureInfo) com.example.camera.SonyUsbPtpController.access$get_exposure$p(v12_0.this$0).getValue()), 0, 0, 0, 0, 0, 0, 0, v27_1, 127, 0));
                                                    v12_0.$onLog.invoke(v6_32);
                                                }
                                            } catch (int v0_1) {
                                                v8 = v9_0;
                                                v7 = v2_12;
                                            } catch (int v0_4) {
                                                v8 = v9_0;
                                                v7 = v2_12;
                                            }
                                            kotlinx.coroutines.flow.MutableStateFlow v1_26 = ((kotlin.coroutines.Continuation) v12_0);
                                            v12_0.L$0 = v4_5;
                                            v12_0.L$1 = v13_3;
                                            v12_0.L$2 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v0_22);
                                            v12_0.L$3 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v14_4);
                                            v12_0.L$4 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v17_1);
                                            v12_0.I$0 = v11_0;
                                            v12_0.J$0 = v9_0;
                                            v12_0.I$1 = v2_12;
                                            v12_0.I$2 = v7_0;
                                            v12_0.label = 4;
                                            if (kotlinx.coroutines.DelayKt.delay(50, v1_26) != v3_1) {
                                                v1_7 = v2_12;
                                                v2_0 = v4_5;
                                                v8_0 = v9_0;
                                                v10_1 = v11_0;
                                                v4_4 = v13_3;
                                                v13_1 = v0_22;
                                                v0_7 = p36;
                                                v1_14 = v0_7;
                                                v0_3 = v3_1;
                                                v3_14 = v7_0;
                                                v7_0 = v1_7;
                                                v11_0 = v14_4;
                                            } else {
                                                return v3_1;
                                            }
                                        }
                                    }
                                    if ((v14_4 == 0) || (v14_4.getResponseCode() != 8217)) {
                                        kotlinx.coroutines.flow.MutableStateFlow v2_7;
                                        v1_14 = (v8_0 + 1);
                                        if (v14_4 == 0) {
                                            v2_7 = -1;
                                        } else {
                                            v2_7 = v14_4.getResponseCode();
                                        }
                                        if ((v2_7 == v7_0) || ((v1_14 != 3) && ((v1_14 % 20) != 0))) {
                                            int v5_6 = v7_0;
                                        } else {
                                            int v6_12;
                                            v5_6 = v2_7;
                                            if (v14_4 == 0) {
                                                int v6_9;
                                                int v6_8 = kotlin.Result.exceptionOrNull-impl(v0_22.unbox-impl());
                                                if (v6_8 == 0) {
                                                    v6_9 = "timeout";
                                                } else {
                                                    v6_9 = v6_8.getMessage();
                                                    if (v6_9 == 0) {
                                                    }
                                                }
                                                v6_12 = new StringBuilder().append("Live View menunggu respons (").append(v6_9).append(").").toString();
                                            } else {
                                                int v6_15 = Integer.toString(v2_7, kotlin.text.CharsKt.checkRadix(16));
                                                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v6_15, "toString(...)");
                                                int v6_16 = v6_15.toUpperCase(java.util.Locale.ROOT);
                                                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(v6_16, "toUpperCase(...)");
                                                v6_12 = new StringBuilder().append("Live View respons 0x").append(v6_16).append(". Pastikan layar kamera aktif & mode Foto (bukan Playback).").toString();
                                            }
                                            int v27_0 = v6_12;
                                            long v8_6 = v27_0;
                                            com.example.camera.SonyUsbPtpController.access$get_exposure$p(v12_0.this$0).setValue(com.example.data.model.CameraExposureInfo.copy$default(((com.example.data.model.CameraExposureInfo) com.example.camera.SonyUsbPtpController.access$get_exposure$p(v12_0.this$0).getValue()), 0, 0, 0, 0, 0, 0, 0, v27_0, 127, 0));
                                            v12_0.$onLog.invoke(v8_6);
                                        }
                                        if (v1_14 < 15) {
                                            int v6_24 = ((kotlin.coroutines.Continuation) v12_0);
                                            v12_0.L$0 = v4_5;
                                            v12_0.L$1 = v13_3;
                                            v12_0.L$2 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v0_22);
                                            v12_0.L$3 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v14_4);
                                            v12_0.I$0 = v11_0;
                                            v12_0.J$0 = v9_0;
                                            v12_0.I$1 = v1_14;
                                            v12_0.I$2 = v5_6;
                                            v12_0.I$3 = v2_7;
                                            v12_0.label = 7;
                                            if (kotlinx.coroutines.DelayKt.delay(70, v6_24) != v3_1) {
                                                v8_3 = v1_14;
                                                v2_0 = v4_5;
                                                v7_8 = v5_6;
                                                v4_4 = v13_3;
                                                v13_1 = v0_22;
                                                v0_23 = p36;
                                                v1_14 = v0_23;
                                                v0_3 = v3_1;
                                                v3_14 = v7_8;
                                                v7_0 = v8_3;
                                                v8_0 = v9_0;
                                                v10_1 = v11_0;
                                                v11_0 = v14_4;
                                            } else {
                                                return v3_1;
                                            }
                                        } else {
                                            int v6_27 = com.example.camera.SonyUsbPtpController.access$getConnection$p(v12_0.this$0);
                                            if (v6_27 != 0) {
                                                int v7_28 = v12_0.this$0;
                                                StringBuilder v15_10 = com.example.camera.SonyUsbPtpController.access$getEpIn$p(v7_28);
                                                if (v15_10 != null) {
                                                    com.example.camera.SonyUsbPtpController.access$clearEndpointHalt(v7_28, v6_27, v15_10);
                                                }
                                            }
                                            int v6_29 = ((kotlin.coroutines.Continuation) v12_0);
                                            v12_0.L$0 = v4_5;
                                            v12_0.L$1 = v13_3;
                                            v12_0.L$2 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v0_22);
                                            v12_0.L$3 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v14_4);
                                            v12_0.I$0 = v11_0;
                                            v12_0.J$0 = v9_0;
                                            v12_0.I$1 = v1_14;
                                            v12_0.I$2 = v5_6;
                                            v12_0.I$3 = v2_7;
                                            v12_0.label = 6;
                                            if (kotlinx.coroutines.DelayKt.delay(250, v6_29) != v3_1) {
                                                v1_14 = v2_7;
                                                v2_0 = v4_5;
                                                v7_8 = v5_6;
                                                v4_4 = v13_3;
                                                v13_1 = v0_22;
                                                v0_24 = p36;
                                                v1_14 = v0_24;
                                                v0_3 = v3_1;
                                                v3_14 = v7_8;
                                                v8_0 = v9_0;
                                                v10_1 = v11_0;
                                                v11_0 = v14_4;
                                                v7_0 = 0;
                                            } else {
                                                return v3_1;
                                            }
                                        }
                                    } else {
                                        kotlinx.coroutines.flow.MutableStateFlow v2_9 = ((kotlin.coroutines.Continuation) v12_0);
                                        v12_0.L$0 = v4_5;
                                        v12_0.L$1 = v13_3;
                                        v12_0.L$2 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v0_22);
                                        v12_0.L$3 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v14_4);
                                        v12_0.I$0 = v11_0;
                                        v12_0.J$0 = v9_0;
                                        v12_0.I$1 = v8_0;
                                        v12_0.I$2 = v7_0;
                                        v12_0.label = 5;
                                        if (kotlinx.coroutines.DelayKt.delay(110, v2_9) != v3_1) {
                                            v1_0 = v0_22;
                                            v2_0 = v4_5;
                                            v0_2 = p36;
                                            v4_4 = v13_3;
                                            v13_1 = v1_0;
                                            v1_14 = v0_2;
                                            v0_3 = v3_1;
                                            v3_14 = v7_0;
                                            v7_0 = v8_0;
                                            v8_0 = v9_0;
                                            v10_1 = v11_0;
                                            v11_0 = v14_4;
                                        } else {
                                            return v3_1;
                                        }
                                    }
                                } else {
                                    int v6_37 = ((kotlin.coroutines.Continuation) v12_0);
                                    v12_0.L$0 = v4_5;
                                    v12_0.L$1 = v13_3;
                                    v12_0.L$2 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v0_22);
                                    v12_0.L$3 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v1_10);
                                    v12_0.I$0 = v11_0;
                                    v12_0.J$0 = v9_0;
                                    v12_0.I$1 = v8_0;
                                    v12_0.I$2 = v7_0;
                                    v12_0.label = 3;
                                    if (kotlinx.coroutines.DelayKt.delay(60, v6_37) != v3_1) {
                                        kotlinx.coroutines.flow.MutableStateFlow v1_2 = v12_0;
                                        v12_0 = v0_22;
                                        v0_3 = v3_1;
                                        v3_2 = v4_5;
                                        v4_0 = v1_2;
                                        v10_0 = v7_0;
                                        v7_0 = v8_0;
                                        v8_0 = v9_0;
                                        v1_0 = v11_0;
                                        v11_0 = v1_0;
                                        v12_0 = v4_0;
                                        v4_1 = 0;
                                        v6_0 = 1;
                                    } else {
                                        return v3_1;
                                    }
                                }
                            } else {
                                return v0_3;
                            }
                        } else {
                            long v14_1 = ((kotlin.coroutines.Continuation) v12_0);
                            v12_0.L$0 = v3_2;
                            v12_0.L$1 = v13_3;
                            v12_0.L$2 = v4_1;
                            v12_0.L$3 = v4_1;
                            v12_0.I$0 = v11_0;
                            v12_0.J$0 = v8_0;
                            v12_0.I$1 = v7_0;
                            v12_0.I$2 = v10_0;
                            v12_0.label = v6_0;
                            if (kotlinx.coroutines.DelayKt.delay(80, v14_1) != v0_3) {
                                v4_1 = 0;
                            } else {
                                return v0_3;
                            }
                        }
                    }
                case 1:
                    int v3_6 = this.I$2;
                    v7_0 = this.I$1;
                    v8_0 = this.J$0;
                    int v10_4 = this.I$0;
                    v13_3 = ((kotlin.jvm.internal.Ref$BooleanRef) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p36);
                    v12_0 = this;
                    v11_0 = v10_4;
                    v10_0 = v3_6;
                    v3_2 = v2_0;
                    v2_0 = p36;
                    break;
                case 2:
                    v7_0 = this.I$2;
                    v8_0 = this.I$1;
                    v9_0 = this.J$0;
                    v11_0 = this.I$0;
                    Throwable v12_5 = ((com.example.camera.SonyUsbPtpController) this.L$3);
                    v14_6 = ((kotlinx.coroutines.sync.Mutex) this.L$2);
                    StringBuilder v15_2 = ((kotlin.jvm.internal.Ref$BooleanRef) this.L$1);
                    try {
                        kotlin.ResultKt.throwOnFailure(p36);
                        v4_5 = v2_0;
                        v19_0 = v12_5;
                        v5_1 = 0;
                        v13_3 = v15_2;
                        v2_0 = p36;
                        v12_0 = this;
                        v3_1 = v0_3;
                    } catch (int v0_1) {
                        v12_0 = this;
                        v3 = v7_0;
                        v8 = v9_0;
                        int v13 = v15_2;
                    } catch (int v0_4) {
                        v12_0 = this;
                        v3 = v7_0;
                        v8 = v9_0;
                        v13 = v15_2;
                    }
                    break;
                case 3:
                    int v3_4 = this.I$2;
                    v7_0 = this.I$1;
                    v8_0 = this.J$0;
                    int v10_3 = this.I$0;
                    Throwable v12 = ((kotlin.Result) this.L$2);
                    v13_3 = ((kotlin.jvm.internal.Ref$BooleanRef) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p36);
                    v4_0 = this;
                    v1_0 = v10_3;
                    v10_0 = v3_4;
                    v3_2 = v2_0;
                    v2_0 = p36;
                    break;
                case 4:
                    int v3_3 = this.I$2;
                    int v7_1 = this.I$1;
                    v8_0 = this.J$0;
                    v10_1 = this.I$0;
                    Throwable v12_2 = ((com.example.camera.SonyUsbPtpController$PtpResult) this.L$3);
                    v13_1 = ((kotlin.Result) this.L$2);
                    long v14_3 = ((kotlin.jvm.internal.Ref$BooleanRef) this.L$1);
                    try {
                        kotlin.ResultKt.throwOnFailure(p36);
                        v4_4 = v14_3;
                        v14_4 = v12_2;
                        v12_0 = this;
                        v1_7 = v7_1;
                        v7_0 = v3_3;
                        v3_1 = v0_3;
                        v0_7 = p36;
                    } catch (int v0_1) {
                        v12_0 = v1_7;
                        v13 = v14_4;
                    } catch (int v0_4) {
                        v12_0 = v1_7;
                        v13 = v14_4;
                    }
                    break;
                case 5:
                    int v3_16 = this.I$2;
                    int v7_35 = this.I$1;
                    long v8_8 = this.J$0;
                    int v10_6 = this.I$0;
                    long v11_11 = ((com.example.camera.SonyUsbPtpController$PtpResult) this.L$3);
                    Throwable v12_14 = ((kotlin.Result) this.L$2);
                    v13_3 = ((kotlin.jvm.internal.Ref$BooleanRef) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p36);
                    v12_0 = this;
                    v1_0 = v12_14;
                    v14_4 = v11_11;
                    v11_0 = v10_6;
                    v9_0 = v8_8;
                    v8_0 = v7_35;
                    v7_0 = v3_16;
                    v3_1 = v0_3;
                    v0_2 = p36;
                    break;
                case 6:
                    int v3_13 = this.I$3;
                    v7_8 = this.I$2;
                    v9_0 = this.J$0;
                    v11_0 = this.I$0;
                    Throwable v12_12 = ((com.example.camera.SonyUsbPtpController$PtpResult) this.L$3);
                    v13_1 = ((kotlin.Result) this.L$2);
                    long v14_14 = ((kotlin.jvm.internal.Ref$BooleanRef) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p36);
                    v4_4 = v14_14;
                    v14_4 = v12_12;
                    v12_0 = this;
                    v1_13 = v3_13;
                    v3_1 = v0_3;
                    v0_24 = p36;
                    break;
                case 7:
                    int v3_12 = this.I$3;
                    v7_8 = this.I$2;
                    v8_3 = this.I$1;
                    v9_0 = this.J$0;
                    v11_0 = this.I$0;
                    Throwable v12_10 = ((com.example.camera.SonyUsbPtpController$PtpResult) this.L$3);
                    v13_1 = ((kotlin.Result) this.L$2);
                    long v14_12 = ((kotlin.jvm.internal.Ref$BooleanRef) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p36);
                    v4_4 = v14_12;
                    v14_4 = v12_10;
                    v12_0 = this;
                    v1_13 = v3_12;
                    v3_1 = v0_3;
                    v0_23 = p36;
                    break;
                case 8:
                    int v3_0 = this.I$2;
                    v7_0 = this.I$1;
                    v8_0 = this.J$0;
                    int v10_2 = this.I$0;
                    v12 = ((kotlin.Result) this.L$2);
                    v13_3 = ((kotlin.jvm.internal.Ref$BooleanRef) this.L$1);
                    kotlin.ResultKt.throwOnFailure(p36);
                    v6_1 = 0;
                    v4_6 = this;
                    v1_0 = v10_2;
                    v10_0 = v3_0;
                    v3_2 = v2_0;
                    v2_0 = p36;
                    break;
                default:
                    throw new IllegalStateException("call to \'resume\' before \'invoke\' with coroutine");
            }
        } catch (int v0_1) {
            v12_0 = v1_0;
            kotlinx.coroutines.flow.MutableStateFlow v2 = p36;
        } catch (int v0_4) {
            v12_0 = v1_0;
            v2 = p36;
        } catch (int v0_1) {
            v12_0 = v1_13;
            v3 = v7_8;
            v8 = v9_0;
            v13 = v14_4;
        } catch (int v0_4) {
            v12_0 = v1_13;
            v3 = v7_8;
            v8 = v9_0;
            v13 = v14_4;
        } catch (int v0_1) {
            v3 = v10_0;
        } catch (int v0_4) {
            v3 = v10_0;
        } catch (int v0_1) {
            v3 = v7_0;
            v8 = v9_0;
        } catch (int v0_4) {
            v3 = v7_0;
            v8 = v9_0;
        } catch (int v0_1) {
            v7 = v1_14;
            v8 = v9_0;
        } catch (int v0_4) {
            v7 = v1_14;
            v8 = v9_0;
        }
        com.example.camera.SonyUsbPtpController.access$get_isStreaming$p(v12_0.this$0).setValue(kotlin.coroutines.jvm.internal.Boxing.boxBoolean(0));
        throw v0_4;
    }
}
