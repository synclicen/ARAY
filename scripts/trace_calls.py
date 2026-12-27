#!/usr/bin/env python3
"""Analisis presisi: ekstrak konteks 25 instruksi sebelum setiap invoke
sendCommandAndReceive / sendCommandWithData / sendControlCommand / bulkTransfer
dari method kritis, untuk mendapatkan urutan + konstanta pasti."""
import sys, os, re
from loguru import logger
logger.remove()
from androguard.misc import AnalyzeAPK

APK = "/home/z/my-project/upload/AlphaBooth.apk"
a, d, dx = AnalyzeAPK(APK)

TARGETS = {
    "openSessionWithRecovery": "Lcom/example/camera/SonyUsbPtpController;",
    "initSonySdioHandshake": "Lcom/example/camera/SonyUsbPtpController;",
    "pollSonyCapturedObject": "Lcom/example/camera/SonyUsbPtpController;",
    "startEventDrainLoop": "Lcom/example/camera/SonyUsbPtpController;",
    "invokeSuspend": "Lcom/example/camera/SonyUsbPtpController$capturePhotoBytes$2;",
    "invokeSuspend": None,
}

INVOKE_KEYS = ("sendCommandAndReceive", "sendCommandWithData", "sendControlCommand",
               "sendPtpDeviceReset", "bulkTransfer", "controlTransfer")

def analyze_method(m, name):
    ins_list = list(m.get_instructions())
    outputs = [(i.get_name(), i.get_output()) for i in ins_list]
    print(f"\n############ {name} :: {m.get_name()} ############")
    for idx, (iname, iout) in enumerate(outputs):
        if any(k in iname for k in ("invoke-virtual", "invoke-direct", "invoke-static", "invoke-interface")) and any(k in iout for k in INVOKE_KEYS):
            # print window of 26 instructions before + the invoke
            lo = max(0, idx - 26)
            print(f"\n--- call @ {idx} ---")
            for j in range(lo, idx + 1):
                ni, no = outputs[j]
                print(f"  [{j:4d}] {ni:28s} {no}")

for dex in d:
    for cls in dex.get_classes():
        cn = cls.get_name()
        if cn == "Lcom/example/camera/SonyUsbPtpController;":
            for m in cls.get_methods():
                if m.get_name() in ("openSessionWithRecovery", "initSonySdioHandshake",
                                     "pollSonyCapturedObject", "startEventDrainLoop",
                                     "scanDevices", "findBestCameraDevice", "usbReceiver",
                                     "parseModelFromDeviceInfo", "parseLastObjectHandle"):
                    analyze_method(m, cn)
        elif cn in ("Lcom/example/camera/SonyUsbPtpController$capturePhotoBytes$2;",
                    "Lcom/example/camera/SonyUsbPtpController$startLiveviewPolling$1;",
                    "Lcom/example/camera/SonyUsbPtpController$usbReceiver$1;",
                    "Lcom/example/camera/SonyUsbPtpController$restartLiveView$1;"):
            for m in cls.get_methods():
                if m.get_name() == "invokeSuspend":
                    analyze_method(m, cn)
        elif cn == "Lcom/example/UsbAttachActivity;":
            for m in cls.get_methods():
                if m.get_name() == "onCreate":
                    analyze_method(m, cn)
