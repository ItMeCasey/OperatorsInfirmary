"""python scripts/client_tour.py <name> [-PdevMods=rei] [-PdevJars=a.jar;b.jar] : runs the dev tour on a hidden, muted client."""
import os
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FOLDER = ROOT / "neoforge-26.3"
TOOLS = Path.home() / ".claude" / "tools"
DESKTOP = "OperatorsInfirmaryTest"
LOG = Path(os.environ["LOCALAPPDATA"]) / "launch-isolated" / f"{DESKTOP}.log"
GRADLE = f'"C:\\Program Files\\Git\\usr\\bin\\bash.exe" "{(TOOLS / "gradle-slot.sh").as_posix()}" ./gradlew'

options = FOLDER / "run" / "options.txt"
options.parent.mkdir(parents=True, exist_ok=True)
wanted = {"tutorialStep": "none", "onboardAccessibility": "false", "skipMultiplayerWarning": "true", "joinedFirstServer": "true", "guiScale": "2", "overrideWidth": "1920", "overrideHeight": "1080"}
lines = options.read_text().splitlines() if options.exists() else []
options.write_text("\n".join([l for l in lines if l.split(":")[0] not in wanted] + [f"{k}:{v}" for k, v in wanted.items()]) + "\n")


def launcher(*args):
    subprocess.run(["powershell", "-NoProfile", "-File", str(TOOLS / "launch-isolated.ps1"), "-Desktop", DESKTOP, "-WorkDir", str(ROOT), *args],
                   stdout=subprocess.DEVNULL, check=False)


name, extra = sys.argv[1], " ".join(f'"{a}"' for a in sys.argv[2:])
command = f'cd /d "{FOLDER}" && set "OI_TOUR={name}"&& {GRADLE} runClient -PdevTools {extra} --no-daemon'
if LOG.exists():
    LOG.unlink()
launcher("-Run", "-RunDir", str(FOLDER / "run"), "-Command", command)
result = 1
try:
    deadline = time.time() + 900
    while time.time() < deadline:
        time.sleep(3)
        text = LOG.read_text(encoding="utf-8", errors="replace") if LOG.exists() else ""
        if "OI-TOUR done" in text:
            result = 0
            time.sleep(8)
            break
        if any(end in text for end in ("BUILD FAILED", "BUILD SUCCESSFUL", "Loading errors encountered", "Mod loading has failed", "Preparing crash report", "Minecraft Crash Report")):
            break
finally:
    launcher("-Kill")
text = LOG.read_text(encoding="utf-8", errors="replace") if LOG.exists() else ""
for line in text.splitlines():
    if any(k in line for k in ("OI-TOUR", "Unable to", "Missing model", "Missing textur", "FAILED", "error:", "Exception")) or "oi:" in line and "WARN" in line:
        print(line[:260])
print("exit", result)
sys.exit(result)
