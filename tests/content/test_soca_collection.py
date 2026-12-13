"""Synthetic transport adapter tests, reusing the original intake fixture."""
import copy
import io
import json
from pathlib import Path
import sys
import tempfile
import unittest
import zipfile

sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'tools'))
from test_stage_soca import fixture
import build_soca_collection as adapter


class CollectionTest(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.addCleanup(self.tmp.cleanup)
        self.root=Path(self.tmp.name)/'original';self.dest=Path(self.tmp.name)/'transport'
        self.payload={k.replace('sample','soca_sample'):v for k,v in fixture().items()}
        for key in ('manifest.json','mapping.json','catalog.csv'):
            self.payload[key]=self.payload[key].replace(b'sample',b'soca_sample')
        for name,data in self.payload.items():
            p=self.root/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(data)

    def test_native_manifest_keeps_originals_and_languages_without_activation(self):
        result=adapter.build(self.root,self.dest)
        self.assertEqual(result,adapter.build(self.root,self.dest))
        self.assertEqual(set(result['files']),{'Original/soca_sample.png','catalog.json','manifest.json'})
        with zipfile.ZipFile(self.dest/'collection.zip') as archive:
            self.assertEqual(archive.read('Original/soca_sample.png'),self.payload['Icons/soca_sample.png'])
            catalog=json.loads(archive.read('catalog.json'));row=catalog['symbols'][0]
            self.assertEqual(row['labels']['uk'],'ВОДА');self.assertEqual(row['speech']['sl'],'Vodo, prosim.')
            self.assertIsNone(row['target_concept_id']);self.assertEqual(row['activation'],'PREVIEW_ONLY')
        self.assertEqual({p.relative_to(self.root).as_posix():p.read_bytes() for p in self.root.rglob('*') if p.is_file()},self.payload)

    def test_no_overwrite_of_existing_transport(self):
        adapter.build(self.root,self.dest);file=self.dest/'collection.zip';file.write_bytes(b'keep')
        with self.assertRaises(ValueError):adapter.build(self.root,self.dest)
        self.assertEqual(file.read_bytes(),b'keep')

    def test_source_cannot_be_output(self):
        for target in (self.root,self.root/'transport',self.root.parent):
            with self.assertRaises(ValueError):adapter.build(self.root,target)

    def test_changed_original_is_rejected(self):
        (self.root/'Icons/soca_sample.png').write_bytes(b'changed')
        with self.assertRaises(ValueError):adapter.build(self.root,self.dest)
        self.assertFalse(self.dest.exists())

    def test_unreviewed_correction_is_not_accepted(self):
        review=dict(authorization='USER_EXPLICIT_TARGETED_PROGRAMMATIC_CROPS',items=[dict(id='soca_sample',visual_acceptance='PENDING')])
        with self.assertRaises(ValueError):adapter.build(self.root,self.dest,self.root,review)
        self.assertFalse(self.dest.exists())

    def test_wrong_source_correction_is_rejected(self):
        review=dict(authorization='USER_EXPLICIT_TARGETED_PROGRAMMATIC_CROPS',items=[dict(id='soca_sample',visual_acceptance='CORRECTED_OUTLINE_REVIEWED',original_sha256='0'*64)])
        with self.assertRaises(ValueError):adapter.build(self.root,self.dest,self.root,review)

    def test_unknown_correction_cannot_create_new_meaning(self):
        review=dict(authorization='USER_EXPLICIT_TARGETED_PROGRAMMATIC_CROPS',items=[dict(id='soca_unknown',visual_acceptance='CORRECTED_OUTLINE_REVIEWED')])
        with self.assertRaises(ValueError):adapter.build(self.root,self.dest,self.root,review)


if __name__=='__main__':unittest.main()
