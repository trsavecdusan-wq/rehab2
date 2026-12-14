"""Prevent implicit transfer of credentials, patient documents and device-bound ciphertext.
This verifies the app's OS declarations, not the completeness of its portable backup.
"""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2] / 'app/src/main'
DOMAINS = {'root', 'file', 'database', 'sharedpref', 'external',
           'device_root', 'device_file', 'device_database', 'device_sharedpref'}
ANDROID = '{http://schemas.android.com/apk/res/android}'

class BackupRulesTest(unittest.TestCase):
    def test_manifest_disallows_unreviewed_system_backup(self):
        app = ET.parse(ROOT / 'AndroidManifest.xml').getroot().find('application')
        self.assertEqual(app.get(ANDROID+'allowBackup'), 'false')
        self.assertEqual(app.get(ANDROID+'fullBackupContent'), '@xml/private_backup_rules')
        self.assertEqual(app.get(ANDROID+'dataExtractionRules'), '@xml/private_data_extraction_rules')

    def check_mode(self, mode):
        self.assertIsNotNone(mode)
        self.assertEqual(mode.findall('include'), [])
        self.assertEqual({(item.get('domain'), item.get('path')) for item in mode.findall('exclude')},
                         {(domain, '.') for domain in DOMAINS})

    def test_legacy_all_domains(self):
        self.check_mode(ET.parse(ROOT / 'res/xml/private_backup_rules.xml').getroot())

    def test_cloud_and_manufacturer_d2d_each_exclude_all_domains(self):
        root = ET.parse(ROOT / 'res/xml/private_data_extraction_rules.xml').getroot()
        self.check_mode(root.find('cloud-backup'))
        self.check_mode(root.find('device-transfer'))

if __name__ == '__main__':
    unittest.main()
