#!/usr/bin/env python3
"""Poll GitHub Actions build untuk tag android-v1.0.142, cek release assets."""
import time, sys, subprocess, json

TAG = "android-v1.0.142"
TOKEN = subprocess.check_output(
    ["git", "-C", "/home/z/my-project", "remote", "get-url", "origin"]
).decode().strip()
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
    try:
        runs = gh(f"/actions/runs?event=push&per_page=8")
        run = None
        for r in runs.get("workflow_runs", []):
            if r.get("head_branch") == TAG:
                run = r
                break
        if run:
            status = run.get("status")
            concl = run.get("conclusion")
            key = f"{status}/{concl}"
            if key != last_status:
                print(f"[{time.strftime('%H:%M:%S')}] run {run.get('id')} status={status} conclusion={concl}", flush=True)
                last_status = key
            if status == "completed":
                if concl == "success":
                    rel = gh(f"/releases/tags/{TAG}")
                    print("BUILD SUCCESS")
                    for a in rel.get("assets", []):
                        print(f"ASSET: {a['name']} {a['size']/1024/1024:.1f}MB")
                        print(f"URL:   {a['browser_download_url']}")
                    sys.exit(0)
                else:
                    jobs = gh(f"/actions/runs/{run.get('id')}/jobs")
                    for j in jobs.get("jobs", []):
                        if j.get("conclusion") != "success":
                            print(f"FAILED JOB: {j.get('name')} — {j.get('conclusion')}")
                            for s in j.get("steps", []):
                                if s.get("conclusion") not in ("success", "skipped", None):
                                    print(f"  step: {s.get('name')} → {s.get('conclusion')}")
                    sys.exit(1)
    except Exception as e:
        print("poll error:", e, flush=True)
    time.sleep(30)
print("TIMEOUT")
sys.exit(2)
