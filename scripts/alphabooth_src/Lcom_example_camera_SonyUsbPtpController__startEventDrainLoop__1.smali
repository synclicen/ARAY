package com.example.camera;
final class SonyUsbPtpController$startEventDrainLoop$1 extends kotlin.coroutines.jvm.internal.SuspendLambda implements kotlin.jvm.functions.Function2 {
    final synthetic android.hardware.usb.UsbDeviceConnection $conn;
    final synthetic android.hardware.usb.UsbEndpoint $intEp;
    int I$0;
    private synthetic Object L$0;
    Object L$1;
    int label;
    final synthetic com.example.camera.SonyUsbPtpController this$0;

    SonyUsbPtpController$startEventDrainLoop$1(android.hardware.usb.UsbEndpoint p2, com.example.camera.SonyUsbPtpController p3, android.hardware.usb.UsbDeviceConnection p4, kotlin.coroutines.Continuation p5)
    {
        this.$intEp = p2;
        this.this$0 = p3;
        this.$conn = p4;
        super(2, p5);
        return;
    }

    public final kotlin.coroutines.Continuation create(Object p5, kotlin.coroutines.Continuation p6)
    {
        kotlin.coroutines.Continuation v0_1 = new com.example.camera.SonyUsbPtpController$startEventDrainLoop$1(this.$intEp, this.this$0, this.$conn, p6);
        v0_1.L$0 = p5;
        return ((kotlin.coroutines.Continuation) v0_1);
    }

    public bridge synthetic Object invoke(Object p2, Object p3)
    {
        return this.invoke(((kotlinx.coroutines.CoroutineScope) p2), ((kotlin.coroutines.Continuation) p3));
    }

    public final Object invoke(kotlinx.coroutines.CoroutineScope p3, kotlin.coroutines.Continuation p4)
    {
        return ((com.example.camera.SonyUsbPtpController$startEventDrainLoop$1) this.create(p3, p4)).invokeSuspend(kotlin.Unit.INSTANCE);
    }

    public final Object invokeSuspend(Object p14)
    {
        boolean v4_0;
        int v2_0;
        com.example.camera.SonyUsbPtpController$startEventDrainLoop$1 v3_0;
        com.example.camera.SonyUsbPtpController$startEventDrainLoop$1 v3_1;
        kotlinx.coroutines.CoroutineScope v0_1 = ((kotlinx.coroutines.CoroutineScope) this.L$0);
        kotlin.Unit v1_2 = kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED();
        switch (this.label) {
            case 0:
                kotlin.ResultKt.throwOnFailure(p14);
                int v2_5 = new byte[kotlin.ranges.RangesKt.coerceAtLeast(this.$intEp.getMaxPacketSize(), 64)];
                v3_1 = v2_5;
                v2_0 = this;
                if ((!kotlinx.coroutines.JobKt.isActive(v2_0.getContext())) || (com.example.camera.SonyUsbPtpController.access$getConnection$p(v2_0.this$0) != v2_0.$conn)) {
                    return kotlin.Unit.INSTANCE;
                } else {
                    try {
                        long v6 = v0_1;
                        boolean v4_7 = kotlin.Result.constructor-impl(kotlin.coroutines.jvm.internal.Boxing.boxInt(v2_0.$conn.bulkTransfer(v2_0.$intEp, v3_1, v3_1.length, 250)));
                    } catch (boolean v4_8) {
                        v4_7 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v4_8));
                    }
                    Object v5_7 = kotlin.coroutines.jvm.internal.Boxing.boxInt(-1);
                    if (kotlin.Result.isFailure-impl(v4_7)) {
                        v4_7 = v5_7;
                    }
                    boolean v4_11 = ((Number) v4_7).intValue();
                    if (v4_11 >= 8) {
                        Object v5_11 = java.nio.ByteBuffer.wrap(v3_1, 0, Math.min(v4_11, 12)).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                        int v8_3 = v5_11.getInt();
                        int v9_2 = (v5_11.getShort() & 65535);
                        int v10_1 = (65535 & v5_11.getShort());
                        if ((v9_2 == 4) && ((v8_3 >= 12) && ((v10_1 == 49665) || (v10_1 == 16386)))) {
                            com.example.camera.SonyUsbPtpController.access$setObjectAddedFlag$p(v2_0.this$0, 1);
                            if (!com.example.camera.SonyUsbPtpController.access$isCapturingPhoto$p(v2_0.this$0)) {
                                com.example.camera.SonyUsbPtpController.access$get_physicalShutterEvents$p(v2_0.this$0).tryEmit(kotlin.Unit.INSTANCE);
                            }
                        }
                    }
                    Object v5_1 = ((kotlin.coroutines.Continuation) v2_0);
                    v2_0.L$0 = v0_1;
                    v2_0.L$1 = v3_1;
                    v2_0.I$0 = v4_11;
                    v2_0.label = 1;
                    if (kotlinx.coroutines.DelayKt.delay(60, v5_1) != v1_2) {
                        v3_0 = v2_0;
                        v4_0 = v3_1;
                    } else {
                        return v1_2;
                    }
                }
            case 1:
                com.example.camera.SonyUsbPtpController$startEventDrainLoop$1 v3_4 = ((byte[]) this.L$1);
                kotlin.ResultKt.throwOnFailure(p14);
                v4_0 = v3_4;
                v3_0 = this;
                break;
            default:
                throw new IllegalStateException("call to \'resume\' before \'invoke\' with coroutine");
        }
        v2_0 = v3_0;
        v3_1 = v4_0;
    }
}
