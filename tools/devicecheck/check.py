import hashlib
import json
import os
import re
import subprocess
import sys
import time
import urllib.request
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
PKG = "dev.starkbit.saki.debug"
PORT = 8765
SERVER = f"http://127.0.0.1:{PORT}"
TRANSCRIPT = "check one two"
IME = f"{PKG}/dev.starkbit.saki.SakiKeyboard"
CHECK_SCREEN = f"{PKG}/dev.starkbit.saki.devicecheck.DeviceCheckActivity"
STATE_FILE = "device_check_state.json"
PREFS = f"""<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="backend_type">openai</string>
    <string name="openai_endpoint">{SERVER}/v1/audio/transcriptions</string>
    <string name="openai_api_key">device-check</string>
    <string name="openai_model">fake</string>
    <string name="endpoint1_name">Check</string>
    <string name="endpoint1_url">{SERVER}/endpoint/1</string>
    <boolean name="imeModeAuto" value="false" />
    <boolean name="imeToolbarExpanded" value="true" />
    <int name="imeSendTarget" value="0" />
</map>
"""


def sdk_adb():
    with open(os.path.join(ROOT, "local.properties")) as f:
        sdk = re.search(r"sdk\.dir=(.*)", f.read()).group(1).strip()
    return os.path.join(sdk, "platform-tools", "adb")


ADB = [sdk_adb()] + (["-s", os.environ["DEVICE"]] if os.environ.get("DEVICE") else [])


def adb(*args, stdin=None, check=True):
    r = subprocess.run(ADB + list(args), input=stdin, capture_output=True, text=True)
    if check and r.returncode != 0:
        raise RuntimeError(f"adb {' '.join(args)} failed: {r.stderr.strip() or r.stdout.strip()}")
    return r.stdout


def shell(cmd, stdin=None, check=True):
    return adb("shell", cmd, stdin=stdin, check=check)


def server(path, data=None):
    req = urllib.request.Request(SERVER + path, data=data, method="POST" if data is not None else "GET")
    with urllib.request.urlopen(req, timeout=5) as r:
        return r.read().decode()


def events(prefix):
    return [e for e in json.loads(server("/log")) if e["path"].startswith(prefix)]


def nodes():
    raw = adb("exec-out", "uiautomator", "dump", "--windows", "/dev/tty", check=False)
    if "<hierarchy" not in raw:
        raw = adb("exec-out", "uiautomator", "dump", "/dev/tty")
    found = []
    for xml in re.findall(r"<hierarchy.*?</hierarchy>", raw, re.S):
        found.extend(ET.fromstring(xml).iter("node"))
    return found


KEYBOARD_KEY = re.compile(r"btn[A-Z]")
ALL_KEYS = {"btnBullet", "btnDot", "btnSpace", "btnDash", "btnDel", "btnEnter", "btnRecord", "btnSendTarget",
            "btnModeAuto", "btnToolbarToggle"}
KEYS = {}


def node(rid):
    found = None
    for n in nodes():
        name = n.get("resource-id", "").removeprefix(f"{PKG}:id/")
        if KEYBOARD_KEY.match(name) and n.get("bounds"):
            KEYS[name] = center(n)
        if name == rid:
            found = n
    return found


def position(rid):
    if rid in KEYS:
        return KEYS[rid]
    return center(wait(rid, lambda: node(rid)))


def center(n):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
    return (x1 + x2) // 2, (y1 + y2) // 2


def present(value):
    if isinstance(value, ET.Element):
        return True
    return value is not None and value is not False and value != "" and value != []


def wait(what, fn, timeout=10):
    began = time.time()
    end = began + timeout
    while time.time() < end:
        try:
            value = fn()
        except OSError:
            value = None
        if present(value):
            if time.time() - began > 2:
                print(f"  slow: {time.time() - began:.1f} s waiting for {what}")
            return value
        time.sleep(0.1)
    raise AssertionError(f"timed out waiting for {what}")


def tap(rid):
    x, y = position(rid)
    shell(f"input tap {x} {y}")
    time.sleep(0.1)


def hold(rid, ms):
    x, y = position(rid)
    shell(f"input swipe {x} {y} {x} {y} {ms}")


def drag(rid, dx_dp):
    x, y = position(rid)
    density = int(re.search(r"(\d+)", shell("wm density").split(":")[-1]).group(1)) / 160
    shell(f"input swipe {x} {y} {x + int(dx_dp * density)} {y} 600")
    time.sleep(0.1)


def check_screen_state():
    raw = shell(f"run-as {PKG} cat files/{STATE_FILE}", check=False)
    try:
        return json.loads(raw)
    except ValueError:
        return None


def field_text():
    state = check_screen_state()
    return state["text"] if state else None


