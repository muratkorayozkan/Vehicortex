"""Host-side regression tests for the emulator harness (no ADB/device required)."""
import contextlib
import io
import os
import subprocess
import tempfile
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path
from unittest.mock import patch

import android_ui_smoke as smoke


class DialogActionTests(unittest.TestCase):
    def test_native_dialog_label_is_case_insensitive(self):
        for label in ("Cancel", "CANCEL"):
            root = ET.fromstring(f'<hierarchy><node text="{label}" resource-id="android:id/button2" bounds="[10,10][70,40]"/></hierarchy>')
            self.assertIsNotNone(smoke.find_dialog_action(root, "android:id/button2", "Cancel"))

    def test_wrong_role_or_hidden_action_is_rejected(self):
        root = ET.fromstring('<hierarchy><node text="CANCEL" resource-id="android:id/button1" bounds="[10,10][70,40]"/><node text="Cancel" resource-id="android:id/button2" bounds="[0,0][0,0]"/></hierarchy>')
        self.assertIsNone(smoke.find_dialog_action(root, "android:id/button2", "Cancel"))


class ScrollLookupTests(unittest.TestCase):
    def test_offscreen_control_is_found_after_swipe(self):
        before = ET.fromstring('<hierarchy><node scrollable="true" bounds="[0,40][1000,570]"/></hierarchy>')
        after = ET.fromstring('<hierarchy><node text="Edit destinations" enabled="true" bounds="[20,400][300,450]"/></hierarchy>')
        with patch.object(smoke, "dump", side_effect=[before, after]), patch.object(smoke, "shell") as shell, patch.object(smoke.time, "sleep"):
            node = smoke.expect_scroll("Edit destinations")
            self.assertEqual(node.get("text"), "Edit destinations")
            shell.assert_called_once()
            self.assertEqual(shell.call_args.args[:2], ("input", "swipe"))

    def test_missing_control_still_fails_after_bounded_scroll(self):
        tree = ET.fromstring('<hierarchy><node scrollable="true" bounds="[0,40][1000,570]"/></hierarchy>')
        with patch.object(smoke, "dump", return_value=tree), patch.object(smoke, "shell") as shell, patch.object(smoke.time, "sleep"):
            with self.assertRaisesRegex(AssertionError, "Could not scroll to"):
                smoke.expect_scroll("Edit destinations", max_swipes=2)
            self.assertEqual(shell.call_count, 2)

    def test_disabled_scrolled_control_is_not_clicked(self):
        tree = ET.fromstring('<hierarchy><node text="Edit destinations" enabled="false" bounds="[20,400][300,450]"/></hierarchy>')
        with patch.object(smoke, "dump", return_value=tree), patch.object(smoke, "click_node") as click:
            with self.assertRaisesRegex(AssertionError, "Disabled UI control"):
                smoke.click_scroll("Edit destinations")
            click.assert_not_called()


class FrameworkHealthTests(unittest.TestCase):
    def test_healthy(self):
        with patch.object(smoke, "adb", return_value=""), patch.object(
            smoke, "shell", side_effect=["1911", "Service package: found"]
        ):
            self.assertIsNone(smoke.system_problem("1911"))

    def test_system_oom(self):
        log = "*** FATAL EXCEPTION IN SYSTEM PROCESS: Thread-116\njava.lang.OutOfMemoryError"
        with patch.object(smoke, "adb", return_value=log):
            self.assertIn("framework fatal crash", smoke.system_problem("1911"))

    def test_restart(self):
        with patch.object(smoke, "adb", return_value=""), patch.object(
            smoke, "shell", return_value="2020"
        ):
            self.assertIn("restarted", smoke.system_problem("1911"))

    def test_service_unavailable(self):
        with patch.object(smoke, "adb", return_value=""), patch.object(
            smoke, "shell", side_effect=["1911", "Service package: not found"]
        ):
            self.assertIn("package service unavailable", smoke.system_problem("1911"))

    def test_adb_failure(self):
        with patch.object(smoke, "adb", side_effect=subprocess.TimeoutExpired("adb", 30)):
            self.assertIn("health check failed", smoke.system_problem("1911"))

    def test_app_crash_is_not_system_crash(self):
        with patch.object(smoke, "adb", return_value="Process: com.vehicortex.inspector, PID: 123"), patch.object(
            smoke, "shell", side_effect=["1911", "Service package: found"]
        ):
            self.assertIsNone(smoke.system_problem("1911"))
            self.assertTrue(smoke.has_app_crash())


