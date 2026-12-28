package de.fantasyserver.kataklysmen.wucherung;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import de.fantasyserver.kataklysmen.boss.AufgabeFenster;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.Boden;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.Ebenen;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import de.fantasyserver.kataklysmen.boss.Grossangriff;
import de.fantasyserver.kataklysmen.boss.Skalierung;
import de.fantasyserver.kataklysmen.boss.Telegraph;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.net.KampfEffekt.Art;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Der Urwuchs (Abschnitt 17.4): Waldriese mit Geweih aus Aesten, in der Brust eine Bluete. Schule Natur, schwach gegen Feuer.
 * Er kriecht ueber den Boden seiner Ebene. Steht sein Ziel woanders, graebt er sich ein und bricht an der naechsten Stelle mit
 * lockerer Erde wieder hervor, im Graben, in der Halle oder auf der Terrasse. Seine Ranken und Wurzeln erreichen jede Ebene.
 * <ul>
 * <li>Phase 1: Wurzelknoten auf mehreren Ebenen heilen ihn, solange sie stehen (Leuchtadern laufen zu ihm). Gift haelt die
 * Heilung auf.</li>
 * <li>Phase 2: Das Glas der Halle birst, er waechst. Dornen ueberwuchern einzelne Zonen, Samenkapseln entlassen Setzlinge.</li>
 * <li>Phase 3: Die Bluete steht offen (Schwachpunkt fuer Geschosse), der Laufsteg bricht, dazu Sporenstoesse.</li>
 * </ul>
 * Aufgaben: Wurzelhieb (Blocken), Rindenpanzer bricht durch Gift (Debuffen), eine Wurzel haelt einen Spieler fest (Buffen:
 * Wurzel kappen, {@code cleanse}, Milch), die Bluete oeffnet sich (Fernkampf), der Wurzelstock liegt offen (Nahkampf).
 */
public class UrwuchsEntity extends AufgabenBoss {
    /** Zusatz-Flags: Wurzelstock offen (Nahkampf), haelt jemanden fest (Buffen), Vollbluete, kriecht, steckt im Boden. */
    public static final int STOCK = 8, HAELT = 16, VOLLBLUETE = 32, GEHT = 64, EINGEGRABEN = 128;
    /** Farbe der Leuchtadern zwischen Wurzelknoten und Boss. */
    static final int FARBE_ADER = 0xB8FF7A;
    private static final BlockState BOMBE = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState();
    private static final BlockState[] SPLITTER = {Blocks.MANGROVE_WOOD.defaultBlockState(), Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState(), Blocks.MOSS_BLOCK.defaultBlockState()};
    private static final BlockState WURZELHOLZ = Blocks.MANGROVE_WOOD.defaultBlockState(), DORN = Blocks.STRIPPED_MANGROVE_WOOD.defaultBlockState(), KAPSEL = Blocks.SNIFFER_EGG.defaultBlockState(),
            SAMEN = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
    private static final BlockState[] ERDE = {Blocks.ROOTED_DIRT.defaultBlockState(), Blocks.MOSS_BLOCK.defaultBlockState(), Blocks.COARSE_DIRT.defaultBlockState()};

    /** Eine Pollenwolke liegt auf ihrer Ebene, wer {@code hoch} Bloecke darueber steht, atmet frei. */
    record Wolke(Vec3 mitte, double radius, double hoch, long bis) {
        boolean drin(Vec3 p) {
            return Math.hypot(p.x - mitte.x, p.z - mitte.z) <= radius && p.y >= mitte.y - 1.2 && p.y <= mitte.y + hoch;
        }
    }

    /** Eine ueberwucherte Zone der Arena: erst Keime, ab {@code dornenAb} Dornen. */
    private static final class Zone {
        final int nr;
        final long dornenAb;
        final List<UUID> ranken = new ArrayList<>();
        boolean scharf;

        Zone(int nr, long dornenAb) {
            this.nr = nr;
            this.dornenAb = dornenAb;
        }
    }

    private final List<UUID> knoten = new ArrayList<>();
    private final List<UUID> setzlinge = new ArrayList<>();
    private final Map<AufgabeFenster, UUID> wurzeln = new IdentityHashMap<>();
    private final List<Wolke> wolken = new ArrayList<>();
    /** Aelteste zuerst. */
    private final List<Zone> zonen = new ArrayList<>();
    private int eng;
    private long regenStopBis, naechsteZone, naechsteKapsel, stehtBis;
    private float geheilt;

    public UrwuchsEntity(EntityType<? extends UrwuchsEntity> type, Level level) {
        super(type, level, Component.translatable("entity.kataklysmen.urwuchs"), BossEvent.BossBarColor.GREEN,
                Component.translatable("kataklysmen.boss.rindenpanzer"));
        setNoGravity(true);
        noPhysics = true;
    }

    @Override
    protected String figur() {
        return "urwuchs";
    }

