#!/usr/bin/env python3
"""Poll the GitHub Actions run for the native Android deploy build.

Usage: python3 poll-android-native-v1.py [run_id] [max_minutes]
Prints status transitions; exits 0 with "SUCCESS"/"FAILURE" marker lines.
"""
import json
import subprocess
import sys
import time
import urllib.request

RUN_ID = sys.argv[1] if len(sys.argv) > 1 else "52130238376"
MAX_MIN = float(sys.argv[2]) if len(sys.argv) > 2 else 8.0

def gh(path):
    # read token from git config remote URL
    out = subprocess.run(
        ["git", "config", "--get", "remote.origin.url"],
        capture_output=True, text=True,
        cwd="/home/z/my-project",
    ).stdout
    token = out.split("synclicen:")[1].split("@")[0]
    req = urllib.request.Request(
        f"https://api.github.com{path}",
        headers={"Authorization": f"token {token}", "User-Agent": "aray-ci-poll"},
    )
    with urllib.request.urlopen(req) as resp:
        return json.load(resp)

deadline = time.time() + MAX_MIN * 60
last = None
while time.time() < deadline:
    run = gh(f"/repos/synclicen/ARAY/actions/runs/{RUN_ID}")
    state = (run["status"], run["conclusion"])
    if state != last:
        print(f"[{time.strftime('%H:%M:%S')}] status={run['status']} conclusion={run['conclusion']}", flush=True)
        last = state
    if run["status"] == "completed":
        print(f"FINAL: {run['conclusion']}")
        if run["conclusion"] != "success":
            # list failed jobs for log diagnosis
            jobs = gh(f"/repos/synclicen/ARAY/actions/runs/{RUN_ID}/jobs")["jobs"]
            for j in jobs:
                print(f"  job: {j['name']} -> {j['conclusion']} id={j['id']}")
        sys.exit(0 if run["conclusion"] == "success" else 1)
    time.sleep(30)

print("TIMEOUT: still running")
sys.exit(2)