def now():
    return shell("date '+%m-%d %H:%M:%S.%N'").strip()[:18]


def logged(since, tag, prefix):
    log = shell(f"logcat -d -v raw -T '{since}' -s {tag}:D", check=False)
    return re.findall(rf"^{re.escape(prefix)}(.*)$", log, re.M)


def pref(name):
    xml = shell(f"run-as {PKG} cat shared_prefs/{PKG}_preferences.xml", check=False)
    m = re.search(rf'name="{re.escape(name)}"(?: value="([^"]*)" />|>([^<]*)<)', xml)
    return (m.group(1) or m.group(2)) if m else None


def strings():
    lang = shell("getprop persist.sys.locale", check=False).strip().replace("-", "-r", 1)
    found = {}
    for folder in ("values", f"values-{lang.split('-r')[0]}", f"values-{lang}"):
        path = os.path.join(ROOT, "app/src/main/res", folder, "strings.xml")
        if os.path.exists(path):
            found.update({e.get("name"): e.text for e in ET.parse(path).getroot().iter("string")})
    return found


def label(name, *args):
    text = STRINGS[name].replace("\\'", "'")
    for i, arg in enumerate(args, 1):
        text = re.sub(rf"%{i}\$[sd]", lambda m: str(arg), text)
        text = re.sub(r"%[sd]", lambda m: str(arg), text, count=1)
    return text


def keyboard_statuses(since):
    return logged(since, "KeyboardService", "Status: ")


def fail(path, **how):
    server("/fail", json.dumps({"path": path, **how}).encode())


def wait_status(what, since, matches):
    try:
        wait(what, lambda: any(matches(s) for s in keyboard_statuses(since)), 15)
    except AssertionError:
        raise AssertionError(f"timed out waiting for {what}; the keyboard showed {keyboard_statuses(since) or 'nothing'}")


def quick_record_finished(since):
    return logged(since, "QuickRecord", "Finished: ")


def keyboard_shown():
    return "mInputShown=true" in shell("dumpsys input_method | grep mInputShown", check=False)


def leave_check_screen():
    KEYS.clear()


def open_check_screen():
    on_top = KEYS and f"{CHECK_SCREEN}" in shell("dumpsys activity activities | grep topResumedActivity", check=False)
    if not on_top:
        KEYS.clear()
    shell(f"run-as {PKG} rm -f files/{STATE_FILE}", check=False)
    shell(f"am start -n {CHECK_SCREEN} --activity-clear-top")
    wait("the device check screen with an empty field", lambda: check_screen_state() == {"text": "", "enter": 0}, 15)
    wait("the keyboard", keyboard_shown, 15)
    if not KEYS:
        time.sleep(0.5)
        wait("every key of the settled keyboard", lambda: node("btnRecord") is not None and ALL_KEYS <= KEYS.keys(), 15)


def check_keys():
    open_check_screen()
    tap("btnBullet")
    tap("btnDot")
    tap("btnSpace")
    tap("btnDash")
    wait("'- . -' in the field", lambda: field_text() == "- . -")
    tap("btnDel")
    wait("delete to remove the dash", lambda: field_text() == "- . ")
    shell("input text don\\'t")
    wait("a typed word", lambda: field_text() == "- . don't")
    tap("btnDel")
    wait("delete to remove the whole word", lambda: field_text() == "- . ")
    tap("btnDel")
    wait("delete to remove only the space", lambda: field_text() == "- .")
    tap("btnEnter")
    wait("enter to run the field's action", lambda: (check_screen_state() or {}).get("enter") == 1)


def check_cursor_drag():
    open_check_screen()
    shell("input text abcdef")
    wait("typed text", lambda: field_text() == "abcdef")
    drag("btnSpace", -40)
    tap("btnDot")
    text = wait("the dot", lambda: field_text() if field_text() and "." in field_text() else None)
    assert not text.endswith("."), f"dragging on space did not move the cursor: {text!r}"


def record(rid="btnRecord"):
    hold(rid, 1200)


def check_dictation_at_cursor():
    open_check_screen()
    server("/reset", b"")
    record()
    wait("the transcript in the field", lambda: TRANSCRIPT in (field_text() or ""), 15)
    calls = events("/v1/audio/transcriptions")
    assert len(calls) == 1, f"expected one transcription request, got {len(calls)}"
    assert calls[0]["auth"] == "Bearer device-check", "the API key was not sent"
    assert not events("/endpoint/"), "typing at the cursor also sent to an endpoint"


