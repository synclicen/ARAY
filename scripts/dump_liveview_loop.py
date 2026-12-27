#!/usr/bin/env python3
"""Extract ordered call sequence for startLiveviewPolling$1 from AlphaBooth APK smali."""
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

if not TARGET:
    print("CLASS NOT FOUND")
    raise SystemExit(1)

print(f"CLASS: {TARGET.get_name()}")
for m in TARGET.get_methods():
    print(f"\n===== METHOD {m.get_name()} {m.get_descriptor()} =====")
    if m.get_name() != "invokeSuspend":
        continue
    idx = 0
    for ins in m.get_instructions():
        name = ins.get_name()
        out = ins.get_output()
        # print only meaningful ops: invokes, consts, branches, switches, monitors
        if (name.startswith("invoke") or name.startswith("const") or
                name.startswith("if") or name.startswith("goto") or
                name.startswith("packed-switch") or name.startswith("sparse-switch") or
                name.startswith("monitor") or name.startswith("aget") or
                name.startswith("move") or name.startswith("return") or
                name.startswith("add") or name.startswith("cmp") or
                name.startswith("rem") or name.startswith("div") or
                name.startswith("mul")):
            print(f"{idx:05d} {name:28s} {out}")
        idx += 1
