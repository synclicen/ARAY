#!/usr/bin/env python3
"""Poll GitHub Actions runs until both v4.8.0 (Windows) and android-v1.0.130 (APK) finish."""
import json
import sys
import time
import urllib.request
import subprocess

REPO = "synclicen/ARAY"
TOKEN_CMD = ["git", "-C", "/home/z/my-project", "remote", "get-url", "origin"]

def get_token():
    out = subprocess.check_output(TOKEN_CMD).decode()
    # URL format: https://USER:TOKEN@host/...
    if "@" in out and ":" in out:
        creds = out.split("://", 1)[1].split("@", 1)[0]
        return creds.split(":", 1)[1]
    return None

TOKEN = get_token()
if not TOKEN:
    print("ERROR: cannot extract token from git remote", file=sys.stderr)
    sys.exit(1)

WATCH_RUNS = {
    46216016195: "Release (Windows v4.8.0)",
    46216016206: "Build Android APK (android-v1.0.130)",
}

def fetch_run(run_id):
    url = f"https://api.github.com/repos/{REPO}/actions/runs/{run_id}"
    req = urllib.request.Request(url, headers={
        "Authorization": f"token {TOKEN}",
        "Accept": "application/vnd.github+json",
        "User-Agent": "aray-poll",
    })
    with urllib.request.urlopen(req, timeout=20) as resp:
        return json.loads(resp.read().decode())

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
    except Exception as e:
        return []

def summarize(run):
    name = WATCH_RUNS.get(run["id"], run["name"])
    status = run["status"]
    conclusion = run["conclusion"] or "-"
    html_url = run["html_url"]
    jobs = fetch_jobs(run["id"])
    job_lines = []
    for j in jobs:
        job_lines.append(f"    {j['name']:40s} | {j['status']:12s} | {j['conclusion'] or '-'}")
    return f"[{name}]\n  status: {status} | conclusion: {conclusion}\n  url: {html_url}\n" + "\n".join(job_lines)

print(f"Polling {len(WATCH_RUNS)} runs every 20s. Press Ctrl+C to abort.\n")
start = time.time()
last_print = 0
while True:
    now = time.time()
    elapsed = int(now - start)
    all_done = True
    summaries = []
    for rid in WATCH_RUNS:
        try:
            r = fetch_run(rid)
            s = summarize(r)
            summaries.append(s)
            if r["status"] != "completed":
                all_done = False
        except Exception as e:
            summaries.append(f"[{WATCH_RUNS[rid]}] fetch error: {e}")
            all_done = False
    if elapsed - last_print >= 20 or all_done:
        print(f"\n=== t={elapsed}s ===")
        for s in summaries:
            print(s)
        last_print = elapsed
    if all_done:
        print("\n>>> ALL RUNS COMPLETED <<<")
        break
    time.sleep(20)
