"""P3 populated music layout; synthetic content in disposable CI only."""
def design_music_ui(active):
 import wave
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 packs={c:json.loads(Path(f'app/src/main/assets/localization/{c}.json').read_text()) for c in ('sl','uk')}
 title='Dolga osebna glasbena zbirka — Спокійна музика для відпочинку — 2026'
 wav=out.parent/'p3-music.wav'
 with wave.open(str(wav),'wb') as audio:
  audio.setnchannels(1);audio.setsampwidth(2);audio.setframerate(16000)
  audio.writeframes(b'\x00\x00'*16000*90)
 path=data+'/files/music/library/p3-music.wav'
 shell('am force-stop '+pkg);shell('mkdir -p '+data+'/files/music/library')
 adb('push',str(wav),path);shell('chown -R '+uid+':'+uid+' '+data+'/files/music')
 track=dict(id='00000000-0000-4000-8000-000000000092',displayName=title,localFileName='p3-music.wav',localPath=path,sourceDisplayName=title,sizeBytes=wav.stat().st_size,mimeType='audio/wav',importedAt=1)
 push_text(data+'/files/music/index.json',json.dumps({'tracks':[track]}))
 before=shell('sha256sum '+path).split()[0]
 def bounds(n):
  assert n is not None
  m=re.fullmatch(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]',n.get('bounds',''))
  assert m is not None
  return tuple(map(int,m.groups()))
 def visible(t,label):
  n=node(t,label)
  if n is None:return False
  x,y,r,b=bounds(n);a,c,d,e=bounds(node(t,'android:id/content'))
  return a<=x<r<=d and c<=y<b<=e
 def seek_visible(label,tag):
  for attempt in range(12):
   t=save(tag+'-'+str(attempt))
   if visible(t,label):return t
   containers=[n for n in t.iter('node') if n.get('scrollable')=='true']
   assert containers,(tag,label,'No scroll container')
   x,y,r,b=bounds(containers[0]);a,c,d,e=bounds(node(t,'android:id/content'))
   assert a<=x<r<=d and c<=y<b<=e
   shell(f'input swipe {(x+r)//2} {y+3*(b-y)//4} {(x+r)//2} {y+(b-y)//4} 350')
  raise AssertionError((tag,label,'Not reachable after scrolling'))
 font=shell('settings get system font_scale').strip()
 try:
  for scale in ('1.0','1.3','1.45','2.0'):
   shell('settings put system font_scale '+scale);restart()
   for language in ('sl','uk'):
    pack=packs[language];tag=scale+'-'+language
    if language=='uk':
     tap(save('p3-music-flag'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-music-language'),'UA')
    tap(save('p3-music-entry-'+tag),'com.rehab2:id/txtRadioTile6')
    t=seek_visible('♫ '+title,'p3-music-library-'+tag)
    assert visible(t,pack['music.exit'])
    tap(t,'♫ '+title);t=save('p3-music-selected-'+tag)
    assert node(t,pack['music.paused']) is not None
    assert visible(t,title),'Long title must fit before scrolling'
    t=seek_visible(pack['music.play'],'p3-music-play-'+tag);tap(t,pack['music.play'])
    t=seek_visible(pack['music.pause'],'p3-music-playing-'+tag);tap(t,pack['music.pause'])
    t=seek_visible(pack['music.rhythm'],'p3-music-rhythm-'+tag)
    assert visible(t,pack['music.exit'])
    t=seek_visible(pack['music.chooseOther'],'p3-music-other-'+tag)
    assert visible(t,pack['music.exit']);tap(t,pack['music.chooseOther'])
    tap(save('p3-music-return-'+tag),pack['music.exit'])
    if language=='uk':
     tap(save('p3-music-reset-flag'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('p3-music-reset-language'),'SI')
  assert shell('sha256sum '+path).split()[0]==before
  assert shell(f'cat {root}/active.properties')==active
  # The bounded per-patient diagnostic store remains the authoritative source.
  events_xml=shell(f'cat {data}/shared_prefs/audio_diagnostics_v2_{owner}.xml')
  entries=json.loads(ET.fromstring(events_xml).find("string[@name='audio_events']").text)
  events=[e['event'] for e in entries]
  assert 'NAV music_radio' in events and 'NAV language_opened' in events and 'NAV language_selected' in events
  (out/'p3-navigation-fixed-events.json').write_text(json.dumps(events,indent=2))
  checks.append('P3 populated music SL/UK at four font scales: full long synthetic title, explicit play/pause, reachable controls (scroll only if needed) and fixed exit, source bytes and UUID preserved. Silent fixture cannot establish sound quality; screenshots need visual review.')
 finally:
  shell('settings put system font_scale '+(font if re.fullmatch(r'[0-9.]+',font) else '1.0'))
