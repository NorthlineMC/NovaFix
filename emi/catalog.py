"""Compile the installed server's recipe definitions. Exclude private server data."""
import json,sys,re,zipfile
from pathlib import Path
server=Path(sys.argv[1])
addons=['Machines','Logistics','Jetpacks','Simple_Upgrades']
output=Path('build/emi-classes')
keys=set()
with zipfile.ZipFile(max((server/'plugins/Nova/resource_pack/.self_host').glob('*.zip'),key=lambda f:f.stat().st_mtime)) as z:
    for path in z.namelist():
        m=re.fullmatch(r'assets/(\w+)/items/(\w+)\.json',path)
        if m and m[1] in [a.lower() for a in addons]: keys.add(m[1]+':'+m[2])
def resolve(s):
    if isinstance(s,list):return [resolve(x) for x in s]
    for candidate in s.split(';'):
        key=candidate.strip()
        if key.startswith('minecraft:') or key in keys:return key
        if key.startswith('nova:'):
            matches=[x for x in keys if x.endswith(key[4:])]
            if len(matches)==1:return matches[0]
    raise ValueError(s)
rows=[]
for addon in addons:
    base=server/'plugins'/addon/'recipes'
    for f in sorted(base.rglob('*.json')):
        if any(x.startswith('.') for x in f.relative_to(base).parts):continue
        d=json.loads(f.read_text(encoding='utf-8-sig'))
        kind=f.parent.name
        d.update(kind=kind,id=addon.lower()+'/'+f.relative_to(base).with_suffix('').as_posix())
        d['result']=resolve(d['result'])
        if 'input' in d:d['input']=resolve(d['input'])
        if 'inputs' in d:d['inputs']=resolve(d['inputs'])
        if kind=='shaped':d['ingredients']={k:resolve(v) for k,v in d['ingredients'].items()}
        if kind=='shapeless':d['ingredients']={resolve(k):v for k,v in d['ingredients'].items()}
        rows.append(d)
if not rows:raise ValueError("No recipes found")
(output/'novafix-recipes.json').write_text(json.dumps(rows,ensure_ascii=True),encoding='utf8')
Path('build/models.txt').write_text('\n'.join(sorted(keys)),encoding='ascii')
print(len(rows),'recipes,',len(keys),'models')
