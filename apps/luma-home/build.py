"""Build with the Android command-line SDK. Signing material is always external."""
import argparse, os, re, subprocess, hashlib, zipfile, tempfile
from pathlib import Path
root = Path(__file__).resolve().parent
os.chdir(root)
p = argparse.ArgumentParser()
for name in ['tools','android','key','cert','jdk']:
    p.add_argument('--'+name, required=True,type=Path)
a=p.parse_args()
bin=a.jdk/'bin'
java=bin/'java'
exe='.exe' if os.name=='nt' else ''
bt=a.tools
def run(*args, capture=False):
    return subprocess.run(list(map(str,args)),check=True,stdout=subprocess.PIPE if capture else None,text=True).stdout
def sign(*args,**opt):
    return run(java,'-jar',bt/'lib/apksigner.jar',*args,**opt)
out=root/'build'
out.mkdir(exist_ok=True)
with tempfile.TemporaryDirectory(dir=out) as d:
    d=Path(d)
    for folder in ['gen','classes','dex','unit']: (d/folder).mkdir()
    src=Path('src/com/projectorlauncher')
    run(bin/'javac','-encoding','UTF-8','--release','11','-d',d/'unit',src/'Logic.java','tests/LogicTest.java')
    run(java,'-ea','-cp',d/'unit','com.projectorlauncher.LogicTest')
    aapt=bt/('aapt2'+exe)
    run(aapt,'compile','--dir','res','-o',d/'resources.zip')
    run(aapt,'link','-o',d/'raw.apk','-I',a.android,'--manifest','AndroidManifest.xml','--java',d/'gen',d/'resources.zip')
    run(bin/'javac','-encoding','UTF-8','--release','11','-cp',a.android,'-d',d/'classes',*sorted(src.glob('*.java')),*sorted((d/'gen').rglob('*.java')))
    run(bin/'jar','cf',d/'classes.jar','-C',d/'classes','.')
    run(java,'-cp',bt/'lib/d8.jar','com.android.tools.r8.D8','--release','--min-api','24','--lib',a.android,'--output',d/'dex',d/'classes.jar')
    with zipfile.ZipFile(d/'raw.apk','a') as z:
        z.write(d/'dex/classes.dex','classes.dex',zipfile.ZIP_DEFLATED)
        for f in sorted(Path('assets').rglob('*')):
            if f.is_file(): z.write(f,f.as_posix())
    align=bt/('zipalign'+exe)
    run(align,'-f','4',d/'raw.apk',d/'aligned.apk')
    final=d/'signed.apk'
    sign('sign','--key',a.key,'--cert',a.cert,'--out',final,d/'aligned.apk')
    info=sign('verify','--verbose','--print-certs',final,capture=True)
    if 'c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8' not in info:
        raise SystemExit('Signing certificate differs from Projector Launcher 0.1')
    run(align,'-c','4',final)
    xml=run(aapt,'dump','xmltree',final,'--file','AndroidManifest.xml',capture=True)
    for x in ['com.projectorlauncher','android.intent.category.HOME','android.intent.category.LEANBACK_LAUNCHER','android.intent.category.LAUNCHER','.SettingsActivity']:
        if x not in xml: raise SystemExit('Missing intent or component '+x)
    for x in ['QUICKBOOT','BOOT_COMPLETED','BootReceiver','QuickPanel','TimerReceiver']:
        if x in xml: raise SystemExit('Unexpected manifest entry '+x)
    with zipfile.ZipFile(final) as z:
        assert z.testzip() is None
        dex=z.read('classes.dex')
        for s in [b'com.my.settings',b'QUICKBOOT_POWERON',b'BootReceiver;',b'QuickPanelActivity;']:
            assert s not in dex
        for s in [b'com.android.tv.settings.mod.SettingsLauncher',b'clock_font',b'wallhaven.cc',b'Logic;',b'PowerService;']:
            assert s in dex
    print(info)
    print(hashlib.sha256(final.read_bytes()).hexdigest(),final.stat().st_size)
    final.replace(out/'LumaHome-0.2.apk')
