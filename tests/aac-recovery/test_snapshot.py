import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location("audit", ROOT / "tools/audit_aac_snapshot.py")
audit = importlib.util.module_from_spec(spec); spec.loader.exec_module(audit)


class FullCatalogueSnapshotTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory(); self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        (self.root / "data").mkdir(); (self.root / "icons").mkdir(); (self.root / "audio").mkdir()
        self.rows = [{"id": str(i), "children": [str(i + 1)] if i < 499 else [], "meaningId": "meaning." + str(i),
                      "labelByLanguage": {"sl": "Čšž", "uk": "Українська"}, "placements": [], "userEdited": True} for i in range(500)]
        self.rows[0]["placements"] = [{"pageId": "home", "position5x5": 6}]
        self.rows[-1]["visibleUnderIds"] = ["10", "50"]
        self.rows[-2]["targetPageId"] = "home"
        (self.root / "icons/personal.jpg").write_bytes(b"personal original")
        (self.root / "audio/voice.mp3").write_bytes(b"personal voice")
        self.write(); self.before = audit.snapshot(self.root, "synthetic-patient-A")

    def write(self):
        (self.root / "data/aac_items.json").write_text(json.dumps(self.rows, ensure_ascii=False), encoding="utf-8")

    def result(self):
        return audit.compare(self.before, audit.snapshot(self.root, "synthetic-patient-A"))

    def test_all_depths_shared_links_and_page_routes(self):
        self.assertEqual(len(self.before["ids"]), 500)
        self.assertIn("499", self.before["edges"]["10"])
        self.assertIn("0", self.before["edges"]["498"])
        self.assertTrue(self.result()["passed"])

    def test_every_stored_field_is_guarded(self):
        for field, value in [("children", []), ("meaningId", "different"), ("labelByLanguage", {"uk": "Інше"}),
                             ("imagePath", "other.png"), ("audioSl", "other.mp3"), ("futureExtension", {"x": 1})]:
            with self.subTest(field=field):
                previous = dict(self.rows[450]); self.rows[450][field] = value; self.write()
                self.assertIn("450", self.result()["changedIds"])
                self.rows[450] = previous; self.write()

    def test_personal_image_and_voice_bytes(self):
        for path in ["icons/personal.jpg", "audio/voice.mp3"]:
            old = (self.root / path).read_bytes(); (self.root / path).write_bytes(b"changed")
            self.assertIn(path, self.result()["modifiedFiles"]); (self.root / path).write_bytes(old)

    def test_removal_and_duplicate_id_fail(self):
        old = self.rows.pop(); self.write(); self.assertIn("499", self.result()["removedIds"])
        self.rows.append(old); self.rows.append(dict(old)); self.write()
        with self.assertRaises(AssertionError): audit.snapshot(self.root, "synthetic-patient-A")

    def test_cross_patient_comparison_rejected(self):
        with self.assertRaises(AssertionError): audit.compare(self.before, audit.snapshot(self.root, "other-patient"))


if __name__ == "__main__": unittest.main()
