package com.example.camera;
final class SonyUsbPtpController$downloadPendingPhysicalPhoto$1 extends kotlin.coroutines.jvm.internal.ContinuationImpl {
    Object L$0;
    int label;
    synthetic Object result;
    final synthetic com.example.camera.SonyUsbPtpController this$0;

    SonyUsbPtpController$downloadPendingPhysicalPhoto$1(com.example.camera.SonyUsbPtpController p1, kotlin.coroutines.Continuation p2)
    {
        this.this$0 = p1;
        super(p2);
        return;
    }

    public final Object invokeSuspend(Object p4)
    {
        this.result = p4;
        this.label = (this.label | -2147483648);
        kotlin.Result v0_1 = this.this$0.downloadPendingPhysicalPhoto-gIAlu-s(0, ((kotlin.coroutines.Continuation) this));
        if (v0_1 != kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED()) {
            return kotlin.Result.box-impl(v0_1);
        } else {
            return v0_1;
        }
    }
}
