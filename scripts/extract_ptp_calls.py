#!/usr/bin/env python3
"""Extract all sendCommandAndReceive$default calls (opcode, params, timeout)
from RAW_ALL_SONY.txt — consts are DECIMAL in this dump."""
import re

PATH = '/home/z/my-project/scripts/alphabooth_src/RAW_ALL_SONY.txt'
lines = open(PATH, encoding='utf-8').read().splitlines()

method = 'FILE'
calls = []

for i, raw in enumerate(lines):
    line = raw.strip()
    m = re.match(r'^---- (L[\w/$;\.]+);', line)
    if m:
        method = m.group(1).split('/')[-1].rstrip(';')
        continue
    if 'sendCommandAndReceive$default' not in line or 'invoke-static/range' not in line:
        continue
    rng = re.search(r'v(\d+)\s*\.\.\.\s*v(\d+)', line)
    if not rng:
        continue
    lo, hi = int(rng.group(1)), int(rng.group(2))
    # scan back for consts (decimal) and filled-new-array
    consts = {}
    arr_elems = []
    back = lines[max(0, i - 40):i]
    for j, brow in enumerate(back):
        bl = brow.strip()
        m2 = re.match(r'const(?:/4|/16)?\s+v(\d+),\s*(-?\d+)(?:h)?$', bl)
        if m2:
            consts[m2.group(1)] = int(m2.group(2))
        m3 = re.match(r'filled-new-array(?:-range)?\s+v(\d+)(?:,\s*\{\S+\})?,\s*\[I', bl)
        if m3:
            base = int(m3.group(1))
            # single-element array: {vN}; range syntax: vN covers vN..vN (1 elem)
            # count elements from following move-result-object usage is unknown;
            # for our purposes params are 1 or 3 ints: read vN, vN+1, vN+2 from consts
            arr_elems = [consts.get(str(base + k)) for k in range(3)]
    regs = list(range(lo, hi + 1))
    # $default signature: (controller, opcode, params[], timeout, Integer, mask, Object)
    # the invoke range maps to (this, opcode, params, timeout, Int, mask, obj)
    vals = {r: consts.get(str(r)) for r in regs}
    opcode = vals.get(regs[1]) if len(regs) > 1 else None
    timeout = vals.get(regs[3]) if len(regs) > 3 else None
    calls.append((i + 1, method, opcode, timeout, arr_elems))

print(f"total: {len(calls)}")
for (ln, meth, opc, tmo, params) in calls:
    def h(v):
        return ('0x%04X' % v) if isinstance(v, int) and 0 <= v <= 0xFFFF else (hex(v) if isinstance(v, int) else '?')
    pstr = [h(p) if isinstance(p, int) else (str(p) if p is not None else '?') for p in params]
    print(f"L{ln:5d} {meth:55s} opcode={h(opc)} timeout={tmo} params~{pstr}")
