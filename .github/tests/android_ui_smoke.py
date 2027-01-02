#!/usr/bin/env python3
"""UI regression on a disposable Android emulator, never a physical device."""
import os
import re
import subprocess
import time
import traceback
import xml.etree.ElementTree as ET
from pathlib import Path

OUT = Path(os.environ.get("UI_REPORT_DIR", "ui-test-results"))
OUT.mkdir(parents=True, exist_ok=True)
INSPECTOR = "com.vehicortex.inspector"
LAUNCHER = "com.vehicortex.launcher"
PACKAGES = (INSPECTOR, LAUNCHER)
REMOTE_XML = "/sdcard/vehicortex-ci-window.xml"


def adb(*args, timeout=30, binary=False):
    result = subprocess.run(["adb", *args], capture_output=True, timeout=timeout, check=True)
    return result.stdout if binary else result.stdout.decode("utf-8", "replace").strip()


def require(condition, message):
    if not condition:
        raise AssertionError(message)


def shell(*args, timeout=30):
    return adb("shell", *args, timeout=timeout)


def dump():
    # uiautomator can be temporarily busy during a window transition.
    last = None
    for _ in range(3):
        try:
            shell("rm", "-f", REMOTE_XML)
            # The CLI can exit zero even if waitForIdle fails and no XML is written.
            result = subprocess.run(["adb", "shell", "uiautomator", "dump", REMOTE_XML],
                                    capture_output=True, timeout=18, check=True)
            diagnostic = (result.stdout + result.stderr).decode("utf-8", "replace").strip()
            if "ERROR:" in diagnostic:
                raise ET.ParseError(diagnostic)
            raw = adb("exec-out", "cat", REMOTE_XML)
            if not raw.lstrip().startswith("<?xml") and not raw.lstrip().startswith("<hierarchy"):
                raise ET.ParseError(f"Missing hierarchy XML: {diagnostic}; read: {raw[:200]}")
            tree = ET.fromstring(raw)
            require(tree.tag == "hierarchy", f"Unexpected UI root: {tree.tag}")
            return tree
        except (subprocess.SubprocessError, ET.ParseError) as e:
            last = e
            time.sleep(0.5)
    raise AssertionError(f"UI hierarchy unavailable: {last}")


def nodes(tree):
    return tree.iter("node")


def bounds(node):
    values = re.findall(r"\d+", node.get("bounds", ""))
    if len(values) != 4:
        return None
    left, top, right, bottom = map(int, values)
    if right <= left or bottom <= top:
        return None
    return left, top, right, bottom


def find(tree, value, prefix=False):
    for node in nodes(tree):
        for key in ("text", "content-desc"):
            text = node.get(key, "")
            if (text.startswith(value) if prefix else text == value) and bounds(node):
                return node
    return None


def expect(value, prefix=False, timeout=20):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        tree = dump()
        node = find(tree, value, prefix)
        if node is not None:
            return node
        time.sleep(0.3)
    raise AssertionError(f"Expected visible UI: {value!r}")


