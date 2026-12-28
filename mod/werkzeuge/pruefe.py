"""Prueft in Sekunden, ohne Spiel: Gibt es alle fremden Gegenstaende, Bloecke, Effekte, Wesen und Tags wirklich, die in
data/ stehen (freiwillige Eintraege meldet das Spiel sonst nie)? Sind die Texte beider Sprachen vollstaendig? Gibt es jede
Animation, Marke und jedes Bild, die der Code nennt? Dazu ein Hinweis, wo die Config der Instanz von den Vorgaben abweicht:
Eine vorhandene Datei behaelt ihre Werte. Soll eine neue Vorgabe auch dort gelten, braucht der Schluessel einen neuen Namen.
Aufruf aus mod/: python werkzeuge/pruefe.py [Ordner mit den Mods des Packs]"""
import json,os,re,sys,zipfile
HIER=os.path.dirname(os.path.abspath(__file__)); MOD=os.path.dirname(HIER); D=MOD+'/src/main/resources/data'; L=MOD+'/src/main/resources/assets/kataklysmen/lang/'
MODS=sys.argv[1] if len(sys.argv)>1 else MOD+'/../../../mods'
fehler=[]
# --- fremde Eintraege einsammeln: (Art, Id, Datei)
soll=[]
def ids(v):
    if isinstance(v,str): yield v
    elif isinstance(v,dict): yield v['id']
Z=MOD+'/src/zauberdeko/resources/data'
for w,_,fs in [*os.walk(D),*os.walk(Z)]:
    for f in fs:
        p=os.path.join(w,f).replace('\\','/'); rel=p.split('/resources/data/')[1]
        m=re.match(r'[^/]+/tags/(item|block|entity_type|mob_effect|fluid|worldgen/\w+)/',rel)
        if not m or not f.endswith('.json'): continue
        for v in json.load(open(p,encoding='utf8'))['values']:
            for i in ids(v):
                if i.lstrip('#').split(':')[0] not in('minecraft','kataklysmen'): soll.append((m.group(1),i,rel))
raeume={i.lstrip('#').split(':')[0] for _,i,_ in soll}
# --- was die Jars bieten
da={};tags=set();gefunden=set()
def merke(a,ns,n): da.setdefault((a,ns),set()).add(n)
for j in os.listdir(MODS):
    if not j.endswith('.jar'): continue
    try: z=zipfile.ZipFile(os.path.join(MODS,j))
    except zipfile.BadZipFile: continue
    for n in z.namelist():
        m=re.match(r'data/([^/]+)/tags/(item|block|entity_type|mob_effect|fluid|worldgen/\w+)/(.+)\.json$',n)
        if m: tags.add((m.group(2),m.group(1)+':'+m.group(3))); continue
        m=re.match(r'assets/([^/]+)/(models/item|blockstates|lang)/(.+)\.json$',n)
        if not m or m.group(1) not in raeume: continue
        ns,o,r=m.groups(); gefunden.add(ns)
        if o=='models/item': merke('item',ns,r)
        elif o=='blockstates': merke('block',ns,r)
        elif r=='en_us':
            for k in json.loads(z.read(n).decode('utf8','replace')):
                t=k.split('.')
                if len(t)==3 and t[1]==ns:
                    if t[0]=='item': merke('item',ns,t[2])
                    if t[0]=='block': merke('block',ns,t[2]); merke('item',ns,t[2])
                    if t[0]=='entity': merke('entity_type',ns,t[2])
                    if t[0]=='effect': merke('mob_effect',ns,t[2])
n=0
for a,i,rel in soll:
    if i.startswith('#'):
        if (a,i[1:]) not in tags: fehler.append('Tag fehlt im Pack: %s (%s)'%(i,rel))
        else: n+=1
        continue
    ns,r=i.split(':')
    if ns not in gefunden: fehler.append('Mod nicht im Pack: %s (%s)'%(i,rel))
    elif r not in da.get((a,ns),()): fehler.append('Id unbekannt: %s (%s)'%(i,rel))
    else: n+=1
# --- Texte
de,en=(json.load(open(L+s+'.json',encoding='utf8')) for s in('de_de','en_us'))
for k in sorted(de.keys()^en.keys()): fehler.append('Text nur in einer Sprache: '+k)
for k in de.keys()&en.keys():
    if sorted(re.findall(r'%\d*\$?s',de[k]))!=sorted(re.findall(r'%\d*\$?s',en[k])): fehler.append('Platzhalter verschieden: '+k)
for w,_,fs in os.walk(MOD+'/src/main/java'):
    for f in fs:
        for k in re.findall(r'translatable\("([a-z_.0-9]+)"',open(os.path.join(w,f),encoding='utf8').read()):
            if k.startswith(('kataklysmen.','item.kataklysmen','entity.kataklysmen','effect.kataklysmen')) and not k.endswith('.') and k not in de: fehler.append('Text fehlt: %s (%s)'%(k,f))
reg=open(MOD+'/src/main/java/de/fantasyserver/kataklysmen/ModRegistry.java',encoding='utf8').read()
for art,feld in(('entity','ENTITIES'),('effect','EFFECTS'),('item','ITEMS')):
    for k in re.findall(feld+r'\.register\w*\(\s*"([a-z_]+)"',reg):
        if '%s.kataklysmen.%s'%(art,k) not in de: fehler.append('Name fehlt: %s.kataklysmen.%s'%(art,k))
