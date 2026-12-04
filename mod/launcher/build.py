"""Build the original plain-SDK launcher; no Gradle, device access or shell commands."""
import argparse,hashlib,json,os,pathlib,shutil,subprocess,sys,zipfile
p=argparse.ArgumentParser()
p.add_argument('--sdk',required=True,type=pathlib.Path)
p.add_argument('--jdk',required=True,type=pathlib.Path)
p.add_argument('--source',type=pathlib.Path,default=pathlib.Path(__file__).parent)
p.add_argument('--out',required=True,type=pathlib.Path)
p.add_argument('--key',type=pathlib.Path)
p.add_argument('--cert',type=pathlib.Path)
args=p.parse_args()
source=args.source.resolve();out=args.out.resolve();project=pathlib.Path(__file__).resolve().parents[2]
if not out.is_relative_to(project) or out==project:raise SystemExit('Output must be a child of this checkout')
if out.exists():shutil.rmtree(out)
for d in ['gen','classes','dex']: (out/d).mkdir(parents=True,exist_ok=True)
sdk=args.sdk.resolve();suffix='.exe' if os.name=='nt' else ''
jdk=args.jdk.resolve();java=jdk/'bin'/('java'+suffix)
bt=sdk/'build-tools/36.0.0'
if not (bt/('aapt2'+suffix)).exists():bt=next(sdk.rglob('aapt2'+suffix)).parent
jar=sdk/'platforms/android-34/android.jar'
if not jar.exists():jar=next(sdk.rglob('android.jar'))
def run(*a):
    subprocess.run([str(x) for x in a],check=True)
run(bt/('aapt2'+suffix),'compile','--dir',source/'res','-o',out/'res.zip')
run(bt/('aapt2'+suffix),'link','-o',out/'linked.apk','-I',jar,'--manifest',source/'AndroidManifest.xml',
    '-A',source/'assets','--java',out/'gen','--min-sdk-version','23','--target-sdk-version','34',
    '--version-code','22','--version-name','2.3.0-8054-stage1',out/'res.zip')
shutil.copyfile(out/'linked.apk',out/'unsigned.apk')
sources=sorted((source/'src').rglob('*.java'))+sorted((out/'gen').rglob('*.java'))
(out/'sources.txt').write_text(''.join('"'+f.as_posix()+'"\n' for f in sources),encoding='utf-8')
run(jdk/'bin'/('javac'+suffix),'-encoding','UTF-8','--release','11','-classpath',jar,'-d',out/'classes','-Xmaxerrs','200','@'+str(out/'sources.txt'))
run(jdk/'bin'/('jar'+suffix),'cf',out/'classes.jar','-C',out/'classes','.')
run(java,'-cp',bt/'lib/d8.jar','com.android.tools.r8.D8','--release','--min-api','23','--lib',jar,'--output',out/'dex',out/'classes.jar')
with zipfile.ZipFile(out/'unsigned.apk','a',compression=zipfile.ZIP_DEFLATED) as z:
    for dex in (out/'dex').glob('*.dex'):z.write(dex,dex.name)
run(bt/('zipalign'+suffix),'-f','4',out/'unsigned.apk',out/'aligned.apk')
apk=out/'tvos-stage1-unsigned.apk';shutil.copyfile(out/'aligned.apk',apk)
if args.key and args.cert:
    import ssl
    der=ssl.PEM_cert_to_DER_cert(args.cert.read_text())
    expected='c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8'
    if hashlib.sha256(der).hexdigest()!=expected:raise SystemExit('Unexpected platform certificate')
    apk=out/'tvos-stage1.apk'
    run(java,'-jar',bt/'lib/apksigner.jar','sign','--key',args.key,'--cert',args.cert,'--out',apk,out/'aligned.apk')
    run(java,'-jar',bt/'lib/apksigner.jar','verify','--verbose','--print-certs',apk)
run(bt/('zipalign'+suffix),'-c','4',apk)
report={'apk':apk.name,'bytes':apk.stat().st_size,'sha256':hashlib.sha256(apk.read_bytes()).hexdigest(),
        'version_code':22,'version_name':'2.3.0-8054-stage1','min_sdk':23,'target_sdk':34,'device_tested':False}
(out/'build-report.json').write_text(json.dumps(report,indent=2)+'\n',encoding='utf-8')
print(json.dumps(report,indent=2))
