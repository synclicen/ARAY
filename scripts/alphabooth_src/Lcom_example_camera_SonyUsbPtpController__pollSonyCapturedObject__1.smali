package com.example.camera;
final class SonyUsbPtpController$pollSonyCapturedObject$1 extends kotlin.coroutines.jvm.internal.ContinuationImpl {
    long J$0;
    long J$1;
    Object L$0;
    Object L$1;
    Object L$2;
    Object L$3;
    int label;
    synthetic Object result;
    final synthetic com.example.camera.SonyUsbPtpController this$0;

    SonyUsbPtpController$pollSonyCapturedObject$1(com.example.camera.SonyUsbPtpController p1, kotlin.coroutines.Continuation p2)
    {
        this.this$0 = p1;
        super(p2);
        return;
    }

    public final Object invokeSuspend(Object p6)
    {
        this.result = p6;
        this.label = (this.label | -2147483648);
        return com.example.camera.SonyUsbPtpController.access$pollSonyCapturedObject(this.this$0, 0, 0, ((kotlin.coroutines.Continuation) this));
    }
}
