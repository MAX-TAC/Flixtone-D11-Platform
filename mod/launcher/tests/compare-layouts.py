"""Compare named view regions in the unmodified upstream APK and the matte/ADB-free APK."""
import json,pathlib,sys
root=pathlib.Path(sys.argv[1]);report=[]
# ADB/glass settings rows deliberately disappear; those pages are tested for visibility and ADB removal separately.
for scenario in ['classic','duo','rounded','tall','settings-look','settings-apps','recents','control','duo-ru','recents-ru']:
    b=json.loads((root/('baseline-'+scenario+'.json')).read_text())
    c=json.loads((root/('candidate-'+scenario+'.json')).read_text())
    assert b['passed'] and c['passed'],scenario
    assert b['geometry'],('Missing reference geometry',scenario)
    same=b['geometry']==c['geometry']
    report.append({'scenario':scenario,'geometry_equal':same,'baseline':b['geometry'],'candidate':c['geometry']})
(root/'layout-comparison.json').write_text(json.dumps(report,indent=2)+'\n')
fail=[x['scenario'] for x in report if not x['geometry_equal']]
if fail:raise SystemExit('Original view geometry changed: '+', '.join(fail))
print('PASS: original named view regions match in all',len(report),'comparison screens')
