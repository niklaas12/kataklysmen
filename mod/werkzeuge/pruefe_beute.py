"""Teil von pruefe.py: Haengen Bloecke, Modelle, Bilder, Texte, Rezepte und Beute aus src/zauberdeko zusammen?"""
import glob,json,os,re,zipfile
def pruefe(MOD,fehler):
    W=[MOD+'/src/main/resources/',MOD+'/src/zauberdeko/resources/']
    code=''.join(open(f,encoding='utf8').read() for f in glob.glob(MOD+'/src/zauberdeko/java/**/*.java',recursive=True))
    lies=lambda f: json.load(open(f,encoding='utf8'))
    da=lambda r: any(os.path.exists(w+r) for w in W)
    van=glob.glob(os.path.expanduser('~/.gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar'))
    VAN=set(zipfile.ZipFile(van[0]).namelist()) if van else None
    def gibt(i,vorn,hinten):
        ns,q=i.split(':') if ':' in i else ('minecraft',i); r=vorn%ns+q+hinten
        if ns=='minecraft': return VAN is None or r in VAN
        return ns!='kataklysmen' or da(r)
    def alle(o):
        for k,v in o.items() if isinstance(o,dict) else [(None,v) for v in o] if isinstance(o,list) else ():
            yield k,v; yield from alle(v)
    bloecke=set(re.findall(r'\bblock\("(\w+)", \(\)',code))
    for z in re.findall(r'new String\[\]\{([^}]*)\}',code): bloecke|=set(re.findall(r'"(\w+)"',z))
    for n,m in re.findall(r'bausatz\("(\w+)".*?(true|false)\);',code): bloecke|={n+e for e in ('','_treppe','_stufe')+(('_mauer',) if m=='true' else ())}
    bloecke|={'trophaee_'+b for b in re.findall(r'"(\w+)"',re.search(r'BOSSE = \{([^}]*)\}',code).group(1))}
    beute={x for z in re.findall(r'beute\(EventType\.\w+, "(\w+)", "(\w+)"\)',code) for x in z}; werk=set(re.findall(r'neu\("(\w+)"',code))
    de,en=[{**lies(W[0]+'assets/kataklysmen/lang/%s.json'%s),**lies(W[1]+'assets/kataklysmen_zd/lang/%s.json'%s)} for s in('de_de','en_us')]
    if set(de)^set(en): fehler.append('Text nur in einer Sprache: '+', '.join(sorted(set(de)^set(en))))
    for b in sorted(bloecke):
        for r in('assets/kataklysmen/blockstates/%s.json','assets/kataklysmen/models/item/%s.json','data/kataklysmen/loot_table/blocks/%s.json','data/kataklysmen/recipe/%s.json'):
            if not da(r%b): fehler.append('Fehlt: '+r%b)
        if 'block.kataklysmen.'+b not in de: fehler.append('Text fehlt: Block '+b)
    for i in sorted(beute|werk):
        if not da('assets/kataklysmen/models/item/%s.json'%i): fehler.append('Modell fehlt: '+i)
        if i in werk and not da('data/kataklysmen/recipe/%s.json'%i): fehler.append('Rezept fehlt: '+i)
        for k in(i,i+'.info1'):
            if 'item.kataklysmen.'+k not in de: fehler.append('Text fehlt: '+k)
    fehler+=['Text fehlt: '+k for k in set(re.findall(r'"(kataklysmen\.[\w.]+\w)"',code)) if k not in de]
    symbole={os.path.basename(f)[:-4] for f in glob.glob(W[1]+'assets/kataklysmen/textures/gui/spell_icons/*.png')}
    for f in glob.glob(W[1]+'**/*.json',recursive=True):
        r=f.replace('\\','/').split('/resources/')[1]
        for k,v in alle(lies(f)):
            if r.startswith('assets') and '/lang/' not in r:
                if k in('model','parent') and isinstance(v,str) and not gibt(v,'assets/%s/models/','.json'): fehler.append('Modell fehlt: %s (%s)'%(v,r))
                if k=='textures': fehler+=['Bild fehlt: %s (%s)'%(t,r) for t in v.values() if not t.startswith('#') and not gibt(t,'assets/%s/textures/','.png')]
            elif isinstance(v,str) and ':' in v and (k=='item' or k=='name' and '/loot_table/' in r or k=='id' and '/recipe/' in r or k=='items'):
                if not gibt(v,'assets/%s/models/item/','.json') and v.split(':')[1] not in symbole: fehler.append('Gegenstand fehlt: %s (%s)'%(v,r))
    return len(bloecke),len(beute|werk)
