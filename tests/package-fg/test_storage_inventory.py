import importlib.util
import json
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location("audit_settings_storage", Path(__file__).resolve().parents[2]/"tools/audit-settings-storage.py")
audit = importlib.util.module_from_spec(spec)
spec.loader.exec_module(audit)


class StorageInventoryTest(unittest.TestCase):
    def test_comments_strings_and_nested_comments_are_not_storage_access(self):
        text = '''// getSharedPreferences("x", 0)
        /* outer /* nested */ SettingsStore(c) */
        val json = """{ "source": "FileOutputStream(file)" }"""
        val quoted = "escaped \\".putString(\\"secret\\", value)"
        val char = '\\''
        context.getSharedPreferences("private-store", 0).edit().putString("token", "DO_NOT_OUTPUT")
        '''
        counts = audit.access_counts(text)
        self.assertEqual(counts, {"preferences_open": 1, "preferences_typed_write": 1})
        self.assertNotIn("DO_NOT_OUTPUT", json.dumps(counts))
        self.assertNotIn("private-store", json.dumps(counts))

    def test_multiline_and_constructor_declaration(self):
        self.assertEqual(audit.access_counts('class SettingsStore(c:Context) { val db = RehabDatabase.open(\nc) }\nSettingsStore(c).save()'),
                         {"encrypted_database": 1, "catalog_store": 1})

    def test_new_and_removed_access_require_review(self):
        baseline = {"sources": {"one.kt": {"preferences_open": 1}}}
        self.assertEqual(audit.differences(baseline, baseline), [])
        self.assertEqual(audit.differences({"sources": {"new.kt": {"file_write": 1}}}, baseline), ["new.kt", "one.kt"])

    def test_changed_access_in_existing_source_requires_review(self):
        self.assertEqual(audit.differences({"sources": {"one.kt": {"preferences_open": 2}}},
                                           {"sources": {"one.kt": {"preferences_open": 1}}}), ["one.kt"])

    def test_profile_update_must_be_reviewed(self):
        source = 'ProfileDocument.update(c) { doc -> } /* ProfileDocument.update(c) */'
        self.assertEqual(audit.access_counts(audit.code_only(source)), {"profile_document": 1})

    def test_catalogue_review_boundaries(self):
        code = '''fun rawStore(file: File) = TODO()
        /* AacDocumentStore.store(file) */
        val text = "getAacItemsFile(context)"
        AacDocumentStore
            .store(file)
        AacDocumentStore.rawStore(file, false)
        AacHomeTransaction.commit(items, profile)
        getProfilesDataDir(context)
        AacStoragePaths.getAacItemsFile(context)
        '''
        self.assertEqual(audit.access_counts(code),
                         {"aac_document": 1, "aac_raw": 1, "aac_pair": 1, "aac_path": 2})

    def test_mask_retains_line_numbers_without_literals(self):
        source = 'val a="SECRET"\n// secret\nfile.writeText("PRIVATE")'
        masked = audit.code_only(source)
        self.assertEqual(masked.count('\n'), source.count('\n'))
        self.assertNotIn('SECRET', masked)
        self.assertNotIn('PRIVATE', masked)
        self.assertEqual(audit.access_counts(masked), {"file_write": 1})


if __name__ == "__main__":
    unittest.main()
