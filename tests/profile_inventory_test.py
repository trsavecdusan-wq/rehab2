import json
from pathlib import Path
import sys
import unittest
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
from compare_profile_inventory import inventory,compare


class InventoryTest(unittest.TestCase):
    def test_compare_without_revealing_identity_or_authorizing(self):
        left = inventory(['a'*64+'  ./NovaRehab/icons/custom/private.png',
                          'b'*64+'  ./NovaRehab/data/aac_items.json',
                          'd'*64+'  ./NovaRehab/audio/private.wav'])
        right = inventory(['c'*64+'  ./NovaRehab/data/aac_items.json',
                           'd'*64+'  ./NovaRehab/audio/private.wav',
                           'a'*64+'  ./NovaRehab/icons/custom/moved.png'])
        result=compare(left,right)
        self.assertEqual(result['groups']['total'],dict(only_first=1,only_second=1,identical=1,different=1))
        self.assertNotIn('private',json.dumps(result))
        self.assertNotIn('a'*64,json.dumps(result))
        self.assertFalse(compare(left,left)['approved_for_activation'])

    def test_reject_ambiguous_and_partial_inputs(self):
        for rows in ([],['bad'],['a'*64+'  ../test'],['b'*64+'  /abs'],
                     ['b'*64+'  ./test','b'*64+'  test']):
            with self.assertRaises(ValueError):
                inventory(rows)
if __name__=='__main__':
    unittest.main()
