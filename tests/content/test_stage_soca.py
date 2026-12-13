"""Synthetic intake regression tests; never uses patient data or licensed images."""
import csv
import importlib.util
import io
import json
from pathlib import Path
import tempfile
import unittest
import zipfile
from PIL import Image

spec = importlib.util.spec_from_file_location('stage_soca', Path(__file__).resolve().parents[2] / 'tools/stage_soca.py')
stage_soca = importlib.util.module_from_spec(spec)
spec.loader.exec_module(stage_soca)


def fixture():
    buf = io.BytesIO()
    Image.new('RGB', (12, 12), 'white').save(buf, format='PNG')
    image = buf.getvalue()
    item = dict(id='sample', sl='VODA', uk='ВОДА', speech_sl='Vodo, prosim.', speech_uk='Води, будь ласка.',
                path='Icons/sample.png', reference='Reference/sample.png', sha256=stage_soca.sha(image),
                activation='PREVIEW_ONLY', target_concept_id='', duplicate_of='', concept_key='proposal:sample', target_path='PIJAČA')
    manifest = dict(id='URI_SOCA', status='PREVIEW_ONLY', version='synthetic', public_distribution_authorized=False,
                    activation_requires_review=True, source_nonempty=1, concept_candidates=1, icons=[item])
    mapping = dict(groups=[dict(path='PIJAČA', items=[dict(source_id='sample', concept_key='proposal:sample', target_concept_id=None)])])
    table = io.StringIO(newline='')
    writer = csv.DictWriter(table, fieldnames=item.keys())
    writer.writeheader(); writer.writerow(item)
    return {'manifest.json': json.dumps(manifest).encode(), 'mapping.json': json.dumps(mapping).encode(),
            'catalog.csv': table.getvalue().encode(), 'VALIDATION.json': b'{}', 'CODEX_IMPORT_SL.md': b'Synthetic instructions only.',
            'Icons/sample.png': image, 'Reference/sample.png': image}


class IntakeTests(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.root = Path(self.temporary.name)
        self.payload = fixture()

    def tearDown(self):
        self.temporary.cleanup()

    def archive(self, payload=None):
        path = self.root / 'part.zip'
        with zipfile.ZipFile(path, 'w') as archive:
            for name, value in (payload or self.payload).items():
                archive.writestr(name, value)
        return path

    def test_merge_and_repeat_preserve_every_byte(self):
        parts = []
        for i in range(5):
            path = self.root / f'part{i}.zip'
            with zipfile.ZipFile(path, 'w') as archive:
                for name, value in list(self.payload.items())[i::5]:
                    archive.writestr(name, value)
            parts.append(path)
        before = [p.read_bytes() for p in parts]
        output = self.root / 'URI_SOCA'
        first = stage_soca.stage(parts, output)
        second = stage_soca.stage(parts, output)
        self.assertEqual('CREATED', first['operation'])
        self.assertEqual('ALREADY_IDENTICAL', second['operation'])
        self.assertEqual('NOT_ACTIVATED', first['activation'])
        self.assertEqual(before, [p.read_bytes() for p in parts])
        self.assertEqual(self.payload, {p.relative_to(output).as_posix():p.read_bytes() for p in output.rglob('*') if p.is_file()})

    def test_changed_existing_collection_is_not_overwritten(self):
        archive = self.archive(); output = self.root / 'URI_SOCA'
        stage_soca.stage([archive], output)
        target = output / 'Icons/sample.png'; target.write_bytes(b'protected original')
        with self.assertRaisesRegex(ValueError, 'differs'):
            stage_soca.stage([archive], output)
        self.assertEqual(b'protected original', target.read_bytes())

    def test_unsafe_paths(self):
        for name in ('../escape.png', '/absolute.png', 'C:/image.png', 'a\\b.png', 'a//b.png',
                     'a/./b.png', 'a./b.png', 'CON.png', 'a/LPT1.png', 'image.png:secret', 'run.exe'):
            with self.subTest(name=name), self.assertRaises(ValueError):
                stage_soca.safe_path(name)

    def test_archive_collision(self):
        payload = dict(self.payload, **{'icons/sample.png': b'collision'})
        with self.assertRaisesRegex(ValueError, 'colliding'):
            stage_soca.read_parts([self.archive(payload)])

    def test_symlink_entry(self):
        path = self.root / 'link.zip'
        with zipfile.ZipFile(path, 'w') as archive:
            entry = zipfile.ZipInfo('link.png'); entry.create_system=3; entry.external_attr=0o120777 << 16
            archive.writestr(entry, '../outside')
        with self.assertRaisesRegex(ValueError, 'Links'):
            stage_soca.read_parts([path])

    def test_bad_image_hash_does_not_create_destination(self):
        self.payload['Icons/sample.png'] = b'changed'
        output = self.root / 'URI_SOCA'
        with self.assertRaisesRegex(ValueError, 'SHA-256'):
            stage_soca.stage([self.archive()], output)
        self.assertFalse(output.exists())

    def test_missing_reference(self):
        del self.payload['Reference/sample.png']
        with self.assertRaisesRegex(ValueError, 'Missing required'):
            stage_soca.verify(self.payload)

    def test_catalog_disagreement(self):
        self.payload['catalog.csv'] = self.payload['catalog.csv'].replace(b'VODA', b'KAVA')
        with self.assertRaisesRegex(ValueError, 'Catalog/manifest'):
            stage_soca.verify(self.payload)

    def test_mapping_disagreement(self):
        mapping = json.loads(self.payload['mapping.json']); mapping['groups'][0]['path']='OTHER'
        self.payload['mapping.json']=json.dumps(mapping).encode()
        with self.assertRaisesRegex(ValueError, 'Mapping differs'):
            stage_soca.verify(self.payload)

    def test_duplicate_mapping(self):
        mapping = json.loads(self.payload['mapping.json']); mapping['groups'][0]['items'] *= 2
        self.payload['mapping.json']=json.dumps(mapping).encode()
        with self.assertRaisesRegex(ValueError, 'mapped ID'):
            stage_soca.verify(self.payload)

    def test_corrupt_reference(self):
        self.payload['Reference/sample.png']=b'not an image'
        with self.assertRaises(Exception):
            stage_soca.verify(self.payload)

    def test_archive_size_bound(self):
        old = stage_soca.FILE_LIMIT
        try:
            stage_soca.FILE_LIMIT=32
            with self.assertRaisesRegex(ValueError, 'size'):
                stage_soca.read_parts([self.archive()])
        finally:
            stage_soca.FILE_LIMIT=old


if __name__ == '__main__':
    unittest.main()