    public static AttributeSupplier.Builder attribute() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0)
                .add(Attributes.ATTACK_DAMAGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    public static void registriere() {
        BossFight.SPAWNER.put(EventType.WUCHERUNG, UrwuchsEntity::spawn);
    }

    /** Er stemmt sich vor dem grossen Baum aus der Erde der Terrasse. */
    @Nullable
    public static UrwuchsEntity spawn(ServerLevel level, BossFight f) {
        UrwuchsEntity b = ModRegistry.URWUCHS.get().create(level);
        if (b == null) return null;
        b.setKampf(f);
        b.skaliere(f.n(), f.weltstufe());
        UrwuchsArena a = b.arena();
        Vec3 p = a == null ? Vec3.atBottomCenterOf(f.origin.above()) : a.ort("auftritt");
        b.moveTo(p.x, p.y, p.z, 180f, 0f);
        level.addFreshEntity(b);
        if (a != null) for (Vec3 k : a.knoten()) {
            RankeEntity t = b.teil(level, ModRegistry.WURZELKNOTEN.get(), k, b.teilLeben(KataklysmenConfig.KNOTEN_LEBEN));
            if (t != null) b.knoten.add(t.getUUID());
        }
        b.spaeterFest(b.abschnittMarke("hand"), () -> b.erdeBricht(level, p, 16));
        b.spaeterFest(b.abschnittMarke("steht"), () -> b.erdeBricht(level, p, 8));
        b.spaeterFest(b.abschnittMarke("bruellt"), () -> {
            level.playSound(null, p.x, p.y, p.z, SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 5f, 0.45f);
            b.beben(1.2, 60, 30);
            for (UUID id : b.knoten) if (level.getEntity(id) instanceof RankeEntity k) level.sendParticles(ParticleTypes.COMPOSTER, k.getX(), k.getY() + 0.8, k.getZ(), 30, 0.6, 0.6, 0.6, 0.1);
        });
        return b;
    }

    @Nullable
    private RankeEntity teil(ServerLevel l, EntityType<RankeEntity> type, Vec3 pos, double leben) {
        RankeEntity t = RankeEntity.erzeuge(l, type, pos, getUUID(), leben);
        if (t != null) melde(t);
        return t;
    }

    private void melde(Entity t) {
        teile.add(t.getUUID());
        if (kampf != null) kampf.registriereTeil(t);
    }

    @Override
    protected KataklysmenConfig.BossWerte werte() {
        return KataklysmenConfig.URWUCHS_WERTE;
    }

    @Override
    protected double phase2Ab() {
        return KataklysmenConfig.URWUCHS_PHASE2_AB.get();
    }

    @Override
    protected double phase3Ab() {
        return KataklysmenConfig.URWUCHS_PHASE3_AB.get();
    }

    @Override
    protected String schule() {
        return "nature";
    }

    @Override
    protected boolean resistent(DamageSource s) {
        return schule(s, "nature");
    }

    @Override
    protected boolean schwach(DamageSource s) {
        return feuer(s);
    }

    /** Phase 3: Die offene Bluete ist ein Schwachpunkt fuer Geschosse auf ihrer Hoehe. */
    @Override
    protected float schadenFaktor(DamageSource s) {
        return phase() == 3 && blueteGetroffen(s) ? KataklysmenConfig.BLUETE_FAKTOR.get().floatValue() : 1f;
    }

    /** Die Bluete sitzt in der Brust, zwischen einem Drittel und zwei Dritteln seiner Hoehe. */
    boolean blueteGetroffen(DamageSource s) {
        if (!(s.getDirectEntity() instanceof Projectile pr) || pr == s.getEntity()) return false;
        double h = (pr.getY() - getY()) / Math.max(0.1, getBbHeight());
        return h >= 0.33 && h <= 0.64;
    }

    @Nullable
    UrwuchsArena arena() {
        return kampf != null && kampf.layout instanceof UrwuchsArena a ? a : null;
    }

    // ------------------------------------------------------------------ Zustand fuer Tests und Anzeige

    public List<UUID> knoten() {
        return knoten;
    }

    public List<UUID> setzlinge() {
        return setzlinge;
    }

    /** Nummern der Zonen, die gerade ueberwuchert sind (Keime oder Dornen), aelteste zuerst. */
    public List<Integer> zonen() {
        return zonen.stream().map(z -> z.nr).toList();
    }

    @Override
    public boolean nachwirkung() {
        return !wolken.isEmpty() || !zonen.isEmpty();
    }

    public int wolken() {
        return wolken.size();
    }

    /** Regeneriert der Boss gerade (Phase 1, Knoten stehen, nicht durch Gift gestoppt)? */
    public boolean regeneriert() {
        return phase() == 1 && !knoten.isEmpty() && jetzt >= regenStopBis;
    }

    public float geheilt() {
        return geheilt;
    }

    @Nullable
    public UUID wurzel(AufgabeFenster f) {
        return wurzeln.get(f);
    }

    // ------------------------------------------------------------------ Haltung

    /** Die Aufgaben bestimmen die Haltung, solange kein Schlag laeuft: So stimmt sie auch, wenn sich Fenster ueberlappen. */
    @Override
    protected String grundhaltung() {
        return hat(EINGEGRABEN) ? "unten" : hat(STOCK) ? "offen" : hat(LEUCHTET) || hat(VOLLBLUETE) ? "bluehen" : hat(HAELT) ? "greifen" : hat(GEHT) ? "gehen" : "ruhe";
    }

    @Override
    public boolean zeigt(String knochen) {
        return !knochen.startsWith("nah_") || hat(STOCK);
    }

    @Override
    public boolean verborgen() {
        return hat(EINGEGRABEN);
    }

    @Override
    public boolean isPickable() {
        return !hat(EINGEGRABEN) && super.isPickable();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource s) {
        return super.isInvulnerableTo(s) || hat(EINGEGRABEN) && !s.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    // ------------------------------------------------------------------ Bewegung

    /** Zwischen den Angriffen kriecht er auf seiner Ebene hinter dem Ziel her. Zeigt er eine offene Stelle, bleibt er stehen. */
    @Override
    protected void bewegen(ServerLevel l) {
        ServerPlayer p = gegenueber(l);
        boolean geht = false;
        // Nach dem Wachsen kann es zu eng sein: Dann graebt er sich heraus
        if (!angreifbar() || angriffLaeuft() || !aktionName().isEmpty() || hat(EINGEGRABEN) || hat(STOCK) || hat(HAELT) || hat(LEUCHTET) || frei(position())) eng = 0;
        else if (++eng > 12) {
            eng = 0;
            UrwuchsArena a = arena();
            Vec3 q = a == null ? null : a.orte("erde").stream().filter(this::frei).min(java.util.Comparator.comparingDouble(o -> o.distanceToSqr(position()))).orElse(null);
            if (q != null) grabe(l, q);
        }
        if (p != null && !hat(EINGEGRABEN)) {
            blicke(p.getEyePosition());
            double weit = Math.hypot(p.getX() - getX(), p.getZ() - getZ());
            boolean steht = !aktionName().isEmpty() || jetzt < stehtBis || hat(STOCK) || hat(HAELT) || hat(LEUCHTET);
            if (angreifbar() && !steht && Math.abs(p.getY() - getY()) < 3 && weit > 3.6 * getScale())
                geht = gehe(p.position(), takt().clip("gehen").werte().get("tempo") * getScale() * (phase() == 3 ? 1.3 : 1), false);
        }
        if (!geht && !hat(EINGEGRABEN) && ablauf() != Ablauf.AUFTRITT) stehe(false);
        if (geht != hat(GEHT)) flag(GEHT, geht);
        if (geht && jetzt % 16 == 0) {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.ROOTED_DIRT_STEP, SoundSource.HOSTILE, 2.5f, 0.4f);
            erde(l, position(), 10, 1.4);
            beben(0.25, 14, 5);
        }
    }

    @Override
    protected float drehTempo() {
        return 6f;
    }

    private static void erde(ServerLevel l, Vec3 m, int zahl, double breit) {
        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ERDE[0]), m.x, m.y + 0.15, m.z, zahl, breit * 0.5, 0.08, breit * 0.5, 0.06);
    }

    /** Hier bricht etwas Grosses durch den Boden. */
    private void erdeBricht(ServerLevel l, Vec3 m, int zahl) {
        l.playSound(null, m.x, m.y, m.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 5f, 0.4f);
        l.playSound(null, m.x, m.y, m.z, SoundEvents.MANGROVE_ROOTS_BREAK, SoundSource.HOSTILE, 4f, 0.5f);
        erde(l, m, 50, 3);
        EffektEntity.truemmer(l, m, zahl, 0.55, ERDE);
        beben(1.1, 30, 14);
    }

    // ------------------------------------------------------------------ Teile, Wolken, Dornen

    @Override
    protected void teileFuehren(ServerLevel l) {
        // Leuchtadern: pulsieren von den Knoten zum Boss, solange er regeneriert
        if (jetzt % 2 == 0 && regeneriert() && !hat(EINGEGRABEN)) {
            double t = (jetzt % 20) / 20.0;
            Vec3 brust = position().add(0, getBbHeight() * 0.45, 0);
            for (UUID id : knoten) if (l.getEntity(id) instanceof RankeEntity k) for (int i = 0; i < 2; i++) {
                Vec3 p = k.position().add(0, 0.7, 0).lerp(brust, (t + i * 0.5) % 1);
                l.sendParticles(Telegraph.farbe(FARBE_ADER, 1.5f), p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
        }
        wolken.removeIf(w -> jetzt >= w.bis);
        if (jetzt % 4 == 0) for (Wolke w : wolken) {
            int n = (int) Mth.clamp(w.radius * w.radius, 6, 60);
            l.sendParticles(ModRegistry.POLLEN.get(), w.mitte.x, w.mitte.y + w.hoch * 0.5, w.mitte.z, n, w.radius * 0.5, w.hoch * 0.25, w.radius * 0.5, 0.01);
        }
        zonenFuehren(l);
        if (angriffeAus || phase() < 2 || !angreifbar() || jetzt < pauseBis) return;
        if (jetzt >= naechsteZone) {
            naechsteZone = jetzt + 20L * KataklysmenConfig.DORNENZONE_SEK.get();
            wuchern(l);
        }
        // Nur in einer Angriffspause: Der Wurf hat eine eigene Animation
        if (jetzt >= naechsteKapsel && !angriffLaeuft() && aktionName().isEmpty()) {
            naechsteKapsel = jetzt + 20L * KataklysmenConfig.SAMENKAPSEL_SEK.get();
            samenkapsel(l);
        }
    }

    private static final int KEIMZEIT = 50;

    private void zonenFuehren(ServerLevel l) {
        UrwuchsArena a = arena();
        if (a == null) return;
        for (Zone z : zonen) {
            if (z.scharf) {
                // Was gebrochen oder verdorrt ist, waechst nach
                if (jetzt % 20 == 0) a.dornen(l, z.nr);
                continue;
            }
            if (jetzt % 6 == 0) for (BlockPos p : a.zellen(z.nr)) if (random.nextInt(5) == 0) erde(l, Vec3.atBottomCenterOf(p), 3, 0.7);
            if (jetzt < z.dornenAb) continue;
            z.scharf = true;
            List<BlockPos> zellen = new ArrayList<>(a.dornen(l, z.nr));
            Collections.shuffle(zellen, new Random(random.nextLong()));
            Vec3 m = a.zonenMitte(z.nr);
            l.playSound(null, m.x, m.y, m.z, SoundEvents.SWEET_BERRY_BUSH_PLACE, SoundSource.HOSTILE, 4f, 0.5f);
            for (BlockPos p : zellen.subList(0, Math.min(zellen.size() / 5, 6))) {
                RankeEntity d = teil(l, ModRegistry.DORNEN.get(), Vec3.atBottomCenterOf(p), teilLeben(KataklysmenConfig.KAMPFRANKE_LEBEN));
                if (d != null) z.ranken.add(d.getUUID());
            }
        }
    }

    /**
     * In einer Zone schiessen Keime aus dem Boden, am liebsten dort, wo gerade jemand steht; nach {@link #KEIMZEIT} Ticks sind es
     * Dornen. Ein Teil der Zonen bleibt immer frei: Sind es zu viele, welkt die aelteste.
     * @return Nummer der Zone, -1 = es gibt keine
     */
    public int wuchern(ServerLevel l) {
        UrwuchsArena a = arena();
        int hoechstens = a == null ? 0 : (int) Math.floor(a.zonen() * (1 - KataklysmenConfig.DORNENZONE_FREI.get()) + 1e-6), wahl = -1;
        if (hoechstens <= 0) return -1;
        double bester = -1;
        for (int i = 0; i < a.zonen(); i++) {
            if (zonen().contains(i)) continue;
            Vec3 m = a.zonenMitte(i);
            double w = random.nextDouble();
            for (ServerPlayer p : lebende(l)) if (aufEbene(p, m.y) && Math.hypot(p.getX() - m.x, p.getZ() - m.z) < 5) w++;
            if (w > bester) {
                bester = w;
                wahl = i;
            }
        }
        if (wahl < 0) return -1;
        while (zonen.size() >= hoechstens) welken(l, a, zonen.remove(0));
        a.keimen(l, wahl);
        zonen.add(new Zone(wahl, jetzt + KEIMZEIT));
        Vec3 m = a.zonenMitte(wahl);
        l.playSound(null, m.x, m.y, m.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 4f, 0.6f);
        return wahl;
    }

    private void welken(ServerLevel l, UrwuchsArena a, Zone z) {
        a.welken(l, z.nr);
        for (UUID id : z.ranken) if (l.getEntity(id) instanceof RankeEntity d) {
            l.sendParticles(ParticleTypes.COMPOSTER, d.getX(), d.getY() + 0.5, d.getZ(), 10, 0.4, 0.3, 0.4, 0.02);
            d.discard();
        }
    }

    /** Samenkapsel: fliegt im Bogen neben einen Spieler, platzt beim Aufschlag und entlaesst Setzlinge. */
    public void samenkapsel(ServerLevel l) {
        List<ServerPlayer> alle = lebende(l);
        if (alle.isEmpty() || setzlingeLebend(l) >= KataklysmenConfig.SETZLINGE_MAX.get()) return;
        ServerPlayer t = alle.get(random.nextInt(alle.size()));
        Vec3 q = t.position().add(random.nextDouble() * 5 - 2.5, 0, random.nextDouble() * 5 - 2.5);
        double y = Boden.unter(l, q.x, q.y + 1.2, q.z, 3);
        Vec3 ziel = Double.isNaN(y) ? Boden.auf(l, t.position()) : new Vec3(q.x, y, q.z);
        schlage("kapsel", 0);
        int los = marke("los"), flug = 24;
        kreis(ziel, 1.4, Telegraph.WEISS, los + flug);
        bei("los", () -> {
            Vec3 von = ort("los");
            EffektEntity.wurf(l, von, ziel.add(0, 0.4, 0), flug, 3 + von.distanceTo(ziel) * 0.15, KAPSEL, 1.1f);
            l.playSound(null, von.x, von.y, von.z, SoundEvents.SNIFFER_EGG_PLOP, SoundSource.HOSTILE, 4f, 0.6f);
        });
        spaeter(los + flug, () -> kapselPlatzt(ziel));
    }

    private int setzlingeLebend(ServerLevel l) {
        setzlinge.removeIf(id -> !(l.getEntity(id) instanceof SetzlingEntity s) || !s.isAlive());
        return setzlinge.size();
    }

    /** Eine Kapsel platzt an dieser Stelle und entlaesst ein bis zwei Setzlinge, hoechstens bis {@code setzlingeMax}. */
    public void kapselPlatzt(Vec3 ort) {
        if (!(level() instanceof ServerLevel l)) return;
        l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.SNIFFER_EGG_HATCH, SoundSource.HOSTILE, 3f, 0.7f);
        l.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, ort.x, ort.y + 0.5, ort.z, 20, 0.6, 0.4, 0.6, 0.02);
        EffektEntity.truemmer(l, ort, 5, 0.35, KAPSEL, ERDE[1]);
        int n = 1 + random.nextInt(2);
        for (int i = 0; i < n && setzlingeLebend(l) < KataklysmenConfig.SETZLINGE_MAX.get(); i++) {
            SetzlingEntity s = ModRegistry.SETZLING.get().create(l);
            if (s == null) break;
            s.besitzer = getUUID();
            s.werte(teilLeben(KataklysmenConfig.SETZLING_LEBEN), nebenSchaden(KataklysmenConfig.SETZLING_SCHADEN));
            s.moveTo(ort.x + random.nextDouble() - 0.5, ort.y, ort.z + random.nextDouble() - 0.5, random.nextFloat() * 360f, 0f);
            l.addFreshEntity(s);
            setzlinge.add(s.getUUID());
            teile.add(s.getUUID());
        }
    }

    // ------------------------------------------------------------------ Phasen, Sekunde

    @Override
    protected void phaseGewechselt(ServerLevel l, int neu) {
        flag(GEHT, false);
        wolken.clear();
        naechsteZone = Math.max(naechsteZone, pauseBis);
        naechsteKapsel = Math.max(naechsteKapsel, pauseBis + 40);
        UrwuchsArena a = arena();
        if (hat(EINGEGRABEN)) {
            // Nur wenn das Leben von aussen gesetzt wurde: Er bricht dort hervor, wo er gerade hinwollte
            flag(EINGEGRABEN, false);
            Vec3 q = a == null ? null : a.naechster("erde", position());
            if (q != null) springe(q, 0, 1, () -> {});
        }
        int platzt = abschnittMarke("platzt");
        if (neu == 2) {
            // Das Wurzelnetz verwelkt, der Boss waechst
            for (UUID id : List.copyOf(knoten)) if (l.getEntity(id) instanceof RankeEntity k) {
                l.sendParticles(ParticleTypes.COMPOSTER, k.getX(), k.getY() + 0.5, k.getZ(), 12, 0.4, 0.4, 0.4, 0.02);
                k.discard();
            }
            knoten.clear();
            double gross = KataklysmenConfig.URWUCHS_WACHSTUM.get();
            int schritte = Math.min(24, platzt);
            for (int i = 1; i <= schritte; i++) {
                double g = 1 + (gross - 1) * i / schritte;
                spaeterFest(platzt - schritte + i, () -> getAttribute(Attributes.SCALE).setBaseValue(g));
            }
        } else if (a != null) einsturzZeichen(a, "galerie", platzt);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.MANGROVE_ROOTS_BREAK, SoundSource.HOSTILE, 5f, 0.4f);
        spaeterFest(platzt, () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 5f, 0.4f);
            beben(1.5, 60, 30);
            EffektEntity.truemmer(l, position().add(0, getBbHeight() * 0.5, 0), 14, 0.6, WURZELHOLZ, ERDE[1], neu == 3 ? Blocks.CHERRY_LEAVES.defaultBlockState() : Blocks.AZALEA_LEAVES.defaultBlockState());
            if (neu == 3) {
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.SPORE_BLOSSOM_PLACE, SoundSource.HOSTILE, 5f, 0.5f);
                l.sendParticles(ParticleTypes.CHERRY_LEAVES, getX(), getY() + getBbHeight() * 0.6, getZ(), 80, 3, 2, 3, 0.05);
            }
            if (a != null) platzen(l, a, neu);
        });
    }

    /** Das Bruellen sprengt das Glas (Phase 2) und reisst den Laufsteg herunter (Phase 3). */
    private void platzen(ServerLevel l, UrwuchsArena a, int neu) {
        if (neu == 3) {
            if (a.einsturz(l, "galerie") > 0) l.playSound(null, getX(), getY() + 6, getZ(), SoundEvents.ANVIL_DESTROY, SoundSource.HOSTILE, 5f, 0.5f);
            return;
        }
        // Ein paar Scherben bleiben in den Rahmen stehen
        int n = a.einsturz(l, "glas", s -> (s.is(Tags.Blocks.GLASS_BLOCKS) || s.is(Tags.Blocks.GLASS_PANES)) && random.nextInt(8) != 0, (p, s, nr) -> {
            if (nr % 3 == 0) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0.1);
            if (nr % 18 == 0) EffektEntity.truemmer(l, Vec3.atCenterOf(p), 1, 0.4, s);
        });
        if (n > 0) for (int i = 0; i < 3; i++) l.playSound(null, getX(), getY() + 4, getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 6f, 0.5f + 0.25f * i);
    }

    @Override
    protected void sekunde(ServerLevel l, List<ServerPlayer> lebende) {
        if (regeneriert()) {
            float vor = getHealth();
            heal((float) (getMaxHealth() * KataklysmenConfig.REGEN_PRO_KNOTEN.get() * knoten.size()));
            geheilt += getHealth() - vor;
        }
        float pollen = KataklysmenConfig.POLLENWOLKE_PRO_SEK.get().floatValue();
        UrwuchsArena a = arena();
        for (ServerPlayer p : lebende) {
            if (wolken.stream().anyMatch(w -> w.drin(p.position()))) Pollen.belasten(p, pollen);
            if (a != null && (!zonen.isEmpty() || a.dornig()) && a.inDornen(l, p.position())) {
                p.invulnerableTime = 0;
                Debuffs.hurt(p, damageSources().thorns(this), nebenSchaden(KataklysmenConfig.KAMPFDORNEN_SCHADEN));
            }
        }
    }

    // ------------------------------------------------------------------ Eigene Angriffe

    @Override
    public List<String> angriffsNamen() {
        return List.of("hieb", "fegen", "ranke", "wurzelbruch", "dornenwurf", "pollen", "graben", "sporenstoss", "anlauf", "stampfen", "peitsche", "knaeuel", "fruehling");
    }

    @Override
    public void starteAngriff(ServerLevel l, String name, ServerPlayer t) {
        switch (name) {
            case "hieb" -> hieb(l, t);
            case "fegen" -> fegen(l, t);
            case "ranke" -> rankenruf(l, t);
            case "wurzelbruch" -> wurzelbruch(l, t);
            case "dornenwurf" -> dornenwurf(l, t);
            case "pollen" -> pollenwurf(l, t);
            case "graben" -> grabe(l, t);
            case "sporenstoss" -> sporenstoss(l);
            case "anlauf" -> geweihstoss(l, t);
            case "stampfen" -> stampfen(l, t);
            case "peitsche" -> peitsche(l, t);
            case "knaeuel" -> knaeuel(l, t);
            case "fruehling" -> letzterFruehling(l);
            default -> super.starteAngriff(l, name, t);
        }
    }

    private final Ebenen ebenen = new Ebenen(this, ParticleTypes.SPORE_BLOSSOM_AIR, SoundEvents.ROOTED_DIRT_BREAK);

    @Override
    public Ebenen ebenen() {
        return ebenen;
    }

    @Override
    protected void geheZu(ServerLevel l, Vec3 ort) {
        grabe(l, ort);
    }

    @Override
    protected Set<String> wandert() {
        return Set.of("graben", "anlauf");
    }

    /** Die Auswahl richtet sich danach, wo das Ziel steht: vor ihm, weit weg oder auf einer anderen Ebene. */
    @Override
    protected void angriffe(ServerLevel l, int ph, Optionen o) {
        ServerPlayer t = o.ziel;
        double weit = Math.hypot(t.getX() - getX(), t.getZ() - getZ()) / getScale();
        boolean eben = Math.abs(t.getY() - getY()) < 2.5;
        o.add("hieb", eben && weit < 6.5 ? 3 : 0, 0);
        o.add("fegen", eben && weit < FEGEN_WEIT ? 2.5 : 0, 3);
        o.add("ranke", !eben ? 3.5 : weit > 5 ? 2.5 : 0.8, 6);
        o.add("wurzelbruch", 2, 7);
        o.add("dornenwurf", weit > 5 || !eben ? 2.5 : 0.5, 4);
        o.add("pollen", 1.6, 11);
        o.add("graben", erdeBei(t) == null ? 0 : !eben || weit > 9 ? 5 : 1.2, ph == 3 ? 6 : 9);
        o.add("anlauf", eben && weit > 4.5 ? 3 : 0, 9);
        o.add("stampfen", eben ? 2 : 0, 8);
        o.add("peitsche", !eben ? 4 : weit > 5 ? 2 : 0.5, 6);
        o.add("knaeuel", ph >= 2 ? !eben || weit > 4 ? 2.5 : 0.5 : 0, 8);
        o.add("fruehling", ph == 3 ? 5 : 0, 45);
        o.add("sporenstoss", ph == 3 && eben && weit < 5.5 ? 4 : 0, 8);
    }

    /** Ein Ziel und so viele weitere, wie die Teilnehmerzahl erlaubt, in zufaelliger Folge. */
    private List<ServerPlayer> ziele(ServerLevel l, ServerPlayer zuerst) {
        List<ServerPlayer> alle = new ArrayList<>(lebende(l));
        Collections.shuffle(alle, new Random(random.nextLong()));
        if (alle.remove(zuerst)) alle.add(0, zuerst);
        return List.copyOf(alle.subList(0, Math.min(alle.size(), Skalierung.maxZiele(alle.size()))));
    }

    private static final double HIEB_R = 3.2, FEGEN_WEIT = 5.6, FEGEN_HALB = 100, RANKE_BREIT = 1.2, BRUCH_R = 1.6, DORN_R = 1.4, GRABEN_R = 3.4;

    /** Fausthieb von oben. Die Faust steckt danach kurz im Boden: Zeit, zuzuschlagen. */
    public void hieb(ServerLevel l, ServerPlayer t) {
        wende(t.position());
        schlage("hieb", 0);
        blickFest(marke("frei"));
        double r = HIEB_R * getScale();
        Vec3 m = Boden.auf(l, ort("treffer").add(0, 1, 0));
        kreis(m, r, Telegraph.ROT, marke("treffer"));
        bei("treffer", () -> {
            erdeBricht(l, m, 10);
            for (ServerPlayer p : imKreis(l, m, r)) {
                treffe(p, schaden());
                p.push(0, 0.5, 0);
                p.hurtMarked = true;
            }
        });
        bei("frei", () -> erde(l, m, 20, 1.5));
    }

    /** Der grosse Arm fegt fast rundum ueber den Boden und raeumt alles weg, was davorsteht. */
    public void fegen(ServerLevel l, ServerPlayer t) {
        wende(t.position());
        schlage("fegen", 0);
        blickFest(marke("treffer") + 8);
        Vec3 m = fuss();
        float yaw = getYRot();
        double weit = FEGEN_WEIT * getScale();
        zeichen(Art.KEGEL, Telegraph.WEISS, m, weit, FEGEN_HALB, yaw, marke("treffer"));
        bei("treffer", () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 3f, 0.4f);
            for (int i = -2; i <= 2; i++) erde(l, m.add(Vec3.directionFromRotation(0, yaw + i * 40).scale(weit * 0.7)), 12, 1.6);
            for (ServerPlayer p : imKegel(l, m, weit, FEGEN_HALB, yaw)) {
                treffe(p, schaden() * 0.8f);
                stosse(p, m, 1.2, 0.45);
            }
        });
    }

    /**
     * Er stoesst beide Haende in die Erde, neben den Zielen brechen Schlagranken hervor, auf jeder Ebene. Wer eine kappt, bevor sie
     * faellt, hat den Schlag verhindert. In jeder Phase kommt eine mehr.
     */
    public void rankenruf(ServerLevel l, ServerPlayer t) {
        List<ServerPlayer> ziele = ziele(l, t);
        // Immer gleich schnell: Die Ranken brauchen ihre Zeit zum Wachsen
        basisangriff("ranke", aktion("rankenruf", 1f) + (phase() - 1) * 10);
        blickFest(marke("reisst"));
        int greift = marke("greift"), warten = Math.max(UrwuchsRanke.VORLAUF, marke("reisst") - greift), zahl = Math.max(phase(), ziele.size());
        float drehung = random.nextFloat() * 360f;
        for (int i = 0; i < zahl; i++) {
            ServerPlayer z = ziele.get(i % ziele.size());
            float seite = drehung + i * 130f;
            spaeter(greift + (i / ziele.size()) * 10, () -> {
                if (z.isAlive()) ranke(l, z, seite, warten);
            });
        }
        bei("greift", () -> erdeBricht(l, Boden.auf(l, ort("greift").add(0, 1.5, 0)), 6));
    }

    private void ranke(ServerLevel l, ServerPlayer t, float seite, int warten) {
        Vec3 ziel = Boden.auf(l, t.position()), ort = rankenOrt(l, ziel, seite);
        if (ort == null) {
            bruch(l, ziel, warten, 0.7f);
            return;
        }
        float yaw = (float) (Mth.atan2(ziel.z - ort.z, ziel.x - ort.x) * Mth.RAD_TO_DEG) - 90f;
        UrwuchsRanke r = UrwuchsRanke.erzeuge(l, this, ort, yaw, warten, 24, () -> {
            Vec3 v = Vec3.directionFromRotation(0, yaw);
            l.playSound(null, ziel.x, ziel.y, ziel.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 4f, 0.5f);
            for (int i = 1; i < 4; i++) erde(l, ort.add(v.scale(i * 2)), 14, 1.4);
            beben(0.6, 20, 8);
            for (ServerPlayer p : imStreifen(l, ort, UrwuchsRanke.LANG, RANKE_BREIT, yaw)) {
                treffe(p, schaden() * 0.8f);
                p.push(0, 0.45, 0);
                p.hurtMarked = true;
            }
        });
        if (r == null) return;
        melde(r);
        zeichen(Art.STREIFEN, Telegraph.ROT, ort, UrwuchsRanke.LANG, RANKE_BREIT, yaw, warten);
    }

    /** Ein Platz neben dem Ziel auf seiner Ebene, mit freier Bahn zu ihm; {@code null} = hier ist es zu eng. */
    @Nullable
    private Vec3 rankenOrt(ServerLevel l, Vec3 z, float richtung) {
        for (double weit : new double[]{4.5, 3.4, 2.4}) for (int i = 0; i < 8; i++) {
            Vec3 q = z.add(Vec3.directionFromRotation(0, richtung + i * 45).scale(weit));
            double y = Boden.unter(l, q.x, z.y + 1.2, q.z, 2);
            if (Double.isNaN(y) || Math.abs(y - z.y) > 1.1 || !l.noCollision(new AABB(q.x - 0.5, y + 0.3, q.z - 0.5, q.x + 0.5, y + 3.2, q.z + 0.5))) continue;
            Vec3 p = new Vec3(q.x, y, q.z);
            if (l.clip(new ClipContext(p.add(0, 1.4, 0), z.add(0, 1.4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) return p;
        }
        return null;
    }

    /** Wurzelbruch: Unter den Zielen hebt sich der Boden, dann brechen Wurzeln heraus. Ab Phase 2 mehrmals, sie folgen den Zielen. */
    public void wurzelbruch(ServerLevel l, ServerPlayer t) {
        List<ServerPlayer> ziele = ziele(l, t);
        schlage("wurzelbruch", (phase() - 1) * BRUCH_ABSTAND);
        blickFest(marke("reisst"));
        int warn = Math.max(KataklysmenConfig.WURZELBRUCH_WARNUNG_TICKS.get(), marke("reisst"));
        bei("greift", () -> erdeBricht(l, Boden.auf(l, ort("greift").add(0, 1.5, 0)), 5));
        for (int i = 0; i < phase(); i++) spaeter(1 + i * BRUCH_ABSTAND, () -> {
            for (ServerPlayer z : ziele) if (z.isAlive()) bruch(l, Boden.auf(l, z.position()), warn, 0.7f);
        });
    }

    private static final int BRUCH_ABSTAND = 16;

    /** Zwischen zwei Angriffen brechen Wurzeln dort auf, wo jemand steht, und dort, wohin er laeuft. */
    @Override
    protected void fuelleLuecke(ServerLevel l, List<ServerPlayer> ziele) {
        int warn = KataklysmenConfig.WURZELBRUCH_WARNUNG_TICKS.get() * 4 / 5;
        for (int i = 0; i < 2; i++) {
            boolean voraus = i > 0;
            spaeter(1 + i * 10, () -> {
                for (ServerPlayer p : ziele) if (p.isAlive()) bruch(l, voraus ? voraus(l, p, warn) : Boden.auf(l, p.position()), warn, 0.45f);
            });
        }
    }

    /** An dieser Stelle hebt sich der Boden, nach {@code warn} Ticks schiessen Wurzeln heraus. */
    private void bruch(ServerLevel l, Vec3 m, int warn, float staerke) {
        kreis(m, BRUCH_R, Telegraph.WEISS, warn);
        for (int i = 2; i < warn; i += 4) spaeter(i, () -> erde(l, m, 7, 1.4));
        spaeter(Math.max(1, warn - 2), () -> {
            for (int i = 0; i < 6; i++) {
                double w = i * Math.PI / 3 + random.nextDouble() * 0.6, r = i == 0 ? 0.2 : 0.5 + random.nextDouble() * 0.7;
                EffektEntity.stachel(l, m.add(Math.cos(w) * r, 0, Math.sin(w) * r), 1, 18, i % 2 == 0 ? WURZELHOLZ : DORN, 1.3f + random.nextFloat());
            }
        });
        spaeter(warn, () -> {
            l.playSound(null, m.x, m.y, m.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 3f, 0.5f);
            erde(l, m, 30, 1.6);
            for (ServerPlayer p : imKreis(l, m, BRUCH_R)) {
                treffe(p, schaden() * staerke);
                p.push(0, 0.7, 0);
                p.hurtMarked = true;
            }
        });
    }

    private static final int DORN_FLUG = 9;

    /** Dornenwurf: Lange Dornen schlagen bei den Zielen ein, spaeter ein ganzer Faecher. */
    public void dornenwurf(ServerLevel l, ServerPlayer t) {
        wende(t.position());
        schlage("dornenwurf", 0);
        blickFest(marke("los") + 4);
        int los = marke("los");
        List<Vec3> orte = new ArrayList<>();
        for (ServerPlayer z : ziele(l, t)) {
            Vec3 m = Boden.auf(l, z.position()), quer = m.subtract(position()).multiply(1, 0, 1).normalize().yRot(Mth.HALF_PI);
            orte.add(m);
            for (int i = 1; i < phase(); i++) for (int s = -1; s <= 1; s += 2) {
                Vec3 q = m.add(quer.scale(s * i * 2.6));
                double y = Boden.unter(l, q.x, m.y + 1.2, q.z, 3);
                if (!Double.isNaN(y)) orte.add(new Vec3(q.x, y, q.z));
            }
        }
        for (Vec3 m : orte) kreis(m, DORN_R, Telegraph.WEISS, los + DORN_FLUG);
        bei("los", () -> {
            Vec3 von = ort("los");
            l.playSound(null, von.x, von.y, von.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 4f, 0.5f);
            for (Vec3 m : orte) EffektEntity.speer(l, von, m, DORN_FLUG, 1.2, DORN, 1.1f);
        });
        spaeter(los + DORN_FLUG, () -> {
            for (Vec3 m : orte) {
                l.playSound(null, m.x, m.y, m.z, SoundEvents.SWEET_BERRY_BUSH_BREAK, SoundSource.HOSTILE, 2f, 0.7f);
                EffektEntity.stachel(l, m, 0, 24, DORN, 1.4f);
                l.sendParticles(ParticleTypes.CRIT, m.x, m.y + 0.5, m.z, 12, 0.4, 0.3, 0.4, 0.1);
            }
            for (ServerPlayer p : lebende(l)) if (orte.stream().anyMatch(m -> aufEbene(p, m.y) && Math.hypot(p.getX() - m.x, p.getZ() - m.z) <= DORN_R + 0.2)) treffe(p, schaden() * 0.5f);
        });
    }

    /** Aus der Bluete fliegt ein Samenball, platzt beim Ziel und hinterlaesst eine Pollenwolke (Maske und Raeucherwerk helfen). */
    public void pollenwurf(ServerLevel l, ServerPlayer t) {
        schlage("pollen", 0);
        double r = KataklysmenConfig.POLLENWOLKE_RADIUS.get() * (phase() >= 2 ? 1.5 : 1);
        int los = marke("los"), flug = 16;
        Vec3 m = Boden.auf(l, t.position());
        kreis(m, r, Telegraph.VIOLETT, los + flug);
        bei("los", () -> {
            Vec3 von = position().add(Vec3.directionFromRotation(0, getYRot()).scale(1.4 * getScale())).add(0, getBbHeight() * 0.48, 0);
            EffektEntity.wurf(l, von, m.add(0, 0.5, 0), flug, 2 + von.distanceTo(m) * 0.12, SAMEN, 0.8f);
            l.playSound(null, von.x, von.y, von.z, SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.HOSTILE, 4f, 0.5f);
            l.sendParticles(ModRegistry.POLLEN.get(), von.x, von.y, von.z, 20, 0.6, 0.6, 0.6, 0.05);
        });
        spaeter(los + flug, () -> {
            pollenwolke(l, m, r, KataklysmenConfig.POLLENWOLKE_TICKS.get());
            for (ServerPlayer p : imKreis(l, m, r)) {
                treffe(p, schaden() * 0.3f);
                Pollen.belasten(p, 0.25f);
            }
        });
    }

    public void pollenwolke(ServerLevel l, Vec3 ort, double radius, int dauer) {
        wolken.add(new Wolke(ort, radius, 3, jetzt + dauer));
        l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.SPORE_BLOSSOM_BREAK, SoundSource.HOSTILE, 2f, 0.6f);
        l.sendParticles(ModRegistry.POLLEN.get(), ort.x, ort.y + 1, ort.z, 40, radius * 0.5, 0.6, radius * 0.5, 0.05);
    }

    /** Phase 3: Die Bluete stoesst Sporen in alle Richtungen, wer nah steht, fliegt weg. */
    public void sporenstoss(ServerLevel l) {
        double r = KataklysmenConfig.SPORENSTOSS_RADIUS.get();
        schlage("sporenstoss", 0);
        blickFest(marke("treffer"));
        Vec3 m = fuss();
        kreis(m, r, Telegraph.ROT, marke("treffer"));
        bei("treffer", () -> {
            l.playSound(null, m.x, m.y, m.z, SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.HOSTILE, 4f, 0.4f);
            l.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2f, 1.4f);
            l.sendParticles(ModRegistry.POLLEN.get(), m.x, m.y + 1, m.z, 80, r * 0.5, 1, r * 0.5, 0.1);
            l.sendParticles(ParticleTypes.CHERRY_LEAVES, m.x, m.y + 2, m.z, 40, r * 0.4, 1, r * 0.4, 0.1);
            beben(0.8, 24, 10);
            for (ServerPlayer p : imKreis(l, m, r)) {
                treffe(p, schaden() * 0.5f);
                Pollen.belasten(p, 0.5f);
                stosse(p, m, 1.3, 0.5);
            }
        });
    }

    private static final double ANLAUF_WEIT = 26, ANLAUF_BREIT = 2.3, PEITSCHE_LANG = 11, PEITSCHE_BREIT = 1.3, KNAEUEL_R = 2.3, SICHER_R = 2.2;

    /** Geweihstoss: Er stuermt geradeaus. Wer ihn gegen einen Pfosten oder die Mauer laufen laesst, hat ihn eine Weile wehrlos. */
    public void geweihstoss(ServerLevel l, ServerPlayer t) {
        flag(GEHT, false);
        wende(t.position());
        schlage("anlauf", 0);
        blickFest(marke("frei"));
        int ab = marke("ab"), an = marke("an");
        float yaw = getYRot();
        Vec3 v = Vec3.directionFromRotation(0, yaw);
        double breit = ANLAUF_BREIT * getScale();
        Strecke s = strecke(v, Mth.clamp(Math.hypot(t.getX() - getX(), t.getZ() - getZ()) + 6, 12, ANLAUF_WEIT), false);
        // Der Streifen reicht so weit wie der Boss am Ende seines Anlaufs, und nur dort trifft er
        Vec3 beginn = fuss();
        double lang = s.weit() + breit;
        zeichen(Art.STREIFEN, Telegraph.ROT, beginn, lang, breit, yaw, ab + (an - ab) / 2);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_AMBIENT, SoundSource.HOSTILE, 4f, 0.4f);
        for (int i = 8; i < ab; i += 5) spaeter(i, () -> erde(l, fuss(), 14, 1.6));
        Set<UUID> getroffen = new HashSet<>();
        bei("ab", () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 4f, 0.6f);
            fahre(s.ende(), an - ab, GLEICH, () -> {
                if (!s.prallt()) return;
                Vec3 m = position().add(v.scale(1.8 * getScale())).add(0, 3, 0);
                l.playSound(null, m.x, m.y, m.z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 4f, 0.4f);
                EffektEntity.truemmer(l, m, 16, 0.6, WURZELHOLZ, ERDE[1]);
                beben(1.4, 40, 18);
                verwundbarMachen();
            });
        });
        zwischen("ab", "an", 1, n -> {
            if (n % 5 == 0) {
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 4f, 0.4f);
                beben(0.5, 24, 6);
            }
            erde(l, new Vec3(getX(), fuss().y, getZ()), 8, 2);
            List<ServerPlayer> imWeg = imStreifen(l, beginn, lang, breit, yaw);
            for (ServerPlayer p : imKreis(l, new Vec3(getX(), fuss().y, getZ()), breit)) if (imWeg.contains(p) && getroffen.add(p.getUUID())) {
                treffe(p, schaden() * 0.9f);
                stosse(p, position().subtract(v.scale(2)), 1.2, 0.75);
            }
        });
    }

    /** Stampfen: Zwei Wellen laufen durch die Erde. Darueberspringen hilft, eine Stufe hoeher stehen auch. */
    public void stampfen(ServerLevel l, ServerPlayer t) {
        flag(GEHT, false);
        wende(t.position());
        schlage("stampfen", 0);
        blickFest(marke("zwei") + 6);
        ringAnMir(Telegraph.WEISS, 3.5 * getScale(), 0, marke("eins"));
        for (String s : new String[]{"eins", "zwei"}) bei(s, () -> {
            Vec3 m = fuss();
            erdeBricht(l, m, 8);
            welle(m, s.equals("eins") ? 0.45 : 0.62, 24, Telegraph.WEISS, p -> treffe(p, schaden() * 0.5f));
        });
    }

    /** Rankenpeitsche: Eine lange Ranke schnellt zweimal ueber die Ebene des Ziels, laengs und dann quer. Sie reicht ueberallhin. */
    public void peitsche(ServerLevel l, ServerPlayer t) {
        flag(GEHT, false);
        wende(t.position());
        schlage("peitsche", 0);
        int eins = marke("eins"), zwei = marke("zwei");
        hiebMitRanke(l, t, "eins", eins, 0);
        spaeter(Math.max(1, eins - 2), () -> hiebMitRanke(l, t, "zwei", zwei - eins + 2, 90));
    }

    private void hiebMitRanke(ServerLevel l, ServerPlayer t, String marke, int in, float dreh) {
        if (!t.isAlive()) return;
        Vec3 m = Boden.auf(l, t.position());
        float yaw = (float) (Mth.atan2(m.z - getZ(), m.x - getX()) * Mth.RAD_TO_DEG) - 90f + dreh;
        Vec3 v = Vec3.directionFromRotation(0, yaw), ab = m.subtract(v.scale(PEITSCHE_LANG / 2)), bis = m.add(v.scale(PEITSCHE_LANG / 2));
        zeichen(Art.STREIFEN, Telegraph.WEISS, ab, PEITSCHE_LANG, PEITSCHE_BREIT, yaw, in);
        spaeter(Math.max(1, in - 3), () -> {
            Vec3 hand = ort(marke);
            EffektEntity.strang(l, hand, m.add(0, 0.4, 0), 3, 5, 6, 1.5, WURZELHOLZ, 1.6f);
            l.playSound(null, m.x, m.y, m.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 4f, 0.5f);
        });
        spaeter(in, () -> {
            EffektEntity.strang(l, ab.add(0, 0.4, 0), bis.add(0, 0.4, 0), 1, 5, 5, 0.6, WURZELHOLZ, 1.4f);
            l.playSound(null, m.x, m.y, m.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 3f, 0.6f);
            for (int i = 0; i <= 4; i++) erde(l, ab.lerp(bis, i / 4.0), 8, 1);
            for (ServerPlayer p : imStreifen(l, ab, PEITSCHE_LANG, PEITSCHE_BREIT, yaw)) {
                treffe(p, schaden() * 0.5f);
                stosse(p, position(), 0.5, 0.35);
            }
        });
    }

    /** Wurzelknaeuel (ab Phase 2): Ein Ballen aus Wurzeln schlaegt beim Ziel ein und huepft dann weiter; alle Aufschlaege sind vorher zu sehen. */
    public void knaeuel(ServerLevel l, ServerPlayer t) {
        flag(GEHT, false);
        wende(t.position());
        schlage("knaeuel", 0);
        blickFest(marke("los") + 4);
        int los = marke("los"), flug = 12;
        List<Vec3> orte = new ArrayList<>(List.of(Boden.auf(l, t.position())));
        double w = Math.atan2(t.getZ() - getZ(), t.getX() - getX());
        for (int i = 0; i < phase() + 1; i++) {
            Vec3 ab = orte.get(orte.size() - 1), nach = null;
            for (int k = 0; k < 8 && nach == null; k++) {
                double r = w + (random.nextDouble() - 0.5) * (1.2 + k * 0.6), x = ab.x + Math.cos(r) * 4.8, z = ab.z + Math.sin(r) * 4.8, y = Boden.unter(l, x, ab.y + 1.6, z, 5);
                if (!Double.isNaN(y)) nach = new Vec3(x, y, z);
            }
            if (nach == null) break;
            orte.add(nach);
        }
        bei("greift", () -> erdeBricht(l, Boden.auf(l, ort("greift").add(0, 1.5, 0)), 6));
        for (int i = 0; i < orte.size(); i++) {
            Vec3 m = orte.get(i);
            int nr = i, an = los + flug * (i + 1);
            kreis(m, KNAEUEL_R, Telegraph.WEISS, an);
            spaeter(an - flug, () -> EffektEntity.wurf(l, nr == 0 ? ort("los") : orte.get(nr - 1).add(0, 0.8, 0), m.add(0, 0.8, 0), flug, nr == 0 ? 4 : 3, Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState(), 2.4f));
            spaeter(an, () -> {
                l.playSound(null, m.x, m.y, m.z, SoundEvents.MANGROVE_ROOTS_BREAK, SoundSource.HOSTILE, 4f, 0.5f);
                erde(l, m, 30, 2);
                EffektEntity.truemmer(l, m, 5, 0.4, WURZELHOLZ, ERDE[0]);
                beben(0.6, 18, 7);
                for (ServerPlayer p : imKreis(l, m, KNAEUEL_R)) {
                    treffe(p, schaden() * 0.6f);
                    stosse(p, m, 0.5, 0.6);
                }
            });
        }
    }

    /**
     * Letzter Fruehling (Phase 3): Dreimal treibt der ganze Boden aus, auf jeder Ebene. Sicher ist nur, wer im gruenen Ring steht, und
     * der wandert jedes Mal. Danach ist er erschoepft.
     */
    public void letzterFruehling(ServerLevel l) {
        flag(GEHT, false);
        schlage("fruehling", 0);
        blickFest(marke("frei") + 20);
        String[] stoesse = {"eins", "zwei", "drei"};
        for (int i = 0; i < stoesse.length; i++) {
            int an = marke(stoesse[i]), ab = i == 0 ? 6 : marke(stoesse[i - 1]) + 6;
            spaeter(ab, () -> {
                int dauer = an - ab;
                gefahrUeberall(l, dauer);
                List<Vec3> sicher = new ArrayList<>();
                for (ServerPlayer p : lebende(l)) {
                    Vec3 q = sichererOrt(l, p);
                    if (q == null) continue;
                    sicher.add(q);
                    zeichen(Art.RING, Telegraph.GRUEN, q, SICHER_R, SICHER_R - 0.6, 0, dauer);
                    p.playNotifySound(SoundEvents.SPORE_BLOSSOM_PLACE, SoundSource.HOSTILE, 1.5f, 0.6f);
                }
                spaeter(Math.max(1, dauer - 2), () -> {
                    for (ServerPlayer p : lebende(l)) for (int k = 0; k < 22; k++) {
                        double w = k * 2.4, r = 0.4 + Math.sqrt(k) * 1.9, x = p.getX() + Math.cos(w) * r, z = p.getZ() + Math.sin(w) * r, y = Boden.unter(l, x, p.getY() + 1.4, z, 3);
                        Vec3 q = new Vec3(x, y, z);
                        if (Double.isNaN(y) || sicher.stream().anyMatch(o -> o.distanceTo(q) < SICHER_R)) continue;
                        EffektEntity.stachel(l, q, 1, 18, k % 3 == 0 ? Blocks.CHERRY_WOOD.defaultBlockState() : k % 3 == 1 ? WURZELHOLZ : DORN, 1.4f + random.nextFloat() * 1.4f);
                    }
                });
                spaeter(dauer, () -> {
                    l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 5f, 0.5f);
                    beben(1.3, 80, 18);
                    for (ServerPlayer p : lebende(l)) {
                        l.sendParticles(ParticleTypes.CHERRY_LEAVES, p.getX(), p.getY() + 3, p.getZ(), 40, 5, 1.5, 5, 0.05);
                        l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 3f, 0.4f);
                        if (!gewarnt(p) || sicher.stream().anyMatch(o -> aufEbene(p, o.y) && Math.hypot(p.getX() - o.x, p.getZ() - o.z) <= SICHER_R + 0.3)) continue;
                        treffe(p, schaden() * 0.6f);
                        p.push(0, 0.5, 0);
                        p.hurtMarked = true;
                    }
                });
            });
        }
        bei("frei", this::verwundbarMachen);
    }

    // ------------------------------------------------------------------ Graben

    /** So weit ist es fuer ihn von dieser Stelle zu dem Spieler; eine andere Ebene zaehlt mehr als ein paar Schritte, wie weit sie
     * weg ist aber nicht: Unter die hohen Stege kommt er ueberall gleich gut. */
    private static double entfernt(Vec3 ort, ServerPlayer t) {
        return Math.hypot(ort.x - t.getX(), ort.z - t.getZ()) + 2.5 * Math.min(3.2, Math.abs(ort.y - t.getY()));
    }

    /** Ist er dort gewachsen, wo er jetzt nicht mehr hinpasst, und steckt mit dem Kopf in einem Ast? Dann graebt er sich zuerst frei. */
    @Override
    protected String muss() {
        return arena() != null && steckt() ? "graben" : null;
    }

    private boolean steckt() {
        return level().getBlockCollisions(this, getBoundingBox().deflate(0.4, 0, 0.4).contract(0, -1.2, 0)).iterator().hasNext();
    }

    /** Die Stelle mit lockerer Erde, die dem Spieler deutlich naeher ist als er jetzt; {@code null} = keine. */
    @Nullable
    private Vec3 erdeBei(ServerPlayer t) {
        UrwuchsArena a = arena();
        Vec3 best = null;
        double weit = steckt() ? Double.MAX_VALUE : entfernt(position(), t) - 2;
        if (a != null) for (Vec3 q : a.orte("erde")) {
            double w = entfernt(q, t);
            if (w >= weit || !frei(q) || ebenen.meidet(q) || kleinUndBesetzt(q)) continue;
            weit = w;
            best = q;
        }
        return best;
    }

    /**
     * Er graebt sich ein und wuehlt sich unter der Erde weiter; die Spur am Boden zeigt den Weg, der rote Kreis, wo er wieder
     * hervorbricht. So wechselt er auch die Ebene.
     */
    public void grabe(ServerLevel l, ServerPlayer t) {
        UrwuchsArena a = arena();
        Vec3 stelle = erdeBei(t), ziel = stelle != null || a == null ? stelle : a.naechster("erde", t.position());
        if (ziel == null) wurzelbruch(l, t);
        else grabe(l, ziel);
    }

    private void grabe(ServerLevel l, Vec3 ziel) {
        flag(GEHT, false);
        aktion("graben");
        int weg = marke("weg"), reise = (int) Mth.clamp(position().distanceTo(ziel) * 1.5, 24, 46), bricht = vorlauf("auftauchen", "bricht");
        basisangriff("graben", weg + reise + Math.round((UEBERGANG + takt().clip("auftauchen").dauer()) / tempo()));
        blickFest(weg);
        zwischen("weg", "weg", 1, n -> erdeBricht(l, fuss(), 8));
        for (int i = 6; i < weg; i += 4) spaeter(i, () -> erde(l, fuss(), 16, 2.4));
        bei("weg", () -> {
            flag(EINGEGRABEN, true);
            aktion("unten");
            kreis(ziel, GRABEN_R * getScale(), Telegraph.ROT, reise + bricht);
            for (int i = 2; i < reise; i += 2) spaeter(i, () -> spur(l));
            fahre(ziel, reise, WEICH, () -> tauchtAuf(l, ziel));
        });
    }

    /** Ueber ihm bricht die Erde auf, auf dem Boden, der dort wirklich liegt. */
    private void spur(ServerLevel l) {
        double y = Boden.unter(l, getX(), getY() + 1.2, getZ(), 8);
        if (Double.isNaN(y)) return;
        Vec3 m = new Vec3(getX(), y, getZ());
        erde(l, m, 14, 2);
        if (jetzt % 6 < 2) {
            EffektEntity.truemmer(l, m, 2, 0.3, ERDE);
            l.playSound(null, m.x, m.y, m.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 3f, 0.3f);
            beben(0.3, 20, 5);
        }
    }

    private void tauchtAuf(ServerLevel l, Vec3 m) {
        ServerPlayer t = gegenueber(l);
        if (t != null) wende(t.position());
        flag(EINGEGRABEN, false);
        aktion("auftauchen");
        blickFest(marke("steht"));
        double r = GRABEN_R * getScale();
        bei("bricht", () -> {
            erdeBricht(l, m, 20);
            l.playSound(null, m.x, m.y, m.z, SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 4f, 0.6f);
            for (ServerPlayer p : imKreis(l, m, r)) {
                treffe(p, schaden());
                stosse(p, m, 0.8, 0.8);
            }
        });
    }

    // ------------------------------------------------------------------ Aufgaben

    /**
     * 2 Wurzelhieb (Blocken + Debuffen), 3 Wurzelnetz (Buffen + Nahkampf + Fernkampf), 4 Dornenbluete (Blocken + Debuffen
     * + Fernkampf + Nahkampf), 5 Vollbluete (alle fuenf, Reihenfolge wie in der Aufgaben-Tabelle).
     */
    @Override
    protected List<Aufgabe> koopFolge(int stufe) {
        return switch (stufe) {
            case 2 -> List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN);
            case 3 -> List.of(Aufgabe.BUFFEN, Aufgabe.NAHKAMPF, Aufgabe.FERNKAMPF);
            case 4 -> List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN, Aufgabe.FERNKAMPF, Aufgabe.NAHKAMPF);
            default -> List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN, Aufgabe.BUFFEN, Aufgabe.FERNKAMPF, Aufgabe.NAHKAMPF);
        };
    }

    private static final int VOLLBLUETE_WARNUNG = 30;

    /**
     * Vollbluete (5): Die Bluete steht ganz offen, Wurzeln brechen unter allen hervor, und nach einer Warnung liegen die Pollen in der
     * ganzen Halle. Sie sinken nach unten: Auf der Terrasse, dem Laufsteg und in den Kronen atmet man frei.
     */
    @Override
    protected void koopBeginnt(ServerLevel l, int stufe) {
        if (stufe < 5) return;
        flag(VOLLBLUETE, true);
        long ende = 0;
        for (AufgabeFenster f : kampf.alleFenster()) ende = Math.max(ende, f.ende);
        int dauer = (int) Math.max(40, ende - kampf.now());
        UrwuchsArena a = arena();
        Vec3 m = a == null ? fuss() : a.ort("mitte");
        kreis(m, VOLLBLUETE_R, Telegraph.VIOLETT, VOLLBLUETE_WARNUNG);
        spaeter(VOLLBLUETE_WARNUNG, () -> {
            wolken.add(new Wolke(m.add(0, -4, 0), 60, 7, jetzt + dauer - VOLLBLUETE_WARNUNG));
            l.playSound(null, m.x, m.y, m.z, SoundEvents.SPORE_BLOSSOM_BREAK, SoundSource.HOSTILE, 5f, 0.5f);
        });
        for (int i = VOLLBLUETE_WARNUNG; i < dauer; i += 6) spaeter(i, () -> l.sendParticles(ModRegistry.POLLEN.get(), m.x, m.y + 1, m.z, 110, 13, 0.8, 13, 0.02));
        for (ServerPlayer t : lebende(l)) bruch(l, Boden.auf(l, t.position()), KataklysmenConfig.WURZELBRUCH_WARNUNG_TICKS.get(), 0.5f);
        spaeterFest(dauer + 10, () -> flag(VOLLBLUETE, false));
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.SPORE_BLOSSOM_PLACE, SoundSource.HOSTILE, 5f, 0.4f);
    }

    private static final double VOLLBLUETE_R = 30;
    /** So lange laeuft die Wurzel des Wurzelhiebs durch den Boden zum Ziel. */
    private static final int WURZEL_LAUF = 10;

    @Override
    protected void fensterTick(ServerLevel l, AufgabeFenster f, long now) {
        if (f.aufgabe != Aufgabe.BLOCKEN) return;
        ServerPlayer t = ziel(l, f);
        // In der Dornenbluete (4) ist es ein Dorn, sonst eine Wurzel im Boden. Beides kommt mit dem Fensterende an
        boolean dorn = f.stufe == 4;
        String clip = dorn ? "dornenwurf" : "stoss";
        long los = f.ende - 1 - (dorn ? DORN_FLUG : WURZEL_LAUF);
        if (t != null && now == Math.max(f.start + 1, los - vorlauf(clip, "los"))) {
            blickZiel(t);
            stehtBis = jetzt + (f.ende - now);
            aktion(clip);
        }
        if (t != null && now == los) {
            Vec3 von = ort(takt().clip(clip).orte().get("los"));
            if (dorn) {
                EffektEntity.speer(l, von, t.getEyePosition().add(t.getDeltaMovement().multiply(4, 0, 4)).add(0, -0.4, 0), DORN_FLUG, 0.5, DORN, 1.3f);
                l.playSound(null, von.x, von.y, von.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 4f, 0.5f);
            } else wurzelLauf(l, Boden.auf(l, von.add(0, 1.5, 0)), t.position());
        }
        if (now != f.ende - 1) return;
        if (t != null) erde(l, t.position(), 25, 1.2);
        ServerPlayer getroffen = lanze(l, f, 1.2f);
        if (getroffen != null) {
            getroffen.push(0, 0.6, 0);
            getroffen.hurtMarked = true;
        }
    }

    /** Eine Wurzel laeuft durch den Boden: Nacheinander brechen ihre Spitzen auf, bis zum Ziel. */
    private void wurzelLauf(ServerLevel l, Vec3 von, Vec3 nach) {
        Vec3 weg = nach.subtract(von);
        int n = Math.max(3, (int) (weg.horizontalDistance() / 1.2));
        for (int i = 1; i <= n; i++) {
            Vec3 p = von.add(weg.scale(i / (double) n));
            double y = Boden.unter(l, p.x, p.y + 1.5, p.z, 4);
            if (!Double.isNaN(y)) EffektEntity.stachel(l, new Vec3(p.x, y, p.z), 1 + i * (WURZEL_LAUF - 1) / n, 14, WURZELHOLZ, 1.1f + 0.7f * i / n);
        }
        erdeBricht(l, von, 6);
    }

    @Override
    protected Grossangriff.Stoff stoff() {
        return new Grossangriff.Stoff(BOMBE, SPLITTER, WURZELHOLZ, ParticleTypes.COMPOSTER, SoundEvents.SPORE_BLOSSOM_STEP, SoundEvents.MANGROVE_ROOTS_BREAK, SoundEvents.WOOD_BREAK);
    }

    @Override
    protected Grossangriff.Bild grossangriff(ServerLevel l, AufgabeFenster f) {
        return switch (f.aufgabe) {
            // Eine Sporenbombe in der Bluete, ein Wurzelwald aus dem Boden, eine Dornenknospe ueber dem Gefangenen
            case FERNKAMPF -> ladungAnMir(getBbHeight() * 0.48 / getScale(), 2.5, 1.5, "speien", "los", 7);
            case NAHKAMPF -> new Grossangriff.Bild(null, null, 0, null, "emporreissen", "los", 0);
            case BUFFEN -> new Grossangriff.Bild(ziel(l, f), new Vec3(0, 3.8, 0), 1.2f, WURZELHOLZ, "emporreissen", "los", 4);
            default -> super.grossangriff(l, f);
        };
    }

    @Override
    protected void start(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2f, 1.1f);
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t == null) return;
                flag(HAELT, true);
                t.addEffect(new MobEffectInstance(ModRegistry.FESTGEHALTEN, (int) (f.ende - f.start) + 20, 0), this);
                RankeEntity w = teil(l, ModRegistry.WURZEL.get(), t.position(), teilLeben(KataklysmenConfig.KAMPFRANKE_LEBEN));
                if (w != null) {
                    w.ziel = t.getUUID();
                    wurzeln.put(f, w.getUUID());
                }
                l.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 2f, 0.6f);
            }
            case FERNKAMPF -> {
                flag(LEUCHTET, true);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.SPORE_BLOSSOM_PLACE, SoundSource.HOSTILE, 3f, 1.2f);
            }
            case NAHKAMPF -> {
                // Der Wurzelstock liegt offen, er stuetzt sich daneben auf
                flag(STOCK, true);
                erde(l, fuss(), 30, 2.4);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.MANGROVE_ROOTS_BREAK, SoundSource.HOSTILE, 4f, 0.5f);
            }
            case DEBUFFEN -> {
                panzerAn(f);
                if (f.stufe == 1 || aktionName().isEmpty()) aktion("panzer");
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.WOOD_PLACE, SoundSource.HOSTILE, 3f, 0.5f);
            }
        }
    }

    @Override
    protected void telegraph(ServerLevel l, AufgabeFenster f, long now) {
        ServerPlayer t = ziel(l, f);
        switch (f.aufgabe) {
            case BLOCKEN -> {
                if (t == null) return;
                if (f.stufe != 4) erde(l, t.position(), 4, 0.8);
            }
            case BUFFEN -> {
                if (t == null) return;
                l.sendParticles(ParticleTypes.COMPOSTER, t.getX(), t.getY() + 0.5, t.getZ(), 3, 0.4, 0.4, 0.4, 0.01);
            }
            case FERNKAMPF -> {
                Vec3 b = position().add(Vec3.directionFromRotation(0, getYRot()).scale(1.3 * getScale())).add(0, getBbHeight() * 0.48, 0);
                l.sendParticles(ParticleTypes.END_ROD, b.x, b.y, b.z, 6, 0.6, 0.5, 0.6, 0.02);
                if (jetzt % 8 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE, 3f, 2f);
            }
            case NAHKAMPF -> {
                if (jetzt % 12 == 0) zeichen(Art.RING, Telegraph.GRUEN, fuss(), 2.6 * getScale(), 1.9 * getScale(), 0, 12);
            }
            case DEBUFFEN -> l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LOG.defaultBlockState()), getX(), getY() + getBbHeight() / 2, getZ(), 4, 1, 1.5, 1, 0.01);
        }
    }

    @Override
    protected void erfolgExtra(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2f, 0.8f);
            case DEBUFFEN -> {
                EffektEntity.truemmer(l, position().add(0, getBbHeight() * 0.5, 0), 14, 0.5, Blocks.OAK_WOOD.defaultBlockState(), WURZELHOLZ);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.WOOD_BREAK, SoundSource.HOSTILE, 3f, 0.6f);
            }
            default -> {}
        }
    }

    /** Misserfolg: Gruppenschaden und Pollen, nie ein sofortiger Tod. */
    @Override
    protected void misserfolg(AufgabeFenster f) {
        ServerLevel l = (ServerLevel) level();
        float dmg = schaden() * 0.5f;
        ServerPlayer t = ziel(l, f);
        switch (f.aufgabe) {
            case BLOCKEN -> {
                mitreissen(l, t, dmg);
            }
            case BUFFEN -> {
                if (t != null) {
                    treffeSicher(t, dmg * 1.5f);
                    Pollen.belasten(t, 1f);
                }
            }
            default -> {
                for (ServerPlayer p : lebende(l)) {
                    treffeSicher(p, dmg);
                    Pollen.belasten(p, 0.5f);
                }
            }
        }
        aufraeumen(l, f);
    }

    @Override
    protected void aufraeumenExtra(ServerLevel l, AufgabeFenster f) {
        if (f.aufgabe == Aufgabe.NAHKAMPF) flag(STOCK, false);
        if (f.aufgabe == Aufgabe.BUFFEN) {
            flag(HAELT, false);
            UUID w = wurzeln.remove(f);
            if (w != null && l.getEntity(w) instanceof RankeEntity r) r.discard();
            ServerPlayer t = ziel(l, f);
            if (t != null) effektWeg(t, ModRegistry.FESTGEHALTEN);
        }
    }

    /** Ein Teil wurde zerstoert: Wurzelknoten gekappt, Wurzel gekappt (befreit das Ziel, zaehlt fuer Buffen). */
    void teilZerstoert(RankeEntity t, DamageSource s) {
        ServerLevel l = (ServerLevel) level();
        switch (t.art()) {
            case KNOTEN -> {
                if (knoten.remove(t.getUUID())) {
                    l.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.MANGROVE_ROOTS_BREAK, SoundSource.HOSTILE, 4f, 0.5f);
                    l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_HURT, SoundSource.HOSTILE, 4f, 0.5f);
                }
            }
            case WURZEL -> {
                if (!(s.getEntity() instanceof ServerPlayer) || t.ziel == null || kampf == null) return;
                if (l.getEntity(t.ziel) instanceof ServerPlayer ziel) kampf.beitrag(Aufgabe.BUFFEN, ziel);
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------------ Was zaehlt (KataklysmusBoss)

    @Override
    public boolean zaehltTreffer(Aufgabe a, Entity getroffen, DamageSource s) {
        return getroffen == this;
    }

    /** Gift-Treffer: Gift (Wurftrank) und Iron's {@code blight}. Jeder stoppt kurz die Regeneration. */
    @Override
    public boolean zaehltDebuffEffekt(Holder<MobEffect> effekt) {
        boolean gift = effekt.is(MobEffects.POISON)
                || effekt.unwrapKey().map(k -> k.location().toString().equals("irons_spellbooks:blight")).orElse(false);
        if (gift) giftTreffer();
        return gift;
    }

    /** Gift stoppt die Regeneration fuer {@code regenStopSek}. */
    public void giftTreffer() {
        regenStopBis = jetzt + 20L * KataklysmenConfig.REGEN_STOP_SEK.get();
        if (level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.ITEM_SLIME, getX(), getY() + getBbHeight() / 2, getZ(), 10, 1, 1.5, 1, 0.02);
    }

    @Override
    public boolean zaehltHeilung() {
        return false;
    }

    @Override
    public boolean zaehltBuffEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return false;
    }

    /** Befreit: Festgehalten entfernt (cleanse, Milch). */
    @Override
    public boolean zaehltEntfernterEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return effekt.is(ModRegistry.FESTGEHALTEN);
    }

    // ------------------------------------------------------------------ Rest

    /** Mit ihm welkt alles, was er wachsen liess. Er faltet sich zusammen und faellt. */
    @Override
    protected void stirbt(ServerLevel l) {
        for (int f : new int[]{EINGEGRABEN, GEHT, STOCK, HAELT, VOLLBLUETE}) flag(f, false);
        UrwuchsArena a = arena();
        if (a != null) for (Zone z : zonen) a.welken(l, z.nr);
        zonen.clear();
        wolken.clear();
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.HOSTILE, 6f, 0.4f);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_DEATH, SoundSource.HOSTILE, 5f, 0.5f);
        fahre(position(), abschnittMarke("faellt"), GLEICH, () -> {
            erdeBricht(l, fuss(), 16);
            l.sendParticles(ParticleTypes.CHERRY_LEAVES, getX(), getY() + 2, getZ(), 80, 3, 1, 3, 0.05);
        });
    }

    private static final String N = "animation.urwuchs.";
    private static final RawAnimation ZU = RawAnimation.begin().thenLoop(N + "bluete_zu"), HALB = RawAnimation.begin().thenLoop(N + "bluete_halb"), OFFEN = RawAnimation.begin().thenLoop(N + "bluete_offen");

    /** Die Bluete hat einen eigenen Regler: Sie oeffnet sich, waehrend der Koerper etwas anderes tut. */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(koerperRegler());
        controllers.add(new AnimationController<>(this, "bluete", 8, s -> s.setAndContinue(
                ablauf() == Ablauf.STERBEN ? ZU : phase() >= 3 || hat(LEUCHTET) || hat(VOLLBLUETE) ? OFFEN : phase() == 2 ? HALB : ZU)));
    }

    @Override
    protected ParticleOptions abschnittPartikel() {
        return ModRegistry.POLLEN.get();
    }
}
