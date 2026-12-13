"""Synthetic reference images only; no supplied art or patient content."""
import copy
import csv
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest
from PIL import Image, ImageChops, PngImagePlugin

spec=importlib.util.spec_from_file_location('corrections',Path(__file__).resolve().parents[2]/'tools/prepare_soca_corrections.py')
c=importlib.util.module_from_spec(spec);spec.loader.exec_module(c)


class CorrectionsTest(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.addCleanup(self.tmp.cleanup)
        self.base=Path(self.tmp.name);self.root=self.base/'original';self.dest=self.base/'corrected'
        for folder in ('Icons','Reference'):(self.root/folder).mkdir(parents=True)
        self.id='soca_synthetic_1'
        self.original=self.root/'Icons'/f'{self.id}.png';self.ref=self.root/'Reference'/f'{self.id}.png'
        Image.new('RGB',(320,320),'blue').save(self.original)
        image=Image.new('RGB',(40,50),'white');image.paste('green',(5,12,35,45))
        info=PngImagePlugin.PngInfo();info.add_text('description','synthetic private metadata')
        image.save(self.ref,pnginfo=info)
        with (self.root/'catalog.csv').open('w',newline='',encoding='utf-8') as stream:
            writer=csv.DictWriter(stream,fieldnames=['id','path','reference']);writer.writeheader()
            writer.writerow(dict(id=self.id,path=f'Icons/{self.id}.png',reference=f'Reference/{self.id}.png'))
        self.decision=dict(schema=1,authorization='TARGETED_PROGRAMMATIC_CROPS',items=[dict(id=self.id,
            original_sha256=c.sha(self.original.read_bytes()),reference_sha256=c.sha(self.ref.read_bytes()),bounds=[4,11,36,46])])
        self.before={p.relative_to(self.root).as_posix():p.read_bytes() for p in self.root.rglob('*') if p.is_file()}

    def unchanged(self):
        self.assertEqual(self.before,{p.relative_to(self.root).as_posix():p.read_bytes() for p in self.root.rglob('*') if p.is_file()})

    def test_separate_output_preserves_sources_and_reuses_identical_result(self):
        receipt=c.prepare(self.root,self.decision,self.dest);self.unchanged()
        self.assertEqual(receipt,c.prepare(self.root,self.decision,self.dest));self.unchanged()
        with Image.open(self.dest/'Icons'/f'{self.id}.png') as image:
            self.assertEqual(image.size,(320,320));self.assertNotIn('description',image.info)
            self.assertEqual(image.getpixel((160,160)),(0,128,0));self.assertEqual(image.getpixel((0,0)),(255,255,255))
            box=ImageChops.difference(image,Image.new('RGB',image.size,'white')).getbbox()
            self.assertGreater(box[3]-box[1],250,'Small source must fill the icon, not remain a tiny thumbnail')
        self.assertEqual(receipt['items'][0]['activation'],'PREVIEW_ONLY')

    def test_existing_changed_output_is_never_overwritten(self):
        c.prepare(self.root,self.decision,self.dest);target=self.dest/'Icons'/f'{self.id}.png';target.write_bytes(b'keep')
        with self.assertRaises(ValueError):c.prepare(self.root,self.decision,self.dest)
        self.assertEqual(target.read_bytes(),b'keep');self.unchanged()

    def test_source_pack_and_parent_cannot_be_destination(self):
        for target in (self.root,self.root/'new',self.base):
            with self.assertRaises(ValueError):c.prepare(self.root,self.decision,target)
        self.unchanged()

    def test_changed_reviewed_reference_fails_before_output(self):
        self.decision['items'][0]['reference_sha256']='0'*64
        with self.assertRaises(ValueError):c.prepare(self.root,self.decision,self.dest)
        self.assertFalse(self.dest.exists());self.unchanged()

    def test_rectangle_must_be_explicit_and_inside_reference(self):
        for bounds in ([0,-1,20,20],[0,0,41,20],[10,10,5,20],[0,0,20.5,20],[True,0,20,20]):
            decision=copy.deepcopy(self.decision);decision['items'][0]['bounds']=bounds
            with self.assertRaises(ValueError):c.prepare(self.root,decision,self.dest)
        self.assertFalse(self.dest.exists());self.unchanged()

    def test_duplicate_id_cannot_overwrite_first_correction(self):
        self.decision['items']*=2
        with self.assertRaises(ValueError):c.prepare(self.root,self.decision,self.dest)
        self.assertFalse(self.dest.exists());self.unchanged()

    def test_unreviewed_operation_is_rejected(self):
        self.decision.pop('authorization')
        with self.assertRaises(ValueError):c.prepare(self.root,self.decision,self.dest)
        self.assertFalse(self.dest.exists());self.unchanged()

    def test_source_path_cannot_escape_or_load_unreviewed_document(self):
        for path in ('../outside.png','Reference/../../outside.png','Reference/instructions.md'):
            with self.assertRaises(ValueError):c.source_file(self.root,path)
        self.unchanged()


if __name__=='__main__':unittest.main()
