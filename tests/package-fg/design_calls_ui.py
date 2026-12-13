"""Installed presentation in isolated inspector UID; never a live call or media-quality test."""
def design_calls_ui(active, compact):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 packs={c:json.loads(Path(f'app/src/main/assets/localization/{c}.json').read_text()) for c in ('sl','uk')}
 font=shell('settings get system font_scale').strip()
 inspector='com.novarehab.ui850'
 evidence='/sdcard/Android/data/'+inspector+'/files/design-preview.json'
 def capture(tag):
  # Instrumenting the inspector would terminate its own fixture activity.
  remote='/sdcard/design-call-tree.xml'
  shell('uiautomator dump '+remote)
  raw=shell('cat '+remote);tree=ET.fromstring(raw)
  (out/(tag+'.xml')).write_text(raw)
  (out/(tag+'.png')).write_bytes(sp.run(['adb','exec-out','screencap','-p'],capture_output=True,check=True).stdout)
  return tree
 def box(n):
  assert n is not None
  return tuple(map(int,re.findall(r'-?\d+',n.get('bounds'))))
 try:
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
        result=json.loads(raw);break
       time.sleep(.25)
      assert result and result.get('ready') is True,(tag,result)
      time.sleep(.6)
      tree=capture(tag);(out/(tag+'.json')).write_text(json.dumps(result,ensure_ascii=False,indent=2))
      if kind=='incoming':
       a,b,c,d=box(node(tree,'android:id/content'))
       for key in ('call.accept','call.decline'):
        n=node(tree,pack[key]);x,y,r,s=box(n)
        assert a<=x<r<=c and b<=y<s<=d,(tag,key,n.attrib)
        assert n.get('enabled')==str(key=='call.decline' or state=='ready').lower()
       # The fixed actions remain visible even after scrolling a long caller name.
       scroll=next(n for n in tree.iter('node') if n.get('class')=='android.widget.ScrollView')
       x,y,r,s=box(scroll)
       shell(f'input swipe {(x+r)//2} {y+3*(s-y)//4} {(x+r)//2} {y+(s-y)//4} 200')
       tree=capture(tag+'-scrolled')
       for key in ('call.accept','call.decline'):
        x,y,r,s=box(node(tree,pack[key]));assert a<=x<r<=c and b<=y<s<=d
       # Exercise the fixture's exit without contacting the backend.
       x,y,r,s=box(node(tree,pack['call.decline']));shell(f'input tap {(x+r)//2} {(y+s)//2}')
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
