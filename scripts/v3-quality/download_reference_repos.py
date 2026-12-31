#!/usr/bin/env python3
"""Cross-platform, dry-run by default. Never executes cloned code."""
from pathlib import Path
import argparse
import csv
import datetime
import shutil
import subprocess

GROUPS = {
    "Core": [
        "mrdoob/three.js",
        "KhronosGroup/glTF-Sample-Assets",
        "KhronosGroup/glTF-Validator",
        "donmccurdy/glTF-Transform",
        "zeux/meshoptimizer"
    ],
    "Tools": [
        "microsoft/playwright-mcp",
        "ahujasid/mcp-for-blender"
    ],
    "Alternative": [
        "google/filament",
        "godotengine/godot-demo-projects",
        "godotengine/tps-demo"
    ],
    "AI": [
        "Mugen87/yuka",
        "isaac-mason/recast-navigation-js"
    ],
    "Web": [
        "gkjohnson/three-mesh-bvh",
        "dimforge/rapier"
    ],
    "Profiling": [
        "wolfpld/tracy",
        "baldurk/renderdoc"
    ]
}
def main():
    root = Path(__file__).resolve().parents[2]
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--group", choices=GROUPS, action="append")
    parser.add_argument("--destination", type=Path, default=root.parent / "game-dev-references")
    parser.add_argument("--execute", action="store_true", help="clone reviewed refs (default dry-run)")
    args = parser.parse_args()
    dest = args.destination.resolve()
    if dest == root or root in dest.parents:
        parser.error("destination must be outside the project")
    repos = sorted({r for g in (args.group or ["Core"]) for r in GROUPS[g]})
    for repo in repos:
        print(f"https://github.com/{repo} -> {dest / repo.replace('/', '--')}")
    if not args.execute:
        print("Dry run. Review upstream licences and source then rerun with --execute.")
        return
    git = shutil.which("git")
    if not git:
        parser.error("git not found")
    dest.mkdir(parents=True, exist_ok=True)
    rows = []
    for repo in repos:
        directory = dest / repo.replace("/", "--")
        url = f"https://github.com/{repo}.git"
        if directory.exists():
            print(f"Exists, not updating: {directory}")
            if not (directory / ".git").is_dir():
                continue
        else:
            try:
                subprocess.run([git, "-c", "protocol.file.allow=never", "-c", "protocol.ext.allow=never",
                                "clone", "--depth", "1", "--no-recurse-submodules", url, str(directory)], check=True)
            except subprocess.CalledProcessError:
                print(f"Clone failed: {repo}")
                continue
        try:
            origin = subprocess.check_output([git, "-C", str(directory), "remote", "get-url", "origin"], text=True).strip()
            if origin != url:
                print(f"Unexpected origin for {directory}; skipping")
                continue
            sha = subprocess.check_output([git, "-C", str(directory), "rev-parse", "HEAD"], text=True).strip()
        except subprocess.CalledProcessError:
            continue
        rows.append((repo, sha, str(directory), "false"))
    stamp = datetime.datetime.now(datetime.timezone.utc).strftime("%Y%m%d-%H%M%S")
    with (dest / f"reference-commits-{stamp}.csv").open("x", newline="", encoding="utf-8") as fh:
        writer = csv.writer(fh)
        writer.writerow(["repository", "commit", "folder", "inspected"])
        writer.writerows(rows)
    print("Reference downloads only. Review licences and pin commits; no packages installed.")

if __name__ == "__main__":
    main()
