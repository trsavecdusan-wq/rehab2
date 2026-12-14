import sys,unittest
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'tools'))
from plan_soca06_mapping import plan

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

if __name__=='__main__':unittest.main()
