"""Baut das Update-Paket fuer den Server aus der fertigen Jar. Aufruf aus mod/: python werkzeuge/serverpaket.py <Version> <Datum JJJJ-MM-TT>"""
import os,sys,zipfile
v,tag=sys.argv[1:3]; HIER=os.path.dirname(os.path.abspath(__file__)); INST=os.path.join(HIER,'..','..','..','..')
jar='kataklysmen-%s.jar'%v; zipname='Server-Update_Kataklysmen-%s_%s.zip'%(v,tag)
text='''Server-Update %s: Kataklysmen %s
%s

Inhalt
  mods/%s

Einspielen
  1. Server stoppen.
  2. Den Weltordner sichern:
       cp -r world world_sicherung_%s
  3. Im Server-Ordner alte Versionen und das alte Jahreszeiten-Skript loeschen
     (das Skript stellt sonst waehrend eines Events den Kalender zurueck):
       rm -f mods/kataklysmen-*.jar
       rm -f kubejs/server_scripts/fantasy_season_clock.js
  4. Dieses Zip im Server-Ordner entpacken:
       unzip -o %s
  5. Server starten. Im Log steht dann "Kataklysmen %s".

Voraussetzung auf dem Server
  NeoForge 21.1.268, GeckoLib, Curios und Ecliptic Seasons.
  Wesen der Fremde ist nicht noetig, passt aber dazu.

Alle Spieler brauchen dieselbe Jar in ihrem mods-Ordner. Ohne sie kommt
niemand mehr auf den Server. Alte Versionen dort ebenfalls loeschen.

Gut zu wissen
  - Der erste Kataklysmus kommt fruehestens nach mehreren hundert Stunden, in
    denen jemand online ist. Zum Testen als Admin:
       /kataklysmen start sturmfront
    (auch: ewiger_winter, aschesommer, wucherung, ewige_nacht)
    /kataklysmen stop bricht ab, /kataklysmen status zeigt den Zustand.
  - Ein gestartetes Event stellt den Kalender auf seine Jahreszeit vor.
  - Die Einstellungen liegen nach dem ersten Start in
    config/kataklysmen-common.toml.
  - Ohne die Mod verschwinden ihre Gegenstaende und Bloecke aus der Welt.
'''%(tag,v,'='*(28+len(v)+len('Kataklysmen')-3),jar,tag,zipname,v)
z=os.path.normpath(os.path.join(INST,zipname))
with zipfile.ZipFile(z,'w',zipfile.ZIP_DEFLATED) as f:
    f.write(os.path.join(HIER,'..','build','libs',jar),'mods/'+jar)
    f.writestr('LIESMICH_Kataklysmen-Update.txt',text.replace('\n','\r\n'))
print(z,os.path.getsize(z)//1024,'KB')
