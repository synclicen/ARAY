package com.example.camera;
final class CameraConnectionManager$connectUsbInternal$1 extends kotlin.coroutines.jvm.internal.ContinuationImpl {
    Object L$0;
    int label;
    synthetic Object result;
    final synthetic com.example.camera.CameraConnectionManager this$0;

    CameraConnectionManager$connectUsbInternal$1(com.example.camera.CameraConnectionManager p1, kotlin.coroutines.Continuation p2)
    {
        this.this$0 = p1;
        super(p2);
        return;
    }

    public final Object invokeSuspend(Object p4)
    {
        this.result = p4;
        this.label = (this.label | -2147483648);
        return com.example.camera.CameraConnectionManager.access$connectUsbInternal(this.this$0, 0, ((kotlin.coroutines.Continuation) this));
    }
}
