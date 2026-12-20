"""Run on an unlocked, dedicated test device with Local already installed.

Requires adb on PATH. Use only on an emulator or after user approval on a test device.
Opens Local, navigates to About device and checks the diagnostic UI tree.
"""
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

name = re.search(r"^productName=(.+)$", Path("gradle.properties").read_text(), re.M).group(1)
package = "studio." + name.lower()


def shell(*args):
    return subprocess.check_output(["adb", "shell", *map(str, args)], timeout=90, text=True)


def find(text):
    deadline = time.monotonic() + 60
    while time.monotonic() < deadline:
        shell("uiautomator", "dump", "/data/local/tmp/diagnostics.xml")
        try:
            tree = ET.fromstring(shell("cat", "/data/local/tmp/diagnostics.xml"))
        except ET.ParseError:
            time.sleep(2)
            continue
        for node in tree.iter("node"):
            if node.get("package") == package and node.get("text") == text:
                return node
        time.sleep(2)
    raise AssertionError(f"Missing diagnostic element: {text}")


if __name__ == "__main__":
    try:
        print(shell("am", "start", "-W", "-n", package + "/studio.paper.app.MainActivity"))
        node = find("About device")
        x, y, right, bottom = map(int, re.findall(r"\d+", node.attrib["bounds"]))
        shell("input", "tap", (x + right) // 2, (y + bottom) // 2)
        find("Pen signals")
        print("Opened Settings and About device successfully")
    finally:
        shell("rm", "-f", "/data/local/tmp/diagnostics.xml")
