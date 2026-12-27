package com.example.camera;
final class SonyUsbPtpController$downloadPendingPhysicalPhoto$2 extends kotlin.coroutines.jvm.internal.SuspendLambda implements kotlin.jvm.functions.Function2 {
    final synthetic kotlin.jvm.functions.Function1 $onLog;
    private synthetic Object L$0;
    Object L$1;
    int label;
    final synthetic com.example.camera.SonyUsbPtpController this$0;

    SonyUsbPtpController$downloadPendingPhysicalPhoto$2(com.example.camera.SonyUsbPtpController p2, kotlin.jvm.functions.Function1 p3, kotlin.coroutines.Continuation p4)
    {
        this.this$0 = p2;
        this.$onLog = p3;
        super(2, p4);
        return;
    }

    public final kotlin.coroutines.Continuation create(Object p4, kotlin.coroutines.Continuation p5)
    {
        kotlin.coroutines.Continuation v0_1 = new com.example.camera.SonyUsbPtpController$downloadPendingPhysicalPhoto$2(this.this$0, this.$onLog, p5);
        v0_1.L$0 = p4;
        return ((kotlin.coroutines.Continuation) v0_1);
    }

    public bridge synthetic Object invoke(Object p2, Object p3)
    {
        return this.invoke(((kotlinx.coroutines.CoroutineScope) p2), ((kotlin.coroutines.Continuation) p3));
    }

    public final Object invoke(kotlinx.coroutines.CoroutineScope p3, kotlin.coroutines.Continuation p4)
    {
        return ((com.example.camera.SonyUsbPtpController$downloadPendingPhysicalPhoto$2) this.create(p3, p4)).invokeSuspend(kotlin.Unit.INSTANCE);
    }

    public final Object invokeSuspend(Object p11)
    {
        try {
            Object v2_0;
            kotlinx.coroutines.CoroutineScope v0_1 = ((kotlinx.coroutines.CoroutineScope) this.L$0);
            int v1_0 = kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED();
            switch (this.label) {
                case 0:
                    kotlin.ResultKt.throwOnFailure(p11);
                    com.example.camera.SonyUsbPtpController.access$setCapturingPhoto$p(this.this$0, 1);
                    com.example.camera.SonyUsbPtpController.access$setObjectAddedFlag$p(this.this$0, 0);
                    Object v2_3 = this.this$0;
                    kotlin.jvm.functions.Function1 v5 = this.$onLog;
                    kotlinx.coroutines.CoroutineScope v6 = v0_1;
                    if ((com.example.camera.SonyUsbPtpController.access$getConnection$p(v2_3) == null) || (!com.example.camera.SonyUsbPtpController.access$isSonySdioActive$p(v2_3))) {
                        throw new IllegalStateException("Kamera Sony USB belum siap menerima foto.");
                    } else {
                        v5.invoke("Mengambil foto asli dari tombol shutter fisik Sony A7...");
                        this.L$0 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v0_1);
                        this.L$1 = kotlin.coroutines.jvm.internal.SpillingKt.nullOutSpilledVariable(v6);
                        this.label = 1;
                        v2_0 = com.example.camera.SonyUsbPtpController.access$pollSonyCapturedObject(v2_3, 15000, v5, this);
                        if (v2_0 != v1_0) {
                            int v1_3 = kotlin.Result.constructor-impl(((byte[]) v2_0));
                        } else {
                            return v1_0;
                        }
                    }
                case 1:
                    kotlin.ResultKt.throwOnFailure(p11);
                    v2_0 = p11;
                    break;
                default:
                    throw new IllegalStateException("call to \'resume\' before \'invoke\' with coroutine");
            }
        } catch (int v1_6) {
            com.example.camera.SonyUsbPtpController.access$setCapturingPhoto$p(this.this$0, 0);
            throw v1_6;
        } catch (int v1_4) {
            v1_3 = kotlin.Result.constructor-impl(kotlin.ResultKt.createFailure(v1_4));
        }
        com.example.camera.SonyUsbPtpController.access$setCapturingPhoto$p(this.this$0, 0);
        return kotlin.Result.box-impl(v1_3);
    }
}