def click_node(node):
    l, t, r, b = bounds(node)
    point = ((l + r) // 2, (t + b) // 2)
    tap(point)
    return point


def tap(point):
    shell("input", "tap", *map(str, point))
    time.sleep(0.25)


def click(value, prefix=False):
    node = expect(value, prefix=prefix)
    require(node.get("enabled") != "false", f"Disabled UI control: {value}")
    return click_node(node)


def find_dialog_action(tree, resource_id, label):
    """Match a native dialog action by role and label, ignoring theme capitalization."""
    for node in nodes(tree):
        if (node.get("resource-id") == resource_id
                and node.get("text", "").casefold() == label.casefold()
                and bounds(node)):
            return node
    return None


def click_dialog_action(resource_id, label, timeout=20):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        node = find_dialog_action(dump(), resource_id, label)
        if node is not None:
            require(node.get("enabled") != "false", f"Disabled dialog action: {label}")
            return click_node(node)
        time.sleep(0.3)
    raise AssertionError(f"Expected dialog action: {label!r} ({resource_id})")


def expect_scroll(value, prefix=False, max_swipes=14):
    """Find a real visible node, scrolling the content if needed; never skip an assertion."""
    for attempt in range(max_swipes + 1):
        tree = dump()
        node = find(tree, value, prefix)
        if node is not None:
            return node
        if attempt == max_swipes:
            break
        scrolls = [n for n in nodes(tree) if n.get("scrollable") == "true" and bounds(n)]
        require(scrolls, f"No scroll container for {value}")
        # Prefer a vertical scroll panel rather than the dashboard's horizontal dock.
        scrolls.sort(key=lambda n: (bounds(n)[3] - bounds(n)[1]) *
                     (bounds(n)[2] - bounds(n)[0]), reverse=True)
        l, t, r, b = bounds(scrolls[0])
        x = (l + r) // 2
        shell("input", "swipe", str(x), str(t + int((b-t)*0.8)),
              str(x), str(t + int((b-t)*0.23)), "380")
        time.sleep(0.3)
    raise AssertionError(f"Could not scroll to {value!r}")


def click_scroll(value, prefix=False, max_swipes=14):
    node = expect_scroll(value, prefix, max_swipes)
    require(node.get("enabled") != "false", f"Disabled UI control: {value}")
    return click_node(node)


def back():
    shell("input", "keyevent", "4")
    time.sleep(0.3)


def launch(package, activity):
    result = shell("am", "start", "-W", "-n", f"{package}/.{activity}")
    require("Status: ok" in result, result)


def reset_app():
    # Reset only the two apps on a CI emulator. No user files or connected devices.
    for package in PACKAGES:
        shell("am", "force-stop", package)
    adb("logcat", "-c")


def inspector_home():
    launch(INSPECTOR, "MainActivity")
    for title in ("Hardware Report", "Modules", "Local Assistant", "Camera"):
        expect(title)
    click("Local Assistant")
    expect("LOCAL ASSISTANT")
    click("Home")
    click("Hardware Report")
    expect("HARDWARE REPORT")
    expect("Technical summary")
    expect("Diagnostic bundle")
    click("Home")
    expect("Modules")


def inspector_projection():
    launch(INSPECTOR, "MainActivity")
    click("Modules")
    click_scroll("CarPlay / Android Auto discovery")
    report = expect("ZLink package:", prefix=True).get("text", "")
    require("Installed and enabled: false" in report and "Accepted candidate events: 0" in report,
            "Stock emulator must not report a ZLink connection")
    require("Last reported connection: UNKNOWN" in report, "Cold start projection state must be unknown")
    click("Restart observation")
    expect("ZLink package:", prefix=True)


def inspector_dashboard():
    launch(INSPECTOR, "MainActivity")
    click("Modules")
    click("Dashboard simulation")
    expect("OFFLINE • Simulation / replay", prefix=True)
    point = click("Run demo")
    # A moving demo continually updates the UI; pause using the located button.
    time.sleep(2.0)
    tap(point)
    expect("SYNTHETIC DEMO", prefix=True)
    expect("Run demo")
    # Record in paused simulation, then verify actual session state and persistence.
    record_point = click("Record")
    time.sleep(2.0)
    tap(record_point)
    expect("Last session:", prefix=True)
    click("Replay")
    time.sleep(2.2)
    expect("OFFLINE REPLAY", prefix=True)
    shell("am", "force-stop", INSPECTOR)
    launch(INSPECTOR, "MainActivity")
    click("Modules")
    click("Dashboard simulation")
    expect("Last session:", prefix=True)


def inspector_can_replay():
    launch(INSPECTOR, "MainActivity")
    click("Modules")
    click("CAN log analyser")
    click("Sample")
    expect("OFFLINE LOG", prefix=True)
    click("Replay log")
    expect("Recorded CAN replay")
    expect("Frame 1/8", prefix=True)
    click("Next")
    expect("Frame 2/8", prefix=True)
    click("Next")
    expect("Frame 3/8", prefix=True)
    recorded = expect("Recorded frame:", prefix=True).get("text", "")
    require("1000.00 rpm" in recorded, "Expected timestamped RPM candidate")
    click("Restart")
    expect("Frame 1/8", prefix=True)
    back()
    expect("Replay log")


def inspector_can_comparison():
    launch(INSPECTOR, "MainActivity")
    click("Modules")
    click("CAN log analyser")
    click("Compare logs")
    expect("CAN log comparison", prefix=True)
    click("Comparison sample")
    report = expect("OFFLINE COMPARISON", prefix=True).get("text", "")
    require("Candidate groups: 1" in report and "rise 0400" in report, "Expected synthetic bit candidate")
    click("Candidate groups only")
    full = expect("OFFLINE COMPARISON", prefix=True).get("text", "")
    require("BASELINE_ONLY" in full and "ACTION_ONLY" in full, "Expected one-sided groups")
    back()
    expect("Compare logs")


def inspector_can_trials():
    launch(INSPECTOR, "MainActivity")
    click("Modules")
    click("CAN log analyser")
    click("Repeat trials")
    expect("CAN repeated trials", prefix=True)
    click("Trial sample")
    report = expect("REPEATED CAN TRIALS", prefix=True).get("text", "")
    require("Repeated groups: 1" in report and "control-matched groups: 1" in report, "Expected repeated synthetic candidate")
    require("conflict 02" in report, "Expected direction conflict")
    click("Repeated groups only")
    filtered = expect("REPEATED CAN TRIALS", prefix=True).get("text", "")
    require("can0 555" not in filtered, "Repeated-only filter failed")
    click("Clear trials")
    expect("0/5 captures", prefix=True)


def inspector_vision():
    launch(INSPECTOR, "MainActivity")
    click("Modules")
    click("Offline vision")
    expect("OFFLINE VISION", prefix=True)
    click_scroll("Demo sequence")
    expect("SYNTHETIC 5/5 placed", prefix=True, timeout=45)
    click_scroll("Time mask")
    expect("TIMED MASK:", prefix=True)
    click_scroll("Gain recovery: Off")
    expect("Gain recovery: On")
    click("Gain recovery: On")
    expect("Gain recovery: Off")
    click_scroll("Feature recovery: On")
    expect("Feature recovery: Off")
    click("Feature recovery: Off")
    expect("Feature recovery: On")
    click_scroll("Feature test")
    expect("Synthetic feature registration test", timeout=120)
    expect("SYNTHETIC FEATURE FALLBACK", prefix=True)
    click("OK")
    back()
    expect("Offline vision")


def launcher_navigation():
    launch(LAUNCHER, "LauncherActivity")
    expect("Vehicle status")
    expect("Navigation status")
    expect("Now playing")
    tree = dump()
    car = find(tree, "Vehicle status")
    speed = find(tree, "Speed")
    rpm = find(tree, "Engine RPM")
    route = find(tree, "Navigation status")
    media = find(tree, "Now playing")
    require(all(n is not None for n in (car, speed, rpm, route, media)), "Primary cockpit content missing")
    require(bounds(car)[3] <= bounds(speed)[1] and bounds(car)[3] <= bounds(rpm)[1], "Vehicle graphic must remain above compact readings")
    require(bounds(car)[2] < bounds(route)[0] and bounds(car)[2] < bounds(media)[0], "Vehicle and infotainment must be in distinct columns")
    require(bounds(car)[3] - bounds(car)[1] >= 32, "Vehicle illustration clipped")
    require(find(tree, "VEHICORTEX") is None and find(tree, "Vehicortex Launcher") is None, "Home must not contain branding")
    require(find(tree, "Phone") is None and find(tree, "Favorite") is None, "Retired shortcuts remain visible")
    require(find(tree, "Route data unavailable") is not None, "Unverified navigation must be unavailable")
    require(find(tree, "No active source") is not None, "No fake media source on stock emulator")
    for name in ("Previous", "Play or pause", "Next"):
        node = find(tree, name)
        require(node is not None and node.get("enabled") == "false", "Unsupported media control must be visible and disabled: " + name)
    for name in ("Apps", "Navigation", "Media", "Radio", "Camera", "Assistant", "Inspector", "Settings"):
        require(find(tree, name) is not None, "Dock item missing: " + name)
    expect("Outside")
    click("Trip A / B")
    expect("Vehicle Trip A / B")
    expect("Trip A distance")
    expect("Trip B distance")
    click("Home")
    click("Navigation")
    expect("Open navigation")
    expect("Enable location")
    click_scroll("Edit destinations")
    expect("Saved destinations")
    click_dialog_action("android:id/button2", "Cancel")
    click("Home")
    click("Media")
    click_scroll("Media source")
    expect("Auto")
    back()
    click("Home")
    expect("Vehicle status")
    click("Assistant")
    expect("Cortex")
    expect("Ready to listen")
    expect("Microphone permission required · manual or steering activation")
    microphone = expect("Enable microphone")
    cancel = expect("Cancel")
    require(microphone.get("enabled") != "false" and cancel.get("enabled") != "false",
            "Cortex controls must be visible and enabled without scrolling")
    click_node(cancel)
    expect("Vehicle status")
    click("Assistant")
    expect("Ready to listen")
    click("Home")
    click("Apps")
    expect("Applications")
    # API 29 may not expose an EditText hint in text/content-desc.
    tree = dump()
    editor = find(tree, "Search apps")
    if editor is None:
        editors = [n for n in nodes(tree) if n.get("class") == "android.widget.EditText" and bounds(n)]
        require(len(editors) == 1, "Expected one visible app-search field")
        editor = editors[0]
    click_node(editor)
    shell("input", "text", "zzvehicortexnomatchzz")
    expect("No matching apps")
    back()
    # The keyboard and activity are independent; Home is in the UI toolbar.
    if find(dump(), "Applications") is not None:
        click("Home")
    expect("Vehicle status")
    # Approximate location permission must enable the navigation control without
    # requiring a precise GPS fix. Do not inject or accept mock vehicle readings.
    shell("pm", "grant", LAUNCHER, "android.permission.ACCESS_COARSE_LOCATION")
    try:
        click("Navigation")
        expect("Navigation location: On")
        click_scroll("Navigation location: On")
        expect("Navigation location off")
        click_scroll("Navigation location: Off")
        expect("Navigation location: On")
        click_scroll("Location names: On")
        click_scroll("Location names: Off")
        expect_scroll("Location names: On")
    finally:
        shell("pm", "revoke", LAUNCHER, "android.permission.ACCESS_COARSE_LOCATION")


def launcher_scenario():
    launch(LAUNCHER, "LauncherActivity")
    expect("Vehicle status")
    click("Vehicle status")
    expect("Vehicle data")
    expect("Live signals: 0/41", prefix=True)
    click_scroll("Replay scenario")
    expect("PARKED SCENARIO — NOT LIVE")
    expect("DEMO • 0.0 /", prefix=True)
    point = click("Replay scenario")
    time.sleep(2.1)
    tap(point)
    status = expect("DEMO • ", prefix=True).get("text", "")
    require(float(re.search(r"DEMO • ([0-9.]+)", status).group(1)) > 0, status)
    click_scroll("Reset scenario")
    expect("DEMO • 0.0 /", prefix=True)
    click("Home")
    expect("Vehicle status")
    require(find(dump(), "PARKED SCENARIO", prefix=True) is None, "Demo leaked onto live page")


def launcher_preferences():
    launch(LAUNCHER, "LauncherActivity")
    click("Settings")
    expect("Launcher settings")
    expect("Vehicortex Launcher")
    click_scroll("Vehicle color: Silver")
    click("Blue")
    click_scroll("Vehicle color: Blue")
    click("Silver")
    click_scroll("Dashboard cards: 4")
    # Verify persistent two-card setting across relaunch, not just button toggling.
    shell("am", "force-stop", LAUNCHER)
    launch(LAUNCHER, "LauncherActivity")
    click("Settings")
    click_scroll("Dashboard cards: 2")
    # Resetting from the 2-card setting is also exercised.
    click_scroll("Dashboard cards: 4")
    click_scroll("Reset dashboard cards")
    click_scroll("Dashboard cards: 4")
    click_scroll("Reset dashboard cards")
    click_scroll("Hey Cortex: On")
    click_scroll("Hey Cortex: Off")
    click_scroll("Voice steering key: On")
    click_scroll("Voice steering key: Off")
    click_scroll("Download Turkish voice model")
    expect("Download from the official Vosk server using your internet connection.")
    require(find_dialog_action(dump(), "android:id/button3", "Choose ZIP") is not None, "Manual ZIP fallback missing")
    click_dialog_action("android:id/button2", "Cancel")
    expect("Download Turkish voice model")
    require(find(dump(), "Import Turkish voice model") is None, "Duplicate model action visible")
    click("Home")
    expect("Vehicle status")
    expect("Hey Cortex model pending")
    # Disposable emulator only. Without host audio, a genuine unavailable state is valid.
    shell("pm", "grant", LAUNCHER, "android.permission.RECORD_AUDIO")
    try:
        expect("Hey Cortex model pending")
        expect("Vehicle status")
        click("Assistant")
        deadline = time.monotonic() + 15
        while True:
            tree = dump()
            if any(find(tree, state) is not None for state in ("Listening…", "Microphone unavailable", "Listening ended")):
                break
            require(time.monotonic() < deadline, "Cortex microphone startup did not settle")
            time.sleep(0.3)
        click("Cancel")
        expect("Vehicle status")
        expect("Hey Cortex model pending")
    finally:
        shell("pm", "revoke", LAUNCHER, "android.permission.RECORD_AUDIO")


def system_problem(expected_pid):
    """Distinguish a dead/restarted Android framework from a failed UI assertion."""
    try:
        log = adb("logcat", "-b", "crash", "-d", "-s", "AndroidRuntime:E")
        if "*** FATAL EXCEPTION IN SYSTEM PROCESS" in log:
            return "Android framework fatal crash (see crash log)"
        pid = shell("pidof", "system_server")
        if not pid or pid != expected_pid:
            return f"Android system_server restarted/disappeared: {expected_pid} -> {pid}"
        if "Service package: found" not in shell("service", "check", "package"):
            return "Android package service unavailable"
    except (subprocess.SubprocessError, OSError) as e:
        return f"Android framework health check failed: {e}"
    return None


def has_app_crash():
    log = adb("logcat", "-d", "-s", "AndroidRuntime:E")
    return re.search(r"Process: com\.vehicortex\.(inspector|launcher),", log) is not None


def capture_failure(name):
    # The emulator contains synthetic/test data only. Store screenshot, not raw hardware export.
    try:
        (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))
    except Exception:
        pass
    try:
        (OUT / f"{name}-crash.txt").write_text(adb("logcat", "-b", "crash", "-d", "-s", "AndroidRuntime:E"))
    except Exception:
        pass
    try:
        (OUT / f"{name}-system.txt").write_text(
            adb("logcat", "-b", "main", "-b", "system", "-b", "crash", "-d", "-t", "2000"))
    except Exception:
        pass


