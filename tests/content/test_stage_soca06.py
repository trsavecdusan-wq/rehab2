"""Synthetic intake only; never includes/distributes user-provided artwork."""
import copy
import csv
import io
import json
from pathlib import Path
import sys
import tempfile
import unittest
import zipfile
from PIL import Image
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'tools'))
import stage_soca06 as intake

def png(color):
    image=Image.new('RGBA',(12,12),(0,0,0,0));image.putpixel((6,6),color)
    out=io.BytesIO();image.save(out,format='PNG');return out.getvalue()

class PreviewTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.root=Path(self.tmp.name)
        self.a=png((255,0,0,255));self.b=png((0,255,0,255));self.ref=png((0,0,255,255))
        self.rows=[]
        for ident in ('soca_test','soca_alias'):
            self.rows.append(dict(id=ident,sl='VODA',uk='ВОДА',speech_sl='Voda.',speech_uk='Вода.',
                shared_image_id='soca_test',duplicate_of='' if ident=='soca_test' else 'soca_test',
                illustrated_path='ILLUSTRATED/soca_test.png',illustrated_sha256=intake.sha(self.a),
                realistic_path='REALISTIC/soca_test.png',realistic_sha256=intake.sha(self.b),
                reference=f'Reference/{ident}.png',activation='PREVIEW_ONLY',target_concept_id='',target_path='PIJAČA'))
    def tearDown(self):self.tmp.cleanup()
    def archive(self,name,entries):
        path=self.root/name
        with zipfile.ZipFile(path,'w') as archive:
            for name,data in entries.items():archive.writestr(name,data)
        return path
    def inputs(self,rows=None,alter_part=False,extra=False):
        rows=rows or self.rows
        table=io.StringIO(newline='');writer=csv.DictWriter(table,fieldnames=list(rows[0]));writer.writeheader();writer.writerows(rows)
        preview={'manifest.json':intake.json_bytes(dict(status='PREVIEW_ONLY',items=rows)),
                 'catalog.csv':table.getvalue().encode('utf-8'), 'VALIDATION.json':b'{}','CODEX_IMPORT_SL.txt':b'Untrusted notes',
                 'ILLUSTRATED/soca_test.png':self.a,'REALISTIC/soca_test.png':self.b,
                 'Reference/soca_test.png':self.ref,'Reference/soca_alias.png':self.ref}
        part={k:v for k,v in preview.items() if k.endswith('.png') and 'alias' not in k}
        part['manifest.json']=intake.json_bytes(dict(status='PREVIEW_ONLY',icons=[self.rows[0]]))
        if alter_part:part['ILLUSTRATED/soca_test.png']=self.b
        if extra:preview['unindexed.png']=self.a
        return [self.archive('part.zip',part)],self.archive('preview.zip',preview)
    def test_shared_images_preserved_and_atomic_repeat(self):
        payload,report=intake.assemble(*self.inputs());dest=self.root/'combined'
        self.assertEqual(2,report['source_rows']);self.assertEqual(1,report['unique_image_pairs'])
        self.assertEqual(0,report['activated_images']);self.assertFalse(report['public_distribution_authorized'])
        self.assertEqual(self.a,payload['ILLUSTRATED/soca_test.png'])
        self.assertEqual('CREATED',intake.publish(payload,dest));self.assertEqual('ALREADY_IDENTICAL',intake.publish(payload,dest))
        (dest/'ILLUSTRATED/soca_test.png').write_bytes(b'preserved manual replacement')
        with self.assertRaises(ValueError):intake.publish(payload,dest)
        self.assertEqual(b'preserved manual replacement',(dest/'ILLUSTRATED/soca_test.png').read_bytes())
    def test_differing_part_rejected(self):
        with self.assertRaisesRegex(ValueError,'mismatch'):intake.assemble(*self.inputs(alter_part=True))
    def test_unindexed_image_rejected(self):
        with self.assertRaisesRegex(ValueError,'Unindexed'):intake.assemble(*self.inputs(extra=True))
    def test_manifest_hash_rejected(self):
        rows=copy.deepcopy(self.rows);rows[0]['illustrated_sha256']='0'*64
        with self.assertRaisesRegex(ValueError,'hash mismatch'):intake.assemble(*self.inputs(rows))
    def test_missing_language_rejected(self):
        rows=copy.deepcopy(self.rows);rows[0]['uk']=''
        with self.assertRaisesRegex(ValueError,'Missing SL/UK'):intake.assemble(*self.inputs(rows))
    def test_active_binding_rejected(self):
        rows=copy.deepcopy(self.rows);rows[0]['target_concept_id']='water'
        with self.assertRaisesRegex(ValueError,'active binding'):intake.assemble(*self.inputs(rows))
    def test_duplicate_meaning_not_silently_collapsed(self):
        rows=copy.deepcopy(self.rows);rows[0]['duplicate_of']='soca_alias'
        payload,report=intake.assemble(*self.inputs(rows))
        self.assertEqual(1,len(report['semantic_alias_conflicts']));self.assertEqual(2,len(json.loads(payload['mapping.json'])['items']))
    def test_opacity_and_empty_are_review_flags(self):
        out=io.BytesIO();Image.new('RGB',(12,12),'white').save(out,format='PNG')
        self.assertIn('NO_FULL_TRANSPARENCY',intake.inspect_image(out.getvalue())['flags'])
        self.assertIn('EMPTY_IMAGE',intake.inspect_image(png((0,0,0,0)))['flags'])

if __name__=='__main__':unittest.main()
