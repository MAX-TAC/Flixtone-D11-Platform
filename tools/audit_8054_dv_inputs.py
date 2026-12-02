"""Audit provided codec XML/HAL/Kodi evidence. Read-only, no ADB/dependencies.

Optional original/performance XML and Settings APK are local user inputs.
Only parses class_defs, never loads DEX code. Does not infer hardware effects.
"""
import argparse,hashlib,json,re,struct,xml.etree.ElementTree as ET,zipfile
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]

def sha(path):return hashlib.sha256(path.read_bytes()).hexdigest()
def dex_definitions(data):
    assert data[:4]==b'dex\n'
    ns,so=struct.unpack_from('<II',data,56)
    nt,to=struct.unpack_from('<II',data,64)
    nc,co=struct.unpack_from('<II',data,96)
    strings=[]
    for i in range(ns):
        at=struct.unpack_from('<I',data,so+i*4)[0]
        while data[at]&128:at+=1
        at+=1;strings.append(data[at:data.index(0,at)].decode('utf-8',errors='replace'))
    types=[strings[struct.unpack_from('<I',data,to+i*4)[0]] for i in range(nt)]
    return {types[struct.unpack_from('<I',data,co+i*32)[0]] for i in range(nc)}

def main():
    ap=argparse.ArgumentParser(description=__doc__)
    folder=ROOT/'docs/codex-handoff/logs'
    ap.add_argument('--xml',type=Path,default=folder/'vendor-etc-media_codecs.xml')
    ap.add_argument('--hal-log',type=Path,default=folder/'c2hal-emplace.log')
    ap.add_argument('--kodi-log',type=Path,default=folder/'kodi.log')
    ap.add_argument('--original-xml',type=Path)
    ap.add_argument('--performance-xml',type=Path)
    ap.add_argument('--settings-apk',type=Path)
    ap.add_argument('--hal-dump',type=Path,default=ROOT/'research/dv-hidden-8054/2026-12-01/live-hal-supported-components.txt')
    args=ap.parse_args()
    xml=ET.parse(args.xml).getroot()
    decoders=xml.findall('./Decoders/MediaCodec')
    dv=[c for c in decoders if c.get('type')=='video/dolby-vision']
    names=re.findall(r'emplace: \[[^]]+\](\S+)',args.hal_log.read_text(encoding='utf-8-sig'))
    kodi=args.kodi_log.read_text(encoding='utf-8-sig')
    regular=[c for c in dv if not c.get('name','').endswith('.secure')]
    required=lambda c,feature:any(f.get('name')==feature and (f.get('required') in ('true','1') or f.get('optional') in ('false','0') or f.get('value')=='1') for f in c.findall('Feature'))
    result={'level':'STATIC_AND_LOG_ONLY','device_access':False,'settings_writes':0,
        'hal_total':len(names),'hal_dv':sum('.dv' in n for n in names),
        'xml_decoders':len(decoders),'xml_dv':len(dv),
        'dv_xml_missing_from_emplace':[c.get('name') for c in dv if c.get('name') not in names],
        'nonsecure_dv_requiring_tunnel':[c.get('name') for c in regular if required(c,'tunneled-playback')],
        'nonsecure_dv_requiring_secure':[c.get('name') for c in regular if required(c,'secure-playback')],
        'kodi_dv_capability_false':bool(re.search(r'GetDolbyVisionCapabilities Display: false, MediaCodec: false',kodi)),
        'kodi_uses_hevc':bool(re.search(r'Using codec: c2\.mtk\.hevc\.decoder',kodi)),
        'input_sha256':{p.name:sha(p) for p in (args.xml,args.hal_log,args.kodi_log)},
        'not_established':['full media file validity','direct HIDL Traits','actual factory failure','APK-side setter result','hardware visual effect']}
    if args.hal_dump:
        dump=args.hal_dump.read_text(encoding='utf-8-sig')
        if 'Supported components:' not in dump:raise ValueError('Missing supported-components section')
        supported=dump.split('Supported components:',1)[1].split('Active components:',1)[0]
        components=re.findall(r'^\s+name: (\S+)\s*\n.*?^\s+mediaType: (\S+)',supported,re.M|re.S)
        result['hal_dump']={
            'components':len(components),'dv_components':sum('.dv' in n or m=='video/dolby-vision' for n,m in components),
            'names':[n for n,_ in components],
            'full_dump_completed':'End of dump -- C2ComponentStore:' in dump,
            'supported_excerpt':'[Active component details omitted; supported-list excerpt only.]' in dump,
            'sha256':sha(args.hal_dump)}
        result['not_established'].remove('direct HIDL Traits')
    if args.original_xml:
        result['original_xml_text_matches']=args.xml.read_text(encoding='utf-8-sig').rstrip()==args.original_xml.read_text(encoding='utf-8-sig').rstrip()
    if args.performance_xml:
        perf=ET.parse(args.performance_xml).getroot()
        result['performance_dv_entries']=sum('.dv' in c.get('name','') or c.get('type')=='video/dolby-vision' for c in perf.iter('MediaCodec'))
    if args.settings_apk:
        found={};wanted=['MtkTvConfig','MtkTvConfigBase','TVNative','TVNativeWrapper']
        with zipfile.ZipFile(args.settings_apk) as archive:
            for name in archive.namelist():
                if not re.fullmatch(r'classes\d*\.dex',name):continue
                defined=dex_definitions(archive.read(name))
                for owner in wanted:
                    if 'Lcom/mediatek/twoworlds/tv/'+owner+';' in defined:found[owner]=name
        result['settings_sdk_class_definitions']=found
        result['settings_apk_sha256']=sha(args.settings_apk)
    print(json.dumps(result,ensure_ascii=False,indent=2))
if __name__=='__main__':main()
