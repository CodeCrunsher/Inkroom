"""Validate signatures and selected merged-manifest invariants for both debug variants."""
from pathlib import Path
import os
import re
import subprocess

tools = Path(os.environ["ANDROID_HOME"]) / "build-tools/35.0.0"
name = re.search(r"^productName=(.+)$", Path("gradle.properties").read_text(), re.M).group(1)
for flavor, suffix, minimum in [("local", "", 23), ("lab", ".lab", 26)]:
    apk = Path(f"app/build/outputs/apk/{flavor}/debug/app-{flavor}-debug.apk")
    subprocess.run([tools/"apksigner", "verify", apk], check=True)
    meta = subprocess.check_output([tools/"aapt", "dump", "badging", apk], text=True)
    assert f"package: name='studio.{name.lower()}{suffix}'" in meta
    assert f"sdkVersion:'{minimum}'" in meta
    assert "launchable-activity: name='studio.paper.app.MainActivity'" in meta
    assert "arm64-v8a" in meta
    assert ("uses-permission: name='android.permission.INTERNET'" in meta) == (flavor == "lab")
    assert "android.permission.RECORD_AUDIO" not in meta
    manifest = subprocess.check_output([tools/"aapt", "dump", "xmltree", apk, "AndroidManifest.xml"], text=True)
    for flag in ["allowBackup", "usesCleartextTraffic"]:
        assert re.search(r"android:" + flag + r"\([^\n]+\)=\(type 0x12\)0x0\b", manifest), flag
    print(f"{flavor} verified, minSdk {minimum}, ARM64, Internet {flavor == 'lab'}")
