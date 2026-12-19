import sys,unittest
from pathlib import Path
import hashlib,tempfile
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'tools'))
from plan_soca06_mapping import plan, protected, compare_catalogues, reviewed_preview, stored

class MappingTests(unittest.TestCase):
    def test_equal_caption_cannot_decide_food_vs_animal_or_change_personal_choice(self):
        source={'items':[dict(id='soca_fish',shared_image_id='soca_fish',sl='RIBA',uk='РИБА',speech_sl='Riba.',speech_uk='Риба.',target_path='ŽIVALI')]}
        items={'items':[dict(id='food_fish',labelSl='riba',labelUk='риба',categoryId='food',userEdited=True),dict(id='animal_fish',labelSl='RIBA',labelUk='РИБА',categoryId='animal')]}
        result=plan(source,items);row=result['items'][0]
        self.assertEqual(1,result['counts']['ambiguous']);self.assertIsNone(row['target_concept_id'])
        self.assertTrue(row['candidates'][0]['protected_choice']);self.assertEqual('PREVIEW_ONLY',row['activation'])
        self.assertEqual(0,result['counts']['activated_bindings'])
        self.assertEqual(['food_fish','animal_fish'],[x['id'] for x in items['items']])
    def test_all_unmatched_and_shared_records_remain_distinct(self):
        rows=[dict(id=i,shared_image_id='soca_a',sl='SAMOSTOJNO',uk='САМОСТІЙНО',speech_sl='Sama bom.',speech_uk='Я сама.') for i in ['soca_a','soca_b']]
        r=plan({'items':rows},{'items':[]});self.assertEqual(2,r['counts']['without_candidate']);self.assertEqual(['soca_a','soca_b'],[x['source_id'] for x in r['items']])
    def test_ambiguous_source_inventory_rejected(self):
        with self.assertRaises(ValueError):plan({'items':[dict(id='a'),dict(id='a')]},{'items':[]})

    def test_personal_and_unknown_images_are_reserved(self):
        for kind in ['PATIENT_PHOTO','CUSTOM_PHOTO','PLACE_PHOTO','UNRECOGNIZED',None]:
            self.assertTrue(protected(dict(iconSource=kind)))
        for path in ['patient/photo','content://custom','system/../patient/a','system/%2e%2e/a','soca/\\personal']:
            self.assertTrue(protected(dict(iconSource='SYSTEM',imagePath=path)))
        self.assertFalse(protected(dict(iconSource='SYSTEM',imagePath='system/a.png')))
        self.assertTrue(protected(dict(iconSource='SYSTEM',personalBinding=True)))

    def test_two_catalogues_no_precedence(self):
        source=dict(items=[dict(id='apple',shared_image_id='fruit',sl='Jabolko',uk='Яблуко',speech_sl='Jabolko',speech_uk='Яблуко')])
        item=dict(id='a',iconSource='SYSTEM',labelSl='Sadje',parentId='food',speechUk='x')
        first=dict(items=[item,dict(item,id='b')])
        second=dict(items=[dict(item,labelSl='Jabolko',parentId='fruit',speechUk='y',personalBinding=True),dict(item,id='c')])
        result=plan(source,first,second)
        self.assertEqual(['layout','captions','speech','image','PROTECTED'],result['comparison']['a'])
        self.assertEqual(['ONLY_FIRST'],result['comparison']['b'])
        self.assertEqual(['ONLY_SECOND'],result['comparison']['c'])
        self.assertTrue(result['items'][0]['candidates'][0]['protected_choice'])
        self.assertEqual(0,result['counts']['approved_bindings'])
        self.assertEqual(result['comparison']['a'],compare_catalogues(second,first)['a'])
        with self.assertRaises(ValueError):plan(source,first,dict(items=[item,item]))

    def test_explicit_decisions_against_both_tablets(self):
        item=dict(id='fruit',iconSource='SYSTEM',labelSl='Sadje')
        key='soca_fruit'
        raw=b'synthetic already screened image'
        digest=hashlib.sha256(raw).hexdigest()
        row=dict(id=key,shared_image_id=key,sl='Sadje',uk='Фрукти',speech_sl='Sadje',speech_uk='Фрукти',
                 realistic_path='REALISTIC/'+key+'.png',realistic_sha256=digest)
        source=dict(status='PREVIEW_ONLY',schema=2,id='URI_SOCA_06',files={row['realistic_path']:digest},items=[row])
        report=plan(source,dict(items=[item]),dict(items=[item]))
        stamps=dict(source_manifest_sha256='a'*64,stored_catalogue_sha256='b'*64,second_catalogue_sha256='c'*64)
        report.update(stamps)
        choice=dict(concept='fruit',image=key,styles=dict(realistic=digest),meaningReviewed=True,personalChecked=True)
        review=dict(stamps,confirmed=True,decisions={key:choice})
        with tempfile.TemporaryDirectory() as root:
            folder=Path(root)
            path=folder/row['realistic_path']
            path.parent.mkdir()
            path.write_bytes(raw)
            preview=reviewed_preview(source,report,review,folder)
            self.assertFalse(preview['enabled'])
            self.assertEqual(preview['bindings'][0]['illustratedHash'],'')
            self.assertEqual(preview['bindings'][0]['realisticHash'],digest)
            for bad in [dict(review,second_catalogue_sha256='d'*64),dict(review,decisions={}),
                        dict(review,decisions={key:dict(choice,personalChecked=False)}),
                        dict(review,decisions={key:dict(choice,image='soca_other')})]:
                with self.assertRaises(ValueError):reviewed_preview(source,report,bad,folder)
            path.write_bytes(b'changed')
            with self.assertRaises(ValueError):reviewed_preview(source,report,review,folder)
            path.write_bytes(raw)
            report['comparison']['fruit']=['PROTECTED']
            with self.assertRaises(ValueError):reviewed_preview(source,report,review,folder)
            self.assertEqual([],reviewed_preview(source,report,dict(review,decisions={key:'KEEP'}),folder)['bindings'])

    def test_review_media_and_legacy_arrays(self):
        self.assertTrue(protected(dict(iconSource='SYSTEM',media=dict(personal=True))))
        self.assertEqual(stored(b'[{"id":"a"}]')['items'][0]['id'],'a')
        with self.assertRaises(ValueError):stored(b'[{"id":"a","id":"b"}]')

if __name__=='__main__':unittest.main()
