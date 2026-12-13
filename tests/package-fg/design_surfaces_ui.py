"""Missing P3 surfaces, same signed APK; root is exclusive to disposable CI."""
def design_surfaces_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 import struct,zlib
 packs={code:json.loads(Path(f'app/src/main/assets/localization/{code}.json').read_text()) for code in ('sl','uk')}
 # Real-sized synthetic six-block image survives Android's gallery downsampling.
 # No private image is read or changed; screenshot geometry is reviewed separately.
 def chunk(kind,value):return struct.pack('>I',len(value))+kind+value+struct.pack('>I',zlib.crc32(kind+value)&0xffffffff)
 colors=[(255,0,0),(0,255,0),(0,0,255),(255,255,0),(0,255,255),(255,0,255)]
 pixels=b''.join(b'\x00'+b''.join(bytes(colors[(y//200)*3+x//200]) for x in range(600)) for y in range(400))
 image=b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',600,400,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(pixels))+chunk(b'IEND',b'')
 image_file=out/'p3-synthetic-gallery.png';image_file.write_bytes(image)
 folder=f'{data}/no_backup/patient-gallery/{owner}'
 shell('mkdir -p '+folder);adb('push',str(image_file),'/data/local/tmp/p3-gallery.png')
 shell(f'cp /data/local/tmp/p3-gallery.png {folder}/synthetic.jpg');shell(f'chown -R {uid}:{uid} {data}/no_backup/patient-gallery')
 before=shell(f'sha256sum {folder}/synthetic.jpg').split()[0]
 original_font=shell('settings get system font_scale').strip()
 try:
  for scale in ('1.0','1.3','1.45','2.0'):
   shell('settings put system font_scale '+scale);restart()
   for language in ('sl','uk'):
    pack=packs[language];tag=scale+'-'+language
    if language=='uk':
     tap(save('p3-surfaces-language-entry'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-surfaces-language-picker'),'UA')
    tap(save('p3-gallery-entry-'+tag),'com.rehab2:id/btnPatientGallery')
    tree=save('p3-gallery-list-'+tag)
    assert node(tree,pack['screen.camera.ea3d4d502933']) is not None
    labels=[n for n in tree.iter('node') if n.get('resource-id')=='android:id/text1' and n.get('text')]
    assert len(labels)==1,'Expected only synthetic photo'
    tap(tree,labels[0].get('text'));tree=save('p3-gallery-photo-'+tag)
    assert node(tree,pack['screen.camera.0d434e303c42']) is not None
    tap(tree,'android:id/button1')
    # Explicit activity starts isolate presentation; this does NOT claim PIN-flow validation.
    shell('am start -n '+pkg+'/.CallDiagnosticsActivity');time.sleep(1)
    tree=save('p3-call-diagnostics-'+tag)
    for key in ('call.back','diagnostics.copy','diagnostics.export','call.refresh'):
     tree=seek(pack[key]);assert node(tree,pack[key]) is not None,(tag,key)
    if any(n.get('scrollable')=='true' for n in tree.iter('node')):scroll_page(tree)
    tree=save('p3-call-diagnostics-scrolled-'+tag)
    assert node(tree,pack['call.back']) is not None,(tag,'Exit must stay visible after report scroll')
    tap(tree,pack['call.back'])
    shell('am start -n '+pkg+'/.RecoveryActivity');time.sleep(1)
    tree=save('p3-recovery-top-'+tag);assert node(tree,pack['recovery.title']) is not None
    for key in ('export','update','settings','retry','isolate','exit'):
     tree=seek(pack['recovery.'+key]);n=node(tree,pack['recovery.'+key])
     assert n.get('enabled')=='true',(tag,key)
     save('p3-recovery-'+key+'-'+tag)
    # Recovery intentionally blocks Android Back in kiosk mode. End this
    # presentation-only visit without changing kiosk or invoking a recovery action.
    restart()
    assert node(save('p3-surfaces-main-'+tag),'com.rehab2:id/mainAacGridContainer') is not None
    if language=='uk':
     tap(save('p3-surfaces-restore-entry'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-surfaces-restore-picker'),'SI')
  # Compact portrait phone viewport, large text. Only isolated CI emulator settings.
  shell('wm size 720x1280');shell('wm density 320');restart()
  for language in ('sl','uk'):
   pack=packs[language]
   if language=='uk':
    tap(save('p3-compact-language-entry'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-compact-language-picker'),'UA')
   shell('am start -n '+pkg+'/.CallDiagnosticsActivity');time.sleep(1)
   tree=save('p3-compact-diagnostics-'+language)
   back=node(tree,pack['call.back']);assert back is not None
   for key in ('diagnostics.copy','diagnostics.export','call.refresh'):
    tree=seek(pack[key]);assert node(tree,pack['call.back']).get('bounds')==back.get('bounds')
   scroll_page(tree);tree=save('p3-compact-diagnostics-scrolled-'+language)
   assert node(tree,pack['call.back']).get('bounds')==back.get('bounds')
   tap(tree,pack['call.back'])
  tap(save('p3-compact-restore-entry'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-compact-restore-picker'),'SI')
  assert before==shell(f'sha256sum {folder}/synthetic.jpg').split()[0]
  assert shell(f'cat {root}/active.properties')==active
  checks.append('P3 gallery list/photo (600x400 synthetic source unchanged), recovery six reachable actions and call diagnostics four controls in SL/UK at 1/1.3/1.45/2 font. Diagnostic exit stays visible during scrolling, also at compact 360dp portrait width and 2x font. Recovery actions not executed; direct isolated starts do not test caregiver gate.')
 finally:
  shell('wm size reset');shell('wm density reset');shell('settings put system font_scale '+(original_font if re.fullmatch(r'[0-9.]+',original_font) else '1.0'));restart()
