"""Decode the checked8054 v0/type1 VCU property. Offline; never applies a table."""
import argparse,json,re
from pathlib import Path

def decode(data):
    bits=''.join(f'{v:08b}' for v in data);offset=0
    def take(n):
        nonlocal offset
        if offset+n>len(bits):raise ValueError('Truncated capability table')
        value=int(bits[offset:offset+n],2);offset+=n;return value
    version=take(2);kind=take(3);groups=take(4);codecs=take(5)
    if version!=0 or kind!=1 or not 1<=groups<=16 or not 1<=codecs<=16:
        raise ValueError('Only the checked v0/type1 layout with nonempty groups is supported')
    types=[take(2) for _ in range(groups)]
    single=[{'max_resolution_code':take(4),'performance_time_01ms':take(16)} for _ in range(groups)]
    multi=[{'max_resolution_code':take(4),'performance_time_01ms':take(16)} for _ in range(groups)]
    map_offset=offset
    mapping=[take(4) for _ in range(codecs)]
    return {'version':version,'kind':kind,'group_count':groups,'codec_count':codecs,
        'group_types':types,'single':single,'multi':multi,
        'codec_group_map_bit_offset':map_offset,'codec_group_map':mapping,'consumed_bits':offset}

def compare_sysfs(decoded,text):
    rows={line.split()[0]:[int(v) for v in line.split()[1:]] for line in text.splitlines()[1:] if line.strip()}
    if rows['codec_group']!=[255 if v==15 else v for v in decoded['codec_group_map']]:return False
    for label,key in (('single','single'),('multi','multi')):
        group_count=decoded['group_count']
        if rows[label+'_max_res'][:group_count]!=[v['max_resolution_code'] for v in decoded[key]]:return False
        if rows[label+'_perf_time(0.1ms)'][:group_count]!=[v['performance_time_01ms'] for v in decoded[key]]:return False
    return True

def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument('--hex',required=True,help='Saved property bytes as hex, not an address')
    ap.add_argument('--sysfs-file',type=Path,help='Saved codec_capability output; no device access')
    args=ap.parse_args()
    result=decode(bytes.fromhex(args.hex))
    if args.sysfs_file:result['saved_sysfs_matches']=compare_sysfs(result,args.sysfs_file.read_text(encoding='utf-8-sig'))
    print(json.dumps(result,indent=2))
if __name__=='__main__':main()
