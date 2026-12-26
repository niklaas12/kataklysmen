package de.fantasyserver.kataklysmen.nacht;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.arena.ArenaEvents;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import de.fantasyserver.kataklysmen.boss.AufgabeFenster;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.Skalierung;
import de.fantasyserver.kataklysmen.boss.Telegraph;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Der Lichtschlinger (Abschnitt 17.5): hohes, schmales Wesen aus lichtschluckenden Schatten mit ueberlangen Armen und
 * einem Maul statt eines Gesichts, kalte violett-blaue Kontur. Im Koerper sitzt als Kern ein gestohlenes Licht: Je mehr
 * Licht er frisst, desto heller der Kern, desto groesser und staerker er (Anzeige "Gefressenes Licht"). Schule
 * Eldritch, resistent gegen Eldritch, schwach gegen Heilig.
 * <ul>
 * <li>Basisangriffe: Verschlingen (Sog zum Maul), Schattenhaende als Bodenzonen, Dunkelheitspuls (Darkness),
 * Lichtfrass (loescht Lichtquellen und Altaere im Umkreis, Fackeln werden nur in der Arena abgebaut).</li>
 * <li>Phase 1: Die Altaere brennen und halten ihn schwach (mehr Schaden je brennendem Altar). Er frisst sie einzeln,
 * Spieler entzuenden sie mit Licht neu.</li>
 * <li>Phase 2: Die Fackeln gehen aus. Je weniger Licht in der Arena, desto staerker (gefressenes Licht).</li>
 * <li>Phase 3: Alle Altaere erloeschen, der Kern liegt frei (Geschosse auf Kernhoehe machen mehr Schaden).</li>
 * </ul>
 * Aufgaben: Verschlingen (Blocken), Schattenhaut bricht durch Leuchten-Treffer (Debuffen: Spektralpfeil, Iron's
 * Heilig-Zauber wie {@code sunbeam} und {@code guiding_bolt}), der Dunkelheitspuls raubt die Sicht (Buffen: Nachtsicht
 * oder Darkness entfernen, Milch, {@code cleanse}), der Kern liegt kurz frei (Fernkampf), Schattenhaende greifen zu
 * (Nahkampf: nur Nahkampf zerschlaegt sie).
 */
public class LichtschlingerEntity extends AufgabenBoss {
    private static final RawAnimation SCHWEBEN = RawAnimation.begin().thenLoop("animation.lichtschlinger.schweben");
    private static final RawAnimation MAUL_AUF = RawAnimation.begin().thenLoop("animation.lichtschlinger.maul");
    private static final RawAnimation FRESSEN = RawAnimation.begin().thenPlay("animation.lichtschlinger.fressen");
    private static final EntityDataAccessor<Float> HUNGER = SynchedEntityData.defineId(LichtschlingerEntity.class, EntityDataSerializers.FLOAT);
    private static final ResourceLocation HUNGER_MOD = Kataklysmen.id("gefressenes_licht");
    /** Zusatz-Flags: Maul offen (Verschlingen), frisst gerade, grosser Hunger (Kern am hellsten). */
    public static final int MAUL = 8, FRISST = 16, GIER = 32;

    protected final ServerBossEvent lichtLeiste;
    private final List<UUID> altaere = new ArrayList<>();
    private final Map<AufgabeFenster, List<UUID>> haende = new IdentityHashMap<>();
    @Nullable private UUID frassZiel;
    private long frassAb, naechsterFrass, sogBis, maulBis, frisstBis, gierBis;

