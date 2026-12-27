#!/usr/bin/env python3
"""Dump SEMAUA method dari semua kelas Sony* + manifest + device_filter."""
import sys, os
from loguru import logger
logger.remove()
from androguard.misc import AnalyzeAPK
from androguard.core.bytecode.dvm import ClassDefItem

APK = "/home/z/my-project/upload/AlphaBooth.apk"
OUT = "/home/z/my-project/scripts/alphabooth_src"
a, d, dx = AnalyzeAPK(APK)

def dump_all(cls, out):
    for m in cls.get_methods():
        out.write(f"\n---- {cls.get_name()} :: {m.get_name()} ({m.get_descriptor()}) ----\n")
        try:
            for ins in m.get_instructions():
                out.write(f"    {ins.get_name():32s} {ins.get_output()}\n")
        except Exception as e:
            out.write(f"    ERROR: {e}\n")

with open(os.path.join(OUT, "RAW_ALL_SONY.txt"), "w") as out:
    for dex in d:
        for cls in dex.get_classes():
            name = cls.get_name()
            if (name.startswith("Lcom/example/camera/SonyUsbPtpController")
                    or name in ("Lcom/example/UsbAttachActivity;",)):
                dump_all(cls, out)

# manifest + device filter
mf = a.get_android_manifest_axml().get_xml()
with open(os.path.join(OUT, "AndroidManifest.xml"), "w") as f:
    f.write(mf.decode() if isinstance(mf, bytes) else str(mf))

for res_name, res_path in [("res/xml/device_filter.xml", "device_filter.xml")]:
    try:
        data = a.get_file(res_name)
        if data:
            with open(os.path.join(OUT, res_path), "wb") as f:
                f.write(data)
            print("GOT", res_name)
    except Exception as e:
        print("ERR", res_name, e)

print("DONE RAW_ALL_SONY.txt:", os.path.getsize(os.path.join(OUT, "RAW_ALL_SONY.txt")))
print("manifest bytes:", os.path.getsize(os.path.join(OUT, "AndroidManifest.xml")))
