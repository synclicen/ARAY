package com.example.camera;
final class SonyUsbPtpController$initSonySdioHandshake$1 extends kotlin.coroutines.jvm.internal.ContinuationImpl {
    int I$0;
    int I$1;
    Object L$0;
    Object L$1;
    Object L$2;
    Object L$3;
    Object L$4;
    Object L$5;
    Object L$6;
    Object L$7;
    int label;
    synthetic Object result;
    final synthetic com.example.camera.SonyUsbPtpController this$0;

    SonyUsbPtpController$initSonySdioHandshake$1(com.example.camera.SonyUsbPtpController p1, kotlin.coroutines.Continuation p2)
    {
        this.this$0 = p1;
        super(p2);
        return;
    }

    public final Object invokeSuspend(Object p4)
    {
        this.result = p4;
        this.label = (this.label | -2147483648);
        return com.example.camera.SonyUsbPtpController.access$initSonySdioHandshake(this.this$0, 0, ((kotlin.coroutines.Continuation) this));
    }
}
