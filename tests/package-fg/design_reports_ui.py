"""Read-only therapist and PDF presentation; disposable CI profile, no export/send."""
def design_reports_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 packs={c:json.loads(Path(f'app/src/main/assets/localization/{c}.json').read_text()) for c in ('sl','uk')}
 scale='2.0'
 def capture(tag):return save(tag+'-font-'+scale)
 def rect(n):
  assert n is not None
  m=re.fullmatch(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]',n.get('bounds',''));assert m
  return tuple(map(int,m.groups()))
 def find(label,tag):
  for attempt in range(25):
   t=capture(tag+'-'+str(attempt));n=node(t,label);a,c,d,e=rect(node(t,'android:id/content'))
   if n is not None:
    x,y,r,b=rect(n)
    if a<=x<r<=d and c<=y<b<=e:return t
   containers=[n for n in t.iter('node') if n.get('scrollable')=='true']
   if not containers:time.sleep(.4);continue
   x,y,r,b=rect(containers[0]);up=n is not None and rect(n)[1]<c
   lo=max(y,c)+40;hi=min(b,e)-40
   shell(f'input swipe {(x+r)//2} {lo if up else hi} {hi if up else lo} 350')
  raise AssertionError(('Unreachable report control',label,tag))
 def click(label,tag):tap(find(label,tag),label)
 font=shell('settings get system font_scale').strip()
 try:
  for scale in ('1.0','1.3','1.45','2.0'):
   shell('settings put system font_scale '+scale);restart()
   for language,pack in packs.items():
    if language=='uk':
     tap(capture('p3-reports-language'),'com.rehab2:id/txtStatusLanguageFlag');tap(capture('p3-reports-language-choice'),'UA')
    t=capture('p3-reports-entry-'+language);x,y,r,b=rect(node(t,'com.rehab2:id/txtStatusSpeed'))
    shell(f'input swipe {(x+r)//2} {(y+b)//2} {(x+r)//2} {(y+b)//2} 1300');time.sleep(1);pin('0416')
    click('com.rehab2:id/btnSettingsHubPatient','p3-reports-patient-'+language)
    click('com.rehab2:id/btnTherapyRecords','p3-reports-therapy-'+language);pin('0416')
    click(pack['overview.title'],'p3-reports-overview-'+language)
    click(pack['overview.export'],'p3-reports-export-dialog-'+language)
    capture('p3-reports-language-dialog-'+language)
    click(pack['clinical.pdf'],'p3-reports-preview-'+language)
    t=find(pack['ui.savePdf'],'p3-reports-pdf-'+language)
    for key in ('back','savePdf','print','sharePdf','previous','next'):
     action=node(t,pack['ui.'+key]);assert action is not None,('Missing PDF action',key,language)
     x,y,r,b=rect(action);a,c,d,e=rect(node(t,'android:id/content'))
     density=int(re.findall(r'\d+',shell('wm density'))[-1])/160
     assert a<=x<r<=d and c<=y<b<=e and b-y>=48*density,('Clipped PDF action',key,action.get('bounds'),scale)
    images=[n for n in t.iter('node') if n.get('class')=='android.widget.ImageView']
    assert images,'No document image'
    x,y,r,b=rect(images[0]);a,c,d,e=rect(node(t,'android:id/content'))
    assert a<=x<r<=d and c<=y<b<=e and b-y>=(e-c)*.25,('Document has insufficient visible space',images[0].get('bounds'))
    capture('p3-reports-pdf-visible-'+language)
    tap(t,pack['ui.back'])
    # Existing therapy exit, then fixed Settings exit. No patient edit/save action.
    click(pack['ui.back'],'p3-reports-exit-therapy-'+language)
    click('com.rehab2:id/btnExitSettingsToMain','p3-reports-exit-settings-'+language)
    if language=='uk':
     tap(capture('p3-reports-restore'),'com.rehab2:id/txtStatusLanguageFlag');tap(capture('p3-reports-restore-choice'),'SI')
  assert shell(f'cat {root}/active.properties')==active
  checks.append('Actual protected therapist overview and PDF preview SL/UK at fonts 1.0/1.3/1.45/2.0; visible document, navigation and actions, no export/send or patient edits. Screenshots reviewed separately.')
 finally:shell('settings put system font_scale '+(font if re.fullmatch(r'[0-9.]+',font) else '1.0'))
