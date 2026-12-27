#!/usr/bin/env python3
"""Full instruction dump with real code offsets for startLiveviewPolling$1.invokeSuspend."""
from loguru import logger
logger.remove()
from androguard.misc import AnalyzeAPK

APK = "/home/z/my-project/upload/AlphaBooth.apk"
a, d, dx = AnalyzeAPK(APK)

TARGET = None
for dex in d:
    for cls in dex.get_classes():
        if cls.get_name() == "Lcom/example/camera/SonyUsbPtpController$startLiveviewPolling$1;":
            TARGET = cls
            break
    if TARGET:
        break

out = open("/home/z/my-project/tool-results/liveview_full.txt", "w")
for m in TARGET.get_methods():
    if m.get_name() != "invokeSuspend":
        continue
    prev_off = 0
    for ins in m.get_instructions():
        try:
            sz = ins.get_length() // 2  # code units
        except Exception:
            sz = 1
        out.write(f"{prev_off:04x} {ins.get_name():28s} {ins.get_output()}\n")
        prev_off += sz
        try:
            _ = ins.get_output()
        except Exception:
            pass
out.close()
print("done")