class ReportingTests(unittest.TestCase):
    def run_suite(self, app_failure=False, framework_failure=False, inspector_version=23):
        cases = ("inspector_home", "inspector_projection", "inspector_dashboard", "inspector_can_replay",
                 "inspector_can_comparison", "inspector_can_trials", "inspector_vision",
                 "launcher_navigation", "launcher_scenario", "launcher_preferences")
        calls = []

        def shell(*args):
            return {("getprop", "ro.kernel.qemu"): "1",
                    ("getprop", "ro.build.version.sdk"): "29",
                    ("wm", "size"): "Override size: 1024x600",
                    ("pidof", "system_server"): "1911",
                    ("dumpsys", "package", smoke.INSPECTOR): f"versionCode={inspector_version}"}.get(args, "")

        def fn(name):
            def scenario():
                calls.append(name)
                if name == "inspector_dashboard" and (app_failure or framework_failure):
                    raise AssertionError("UI unreachable")
            scenario.__name__ = name
            return scenario

        def health(_):
            if framework_failure and "inspector_dashboard" in calls:
                return "Android framework fatal crash"
            return None

        with tempfile.TemporaryDirectory() as tmp, contextlib.ExitStack() as stack:
            stack.enter_context(patch.dict(os.environ, {"ANDROID_SERIAL": "emulator-5554", "ANDROID_API": "29", "GITHUB_STEP_SUMMARY": ""}))
            stack.enter_context(patch.object(smoke, "OUT", Path(tmp)))
            for name in cases:
                stack.enter_context(patch.object(smoke, name, fn(name)))
            for name, kwargs in (("shell", {"side_effect": shell}), ("system_problem", {"side_effect": health}),
                                 ("reset_app", {}), ("has_app_crash", {"return_value": False}), ("capture_failure", {})):
                stack.enter_context(patch.object(smoke, name, **kwargs))
            stack.enter_context(contextlib.redirect_stdout(io.StringIO()))
            code = smoke.main()
            root = ET.parse(Path(tmp) / "junit.xml").getroot()
            summary = (Path(tmp) / "summary.md").read_text()
        return code, root, summary, calls

    def test_pass(self):
        code, root, summary, calls = self.run_suite()
        self.assertEqual((code, root.get("failures"), root.get("skipped"), len(calls)), (0, "0", "0", 10))
        self.assertIn("10/10 passed", summary)

    def test_previous_inspector_version_keeps_launcher_gate(self):
        code, root, summary, calls = self.run_suite(inspector_version=22)
        self.assertEqual((code, root.get("failures"), len(calls)), (0, "0", 9))
        self.assertNotIn("inspector_projection", calls)
        self.assertIn("launcher_preferences", calls)
        self.assertIn("9/9 passed", summary)

    def test_real_ui_failure_remains_failure(self):
        code, root, summary, calls = self.run_suite(app_failure=True)
        self.assertEqual((code, root.get("failures"), root.get("skipped"), len(calls)), (1, "1", "0", 10))
        self.assertIn("9/10 passed", summary)

    def test_framework_failure_blocks_remaining_cases_and_fails_gate(self):
        code, root, summary, calls = self.run_suite(framework_failure=True)
        self.assertEqual((code, root.get("failures"), root.get("skipped"), len(calls)), (1, "1", "7", 3))
        self.assertIn("2/10 passed; 1 failed; 7 blocked", summary)
        self.assertIn("Android framework fatal crash", root.find("testcase/failure").get("message"))


if __name__ == "__main__":
    unittest.main()
