#!/usr/bin/env python3
"""Dump raw instruction listing untuk method-method kritis Sony (ground truth)."""
import sys, os
from loguru import logger
logger.remove()
from androguard.misc import AnalyzeAPK

APK = "/home/z/my-project/upload/AlphaBooth.apk"
OUT = "/home/z/my-project/scripts/alphabooth_src"
a, d, dx = AnalyzeAPK(APK)

WANTED = {
    "Lcom/example/camera/SonyUsbPtpController;": [
        "openSessionWithRecovery", "initSonySdioHandshake",
        "pollSonyCapturedObject", "startEventDrainLoop",
        "findBestCameraDevice", "scanDevices", "usbReceiver",
        "connect", "disconnect", "capturePhotoBytes",
        "downloadPendingPhysicalPhoto", "restartLiveView",
        "parseModelFromDeviceInfo", "parseLastObjectHandle",
    ],
}
WANTED_LAMBDAS = [
    "Lcom/example/camera/SonyUsbPtpController$capturePhotoBytes$2;",
    "Lcom/example/camera/SonyUsbPtpController$startLiveviewPolling$1;",
    "Lcom/example/camera/SonyUsbPtpController$usbReceiver$1;",
    "Lcom/example/camera/SonyUsbPtpController$openAndConnect$2;",
    "Lcom/example/camera/SonyUsbPtpController$initSonySdioHandshake$1;",
    "Lcom/example/camera/SonyUsbPtpController$pollSonyCapturedObject$1;",
    "Lcom/example/camera/SonyUsbPtpController$restartLiveView$1;",
    "Lcom/example/UsbAttachActivity;",
]

def dump_method(m, out):
    lines = []
    for ins in m.get_instructions():
        lines.append(f"    {ins.get_name():30s} {ins.get_output()}")
    out.write(f"\n.method {m.get_name()}\n{''.join(lines)}\n.end method\n")

with open(os.path.join(OUT, "RAW_INSTRUCTIONS.txt"), "w") as out:
    for dex in d:
        for cls in dex.get_classes():
            name = cls.get_name()
            is_target = False
            if name in WANTED_LAMBDAS:
                is_target = True
            elif name in WANTED:
                is_target = True
            if is_target:
                out.write(f"\n\n========== CLASS {name} ==========\n")
                for m in cls.get_methods():
                    # filter by name for the big controller class
                    if name in WANTED and name == "Lcom/example/camera/SonyUsbPtpController;":
                        short = m.get_name()
                        if not any(short.startswith(w.split("$")[0][:20]) for w in WANTED[name]):
                            continue
                    out.write(f"\n---- {m.get_name()} ({m.get_descriptor()}) ----\n")
                    try:
                        dump_method(m, out)
                    except Exception as e:
                        out.write(f"    ERROR: {e}\n")

print("DONE ->", os.path.join(OUT, "RAW_INSTRUCTIONS.txt"),
      os.path.getsize(os.path.join(OUT, "RAW_INSTRUCTIONS.txt")), "bytes")
