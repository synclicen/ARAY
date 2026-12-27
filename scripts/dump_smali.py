#!/usr/bin/env python3
"""Dump smali lengkap SonyUsbPtpController + CameraConnectionManager dari AlphaBooth.apk."""
import sys, os
from loguru import logger
logger.remove()
from androguard.misc import AnalyzeAPK

APK = "/home/z/my-project/upload/AlphaBooth.apk"
OUT = "/home/z/my-project/scripts/alphabooth_src"
os.makedirs(OUT, exist_ok=True)

a, d, dx = AnalyzeAPK(APK)

PREFIXES = (
    "Lcom/example/camera/SonyUsbPtpController",
    "Lcom/example/camera/CameraConnectionManager$connectUsbInternal",
    "Lcom/example/camera/CameraConnectionManager$connectUsb",
    "Lcom/example/UsbAttachActivity",
)

count = 0
for dex in d:
    for cls in dex.get_classes():
        name = cls.get_name()
        if any(name.startswith(p) for p in PREFIXES):
            cname = name.replace("/", "_").replace(";", "").replace("$", "__")
            path = os.path.join(OUT, cname + ".smali")
            with open(path, "w") as f:
                f.write(cls.get_source())
            count += 1
            print(f"{name} -> {path} [{os.path.getsize(path)} bytes]")

print(f"TOTAL: {count} kelas")