def check_send_target():
    open_check_screen()
    server("/reset", b"")
    tap("btnSendTarget")
    wait("send target 1 saved", lambda: pref("imeSendTarget") == "1")
    record()
    sent = wait("a POST to endpoint 1", lambda: events("/endpoint/1"), 15)
    assert TRANSCRIPT in sent[0]["body"], f"endpoint body has no transcript: {sent[0]['body']!r}"
    assert field_text() == "", "sending to an endpoint also typed into the field"
    tap("btnSendTarget")
    wait("send target back to the cursor", lambda: pref("imeSendTarget") == "0")


def check_toggles_are_saved():
    open_check_screen()
    expanded = dict(KEYS)
    for rid, key, moves_keys in (("btnModeAuto", "imeModeAuto", False),
                                 ("btnToolbarToggle", "imeToolbarExpanded", True)):
        before = pref(key)
        tap(rid)
        wait(f"{key} to change", lambda: pref(key) != before)
        if moves_keys:
            KEYS.clear()
        tap(rid)
        wait(f"{key} to change back", lambda: pref(key) == before)
        KEYS.update(expanded)


def check_quick_record():
    leave_check_screen()
    shell("input keyevent KEYCODE_HOME")
    server("/reset", b"")
    start = f"am start -n {PKG}/dev.starkbit.saki.QuickRecordActivity --ei endpoint 1"
    shell(start)
    time.sleep(1.2)
    shell(start)
    sent = wait("quick record to POST to endpoint 1", lambda: events("/endpoint/1"), 15)
    assert TRANSCRIPT in sent[0]["body"], f"endpoint body has no transcript: {sent[0]['body']!r}"


def check_server_error():
    open_check_screen()
    server("/reset", b"")
    fail("/v1/audio/transcriptions", code=500, body="boom")
    since = now()
    record()
    expected = label("status_with_detail", label("status_server_rejected"), "500: boom")
    wait_status(f"the server error {expected!r} in the keyboard", since, lambda s: s == expected)
    assert field_text() == "", "a failed transcription typed into the field"


def check_network_error():
    open_check_screen()
    server("/reset", b"")
    fail("/v1/audio/transcriptions", drop=True)
    since = now()
    record()
    prefix = label("status_network_error")
    wait_status(f"a network error {prefix!r} in the keyboard", since, lambda s: s.startswith(prefix))
    assert field_text() == "", "a failed transcription typed into the field"


def with_send_target(fn):
    tap("btnSendTarget")
    wait("send target 1 saved", lambda: pref("imeSendTarget") == "1")
    try:
        fn()
    finally:
        tap("btnSendTarget")
        wait("send target back to the cursor", lambda: pref("imeSendTarget") == "0")


def check_endpoint_error():
    open_check_screen()
    server("/reset", b"")
    fail("/endpoint/1", code=503)
    expected = label("endpoint_failed", "Check", label("send_failed_http", 503))

    def send():
        since = now()
        record()
        wait_status(f"the endpoint error {expected!r} in the keyboard", since, lambda s: s == expected)

    with_send_target(send)


def check_quick_record_error():
    leave_check_screen()
    shell("input keyevent KEYCODE_HOME")
    server("/reset", b"")
    fail("/endpoint/1", code=503)
    since = now()
    start = f"am start -n {PKG}/dev.starkbit.saki.QuickRecordActivity --ei endpoint 1"
    shell(start)
    time.sleep(1.2)
    shell(start)
    finished = wait("quick record to finish", lambda: quick_record_finished(since), 15)
    expected = label("endpoint_failed", "Check", label("send_failed_http", 503))
    assert finished == [expected], f"quick record showed {finished}, expected {expected!r}"


def voice_input_shown():
    return "VoiceInputActivity" in shell("dumpsys activity activities | grep topResumedActivity", check=False)


def check_voice_input():
    leave_check_screen()
    shell("input keyevent KEYCODE_HOME")
    server("/reset", b"")
    since = now()
    shell(f"am start -a android.speech.action.RECOGNIZE_SPEECH -n {PKG}/dev.starkbit.saki.SakiVoiceInputActivity")
    listening = label("voice_input_listening")
    wait("the voice input dialog to listen", lambda: (getattr(node("tv_status"), "get", lambda k: None)("text")) == listening)
    time.sleep(1.2)
    tap("btnRecord")
    wait("the voice input dialog to return the text", lambda: logged(since, "VoiceInputActivity", "Returned a result"), 15)
    assert len(events("/v1/audio/transcriptions")) == 1, "the voice input dialog did not transcribe once"
    wait("the voice input dialog to close", lambda: not voice_input_shown())


def open_dictionary_screen():
    leave_check_screen()
    shell(f"am start -n {PKG}/dev.starkbit.saki.settings.SettingsActivity --activity-clear-task")
    tap("row_dictionary")


