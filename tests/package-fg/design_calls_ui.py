"""Installed presentation in isolated inspector UID; never a live call or media-quality test."""
def design_calls_ui(active, compact):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 packs={c:json.loads(Path(f'app/src/main/assets/localization/{c}.json').read_text()) for c in ('sl','uk')}
 font=shell('settings get system font_scale').strip()
 inspector='com.novarehab.ui850'
 evidence='/sdcard/Android/data/'+inspector+'/files/design-preview.json'
 def capture(tag):
  # Read measured production widgets/DOM in the isolated activity itself. A separate
  # uiautomator VM was killed (137) on the 2 GiB emulator; it is not a product failure.
  value=json.loads(shell('cat '+evidence))
  (out/(tag+'.json')).write_text(json.dumps(value,ensure_ascii=False,indent=2))
  (out/(tag+'.png')).write_bytes(sp.run(['adb','exec-out','screencap','-p'],capture_output=True,check=True).stdout)
  return value
 try:
  adb('shell','am','force-stop',pkg)
  shell('wm size '+('720x1280' if compact else '1200x1920'))
  shell('wm density '+('320' if compact else '240'))
  for scale in ('1.0','1.3','1.45','2.0'):
   shell('settings put system font_scale '+scale)
   for language,pack in packs.items():
    for kind,states in [('incoming',('checking','ready','error')),('web',('connecting','connected','reconnecting','failed'))]:
     for state in states:
      tag='p3-call-'+('compact' if compact else 'tablet')+'-'+scale+'-'+language+'-'+kind+'-'+state
      adb('shell','am','force-stop',inspector);shell('rm -f '+evidence)
      adb('shell','am','start','-W','-n',inspector+'/.DesignPreviewActivity','--es','kind',kind,'--es','state',state,'--es','language',language)
      result=None
      for attempt in range(20):
       raw=adb('shell','cat',evidence,check=False).strip()
       if raw:
        result=json.loads(raw)
        v=result.get('viewport',{})
        if result.get('ready') and v.get('h',0)>v.get('w',0):break
       time.sleep(.25)
      assert result and result.get('ready') is True,(tag,result)
      time.sleep(.6)
      result=capture(tag)
      if kind=='incoming':
       v=result['viewport']
       for action,key in [('accept','call.accept'),('decline','call.decline')]:
        n=result[action]
        assert n['text']==pack[key] and n['complete'],(tag,key,n)
        assert v['x']<=n['x']<n['x']+n['w']<=v['x']+v['w'] and v['y']<=n['y']<n['y']+n['h']<=v['y']+v['h'],(tag,key,n)
        assert n['enabled']==(action=='decline' or state=='ready')
       n=result['scroll'];x=n['x']+n['w']//2;y=n['y'];h=n['h']
       shell(f'input swipe {x} {y+3*h//4} {x} {y+h//4} 200')
       result=capture(tag+'-scrolled')
       n=result['decline'];shell(f"input tap {n['x']+n['w']//2} {n['y']+n['h']//2}")
       for attempt in range(20):
        resumed=shell('dumpsys activity activities')
        if not any('mResumedActivity' in row and 'DesignPreviewActivity' in row for row in resumed.splitlines()):break
        time.sleep(.1)
       else:raise AssertionError((tag,'Exit failed'))
      else:
       v=result['viewport']
       for key in ('status','end','videos'):
        r=result[key];assert r['w']>0 and r['h']>0,(tag,key,r)
        assert r['x']>=-1 and r['y']>=-1 and r['x']+r['w']<=v['w']+1 and r['y']+r['h']<=v['h']+1,(tag,key,r,v)
       assert result['status']['scroll']<=result['status']['client']+1,(tag,'status clipped')
       if state=='connected':assert result['label']['scroll']<=result['label']['client']+1,(tag,'AAC caption clipped')
      shell('input keyevent KEYCODE_BACK')
  assert shell(f'cat {root}/active.properties')==active
  checks.append('P3 actual incoming panel and installed WebView assets: SL/UK, four font scales, '+('360 dp phone' if compact else '800 dp tablet')+', fixed call actions, long names and synthetic media. No network/camera/microphone permission; no real-call claim.')
 finally:
  adb('shell','am','force-stop',inspector)
  shell('settings put system font_scale '+(font if re.fullmatch(r'[0-9.]+',font) else '1.0'))
  shell('wm size reset');shell('wm density reset')
