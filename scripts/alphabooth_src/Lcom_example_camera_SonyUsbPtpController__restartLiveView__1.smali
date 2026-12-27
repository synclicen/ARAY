package com.example.camera;
final class SonyUsbPtpController$restartLiveView$1 extends kotlin.coroutines.jvm.internal.SuspendLambda implements kotlin.jvm.functions.Function2 {
    final synthetic kotlin.jvm.functions.Function1 $onLog;
    final synthetic kotlinx.coroutines.CoroutineScope $scope;
    int label;
    final synthetic com.example.camera.SonyUsbPtpController this$0;

    SonyUsbPtpController$restartLiveView$1(com.example.camera.SonyUsbPtpController p2, kotlin.jvm.functions.Function1 p3, kotlinx.coroutines.CoroutineScope p4, kotlin.coroutines.Continuation p5)
    {
        this.this$0 = p2;
        this.$onLog = p3;
        this.$scope = p4;
        super(2, p5);
        return;
    }

    public final kotlin.coroutines.Continuation create(Object p5, kotlin.coroutines.Continuation p6)
    {
        return ((kotlin.coroutines.Continuation) new com.example.camera.SonyUsbPtpController$restartLiveView$1(this.this$0, this.$onLog, this.$scope, p6));
    }

    public bridge synthetic Object invoke(Object p2, Object p3)
    {
        return this.invoke(((kotlinx.coroutines.CoroutineScope) p2), ((kotlin.coroutines.Continuation) p3));
    }

    public final Object invoke(kotlinx.coroutines.CoroutineScope p3, kotlin.coroutines.Continuation p4)
    {
        return ((com.example.camera.SonyUsbPtpController$restartLiveView$1) this.create(p3, p4)).invokeSuspend(kotlin.Unit.INSTANCE);
    }

    public final Object invokeSuspend(Object p15)
    {
        kotlin.Unit v1_0;
        boolean v0_0 = kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED();
        switch (this.label) {
            case 0:
                kotlin.ResultKt.throwOnFailure(p15);
                kotlin.Unit v1_8 = this.this$0;
                com.example.data.model.CameraExposureInfo v2_10 = this.$onLog;
                this.label = 1;
                v1_0 = com.example.camera.SonyUsbPtpController.access$initSonySdioHandshake(v1_8, v2_10, ((kotlin.coroutines.Continuation) this));
                if (v1_0 != v0_0) {
                } else {
                    return v0_0;
                }
            case 1:
                kotlin.ResultKt.throwOnFailure(p15);
                v1_0 = p15;
                break;
            default:
                throw new IllegalStateException("call to \'resume\' before \'invoke\' with coroutine");
        }
        boolean v0_1 = ((Boolean) v1_0).booleanValue();
        com.example.camera.SonyUsbPtpController.access$setSonySdioActive$p(this.this$0, v0_1);
        kotlin.Unit v1_4 = this.this$0;
        if (!v0_1) {
            kotlin.Unit v1_5 = com.example.camera.SonyUsbPtpController.access$get_exposure$p(v1_4);
            Object vtmp10 = com.example.camera.SonyUsbPtpController.access$get_exposure$p(this.this$0).getValue();
            v1_5.setValue(com.example.data.model.CameraExposureInfo.copy$default(((com.example.data.model.CameraExposureInfo) vtmp10), 0, 0, 0, 0, 0, 0, 0, "Handshake SDIO belum berhasil. Pastikan USB Connection = PC Remote & layar kamera aktif.", 127, 0));
        } else {
            com.example.camera.SonyUsbPtpController.access$get_exposure$p(v1_4).setValue(com.example.data.model.CameraExposureInfo.copy$default(((com.example.data.model.CameraExposureInfo) com.example.camera.SonyUsbPtpController.access$get_exposure$p(this.this$0).getValue()), 0, 0, 0, 0, 0, 0, 0, "Meminta frame Live View...", 127, 0));
            com.example.camera.SonyUsbPtpController.access$startEventDrainLoop(this.this$0, this.$scope);
            com.example.camera.SonyUsbPtpController.access$startLiveviewPolling(this.this$0, this.$scope, this.$onLog);
        }
        return kotlin.Unit.INSTANCE;
    }
}
