package com.example.camera;
final class SonyUsbPtpController$disconnect$2 extends kotlin.coroutines.jvm.internal.SuspendLambda implements kotlin.jvm.functions.Function2 {
    final synthetic kotlin.jvm.functions.Function1 $onLog;
    int label;
    final synthetic com.example.camera.SonyUsbPtpController this$0;

    SonyUsbPtpController$disconnect$2(com.example.camera.SonyUsbPtpController p2, kotlin.jvm.functions.Function1 p3, kotlin.coroutines.Continuation p4)
    {
        this.this$0 = p2;
        this.$onLog = p3;
        super(2, p4);
        return;
    }

    public final kotlin.coroutines.Continuation create(Object p4, kotlin.coroutines.Continuation p5)
    {
        return ((kotlin.coroutines.Continuation) new com.example.camera.SonyUsbPtpController$disconnect$2(this.this$0, this.$onLog, p5));
    }

    public bridge synthetic Object invoke(Object p2, Object p3)
    {
        return this.invoke(((kotlinx.coroutines.CoroutineScope) p2), ((kotlin.coroutines.Continuation) p3));
    }

    public final Object invoke(kotlinx.coroutines.CoroutineScope p3, kotlin.coroutines.Continuation p4)
    {
        return ((com.example.camera.SonyUsbPtpController$disconnect$2) this.create(p3, p4)).invokeSuspend(kotlin.Unit.INSTANCE);
    }

    public final Object invokeSuspend(Object p3)
    {
        kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED();
        switch (this.label) {
            case 0:
                kotlin.ResultKt.throwOnFailure(p3);
                com.example.camera.SonyUsbPtpController.access$disconnectInternal(this.this$0);
                this.$onLog.invoke("Koneksi USB PTP diputus.");
                return kotlin.Unit.INSTANCE;
            default:
                throw new IllegalStateException("call to \'resume\' before \'invoke\' with coroutine");
        }
    }
}
