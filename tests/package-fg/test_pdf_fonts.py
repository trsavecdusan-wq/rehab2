import unittest
from pypdf.generic import DictionaryObject, NameObject, DecodedStreamObject, ArrayObject, NumberObject
from pdf_fonts import assert_font

def mapping(**values):
    return DictionaryObject({NameObject('/'+key): value for key, value in values.items()})

def stream(data=b'embedded-font-program'):
    result=DecodedStreamObject(); result.set_data(data); return result

def glyph_font():
    return mapping(Subtype=NameObject('/Type3'), CharProcs=mapping(A=stream(b'500 0 d0 0 0 m 1 1 l f')),
                   ToUnicode=stream(b'1 beginbfchar <01> <0414> endbfchar'),
                   Encoding=mapping(Differences=ArrayObject([NumberObject(1), NameObject('/A')])))

class FontResources(unittest.TestCase):
    def test_true_type_and_cid(self):
        child=mapping(FontDescriptor=mapping(FontFile2=stream()))
        assert_font(child)
        assert_font(mapping(Subtype=NameObject('/Type0'),DescendantFonts=ArrayObject([child])))
    def test_type3(self):
        assert_font(glyph_font())
    def test_missing_program(self):
        for font in (mapping(), mapping(FontDescriptor=mapping(FontFile2=stream(b'')))):
            with self.assertRaises(AssertionError): assert_font(font)
    def test_missing_glyph(self):
        font=glyph_font(); font['/CharProcs'].clear()
        with self.assertRaises(AssertionError): assert_font(font)
    def test_missing_unicode(self):
        font=glyph_font(); del font['/ToUnicode']
        with self.assertRaises(AssertionError): assert_font(font)
    def test_wrong_encoding(self):
        font=glyph_font(); font['/Encoding']['/Differences'][1]=NameObject('/Missing')
        with self.assertRaises(AssertionError): assert_font(font)
    def test_every_descendant_required(self):
        font=mapping(Subtype=NameObject('/Type0'), DescendantFonts=ArrayObject([
            mapping(FontDescriptor=mapping(FontFile2=stream())), mapping()]))
        with self.assertRaises(AssertionError): assert_font(font)

if __name__=='__main__': unittest.main()
