"""Wrong-device/window/field regressions. No real device or credential is used."""
import importlib.util
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

path = Path(__file__).resolve().parents[2] / 'tools/rehab_development_access.py'
spec = importlib.util.spec_from_file_location('access', path)
access = importlib.util.module_from_spec(spec)
spec.loader.exec_module(access)


def tree(**changes):
    root = ET.Element('hierarchy')
    window = ET.SubElement(root, 'node', {'package': 'com.rehab2', 'bounds': '[0,0][1200,1920]'})
    attributes = {'resource-id': 'control', 'package': 'com.rehab2', 'bounds': '[100,100][300,200]',
                  'enabled': 'true', 'visible': 'true'}
    attributes.update(changes)
    ET.SubElement(window, 'node', attributes)
    return root


class AccessTest(unittest.TestCase):
    def test_correct_bounds(self):
        self.assertEqual(access.visible_node(tree(), 'control')[1], (200, 150))

    def test_wrong_window_hidden_and_off_screen(self):
        for changes in [{'package': 'android'}, {'bounds': '[100,2000][300,2100]'},
                        {'visible': 'false'}, {'enabled': 'false'}]:
            with self.subTest(changes=changes), self.assertRaises(RuntimeError):
                access.visible_node(tree(**changes), 'control')

    def test_ambiguous_control(self):
        root = tree()
        root.append(next(root.iter('node'))[0])
        with self.assertRaises(RuntimeError):
            access.visible_node(root, 'control')

    def test_signed_and_inverted_clipped_bounds_rejected(self):
        for value in ('[48,414][1152,-911]', '[-300,100][-100,200]',
                      '[100,-300][300,-100]', '[100,100][300,100]',
                      '[300,100][100,200]', 'junk[100,100][300,200]',
                      '[100,100][300,200]extra', ''):
            with self.subTest(value=value), self.assertRaises(RuntimeError):
                access.visible_node(tree(bounds=value), 'control')

    def test_invalid_fresh_target_never_injects_input(self):
        device = access.Device('unused', 'explicit-target', 'SM-X306B')
        device.snapshot = lambda: tree(bounds='[48,414][1152,-911]')
        device.run = lambda *args: self.fail('Off-screen target must not receive input')
        with self.assertRaises(RuntimeError):
            device.tap('control')

    def test_wrong_model_does_not_inject(self):
        calls = []
        device = access.Device('unused', 'explicit-target', 'SM-X306B')
        def fake(*args):
            calls.append(args)
            return 'device' if args == ('get-state',) else 'VOG-L29'
        device.run = fake
        with self.assertRaises(RuntimeError):
            device.snapshot()
        self.assertFalse(any('input' in args or 'instrument' in args for args in calls))

    def test_wrong_pin_dialog_is_not_filled(self):
        root = tree(**{'resource-id': 'android:id/button1'})
        ET.SubElement(root[0], 'node', {'resource-id': 'com.rehab2:id/alertTitle', 'text': 'New PIN'})
        ET.SubElement(root[0], 'node', {'class': 'android.widget.EditText', 'password': 'true'})
        device = access.Device('unused', 'explicit-target', 'SM-X306B')
        device.snapshot = lambda: root
        device.run = lambda *args: self.fail('Must not type into a different dialog')
        with self.assertRaises(RuntimeError):
            device.authenticate('unused', 'unused', 'android.admin_pin_title', 'unused')


if __name__ == '__main__':
    unittest.main()
