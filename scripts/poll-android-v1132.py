#!/usr/bin/env python3
"""Poll only the Build Android APK workflow for android-v1.0.132."""
import json
import sys
import time
import urllib.request
import subprocess

REPO = "synclicen/ARAY"

def get_token():
    out = subprocess.check_output(["git", "-C", "/home/z/my-project", "remote", "get-url", "origin"]).decode()
    if "@" in out and ":" in out:
        creds = out.split("://", 1)[1].split("@", 1)[0]
        return creds.split(":", 1)[1]
    return None

TOKEN = get_token()

def fetch_runs():
    url = f"https://api.github.com/repos/{REPO}/actions/workflows/build-android.yml/runs?per_page=5"
    req = urllib.request.Request(url, headers={
        "Authorization": f"token {TOKEN}",
        "Accept": "application/vnd.github+json",
        "User-Agent": "aray-poll",
    })
    with urllib.request.urlopen(req, timeout=20) as resp:
        return json.loads(resp.read().decode()).get("workflow_runs", [])

def fetch_jobs(run_id):
    url = f"https://api.github.com/repos/{REPO}/actions/runs/{run_id}/jobs"
    req = urllib.request.Request(url, headers={
        "Authorization": f"token {TOKEN}",
        "Accept": "application/vnd.github+json",
        "User-Agent": "aray-poll",
    })
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            return json.loads(resp.read().decode()).get("jobs", [])
    except Exception:
        return []

print("Polling Build Android APK workflow for android-v1.0.132...\n")
start = time.time()
last_print = 0
while True:
    now = time.time()
    elapsed = int(now - start)
    if elapsed - last_print >= 15:
        runs = fetch_runs()
        target_runs = [r for r in runs if r.get("head_branch") == "android-v1.0.132"]
        if not target_runs:
            print(f"t={elapsed}s: no android-v1.0.132 run found yet.")
            for r in runs[:3]:
                print(f"  {r['id']} | {r['head_branch']} | {r['status']}/{r['conclusion']}")
        else:
            r = target_runs[0]
            jobs = fetch_jobs(r["id"])
            print(f"\n=== t={elapsed}s === [{r['name']}] status={r['status']} conclusion={r['conclusion']}")
            for j in jobs:
                print(f"  {j['name']:40s} | {j['status']:12s} | {j['conclusion'] or '-'}")
            if r["status"] == "completed":
                print(f"\n>>> BUILD COMPLETED: {r['conclusion']} <<<")
                print(f"URL: {r['html_url']}")
                sys.exit(0 if r["conclusion"] == "success" else 2)
        last_print = elapsed
    time.sleep(10)
