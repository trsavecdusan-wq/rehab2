"""Local, explicitly invoked UI access on the authorized development tablet.

Uses existing application login paths, never changes PINs or Android security.
No installed receiver, exported activity, permanent session or production bypass.
An existing non-default administrator PIN still requires the owner's entry.
"""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]


def parse_bounds(value):
    # Off-screen Android nodes can have negative or inverted clipped bounds.
    # Dropping '-' would turn an invisible control into a plausible tap target.
    match = re.fullmatch(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]', value or '')
    if match is None:
        raise RuntimeError('Malformed control bounds')
    return tuple(map(int, match.groups()))


def visible_node(tree, resource_id):
    matches = [n for n in tree.iter('node') if n.get('resource-id') == resource_id]
    if len(matches) != 1:
        raise RuntimeError('Expected control is not uniquely visible: ' + resource_id)
    node = matches[0]
    bounds = parse_bounds(node.get('bounds'))
    root = next(tree.iter('node'))
    screen = parse_bounds(root.get('bounds'))
    if (node.get('package') != 'com.rehab2' or node.get('visible') == 'false'
            or node.get('enabled') == 'false' or len(bounds) != 4 or len(screen) != 4
            or not screen[0] <= bounds[0] < bounds[2] <= screen[2]
            or not screen[1] <= bounds[1] < bounds[3] <= screen[3]):
        raise RuntimeError('Control is outside the actual REHAB window')
    return node, ((bounds[0] + bounds[2]) // 2, (bounds[1] + bounds[3]) // 2)


class Device:
    def __init__(self, adb, serial, model):
        self.adb, self.serial, self.model = adb, serial, model
        self.events = []

    def run(self, *args):
        result = subprocess.run([self.adb, '-s', self.serial, *args], capture_output=True, timeout=30)
        if result.returncode:
            # Never include arguments, stdout or stderr: input may contain a PIN.
            raise RuntimeError('ADB action failed; no alternate device was selected')
        return result.stdout.decode('utf-8', errors='replace')

    def verify(self):
        if self.run('get-state').strip() != 'device':
            raise RuntimeError('Selected tablet is not authorized/online')
        if self.run('shell', 'getprop', 'ro.product.model').strip() != self.model:
            raise RuntimeError('Selected device model does not match')

    def snapshot(self):
        self.verify()
        output = self.run('shell', 'am', 'instrument', '-w', 'com.novarehab.ui850/.DumpInstrumentation')
        if 'INSTRUMENTATION_CODE: -1' not in output:
            raise RuntimeError('Read-only UI inspector failed')
        tree = ET.fromstring(self.run('shell', 'cat', '/sdcard/Android/data/com.novarehab.ui850/files/tree.xml'))
        if next(tree.iter('node')).get('package') != 'com.rehab2':
            raise RuntimeError('REHAB is not the active window; refusing blind gestures')
        return tree

    def tap(self, resource_id, duration=120):
        # Always resolve fresh bounds immediately before each gesture.
        _, (x, y) = visible_node(self.snapshot(), resource_id)
        self.run('shell', 'input', 'swipe', str(x), str(y), str(x), str(y), str(duration))
        time.sleep(.5)

    def authenticate(self, source_file, constant, title_key, expected_target):
        tree = self.snapshot()
        edits = [n for n in tree.iter('node') if n.get('class') == 'android.widget.EditText']
        visible_node(tree, 'android:id/button1')
        titles = {value for p in (ROOT / 'app/src/main/assets/localization').glob('*.json')
                  if (value := json.loads(p.read_text(encoding='utf-8')).get(title_key))}
        title_nodes = [n for n in tree.iter('node') if n.get('resource-id') in
                       ('com.rehab2:id/alertTitle', 'android:id/alertTitle')]
        if (len(title_nodes) != 1 or title_nodes[0].get('text') not in titles
                or len(edits) != 1 or edits[0].get('password') != 'true'):
            raise RuntimeError('Expected password dialog is not active')
        pin = re.search(r'private const val ' + constant + r' = "(\d{4,8})"',
                        (ROOT / source_file).read_text(encoding='utf-8'))
        if pin is None:
            raise RuntimeError('Existing application login path changed; stop for review')
        # Only one attempt, using the existing source-defined login. No guessing,
        # preference reads, screen-lock dismissal, logging or credential persistence.
        # Reuse the same signed/window checks for the password field as for buttons.
        original_id = edits[0].get('resource-id')
        edits[0].set('resource-id', '__verified_login_field__')
        try:
            _, (x, y) = visible_node(tree, '__verified_login_field__')
        finally:
            if original_id is None:
                edits[0].attrib.pop('resource-id', None)
            else:
                edits[0].set('resource-id', original_id)
        self.run('shell', 'input', 'tap', str(x), str(y))
        self.run('shell', 'input', 'text', pin.group(1))
        self.tap('android:id/button1')
        visible_node(self.snapshot(), expected_target)
        self.events.append('existing_application_login_verified')

    def open(self, target):
        tree = self.snapshot()
        ids = {n.get('resource-id') for n in tree.iter('node')}
        if 'com.rehab2:id/btnSettingsHubIcons' not in ids:
            visible_node(tree, 'com.rehab2:id/txtStatusSpeed')
            self.tap('com.rehab2:id/txtStatusSpeed', 1300)
            self.authenticate('app/src/main/java/com/rehab2/MainActivity.kt', 'DEFAULT_ADMIN_PIN',
                              'android.admin_pin_title',
                              'com.rehab2:id/btnSettingsHubIcons')
        if target == 'catalog':
            self.tap('com.rehab2:id/btnSettingsHubIcons')
            visible_node(self.snapshot(), 'com.rehab2:id/btnAacEditorAudit')
        elif target == 'advanced':
            self.tap('com.rehab2:id/btnSettingsModeAdvanced')
            self.authenticate('app/src/main/java/com/rehab2/SettingsActivity.kt', 'DEFAULT_PROGRAMMER_PIN',
                              'screen.settings.advancedPin',
                              'com.rehab2:id/btnSettingsHubIcons')
            selected, _ = visible_node(self.snapshot(), 'com.rehab2:id/btnSettingsModeAdvanced')
            if selected.get('selected') != 'true':
                raise RuntimeError('Advanced mode was not confirmed')
        self.events.append('verified_target_' + target)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--model', required=True)
    parser.add_argument('--target', choices=['settings', 'catalog', 'advanced'], default='catalog')
    parser.add_argument('--adb', default=os.path.expandvars(r'%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe'))
    args = parser.parse_args()
    device = Device(args.adb, args.serial, args.model)
    try:
        device.open(args.target)
    except Exception as error:
        print(json.dumps({'status': 'STOPPED', 'reason': str(error)}, ensure_ascii=False))
        raise SystemExit(1)
    print(json.dumps({'status': 'VERIFIED', 'model': args.model, 'target': args.target,
                      'events': device.events, 'security_settings_changed': False}))


if __name__ == '__main__':
    main()
