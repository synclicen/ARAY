#!/usr/bin/env python3
"""Poll the android-v1.0.131 build until completion."""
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
if not TOKEN:
    sys.exit(1)

def fetch_runs():
    url = f"https://api.github.com/repos/{REPO}/actions/runs?per_page=8"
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

print("Polling for android-v1.0.131 build...\n")
start = time.time()
last_print = 0
while True:
    now = time.time()
    elapsed = int(now - start)
    if elapsed - last_print >= 20:
        runs = fetch_runs()
        android_runs = [r for r in runs if r.get("head_branch") == "android-v1.0.131" or "android-v1.0.131" in r.get("display_title", "")]
        if not android_runs:
            # Try by display_title containing v1.0.131
            android_runs = [r for r in runs if "v1.0.131" in (r.get("display_title", "") + r.get("head_branch", ""))]
        if not android_runs:
            print(f"t={elapsed}s: no android-v1.0.131 run found yet. Latest runs:")
            for r in runs[:3]:
                print(f"  {r['id']} | {r['name']} | {r['head_branch']} | {r['status']}/{r['conclusion']}")
        else:
            for r in android_runs:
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
