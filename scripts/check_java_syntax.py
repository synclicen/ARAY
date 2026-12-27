#!/usr/bin/env python3
"""Verifikasi sintaks Java: keseimbangan brace/paren + struktur dasar."""
import re, sys

path = "/home/z/my-project/android-app/android-patches/PTPCameraNativePlugin.java"
src = open(path).read()

# 1. Keseimbangan token (abaikan string & komentar)
clean = re.sub(r'//[^\n]*', '', src)
clean = re.sub(r'/\*.*?\*/', '', clean, flags=re.S)
clean = re.sub(r'"(\\.|[^"\\])*"', '""', clean)
clean = re.sub(r"'(\\.|[^'\\])*'", "''", clean)

for o, c in [("{", "}"), ("(", ")"), ("[", "]")]:
    print(f"{o}{c}: open={clean.count(o)} close={clean.count(c)} balanced={clean.count(o) == clean.count(c)}")

# 2. Tidak ada sisa placeholder
for bad in ["TODO", "XXX", "FIXME", "<<<", ">>>"]:
    if bad in clean:
        print("PLACEHOLDER FOUND:", bad)

# 3. Cek method utama ada
methods = ["openCamera", "capturePhoto", "getLiveViewFrame", "initSonySdioHandshake",
           "openSessionWithRecovery", "pollSonyCapturedObject", "sendCommandAndReceive",
           "sendCommandWithData", "readResponseContainer", "sendPtpDeviceReset",
           "parseModelFromDeviceInfo", "extractEmbeddedJpeg", "startEventDrainLoop",
           "clearEndpointHalt", "drainStaleBulkIn", "sendControlCommand",
           "findPreferredPtpInterface", "hasBulkPair", "skipPtpString", "skipPtpUInt16Array"]
for m in methods:
    n = len(re.findall(rf"(?:private|public|protected)[\w<>\[\], ]* {m}\(", clean))
    print(f"method {m}: {n} definisi")

# 4. Konstanta kritis
consts = ["0xFFFFC001", "0xFFFFC002", "37377", "37378", "37383", "37385", "53953", "53954",
          "1356", "8193", "8222", "8197", "16386", "49665"]
for c in consts:
    print(f"const {c}: {'ADA' if c in clean else 'HILANG!!'}")

# 5. Delay AlphaBooth
for d in ["sleep(60)", "sleep(150)", "sleep(200)", "sleep(220)", "sleep(300)", "sleep(350)", "sleep(40)"]:
    print(f"delay {d}: {'ADA' if d in clean else 'HILANG!!'}")

# 6. Kandidat versi SDIO
print("candidates {200,300}:", "ADA" if re.search(r"int\[\] candidates = \{ 200, 300 \}", clean) else "HILANG!!")
print("LINE COUNT:", len(src.splitlines()))