# --- Animationen: Jeder Name und jede Marke im Code eines Bosses muss in seinen Zeiten stehen (gen/figur.py), sonst bricht der Kampf erst mitten im Spiel ab
J=MOD+'/src/main/java/de/fantasyserver/kataklysmen/'; A=MOD+'/src/main/resources/assets/kataklysmen/'
clips=marken=0
for f,b in(('asche/GlutfuerstEntity','glutfuerst'),('winter/WinterherzEntity','winterherz'),('sturm/SturmaugeEntity','sturmauge'),('wucherung/UrwuchsEntity','urwuchs'),('nacht/LichtschlingerEntity','lichtschlinger')):
    q=open(J+f+'.java',encoding='utf8').read(); t=json.load(open(D+'/kataklysmen/takte/'+b+'.json',encoding='utf8'))
    alle={m for c in t.values() for m in c['marken']}|{m for c in t.values() for m in c['orte']}
    halt=re.search(r'String grundhaltung\(\) \{(.*?)\n    \}',q,re.S)
    for c in set(re.findall(r'(?:aktion|schlage|clip|vorlauf)\("(\w+)"',q))|set(re.findall(r'"(\w+)"',halt.group(1) if halt else ''))|{'auftritt','sterben'}:
        clips+=1
        if c not in t: fehler.append('Animation fehlt: %s (%s)'%(c,f))
    for c,art,m in [(c,'marken',m) for c,m in re.findall(r'vorlauf\("(\w+)", "(\w+)"\)',q)]+[(c,{'marke(':'marken','orte().get(':'orte','werte().get(':'werte'}[a],m) for c,a,m in re.findall(r'clip\("(\w+)"\)\.(marke\(|orte\(\)\.get\(|werte\(\)\.get\()"(\w+)"',q)]:
        marken+=1
        if m not in t.get(c,{}).get(art,{}): fehler.append('%s fehlt in Animation %s: %s (%s)'%(art,c,m,f))
    for m in set(re.findall(r'(?:marke|bei|abschnittMarke)\("(\w+)"',q))|{m for z in re.findall(r'zwischen\("(\w+)", "(\w+)"',q) for m in z}:
        marken+=1
        if m not in alle: fehler.append('Marke fehlt in allen Animationen: %s (%s)'%(m,f))
    geo=json.load(open(A+'geo/entity/'+b+'.geo.json',encoding='utf8')); knochen={k['name'] for k in geo['minecraft:geometry'][0]['bones']}
    for c,a in json.load(open(A+'animations/entity/'+b+'.animation.json',encoding='utf8'))['animations'].items():
        for k in a.get('bones',{}):
            if k not in knochen: fehler.append('Knochen fehlt im Modell: %s (%s)'%(k,c))
# --- Bilder und Modelle, die der Code nennt
bilder=0
for w,_,fs in os.walk(MOD+'/src/main/java'):
    for f in fs:
        for k in re.findall(r'Kataklysmen\.id\("(textures/[\w/]+\.png)"',open(os.path.join(w,f),encoding='utf8').read()):
            bilder+=1
            if not os.path.exists(A+k): fehler.append('Bild fehlt: %s (%s)'%(k,f))
# --- Zauber, Deko und Boss-Beute
sys.path.insert(0,HIER); import pruefe_beute
eigene=pruefe_beute.pruefe(MOD,fehler)
# --- Config der Instanz gegen die Vorgaben im Code
vor,pfad={},[]
for m in re.finditer(r'push\("(\w+)"\)|b\.pop\(\)|\.defineInRange\("(\w+)",\s*([-\d.]+)|\.define\("(\w+)",\s*(true|false)',open(J+'KataklysmenConfig.java',encoding='utf8').read()):
    if m.group(1): pfad.append(m.group(1))
    elif m.group(0)=='b.pop()': pfad.pop()
    else: vor['.'.join(pfad+[m.group(2) or m.group(4)])]=m.group(3) or m.group(5)
anders=[];sek='';c=MOD+'/../../../config/kataklysmen-common.toml'
for z in open(c,encoding='utf8') if os.path.exists(c) else ():
    m=re.match(r'\s*\[(.+)\]\s*$',z)
    if m: sek=m.group(1); continue
    m=re.match(r'\s*(\w+)\s*=\s*(\S+)\s*$',z); v=vor.get(sek+'.'+m.group(1)) if m else None
    if v is not None and (m.group(2)!=v if v in('true','false') else float(m.group(2))!=float(v)): anders.append('%s.%s = %s statt %s'%(sek,m.group(1),m.group(2),v))
print('%d fremde Eintraege vorhanden, %d Texte, %d Animationen und %d Marken im Code, %d Bilder, Deko und Beute: %d Bloecke, %d Gegenstaende'%(n,len(de),clips,marken,bilder,*eigene))
for f in fehler: print('  '+f)
if anders: print('  Hinweis, andere Werte in config/kataklysmen-common.toml: '+', '.join(anders))
sys.exit(1 if fehler else 0)