def check_dictionary():
    open_dictionary_screen()
    tap("btn_dictionary_add")
    shell("input text one")
    tap("edit_dictionary_written")
    shell("input text 1")
    wait("the entry to be saved", lambda: re.search(r"one.*1", pref("dictionary") or ""))
    open_check_screen()
    server("/reset", b"")
    record()
    expected = TRANSCRIPT.replace("one", "1")
    wait(f"{expected!r} in the field", lambda: expected in (field_text() or ""), 15)
    open_dictionary_screen()
    tap("btn_dictionary_delete")
    wait("the entry to be deleted", lambda: pref("dictionary") == "[]")


def dismiss_notices():
    found = nodes()
    ok = [n for n in found if n.get("resource-id") == "android:id/button1"]
    if ok:
        x, y = center(ok[0])
        shell(f"input tap {x} {y}")
        return None
    return any(n.get("resource-id") == f"{PKG}:id/tvResult" for n in found)


def check_test_screen():
    leave_check_screen()
    server("/reset", b"")
    shell(f"am start -n {PKG}/dev.starkbit.saki.MainActivity")
    wait("the test screen, after dismissing its first-run notices", dismiss_notices, 20)
    record()
    wait("the transcript on the test screen",
         lambda: TRANSCRIPT in (getattr(node("tvResult"), "get", lambda k: None)("text") or ""), 15)


def describe_screen():
    ours = [n for n in nodes() if n.get("package") in (PKG, "android")]
    shown = [f"{n.get('resource-id', '').split('/')[-1] or n.get('class', '').split('.')[-1]}"
             + (f"={n.get('text')!r}" if n.get("text") else "") for n in ours]
    return ", ".join(x for x in shown if x) or "nothing from the debug app"


STRINGS = {}

CHECKS = [check_keys, check_cursor_drag, check_dictation_at_cursor, check_send_target,
          check_toggles_are_saved, check_quick_record, check_voice_input, check_test_screen, check_server_error,
          check_network_error, check_endpoint_error, check_quick_record_error, check_dictionary]


def install(apk):
    with open(apk, "rb") as f:
        local = hashlib.file_digest(f, "sha256").hexdigest()
    installed = shell(f"pm path {PKG} | head -1 | cut -d: -f2", check=False).strip()
    if installed and local in shell(f"sha256sum {installed}", check=False):
        return
    adb("push", apk, "/data/local/tmp/saki-check.apk")
    shell("pm install -r -g /data/local/tmp/saki-check.apk")
    shell("rm /data/local/tmp/saki-check.apk")


def setup():
    if "device" not in adb("get-state", check=False):
        sys.exit("No device. Is USB debugging on and the phone unlocked?")
    window = shell("dumpsys window", check=False)
    if re.search(r"mKeyguardShowing=true|isKeyguardShowing=true|mShowingLockscreen=true", window):
        sys.exit("The phone is locked. Unlock it and run again.")
    apk = os.path.join(ROOT, "app/build/outputs/apk/debug/app-debug.apk")
    install(apk)
    shell(f"am force-stop {PKG}")
    shell(f"run-as {PKG} sh -c 'mkdir -p shared_prefs && cat > shared_prefs/{PKG}_preferences.xml'", stdin=PREFS)
    adb("reverse", f"tcp:{PORT}", f"tcp:{PORT}")
    previous = shell("settings get secure default_input_method").strip()
    shell(f"ime enable {IME}")
    shell(f"ime set {IME}")
    shell("input keyevent KEYCODE_WAKEUP")
    STRINGS.update(strings())
    return previous


def teardown(previous_ime):
    if previous_ime and previous_ime != "null":
        shell(f"ime set {previous_ime}", check=False)
    shell(f"ime disable {IME}", check=False)
    adb("reverse", "--remove", f"tcp:{PORT}", check=False)
    shell(f"am force-stop {PKG}", check=False)
    shell("input keyevent KEYCODE_HOME", check=False)


def main():
    fake = subprocess.Popen([sys.executable, "-I", os.path.join(os.path.dirname(__file__), "fake_server.py"), str(PORT)])
    try:
        wait("the fake server", lambda: server("/log") is not None)
        previous = setup()
        try:
            failed = 0
            began_all = time.time()
            wanted = sys.argv[1:]
            for check in CHECKS:
                if wanted and check.__name__ not in wanted:
                    continue
                began = time.time()
                try:
                    check()
                    print(f"PASS {check.__name__} ({time.time() - began:.1f} s)")
                except Exception as e:
                    failed += 1
                    print(f"FAIL {check.__name__} ({time.time() - began:.1f} s): {e}")
                    print("  on screen: " + describe_screen())
            print(f"{'FAILED' if failed else 'PASSED'} in {time.time() - began_all:.0f} s")
        finally:
            teardown(previous)
    finally:
        fake.terminate()
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
