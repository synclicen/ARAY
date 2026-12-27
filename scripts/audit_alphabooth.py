#!/usr/bin/env python3
"""Decompile AlphaBooth.apk dengan androguard, fokus kamera Sony."""
import sys, os
sys.stderr = open(os.devnull, 'w')  # suppress chatty logs
from androguard.misc import AnalyzeAPK

APK = "/home/z/my-project/upload/AlphaBooth.apk"
OUT = "/home/z/my-project/scripts/alphabooth_src"
os.makedirs(OUT, exist_ok=True)

a, d, dx = AnalyzeAPK(APK)

print("== PACKAGE ==")
print(a.get_package())
print("== MAIN ACTIVITY ==")
print(a.get_main_activity())

# List classes matching camera/sony/ptp/usb keywords
print("== RELEVANT CLASSES ==")
interesting = []
for cls in dx.get_classes():
    name = cls.name
    low = name.lower()
    if any(k in low for k in ("camera", "sony", "ptp", "usb", "dslr")):
        if "android" in name and "/android/" in name:
            continue
        interesting.append(name)

for n in sorted(set(interesting)):
    print(n)
sys.stderr = sys.__stderr__
