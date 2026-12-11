"""Synthetic local music only. This suite is never permitted on a physical patient's device."""
def music_ui(active):
 import wave,math,struct,hashlib
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 probe=adb('shell','am','instrument','-w','-e','musicTest','true','com.novarehab.ui850/.DumpInstrumentation')
 (out/'music-native.txt').write_text(probe);assert 'musicTest=PASS:' in probe,probe
 checks.append('Signed native Media3 actual local PCM, pause/resume preserves position, duck/restore, stop/release; corrupt index preservation, bounded path resolution, encrypted per-patient favourites')
 sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text());uk=json.loads(Path('app/src/main/assets/localization/uk.json').read_text())
 def open_music():tap(save('music-entry'),'com.rehab2:id/txtRadioTile6');return save('music-library')
 restart();grid=ET.tostring(node(save('music-grid-before'),'com.rehab2:id/mainAacGridContainer'),encoding='unicode')
 t=open_music();assert node(t,sl['music.empty']) is not None
 tap(t,sl['music.exit']);adb('shell','am','force-stop',pkg)
 wav=out.parent/'ci-music.wav'
 with wave.open(str(wav),'wb') as audio:
  audio.setnchannels(1);audio.setsampwidth(2);audio.setframerate(16000)
  second=b''.join(struct.pack('<h',int(1500*math.sin(2*math.pi*440*i/16000))) for i in range(16000))
  for i in range(180):audio.writeframesraw(second)
 path=data+'/files/music/library/ci-music.wav';shell('mkdir -p '+data+'/files/music/library');adb('push',str(wav),path);shell('chown -R '+uid+':'+uid+' '+data+'/files/music')
 track=dict(id='00000000-0000-4000-8000-000000000091',displayName='CI MUSIC',localFileName='ci-music.wav',localPath=path,sourceDisplayName='CI MUSIC',sizeBytes=wav.stat().st_size,mimeType='audio/wav',importedAt=1)
 push_text(data+'/files/music/index.json',json.dumps({'tracks':[track]}))
 before=shell('sha256sum '+path).split()[0]
 restart();t=open_music();tap(t,'♫ CI MUSIC');t=save('music-selected-sl')
 assert node(t,sl['music.paused']) is not None and node(t,sl['music.play']) is not None
 tap(t,sl['music.play']);t=save('music-playing-sl');assert node(t,sl['music.playing']) is not None
 tap(t,sl['music.pause']);t=save('music-paused-sl');assert node(t,sl['music.paused']) is not None
 tap(t,sl['music.addFavorite']);t=save('music-favorite-sl');assert node(t,sl['music.removeFavorite']) is not None
 tap(t,sl['music.play']);t=save('music-resumed-sl');assert node(t,sl['music.playing']) is not None
 tap(seek(sl['music.rhythm']),sl['music.rhythm']);label=sl['music.tap'].replace('{count}','0');tap(seek(label),label)
 assert node(save('music-rhythm-sl'),sl['music.tap'].replace('{count}','1')) is not None
 shell('input keyevent KEYCODE_HOME');shell('am start -n com.rehab2/.MainActivity');t=open_music();tap(t,'★ CI MUSIC')
 assert node(save('music-after-home-sl'),sl['music.paused']) is not None
 tap(save('music-exit-sl'),sl['music.exit']);restart();t=open_music();tap(t,sl['music.favorites']);t=save('music-favorites-after-restart');assert node(t,'★ CI MUSIC') is not None
 tap(t,sl['music.exit']);tap(save('music-change-language'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('music-language-options'),'UA')
 t=open_music();tap(t,'★ CI MUSIC');t=save('music-selected-uk')
 assert node(t,uk['music.play']) is not None and node(t,sl['music.play']) is None
 assert node(t,uk['music.paused']) is not None
 tap(t,uk['music.play']);assert node(save('music-playing-uk'),uk['music.playing']) is not None
 shell('input keyevent KEYCODE_BACK');assert node(save('music-back-main'),'com.rehab2:id/mainAacGridContainer') is not None
 assert shell('sha256sum '+path).split()[0]==before and shell(f'cat {root}/active.properties')==active
 tap(save('music-restore-language'),'com.rehab2:id/txtStatusLanguageFlag');tap(save('music-sl-options'),'SI')
 assert ET.tostring(node(save('music-grid-after'),'com.rehab2:id/mainAacGridContainer'),encoding='unicode')==grid
 checks.append('Actual music UI: empty library guidance, no selection autoplay, play/pause/resume, favourite survives restart, voluntary tap counter, Home pauses, SL/UK labels, normal Android Back, original audio/grid/UUID unchanged. Synthetic audio does not establish perceived quality.')
