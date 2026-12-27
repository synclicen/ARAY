#!/usr/bin/env python3
"""Poll GitHub Actions build untuk tag android-v1.0.140, cek release assets."""
import time, sys, subprocess, json

TAG = "android-v1.0.140"
TOKEN = subprocess.check_output(
    ["git", "-C", "/home/z/my-project", "remote", "get-url", "origin"]
).decode().strip()
# token from remote url https://synclicen:TOKEN@github.com/...
TOKEN = TOKEN.split("//")[1].split("@")[0].split(":")[1]

def gh(path):
    out = subprocess.check_output([
        "curl", "-s", "-H", f"Authorization: token {TOKEN}",
        f"https://api.github.com/repos/synclicen/ARAY{path}"
    ]).decode()
    return json.loads(out)

deadline = time.time() + 50 * 60
last_status = ""
while time.time() < deadline:
    runs = gh(f"/actions/runs?event=push&per_page=5")
    run = None
    for r in runs.get("workflow_runs", []):
        if r.get("head_branch") == TAG:
            run = r
            break
    if run:
        status = run.get("status")
        concl = run.get("conclusion")
        line = f"run {run['id']}: status={status} conclusion={concl}"
        if line != last_status:
            print(time.strftime("%H:%M:%S"), line, flush=True)
            last_status = line
        if status == "completed":
            print("BUILD COMPLETED:", concl)
            if concl == "success":
                rel = gh(f"/releases/tags/{TAG}")
                for a in rel.get("assets", []):
                    print("ASSET:", a["name"], a["size"], "bytes")
                    print("URL:", a["browser_download_url"])
            sys.exit(0 if concl == "success" else 1)
    time.sleep(30)
print("TIMEOUT waiting for build")
sys.exit(2)
