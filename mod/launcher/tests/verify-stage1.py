"""Check retained original assets and the absence of the removed transport in the actual compiled classes."""
import pathlib,hashlib,json,re,zipfile
module=pathlib.Path(__file__).resolve().parents[1]
lock=json.loads((module/'UPSTREAM.json').read_text())
checked=[]
for path,sha in lock['original_files'].items():
    if not (path.startswith('assets/') or path.startswith('res/drawable') or path.startswith('res/anim/')):continue
    b=(module/path).read_bytes();actual=hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()
    assert actual==sha,('Original resource changed',path)
    checked.append(path)
sources='\n'.join(p.read_text(encoding='utf-8-sig') for p in (module/'src').rglob('*.java'))
for forbidden in ['LocalAdb.','AdbWifi.','CleanYourTv.','setBlurBehindRadius(','Ui.glassBackdrop(','Ui.blur(']:
    assert forbidden not in sources,('Removed backend remains',forbidden)
with zipfile.ZipFile(module/'build/candidate/classes.jar') as z:
    removed=[name for name in z.namelist() if re.search(r'/(LocalAdb|AdbWifi|CleanYourTv)(?:\$|\.)',name)]
assert not removed,removed
report={'upstream_commit':lock['commit'],'original_resources_verified':checked,'removed_backend_classes_absent':True,'ui_geometry_verified':False,'device_tested':False}
(module/'build/stage1-static-verification.json').write_text(json.dumps(report,indent=2)+'\n')
print('PASS:',len(checked),'original resources preserved; ADB transport classes absent')
