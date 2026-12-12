"""Check every font, including Android 16's self-contained Type3 glyph programs.

This verifies resources, not appearance. Unicode text tests and visual inspection
remain necessary; accepting one embedded font cannot validate the other fonts.
"""
def assert_font(font):
    font = font.get_object()
    if font.get('/Subtype') == '/Type3':
        glyphs = font.get('/CharProcs')
        assert glyphs and all(ref.get_object().get_data() for ref in glyphs.values()), 'Missing Type3 glyph programs'
        mapping = font.get('/ToUnicode')
        assert mapping is not None and mapping.get_object().get_data(), 'Missing Type3 Unicode mapping'
        encoding = font.get('/Encoding')
        assert encoding and encoding.get_object().get('/Differences'), 'Missing Type3 glyph encoding'
        names = [name for name in encoding.get_object()['/Differences'] if isinstance(name, str)]
        assert names and all(name in glyphs for name in names), 'Unresolved Type3 glyph name'
    else:
        descendants = font.get('/DescendantFonts', [font])
        assert descendants, 'Missing descendant fonts'
        for child in descendants:
            descriptor = child.get_object().get('/FontDescriptor')
            assert descriptor, 'Missing font descriptor'
            streams = [descriptor.get_object().get(key) for key in ('/FontFile', '/FontFile2', '/FontFile3')]
            assert any(stream is not None and stream.get_object().get_data() for stream in streams), 'Missing embedded font program'


def assert_self_contained_fonts(reader):
    count = 0
    for page in reader.pages:
        fonts = page['/Resources'].get('/Font', {})
        for ref in fonts.values():
            assert_font(ref)
            count += 1
    assert count, 'Document has no text fonts'

