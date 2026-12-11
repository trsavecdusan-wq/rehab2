"""Signed upgrade: the actual bottom bar uses the same protected, audited catalog."""
def module_settings_ui(active):
 assert os.environ.get('GITHUB_ACTIONS')=='true' and shell('getprop ro.kernel.qemu').strip()=='1'
 uk=json.loads(Path('app/src/main/assets/localization/uk.json').read_text());sl=json.loads(Path('app/src/main/assets/localization/sl.json').read_text())
 legacy=data+'/shared_prefs/modules_'+owner+'.xml';before=shell('cat '+legacy)
 restart();t=save('module-before')
 def bounds(tree,id):return list(map(int,re.findall(r'\d+',node(tree,'com.rehab2:id/'+id).get('bounds'))))
 assert bounds(t,'btnMirror')[0]<bounds(t,'btnVideoCalls')[0]
 assert node(t,'com.rehab2:id/btnPatientGallery') is None
 height=bounds(t,'btnMirror')[3]-bounds(t,'btnMirror')[1]
 grid=node(t,'com.rehab2:id/mainAacGridContainer');positions=[(n.get('resource-id'),n.get('text')) for n in grid.iter('node')]
 n=node(t,'com.rehab2:id/txtStatusSpeed');x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds')));x=(x1+x2)//2;y=(y1+y2)//2
 shell(f'input swipe {x} {y} {x} {y} 1300');time.sleep(1);pin('0416')
 tap(seek('com.rehab2:id/btnSettingsHubCommunicator'),'com.rehab2:id/btnSettingsHubCommunicator')
 tap(seek('com.rehab2:id/btnSettingsModuleMirror'),'com.rehab2:id/btnSettingsModuleMirror');pin('0416')
 tap(save('module-existing-entry'),uk['screen.settings.moduleButtons'])
 tap(seek(uk['setting.modules.moduleGallery.title']),uk['setting.modules.moduleGallery.title'])
 t=save('module-help-uk');assert uk['setting.modules.moduleGallery.help'] in ET.tostring(t,encoding='unicode')
 control=next(n for n in t.iter('node') if n.get('class')=='android.widget.Switch');assert control.get('checked')=='false'
 x1,y1,x2,y2=map(int,re.findall(r'\d+',control.get('bounds')));shell(f'input tap {(x1+x2)//2} {(y1+y2)//2}')
 tap(save('module-visibility-stage'),uk['ui.confirm'])
 tap(seek(uk['setting.modules.moduleOrder.title']),uk['setting.modules.moduleOrder.title'])
 tap(seek(uk['screen.modules.label.video']+' — '+uk['ui.orderUp']),uk['screen.modules.label.video']+' — '+uk['ui.orderUp'])
 tap(save('module-order-stage'),uk['ui.confirm']);tap(seek(uk['ui.save']),uk['ui.save'])
 t=save('module-confirm');assert uk['setting.modules.moduleGallery.title'] in ET.tostring(t,encoding='unicode') and uk['setting.modules.moduleOrder.title'] in ET.tostring(t,encoding='unicode')
 tap(t,uk['ui.confirm']);restart();t=save('module-after')
 assert node(t,'com.rehab2:id/btnPatientGallery').get('visible')=='true'
 assert bounds(t,'btnVideoCalls')[0]<bounds(t,'btnMirror')[0]
 assert bounds(t,'btnMirror')[3]-bounds(t,'btnMirror')[1]==height
 after=node(t,'com.rehab2:id/mainAacGridContainer');assert positions==[(n.get('resource-id'),n.get('text')) for n in after.iter('node')]
 assert shell('cat '+legacy)==before and shell(f'cat {root}/active.properties')==active
 checks.append('Bottom menu: legacy order/height/visibility preserved through upgrade, existing PIN route, two staged edits committed together, actual renderer after restart, original preferences and main grid unchanged')
