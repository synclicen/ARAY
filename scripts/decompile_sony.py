#!/usr/bin/env python3
"""Decompile kelas-kelas kunci AlphaBooth ke source Java-like."""
import sys, os
from loguru import logger
logger.remove()
sys.stderr = open(os.devnull, 'w')
from androguard.misc import AnalyzeAPK
from androguard.decompiler.dad.decompile import DvMethod

APK = "/home/z/my-project/upload/AlphaBooth.apk"
OUT = "/home/z/my-project/scripts/alphabooth_src"
os.makedirs(OUT, exist_ok=True)

a, d, dx = AnalyzeAPK(APK)

targets = [
    "Lcom/example/camera/SonyUsbPtpController;",
    "Lcom/example/camera/CameraConnectionManager;",
    "Lcom/example/UsbAttachActivity;",
    "Lcom/example/MainActivity;",
    "Lcom/example/camera/CameraConnectionManager$connectUsbInternal$1;",
]

for dex in d:
    for cls in dex.get_classes():
        if cls.get_name() in targets or cls.get_name().startswith("Lcom/example/camera/SonyUsbPtpController$"):
            cname = cls.get_name().replace("/", "_").replace(";", "").replace("$", "_INNER_")
            path = os.path.join(OUT, cname + ".java")
            try:
                cls.source()
                src = cls.get_source()
                with open(path, "w") as f:
                    f.write(src)
                print(f"OK  {cls.get_name()} -> {path} ({len(src)} chars)")
            except Exception as e:
                print(f"FAIL {cls.get_name()}: {e}")
sys.stderr = sys.__stderr__
print("DONE")