    public LichtschlingerEntity(EntityType<? extends LichtschlingerEntity> type, Level level) {
        super(type, level, Component.translatable("entity.kataklysmen.lichtschlinger"), BossEvent.BossBarColor.PURPLE,
                Component.translatable("kataklysmen.boss.schattenhaut"));
        lichtLeiste = new ServerBossEvent(Component.translatable("kataklysmen.boss.gefressenes_licht"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
        lichtLeiste.setProgress(0f);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder attribute() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 800.0)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(HUNGER, 0f);
    }

    public static void registriere() {
        BossFight.SPAWNER.put(EventType.EWIGE_NACHT, LichtschlingerEntity::spawn);
    }

    @Nullable
    public static LichtschlingerEntity spawn(ServerLevel level, BossFight f) {
        LichtschlingerEntity b = ModRegistry.LICHTSCHLINGER.get().create(level);
        if (b == null) return null;
        b.setKampf(f);
        b.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(1024.0, KataklysmenConfig.LICHTSCHLINGER_LEBEN.get()));
        b.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(KataklysmenConfig.LICHTSCHLINGER_SCHADEN.get());
        b.setHealth(b.getMaxHealth());
        Vec3 p = b.mitte();
        b.moveTo(p.x, p.y, p.z, 0f, 0f);
        level.addFreshEntity(b);
        if (f.layout instanceof LichtschlingerArena a) {
            for (Vec3 pos : a.altaere()) {
                AltarEntity al = AltarEntity.erzeuge(level, pos, b.getUUID());
                if (al == null) continue;
                b.altaere.add(al.getUUID());
                b.teile.add(al.getUUID());
                f.registriereTeil(al);
            }
        }
        b.naechsterFrass = 20L * KataklysmenConfig.ALTAR_FRASS_SEK.get();
        level.playSound(null, p.x, p.y, p.z, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 4f, 0.6f);
        return b;
    }

    @Override
    protected double phase2Ab() {
        return KataklysmenConfig.LICHTSCHLINGER_PHASE2_AB.get();
    }

    @Override
    protected double phase3Ab() {
        return KataklysmenConfig.LICHTSCHLINGER_PHASE3_AB.get();
    }

    @Override
    protected String schule() {
        return "eldritch";
    }

    @Override
    protected boolean resistent(DamageSource s) {
        return schule(s, "eldritch");
    }

    /** Heilig: Iron's Heilig-Schule (sunbeam, guiding_bolt ...). Er wird von Licht geschwaecht. */
    @Override
    protected boolean schwach(DamageSource s) {
        return schule(s, "holy");
    }

    /** Brennende Altaere halten ihn schwach; in Phase 3 ist der freie Kern ein Schwachpunkt fuer Geschosse. */
    @Override
    protected float schadenFaktor(DamageSource s) {
        float f = 1f;
        if (level() instanceof ServerLevel l) f += KataklysmenConfig.ALTAR_SCHWAECHE.get().floatValue() * brennende(l);
        if (phase() == 3 && kernGetroffen(s)) f *= KataklysmenConfig.KERN_FAKTOR.get().floatValue();
        return f;
    }

    boolean kernGetroffen(DamageSource s) {
        if (!(s.getDirectEntity() instanceof Projectile pr) || pr == s.getEntity()) return false;
        double h = (pr.getY() - getY()) / Math.max(0.1, getBbHeight());
        return h >= 0.4 && h <= 0.75;
    }

    @Nullable
    LichtschlingerArena arena() {
        return kampf != null && kampf.layout instanceof LichtschlingerArena a ? a : null;
    }

    private Vec3 mitte() {
        BlockPos o = kampf != null ? kampf.origin : blockPosition().below();
        return Vec3.atBottomCenterOf(o).add(0, 1, 0);
    }

    private double arenaRadius() {
        LichtschlingerArena a = arena();
        return a != null ? a.radius() : 20;
    }

    // ------------------------------------------------------------------ Gefressenes Licht

    public float hunger() {
        return entityData.get(HUNGER);
    }

