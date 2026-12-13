"""Actual signed phone home, disposable CI emulator and synthetic pairing only."""
def phone_home_ui(scales=('1.3',)):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 import struct,zlib
 from PIL import Image
 def fully_visible(tree,label):
  n=node(tree,label)
  if n is None:return False
  match=re.fullmatch(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]',n.get('bounds',''))
  if not match:return False
  x1,y1,x2,y2=map(int,match.groups())
  content=node(tree,'android:id/content');a,b,c,d=map(int,re.findall(r'-?\d+',content.get('bounds')))
  # UI automation may expose an offscreen node with inverted or clipped bounds.
  return a<=x1<x2<=c and b<=y1<y2<=d
 packs={code:json.loads(Path(f'app/src/main/assets/localization/{code}.json').read_text()) for code in ['sl','uk']}
 # Configure a synthetic credential using the protected production UI, not a bypass.
 # The UID firewall prevents the app reaching any external service.
 settings(save('fg-phone-fixture-settings'))
 for label,value in [('HTTPS-naslov strežnika','https://example.invalid'),('Omejeni ključ naprave (ne OpenAI API-ključ)','ci-phone-home-only-not-a-real-key-0000')]:
  tap(seek(label),label);enter(value);hide_keyboard()
 tap(seek('SHRANI POVEZAVO'),'SHRANI POVEZAVO')
 assert json.loads(shell(f'cat {data}/no_backup/live-backend.json'))['url']=='https://example.invalid'
 adb('shell','am','force-stop',pkg)
 binding=hashlib.sha256(b'ci-phone-home-only-not-a-real-key-0000').hexdigest()
 role='<map><boolean name="peer" value="true"/><boolean name="initial_permissions_requested" value="true"/><boolean name="show_received_symbols" value="true"/><string name="language">sl</string><string name="patient_name">FG SYNTHETIC PATIENT</string></map>'
 push_text(f'{data}/shared_prefs/call_role.xml',role)
 push_text(f'{data}/shared_prefs/call_transcription.xml','<map><boolean name="peer_notice_v1" value="true"/><boolean name="peer" value="false"/></map>')
 push_text(f'{data}/shared_prefs/rehab_ui_locale.xml','<map><string name="language">sl</string></map>')
 # Six colored blocks, no person's photo. Non-square source tests FIT_CENTER visually.
 def chunk(kind,value):return struct.pack('>I',len(value))+kind+value+struct.pack('>I',zlib.crc32(kind+value)&0xffffffff)
 colors=((255,0,0),(0,255,0),(0,0,255),(255,255,0),(0,255,255),(255,0,255))
 raw=b''.join(b'\0'+b''.join(bytes(colors[(y//80)*3+x//80]) for x in range(240)) for y in range(160))
 png=b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',240,160,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(raw))+chunk(b'IEND',b'')
 photo=out/'phone-synthetic-portrait.png';photo.write_bytes(png)
 portrait_dir=f'{data}/no_backup/call-portraits';shell(f'mkdir -p {portrait_dir}')
 adb('push',str(photo),'/data/local/tmp/phone-portrait.png')
 shell(f'cp /data/local/tmp/phone-portrait.png {portrait_dir}/{binding}.jpg')
 before=hashlib.sha256(png).hexdigest()
 font=shell('settings get system font_scale').strip()
 try:
  for scale in scales:
   shell('wm size 720x1280');shell('wm density 320');shell('settings put system font_scale '+scale)
   restart();time.sleep(2)
   initial=save('fg-phone-language-initial-'+scale)
   if node(initial,'com.rehab2:id/phoneLanguage').get('text')!=packs['sl']['phone.flag']:
    tap(initial,'com.rehab2:id/phoneLanguage');tap(save('fg-phone-language-reset-'+scale),packs['sl']['ui.languageName'])
   for language in ['sl','uk']:
    pack=packs[language];t=save('fg-phone-home-'+scale+'-'+language)
    assert node(t,'com.rehab2:id/phonePatientName').get('text')=='FG SYNTHETIC PATIENT'
    assert node(t,'com.rehab2:id/phonePatientPhoto') is not None
    area=list(map(int,re.findall(r'\d+',node(t,'com.rehab2:id/phonePatientPhoto').get('bounds'))))
    pixels=Image.open(out/('fg-phone-home-'+scale+'-'+language+'.png')).convert('RGB').crop(tuple(area))
    histogram=pixels.getcolors(pixels.width*pixels.height)
    assert all(sum(count for count,color in histogram if all(abs(color[c]-wanted[c])<12 for c in range(3)))>100 for wanted in colors),'Synthetic portrait was not rendered'
    assert node(t,'com.rehab2:id/phoneSettings').get('content-desc')==pack['phone.settings']
    assert not node(t,'com.rehab2:id/phoneSettings').get('text'),'Gear must not have a caption'
    call=node(t,'com.rehab2:id/phoneStartCall');assert call is not None and call.get('enabled')=='false'
    assert call.get('text')==pack['phone.startCall']
    bounds=list(map(int,re.findall(r'\d+',call.get('bounds'))));content=node(t,'android:id/content')
    frame=list(map(int,re.findall(r'\d+',content.get('bounds'))))
    assert bounds[2]<=frame[2] and bounds[3]<=frame[3],('Call button partly offscreen at 360dp / requested font',bounds,frame)
    assert node(t,pack['call.automaticTranscript']) is None and node(t,pack['diagnostics.title']) is None,'Technical settings leaked onto home'
    # Force a real scroll, not only an XML-presence check of an offscreen node.
    scroll_page(t)
    for _ in range(18):
     status=save('fg-phone-scroll-status')
     if fully_visible(status,'com.rehab2:id/phoneConnectionStatus'):break
     scroll_page(status)
    assert fully_visible(status,'com.rehab2:id/phoneConnectionStatus'),'Status did not become visible'
    assert node(status,'com.rehab2:id/phoneConnectionStatus').get('text')==pack['phone.unavailable'],'Offline was presented as pending approval or online'
    assert list(map(int,re.findall(r'\d+',node(status,'com.rehab2:id/phoneStartCall').get('bounds'))))==bounds,'Call action scrolled away with long identity/status'
    save('fg-phone-scrolled-status-'+scale+'-'+language)
    for _ in range(10):
     t=save('fg-phone-header-return')
     if fully_visible(t,'com.rehab2:id/phoneSettings'):break
     scroll_page(t,False)
    assert fully_visible(t,'com.rehab2:id/phoneSettings')
    tap(t,'com.rehab2:id/phoneSettings')
    tap(seek(pack['diagnostics.title']),pack['diagnostics.title'])
    assert node(save('fg-phone-diagnostics-'+scale+'-'+language),pack['diagnostics.copy']) is not None
    shell('input keyevent KEYCODE_BACK')
    toggle=pack['call.automaticTranscript'];t=seek(toggle);assert node(t,toggle).get('checked')=='false'
    tap(t,toggle);assert node(save('fg-phone-transcript-on-'+scale+'-'+language),toggle).get('checked')=='true'
    tap(seek(toggle),toggle);assert node(save('fg-phone-transcript-restored-'+scale+'-'+language),toggle).get('checked')=='false'
    symbols=pack['call.showSymbols'];assert node(seek(symbols),symbols).get('checked')=='true'
    shell('input keyevent KEYCODE_BACK')
    t=save('fg-phone-android-back-'+scale+'-'+language);assert node(t,'com.rehab2:id/phonePatientName') is not None
    # A manual landscape rotation request must not rotate the locked phone activity.
    shell('settings put system accelerometer_rotation 0');shell('settings put system user_rotation 1');time.sleep(1)
    # Screenshot dimensions reflect actual rendered orientation, unlike wm's requested base size.
    save('fg-phone-portrait-locked-'+scale+'-'+language)
    width,height=struct.unpack('>II',(out/('fg-phone-portrait-locked-'+scale+'-'+language+'.png')).read_bytes()[16:24])
    assert width<height
    assert 'mResumedActivity' in shell('dumpsys activity activities') and 'CallPhoneActivity' in shell('dumpsys activity activities')
    if language=='sl':
     tap(save('fg-phone-language-entry'),'com.rehab2:id/phoneLanguage');tap(save('fg-phone-language-picker'),'Українська')
  t=seek('com.rehab2:id/phoneNotifications');tap(t,'com.rehab2:id/phoneNotifications')
  assert node(save('fg-phone-notifications'),packs['uk']['phone.notifications']) is not None
  tap(save('fg-phone-notification-close'),'android:id/button2')
  assert 'value="false"' in shell(f'cat {data}/shared_prefs/call_transcription.xml')
  assert before==shell(f'sha256sum {portrait_dir}/{binding}.jpg').split()[0],'Home modified original portrait'
  restart();assert node(save('fg-phone-language-restart'),'com.rehab2:id/phoneLanguage').get('text')==packs['uk']['phone.flag']
  checks.append('Phone home: synthetic bound name and non-square cached portrait, 360dp width/fonts '+','.join(scales)+', SL/UK flag and persistence, gear-only settings, offline call disabled, diagnostics, opt-out preserved, Android back returns home, portrait lock; no live call or pairing tested')
 finally:
  shell('settings put system user_rotation 0');shell('settings put system font_scale '+(font if re.fullmatch(r'[0-9.]+',font) else '1.0'))
  shell('wm size reset');shell('wm density reset')
