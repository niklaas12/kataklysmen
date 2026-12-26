package de.fantasyserver.kataklysmen.sturm;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.compat.Origins;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.item.SturmAmulett;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;

/**
 * Debuff Aufgeladen (Abschnitt 9, Sturmfront). Die Ladung steigt nicht von selbst, sondern mit Blitzen
 * ({@link #laden}) und baut sonst langsam ab. Volle Ladung entlaedt sich: Schaden fuer den Spieler und
 * Umstehende (stoppt bei debuffMinLeben), danach ist die Ladung weg. Kontakt mit einem Blitzableiter baut die
 * Ladung schnell ab (ueberall, auch in der Arena).
 */
public final class Aufgeladen {
    public static final TagKey<Item> METALLRUESTUNG = TagKey.create(Registries.ITEM, Kataklysmen.id("metallruestung"));
    private static final EquipmentSlot[] RUESTUNG = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private Aufgeladen() {}

    /** Anteil Metallruestung 0-1 (je Teil im Tag metallruestung 0,25). Origins aus metallOrigins zaehlen als voll. */
    public static float metallAnteil(ServerPlayer p) {
        for (String id : KataklysmenConfig.METALL_ORIGINS.get()) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            if (rl != null && Origins.originsOf(p).contains(rl)) return 1f;
        }
        int n = 0;
        for (EquipmentSlot s : RUESTUNG) if (p.getItemBySlot(s).is(METALLRUESTUNG)) n++;
        return n / 4f;
    }

    /** Ladung hinzufuegen. Das Sturm-Amulett schuetzt teilweise. Volle Ladung entlaedt sich sofort. */
    public static void laden(ServerPlayer p, float stufen) {
        if (stufen <= 0 || p.isCreative() || p.isSpectator()) return;
        float f = SturmAmulett.traegt(p) ? KataklysmenConfig.AMULETT_LADUNG_FAKTOR.get().floatValue() : 1f;
        Debuffs.add(p, DebuffType.AUFGELADEN, stufen * f);
        if (Debuffs.get(p).get(DebuffType.AUFGELADEN) >= Debuffs.maxStage(p, DebuffType.AUFGELADEN) - 1e-3f) entladen(p);
    }

    /** Volle Ladung: sichtbarer Blitz am Spieler, Schaden fuer ihn und alle Spieler im Umkreis, Ladung weg. */
    public static void entladen(ServerPlayer p) {
        var level = p.serverLevel();
        Blitz.sichtbar(level, p.position());
        float dmg = KataklysmenConfig.ENTLADUNG_SCHADEN.get().floatValue();
        double r = KataklysmenConfig.ENTLADUNG_RADIUS.get();
        Debuffs.set(p, DebuffType.AUFGELADEN, 0f);
        Debuffs.hurt(p, level.damageSources().lightningBolt(), dmg);
        for (ServerPlayer o : level.players()) {
            if (o == p || o.isSpectator() || o.isCreative() || o.distanceTo(p) > r) continue;
            Debuffs.hurt(o, level.damageSources().lightningBolt(), dmg);
        }
    }

    /** Jede Sekunde: Kontakt mit einem Blitzableiter baut die Ladung ab. Liefert true, wenn abgebaut wurde. */
    public static boolean sekunde(ServerPlayer p) {
        float v = Debuffs.get(p).get(DebuffType.AUFGELADEN);
        if (v <= 0f || !Blitzableiter.kontakt(p.serverLevel(), p)) return false;
        Debuffs.set(p, DebuffType.AUFGELADEN, v - KataklysmenConfig.LADUNG_ABBAU_BLITZABLEITER.get().floatValue());
        return true;
    }
}