    /** Gefressenes Licht 0-1: Kern heller, Boss groesser (scale) und staerker (Schaden). */
    public void setHunger(float h) {
        h = Mth.clamp(h, 0f, 1f);
        entityData.set(HUNGER, h);
        getAttribute(Attributes.SCALE).setBaseValue(1.0 + KataklysmenConfig.HUNGER_WACHSTUM.get() * h);
        AttributeInstance a = getAttribute(Attributes.ATTACK_DAMAGE);
        if (a != null) {
            a.removeModifier(HUNGER_MOD);
            if (h > 0f) a.addTransientModifier(new AttributeModifier(HUNGER_MOD, KataklysmenConfig.HUNGER_STAERKE.get() * h, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        lichtLeiste.setProgress(h);
    }

    public List<UUID> altaere() {
        return altaere;
    }

    public List<AltarEntity> altarListe(ServerLevel l) {
        List<AltarEntity> out = new ArrayList<>();
        for (UUID id : altaere) if (l.getEntity(id) instanceof AltarEntity a) out.add(a);
        return out;
    }

    public int brennende(ServerLevel l) {
        int n = 0;
        for (AltarEntity a : altarListe(l)) if (a.brennt()) n++;
        return n;
    }

    @Nullable
    public UUID frassZiel() {
        return frassZiel;
    }

    public boolean sogAktiv() {
        return jetzt < sogBis;
    }

    public List<UUID> haende(AufgabeFenster f) {
        return haende.getOrDefault(f, List.of());
    }

    /** Er frisst einen brennenden Altar: der Altar erlischt, das gefressene Licht steigt. */
    public void altarFressen(ServerLevel l, AltarEntity a) {
        if (!a.brennt()) return;
        strahl(l, a.position().add(0, 1.2, 0));
        a.loeschen();
        setHunger(hunger() + KataklysmenConfig.ALTAR_LICHT.get().floatValue());
        frisstBis = jetzt + 20;
        flag(FRISST, true);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EAT, SoundSource.HOSTILE, 3f, 0.6f * tonhoehe());
    }

    /** Ein Spieler hat einen Altar neu entzuendet: Das Licht ist zurueck. */
    void altarEntzuendet(AltarEntity a, ServerPlayer p) {
        setHunger(hunger() - KataklysmenConfig.ALTAR_LICHT.get().floatValue());
        if (level() instanceof ServerLevel l) l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_HURT, SoundSource.HOSTILE, 2f, 1.4f);
    }

    /**
     * Lichtfrass: Lichtquellen der Spieler (Whitelist der Arena) im Umkreis werden abgebaut, nur in der Halle; mit
     * {@code altaereAuch} erloeschen auch die Altaere darin. Jede gefressene Quelle laesst das gefressene Licht steigen.
     * @return Zahl der abgebauten Lichtquellen
     */
    public int lichtfrass(ServerLevel l, Vec3 mitte, double radius, boolean altaereAuch) {
        int n = 0;
        LichtschlingerArena a = arena();
        if (a != null) {
            TagKey<Block> licht = ArenaEvents.whitelist(EventType.EWIGE_NACHT.boss);
            BlockPos c = BlockPos.containing(mitte);
            int ri = (int) Math.ceil(radius);
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-ri, -4, -ri), c.offset(ri, 8, ri))) {
                if (Math.hypot(p.getX() + 0.5 - mitte.x, p.getZ() + 0.5 - mitte.z) > radius || !a.inHalle(p)) continue;
                BlockState s = l.getBlockState(p);
                if (!s.is(licht)) continue;
                l.removeBlock(p, false);
                l.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.1, 0.1, 0.1, 0.01);
                n++;
            }
        }
        if (n > 0) setHunger(hunger() + n * KataklysmenConfig.FACKEL_LICHT.get().floatValue());
        if (altaereAuch) {
            for (AltarEntity al : altarListe(l))
                if (al.brennt() && Math.hypot(al.getX() - mitte.x, al.getZ() - mitte.z) <= radius) altarFressen(l, al);
        }
        l.playSound(null, mitte.x, mitte.y, mitte.z, SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.HOSTILE, 3f, 0.5f);
        return n;
    }

    /** Das ganze Licht der Halle (Phase 2: nur die Fackeln; Grosser Hunger: auch die Altaere). */
    public int allesLicht(ServerLevel l, boolean altaereAuch) {
        BlockPos o = kampf != null ? kampf.origin : blockPosition();
        return lichtfrass(l, Vec3.atBottomCenterOf(o), arenaRadius() + 1.5, altaereAuch);
    }

    /** Dunkler Strahl von einer Lichtquelle zum Maul. */
    private void strahl(ServerLevel l, Vec3 von) {
        Vec3 nach = position().add(0, getBbHeight() * 0.85, 0), d = nach.subtract(von);
        for (int i = 0; i <= 12; i++)
            l.sendParticles(Telegraph.farbe(Telegraph.VIOLETT, 1.2f), von.x + d.x * i / 12, von.y + d.y * i / 12, von.z + d.z * i / 12, 1, 0, 0, 0, 0);
    }

    // ------------------------------------------------------------------ Bewegung, Teile

    @Override
    protected void bewegen(ServerLevel l) {
        gleite(mitte(), 0.08);
        blickeZumNaechsten(l);
    }

    @Override
    protected void teileFuehren(ServerLevel l) {
        if (hat(FRISST) && jetzt >= frisstBis) flag(FRISST, false);
        if (hat(MAUL) && jetzt >= maulBis && jetzt >= sogBis) flag(MAUL, false);
        if (hat(GIER) && jetzt >= gierBis) flag(GIER, false);
        if (jetzt < sogBis) sog(l);
        // Ein Altar wird gefressen: Warnung als Strahl, danach erlischt er
        if (frassZiel != null) {
            AltarEntity a = l.getEntity(frassZiel) instanceof AltarEntity al ? al : null;
            if (a == null || !a.brennt()) frassZiel = null;
            else if (jetzt >= frassAb) {
                altarFressen(l, a);
                frassZiel = null;
            } else if (jetzt % 3 == 0) strahl(l, a.position().add(0, 1.2, 0));
        }
        if (angriffeAus) return;
        if (phase() <= 2 && frassZiel == null && jetzt >= naechsterFrass && jetzt >= pauseBis) {
            naechsterFrass = jetzt + 20L * KataklysmenConfig.ALTAR_FRASS_SEK.get();
            altarAnvisieren(l);
        }
    }

    /** Waehlt einen brennenden Altar, den er nach der Warnzeit frisst. */
    @Nullable
    public AltarEntity altarAnvisieren(ServerLevel l) {
        List<AltarEntity> brennen = new ArrayList<>();
        for (AltarEntity a : altarListe(l)) if (a.brennt()) brennen.add(a);
        if (brennen.isEmpty()) return null;
        AltarEntity a = brennen.get(random.nextInt(brennen.size()));
        frassZiel = a.getUUID();
        frassAb = jetzt + KataklysmenConfig.ALTAR_FRASS_WARNUNG_TICKS.get();
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SNIFF, SoundSource.HOSTILE, 3f, 0.6f);
        return a;
    }

    /** Verschlingen: Sog zum Maul, wer am Maul ist, nimmt Schaden. */
    private void sog(ServerLevel l) {
        double r = KataklysmenConfig.SOG_RADIUS.get(), st = KataklysmenConfig.SOG_STAERKE.get();
        for (ServerPlayer p : lebende(l)) {
            double d = Math.hypot(p.getX() - getX(), p.getZ() - getZ());
            if (d > r) continue;
            if (d > 1.5) {
                Vec3 zu = new Vec3(getX() - p.getX(), 0, getZ() - p.getZ()).normalize().scale(st);
                p.push(zu.x, 0, zu.z);
                p.hurtMarked = true;
            }
            if (d <= 2.5 && jetzt % 10 == 0) p.hurt(schulSchaden(), schaden() * 0.4f);
        }
        if (jetzt % 4 == 0) Telegraph.ring(l, new Vec3(getX(), kampfBodenY(), getZ()), r * (1 - (jetzt % 20) / 20.0), Telegraph.VIOLETT);
    }

    // ------------------------------------------------------------------ Phasen, Sekunde

    @Override
    protected void phaseGewechselt(ServerLevel l, int neu) {
        if (neu == 2) {
            // Die Fackeln gehen aus
            allesLicht(l, false);
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 5f, 0.5f);
        }
        if (neu == 3) {
            // Alle Altaere erloeschen, der Kern liegt frei
            frassZiel = null;
            for (AltarEntity a : altarListe(l)) altarFressen(l, a);
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 4f, 0.5f);
            l.sendParticles(ParticleTypes.END_ROD, getX(), getY() + getBbHeight() * 0.55, getZ(), 60, 0.6, 0.8, 0.6, 0.05);
        }
        naechsterFrass = Math.max(naechsterFrass, pauseBis + 40);
    }

    @Override
    protected void sekunde(ServerLevel l, List<ServerPlayer> lebende) {
        for (ServerPlayer p : List.copyOf(lichtLeiste.getPlayers())) if (!lebende.contains(p)) lichtLeiste.removePlayer(p);
        for (ServerPlayer p : lebende) lichtLeiste.addPlayer(p);
        // Der Kern leuchtet heller, je mehr Licht er gefressen hat
        int n = 1 + Math.round(hunger() * 6);
        l.sendParticles(ParticleTypes.END_ROD, getX(), getY() + getBbHeight() * 0.55, getZ(), n, 0.2, 0.3, 0.2, 0.005);
        // Chor aus Fluestern und leiser Herzschlag (Platzhalter-Sounds), die Tonhoehe faellt mit dem gefressenen Licht
        if (tickCount % 40 < 20) l.playSound(null, getX(), getY() + 2, getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.5f, tonhoehe());
        if (random.nextInt(4) == 0) l.playSound(null, getX(), getY() + 3, getZ(), ModRegistry.SOUND_FLUESTERN.get(), SoundSource.HOSTILE, 2f, tonhoehe());
    }

    /** Tonhoehe der Boss-Geraeusche: faellt, je mehr Licht er gefressen hat. */
    float tonhoehe() {
        return 1f - 0.4f * hunger();
    }

    // ------------------------------------------------------------------ Basisangriffe

    @Override
    protected void angriffe(ServerLevel l, int ph, Optionen o) {
        o.add("verschlingen", 3, () -> verschlingen(l));
        o.add("schattenhaende", 3, () -> schattenhaende(l));
        o.add("dunkelheitspuls", 2, () -> dunkelheitspuls(l));
        o.add("lichtfrass", ph == 1 ? 1 : 2, () -> lichtfrassAngriff(l));
    }

    private List<ServerPlayer> ziele(ServerLevel l) {
        List<ServerPlayer> z = new ArrayList<>(lebende(l));
        Collections.shuffle(z, new Random(random.nextLong()));
        return z.subList(0, Math.min(Skalierung.maxZiele(z.size()), z.size()));
    }

    /** Verschlingen: Das Maul oeffnet sich, ein Sog zieht alle in der Naehe heran. */
    public void verschlingen(ServerLevel l) {
        int t = KataklysmenConfig.SOG_TICKS.get();
        sogBis = jetzt + t;
        maulBis = jetzt + t + 10;
        flag(MAUL, true);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 3f, 0.6f);
        basisangriff("verschlingen", t + 10);
    }

    /** Schattenhaende als Bodenzonen unter den Zielen: Warnung, dann greifen sie zu (Schaden, Verlangsamung). */
    public void schattenhaende(ServerLevel l) {
        int warn = KataklysmenConfig.HAND_WARNUNG_TICKS.get();
        double r = KataklysmenConfig.HAND_RADIUS.get();
        for (ServerPlayer t : ziele(l)) {
            Vec3 ort = new Vec3(t.getX(), kampfBodenY(), t.getZ());
            for (int i = 0; i < warn; i += 4) spaeter(i, () -> {
                Telegraph.warnung(l, ort, r);
                l.sendParticles(ParticleTypes.SQUID_INK, ort.x, ort.y + 0.1, ort.z, 3, r * 0.4, 0.02, r * 0.4, 0.01);
            });
            spaeter(warn, () -> {
                l.sendParticles(ParticleTypes.SQUID_INK, ort.x, ort.y + 0.8, ort.z, 30, r * 0.4, 0.6, r * 0.4, 0.05);
                l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 1.5f, 1.4f);
                for (ServerPlayer p : lebende(l)) {
                    if (Math.hypot(p.getX() - ort.x, p.getZ() - ort.z) > r) continue;
                    p.hurt(schulSchaden(), schaden() * 0.6f);
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2), this);
                }
            });
        }
        basisangriff("schattenhaende", warn + 10);
    }

    /** Dunkelheitspuls: ein dunkler Ring laeuft vom Boss aus, wer darin steht, bekommt Darkness. */
    public void dunkelheitspuls(ServerLevel l) {
        double r = KataklysmenConfig.DUNKELHEIT_RADIUS.get();
        Vec3 m = new Vec3(getX(), kampfBodenY(), getZ());
        for (int i = 0; i < 20; i += 4) {
            double rr = r * (i + 4) / 20.0;
            spaeter(i, () -> Telegraph.ring(l, m, rr, Telegraph.VIOLETT));
        }
        spaeter(20, () -> {
            l.playSound(null, m.x, m.y, m.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 4f, 0.5f);
            for (ServerPlayer p : lebende(l))
                if (Math.hypot(p.getX() - m.x, p.getZ() - m.z) <= r)
                    p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, KataklysmenConfig.DUNKELHEIT_SEK.get() * 20, 0), this);
        });
        basisangriff("dunkelheitspuls", 30);
    }

    /** Lichtfrass um ein Ziel: Warnung, dann erloeschen Fackeln, Laternen und Altaere im Umkreis. */
    public void lichtfrassAngriff(ServerLevel l) {
        List<ServerPlayer> z = ziele(l);
        Vec3 ort = z.isEmpty() ? position() : z.get(0).position();
        double r = KataklysmenConfig.LICHTFRASS_RADIUS.get();
        Vec3 boden = new Vec3(ort.x, kampfBodenY(), ort.z);
        for (int i = 0; i < 30; i += 4) spaeter(i, () -> Telegraph.ring(l, boden, r, Telegraph.VIOLETT));
        spaeter(30, () -> lichtfrass(l, boden, r, true));
        basisangriff("lichtfrass", 40);
    }

    // ------------------------------------------------------------------ Aufgaben

    /**
     * 2 Verschlingen (Blocken + Buffen), 3 Lichtraub (Buffen + Debuffen + Fernkampf), 4 Finsternis (Blocken + Buffen +
     * Fernkampf + Nahkampf), 5 Der grosse Hunger (alle fuenf, Reihenfolge wie in der Aufgaben-Tabelle).
     */
    @Override
    protected List<Aufgabe> koopFolge(int stufe) {
        return switch (stufe) {
            case 2 -> List.of(Aufgabe.BLOCKEN, Aufgabe.BUFFEN);
            case 3 -> List.of(Aufgabe.BUFFEN, Aufgabe.DEBUFFEN, Aufgabe.FERNKAMPF);
            case 4 -> List.of(Aufgabe.BLOCKEN, Aufgabe.BUFFEN, Aufgabe.FERNKAMPF, Aufgabe.NAHKAMPF);
            default -> List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN, Aufgabe.BUFFEN, Aufgabe.FERNKAMPF, Aufgabe.NAHKAMPF);
        };
    }

    /** Lichtraub: ein Altar erlischt; Finsternis: alle Altaere; Der grosse Hunger: alles Licht der Arena. */
    @Override
    protected void koopBeginnt(ServerLevel l, int stufe) {
        switch (stufe) {
            case 2 -> dunkelRing(l);
            case 3 -> {
                List<AltarEntity> brennen = new ArrayList<>();
                for (AltarEntity a : altarListe(l)) if (a.brennt()) brennen.add(a);
                if (!brennen.isEmpty()) altarFressen(l, brennen.get(random.nextInt(brennen.size())));
            }
            case 4 -> {
                frassZiel = null;
                for (AltarEntity a : altarListe(l)) altarFressen(l, a);
            }
            default -> {
                frassZiel = null;
                allesLicht(l, true);
                long ende = 0;
                for (AufgabeFenster f : kampf.alleFenster()) ende = Math.max(ende, f.ende);
                gierBis = jetzt + Math.max(40, ende - kampf.now()) + 10;
                flag(GIER, true);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 5f, 0.4f);
            }
        }
    }

    private void dunkelRing(ServerLevel l) {
        Vec3 m = new Vec3(getX(), kampfBodenY(), getZ());
        double r = KataklysmenConfig.DUNKELHEIT_RADIUS.get();
        for (int i = 0; i < 20; i += 4) {
            double rr = r * (i + 4) / 20.0;
            spaeter(i, () -> Telegraph.ring(l, m, rr, Telegraph.VIOLETT));
        }
    }

    @Override
    protected void start(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> {
                flag(MAUL, true);
                maulBis = Math.max(maulBis, f.ende + 10);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2f, 1.3f);
            }
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t == null) return;
                t.addEffect(new MobEffectInstance(MobEffects.DARKNESS, (int) (f.ende - f.start) + 40, 0), this);
                l.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2f, 0.6f);
            }
            case FERNKAMPF -> {
                flag(LEUCHTET, true);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 3f, 1.4f);
            }
            case NAHKAMPF -> {
                List<UUID> hs = new ArrayList<>();
                for (ServerPlayer t : ziele(l)) {
                    SchattenhandEntity h = hand(l, t);
                    if (h != null) hs.add(h.getUUID());
                }
                haende.put(f, hs);
            }
            case DEBUFFEN -> {
                panzerAn(f);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 3f, 0.5f);
            }
        }
    }

    @Nullable
    private SchattenhandEntity hand(ServerLevel l, ServerPlayer t) {
        SchattenhandEntity h = SchattenhandEntity.erzeuge(l, new Vec3(t.getX(), kampfBodenY(), t.getZ()), getUUID(), t.getUUID());
        if (h == null) return null;
        teile.add(h.getUUID());
        if (kampf != null) kampf.registriereTeil(h);
        return h;
    }

    @Override
    protected void telegraph(ServerLevel l, AufgabeFenster f, long now) {
        float rest = (f.ende - now) / (float) Math.max(1, f.ende - f.start);
        switch (f.aufgabe) {
            case BLOCKEN -> {
                ServerPlayer t = ziel(l, f);
                if (t == null) return;
                Telegraph.ring(l, t.position(), 1.5, Telegraph.ROT);
                Telegraph.marker(l, t, Telegraph.ROT);
                // Das Maul oeffnet sich zum Markierten
                Vec3 von = position().add(0, getBbHeight() * 0.85, 0), d = t.position().add(0, 1, 0).subtract(von);
                for (int i = 0; i < 6; i++) l.sendParticles(Telegraph.farbe(Telegraph.ROT, 0.8f), von.x + d.x * i / 6, von.y + d.y * i / 6, von.z + d.z * i / 6, 1, 0, 0, 0, 0);
            }
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t == null) return;
                // Ueber dem Kopf: Auf Augenhoehe naehme die Tinte dem Betroffenen die ganze Sicht
                l.sendParticles(ParticleTypes.SQUID_INK, t.getX(), t.getY() + t.getBbHeight() + 0.9, t.getZ(), 2, 0.2, 0.1, 0.2, 0.01);
                Telegraph.fortschritt(l, t, rest, Telegraph.VIOLETT);
            }
            case FERNKAMPF -> {
                l.sendParticles(ParticleTypes.END_ROD, getX(), getY() + getBbHeight() * 0.55, getZ(), 6, 0.3, 0.3, 0.3, 0.02);
                if (jetzt % 8 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE, 3f, 2f);
            }
            case NAHKAMPF -> {
                for (UUID id : haende(f))
                    if (l.getEntity(id) instanceof SchattenhandEntity h)
                        Telegraph.ring(l, new Vec3(h.getX(), kampfBodenY(), h.getZ()), 1.2 + 0.3 * Mth.sin(jetzt * 0.6f), Telegraph.GRUEN);
            }
            case DEBUFFEN -> l.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + getBbHeight() / 2, getZ(), 4, 0.6, 1.5, 0.6, 0.01);
        }
    }

    @Override
    protected void fensterTick(ServerLevel l, AufgabeFenster f, long now) {
        if (f.aufgabe == Aufgabe.BLOCKEN && now == f.ende - 1) {
            ServerPlayer getroffen = lanze(l, f, 1.2f);
            if (getroffen != null) {
                // Ungeblockt: zum Maul gerissen
                Vec3 zu = new Vec3(getX() - getroffen.getX(), 0, getZ() - getroffen.getZ());
                if (zu.lengthSqr() > 1e-4) zu = zu.normalize().scale(1.2);
                getroffen.push(zu.x, 0.3, zu.z);
                getroffen.hurtMarked = true;
            }
        }
        // Zerschlagene Haende greifen neu zu, bis die Aufgabe erfuellt oder das Fenster zu ist
        if (f.aufgabe == Aufgabe.NAHKAMPF && now % 10 == 0) {
            List<UUID> hs = haende.computeIfAbsent(f, k -> new ArrayList<>());
            hs.removeIf(id -> !(l.getEntity(id) instanceof SchattenhandEntity h) || !h.isAlive());
            if (hs.isEmpty()) for (ServerPlayer t : ziele(l)) {
                SchattenhandEntity h = hand(l, t);
                if (h != null) hs.add(h.getUUID());
            }
        }
    }

    @Override
    protected void erfolgExtra(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2f, 0.8f);
            case DEBUFFEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 3f, 0.6f);
            default -> {}
        }
    }

    /** Misserfolg: Gruppenschaden und Schlaflos, nie ein sofortiger Tod. */
    @Override
    protected void misserfolg(AufgabeFenster f) {
        ServerLevel l = (ServerLevel) level();
        float dmg = schaden() * 0.5f;
        switch (f.aufgabe) {
            case BLOCKEN -> {
                ServerPlayer t = ziel(l, f);
                if (t != null) for (ServerPlayer p : lebende(l)) if (p != t && p.distanceTo(t) <= 6) Debuffs.hurt(p, schulSchaden(), dmg);
            }
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t != null) {
                    Debuffs.hurt(t, schulSchaden(), dmg * 1.5f);
                    Debuffs.add(t, DebuffType.SCHLAFLOS, 1f);
                }
            }
            default -> {
                for (ServerPlayer p : lebende(l)) {
                    Debuffs.hurt(p, schulSchaden(), dmg);
                    Debuffs.add(p, DebuffType.SCHLAFLOS, 0.5f);
                }
            }
        }
        aufraeumen(l, f);
    }

    @Override
    protected void aufraeumenExtra(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> maulBis = Math.min(maulBis, jetzt);
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t != null) effektWeg(t, MobEffects.DARKNESS);
            }
            case NAHKAMPF -> {
                List<UUID> hs = haende.remove(f);
                if (hs != null) for (UUID id : hs) if (l.getEntity(id) instanceof SchattenhandEntity h) {
                    loslassen(l, h);
                    h.discard();
                }
            }
            default -> {}
        }
    }

    private void loslassen(ServerLevel l, SchattenhandEntity h) {
        if (h.ziel() != null && l.getEntity(h.ziel()) instanceof ServerPlayer p) effektWeg(p, ModRegistry.FESTGEHALTEN);
    }

    /** Eine Hand wurde im Nahkampf zerschlagen: Ihr Spieler ist frei. */
    void handZerschlagen(SchattenhandEntity h) {
        if (level() instanceof ServerLevel l) loslassen(l, h);
    }

    // ------------------------------------------------------------------ Was zaehlt (KataklysmusBoss)

    /** Fernkampf trifft den Kern (den Boss), Nahkampf die Schattenhaende. */
    @Override
    public boolean zaehltTreffer(Aufgabe a, Entity getroffen, DamageSource s) {
        return a == Aufgabe.NAHKAMPF ? getroffen instanceof SchattenhandEntity : getroffen == this;
    }

    /** Leuchten-Treffer: Spektralpfeil (Leuchtpfeil) oder Iron's Heilig-Schule (sunbeam, guiding_bolt). */
    @Override
    public boolean zaehltDebuffTreffer(DamageSource s) {
        return s.getDirectEntity() instanceof SpectralArrow || schule(s, "holy");
    }

    /** Effekte zaehlen nicht (Leuchten ist neutral, der Treffer zaehlt). */
    @Override
    public boolean zaehltDebuffEffekt(Holder<MobEffect> effekt) {
        return false;
    }

    @Override
    public boolean zaehltHeilung() {
        return false;
    }

    /** Nachtsicht-Trank gegen den Dunkelheitspuls. */
    @Override
    public boolean zaehltBuffEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return effekt.is(MobEffects.NIGHT_VISION);
    }

    /** Darkness entfernt (Milch, cleanse). */
    @Override
    public boolean zaehltEntfernterEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return effekt.is(MobEffects.DARKNESS);
    }

    // ------------------------------------------------------------------ Rest

    @Override
    public void die(DamageSource s) {
        super.die(s);
        if (level() instanceof ServerLevel l) {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_DEATH, SoundSource.HOSTILE, 6f, 0.6f);
            l.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 2.5, getZ(), 150, 1, 2, 1, 0.2);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        lichtLeiste.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "koerper", 4,
                s -> s.setAndContinue(hat(FRISST) ? FRESSEN : hat(MAUL) ? MAUL_AUF : SCHWEBEN)));
        controllers.add(abschnittRegler("lichtschlinger"));
    }

    @Override
    protected ParticleOptions abschnittPartikel() {
        return ParticleTypes.SQUID_INK;
    }
}