def main():
    require(shell("getprop", "ro.kernel.qemu") == "1", "UI tests require a disposable emulator")
    require(os.environ.get("ANDROID_SERIAL") == "emulator-5554", "Unexpected emulator serial")
    shell("wm", "size", "1024x600")
    shell("wm", "density", "240")
    shell("input", "keyevent", "82")
    sdk = shell("getprop", "ro.build.version.sdk")
    require(sdk == os.environ.get("ANDROID_API"), f"Unexpected API: {sdk}")
    require("Override size: 1024x600" in shell("wm", "size"), "Target resolution was not applied")
    system_pid = shell("pidof", "system_server")
    require(system_pid.isdigit(), "Android system_server is not ready")
    suite = ET.Element("testsuite", name=f"Vehicortex UI API {sdk}")
    cases = [inspector_home, inspector_dashboard, inspector_can_replay, inspector_can_comparison, inspector_can_trials, inspector_vision,
             launcher_navigation, launcher_scenario, launcher_preferences]
    # Projection diagnostics were introduced by Inspector 0.16, independently of Cortex.
    inspector_info = shell("dumpsys", "package", INSPECTOR)
    version = re.search(r"\bversionCode=(\d+)", inspector_info)
    if version and int(version.group(1)) >= 23:
        cases.insert(1, inspector_projection)
    failures = 0
    blocked = 0
    passed = 0
    framework_failure = None
    lines = [f"### Android API {sdk} — 1024×600 UI regressions", "", "| Test | Result |", "|---|---|"]
    try:
        for case in cases:
            start = time.monotonic()
            entry = ET.SubElement(suite, "testcase", name=case.__name__, classname="vehicortex.ui")
            if framework_failure:
                blocked += 1
                ET.SubElement(entry, "skipped", message="Blocked by Android framework failure")
                result = "BLOCKED (framework)"
            else:
                try:
                    framework_failure = system_problem(system_pid)
                    require(not framework_failure, framework_failure)
                    reset_app()
                    case()
                    framework_failure = system_problem(system_pid)
                    require(not framework_failure, framework_failure)
                    require(not has_app_crash(), "AndroidRuntime crash detected")
                    result = "PASS"
                    passed += 1
                except Exception as e:
                    failures += 1
                    # Preserve the first crash and stop cascading false UI failures.
                    framework_failure = framework_failure or system_problem(system_pid)
                    failure = ET.SubElement(entry, "failure", message=framework_failure or str(e))
                    failure.text = traceback.format_exc()
                    capture_failure(case.__name__)
                    result = "FAIL (framework)" if framework_failure else "FAIL"
                    if framework_failure:
                        print(framework_failure, flush=True)
                    print(failure.text, flush=True)
            entry.set("time", f"{time.monotonic() - start:.2f}")
            lines.append(f"| {case.__name__} | {result} |")
            print(f"{result}: {case.__name__}", flush=True)
    finally:
        suite.set("tests", str(len(cases)))
        suite.set("failures", str(failures))
        suite.set("skipped", str(blocked))
        ET.ElementTree(suite).write(OUT / "junit.xml", encoding="utf-8", xml_declaration=True)
        lines.append(f"\n**{passed}/{len(cases)} passed; {failures} failed; {blocked} blocked**\n")
        summary = "\n".join(lines)
        (OUT / "summary.md").write_text(summary, encoding="utf-8")
        if os.environ.get("GITHUB_STEP_SUMMARY"):
            with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as f:
                f.write(summary)
        for arg in ("size", "density"):
            try:
                shell("wm", arg, "reset")
            except Exception:
                pass
    return 1 if failures else 0


if __name__ == "__main__":
    raise SystemExit(main())
