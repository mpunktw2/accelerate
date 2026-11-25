"""PreToolUse hook (Bash, PowerShell): fetching files from a device is only allowed from the two test devices,
and only into claude/daten/ (Manfred, 25.11.2026).

Every command segment that contains "pull" or "run-as" (except git commands) must
- address the device with -s RF8NA2TFH2Y (S20) or -s R52N9002ZVV (Tab A), and no other -s,
- for pull: name a destination under claude/daten/ as the last argument,
- for run-as: be "run-as at.wima.accelerate cat ..." with its output redirected (>) into claude/daten/.
Anything else is blocked (exit 2, reason on stderr). Unreadable input is blocked as well (fail closed).
"""
import json
import re
import sys

ALLOWED_SERIALS = {"RF8NA2TFH2Y", "R52N9002ZVV"}
PACKAGE = "at.wima.accelerate"
# claude/daten relative to the repo, or an absolute path ending in accelerate-android/claude/daten
DATEN = re.compile(r"""^["']?(\./|\.\\)?(.*accelerate-android[/\\])?claude[/\\]daten([/\\]|["']?$)""", re.I)


def block(reason):
    print("Blocked by adb_fetch_guard: " + reason, file=sys.stderr)
    sys.exit(2)


def check_target(path, what):
    if ".." in path or not DATEN.match(path):
        block(f"{what} target '{path}' is not under claude/daten/")


def check_segment(seg):
    serials = re.findall(r"(?:^|\s)-s\s+[\"']?([A-Za-z0-9]+)", seg)
    if not serials:
        block("pull/run-as without -s <serial> (only S20 RF8NA2TFH2Y and Tab A R52N9002ZVV allowed)")
    bad = [s for s in serials if s not in ALLOWED_SERIALS]
    if bad:
        block(f"pull/run-as from device {', '.join(bad)} is not allowed (only RF8NA2TFH2Y and R52N9002ZVV)")
    pull = re.search(r"\bpull\b", seg)
    if pull:
        args = seg[pull.end():].split()
        if len(args) < 2:
            block("pull without an explicit destination under claude/daten/")
        check_target(args[-1], "pull")
    if "run-as" in seg:
        if not re.search(r"\brun-as\s+" + re.escape(PACKAGE) + r"\s+cat\s", seg):
            block(f"run-as is only allowed as 'run-as {PACKAGE} cat <file>'")
        redirect = re.search(r">\s*(\S+)", seg)
        if not redirect:
            block("run-as cat without redirect (>) into claude/daten/")
        check_target(redirect.group(1), "run-as cat")


def main():
    try:
        data = json.load(sys.stdin)
        command = data.get("tool_input", {}).get("command", "")
    except Exception as e:  # fail closed
        block(f"hook input unreadable ({e})")
    for seg in re.split(r"\r?\n|;|&&|\|\||\|", command):
        if re.match(r"^\s*git\b", seg):
            continue
        if re.search(r"\bpull\b", seg) or "run-as" in seg:
            check_segment(seg)
    sys.exit(0)


main()
