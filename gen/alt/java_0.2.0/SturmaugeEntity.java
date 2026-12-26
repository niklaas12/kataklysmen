package de.fantasyserver.kataklysmen.sturm;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Das Sturmauge (Abschnitt 17.3). Ein riesiges Wolkenauge ohne Koerper, vier Wolkenarme als Teil-Entities.
 * Schule Blitz: resistent gegen Blitz, schwach gegen Eis. Modell, Texturen und Sounds sind Platzhalter.
 * <ul>
 * <li>Phase 1 (Auge halb geschlossen): kreist weit oben ueber den Inseln.</li>
 * <li>Phase 2 (Auge weit offen): sinkt ins Zentrum, die Windrichtung wechselt.</li>
 * <li>Phase 3 (Auge glueht): bleibt offen, der Boden laedt die Spieler auf, Ladung an einem Blitzableiter wird gegen
 * den Boss zurueckgeleitet.</li>
 * </ul>
 * Basisangriffe: Blitzschlaege auf markierte Kreise, Windstoss-Wellen, Armschlaege. Dazu die fuenf Auspraegungen der
 * Aufgaben einzeln und die Koop-Angriffe Stufe 2 bis 5 (Abschnitt 16). Die Angriffsauswahl liest N jedes Mal neu,
 * neue Stufen gelten damit ab der naechsten Auswahl.
 */
public class SturmaugeEntity extends AufgabenBoss {
    private static final RawAnimation RUHIG = RawAnimation.begin().thenLoop("animation.sturmauge.ruhig");
    private static final RawAnimation WIRBEL = RawAnimation.begin().thenLoop("animation.sturmauge.wirbel");


    private final Set<UUID> belegteArme = new HashSet<>();
    @Nullable private UUID nahArm;
    private double kreisWinkel;
    private float windYaw;

    public SturmaugeEntity(EntityType<? extends SturmaugeEntity> type, Level level) {
        super(type, level, Component.translatable("entity.kataklysmen.sturmauge"), BossEvent.BossBarColor.GREEN,
                Component.translatable("kataklysmen.boss.wolkenpanzer"));
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder attribute() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 600.0)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    /** Erzeugt den Boss am Slot (BossFight.SPAWNER). */
    public static void registriere() {
        BossFight.SPAWNER.put(EventType.STURMFRONT, SturmaugeEntity::spawn);
    }

    @Nullable
    public static SturmaugeEntity spawn(ServerLevel level, BossFight f) {
        SturmaugeEntity b = ModRegistry.STURMAUGE.get().create(level);
        if (b == null) return null;
        b.setKampf(f);
        b.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(1024.0, KataklysmenConfig.STURMAUGE_LEBEN.get()));
        b.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(KataklysmenConfig.STURMAUGE_SCHADEN.get());
        b.setHealth(b.getMaxHealth());
        Vec3 p = b.zielPosition();
        b.moveTo(p.x, p.y, p.z, 0f, 0f);
        level.addFreshEntity(b);
        for (int i = 0; i < 4; i++) {
            SturmaugeArm a = ModRegistry.STURMAUGE_ARM.get().create(level);
            if (a == null) continue;
            a.boss = b.getUUID();
            a.moveTo(p.x, p.y - 2, p.z, 0f, 0f);
            level.addFreshEntity(a);
            b.teile.add(a.getUUID());
            f.registriereTeil(a);
        }
        level.playSound(null, p.x, p.y, p.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 4f, 0.6f);
        return b;
    }

    @Override
    protected double phase2Ab() {
        return KataklysmenConfig.STURMAUGE_PHASE2_AB.get();
    }

    @Override
    protected double phase3Ab() {
        return KataklysmenConfig.STURMAUGE_PHASE3_AB.get();
    }

    @Override
    protected String schule() {
        return "lightning";
    }

    @Override
    protected boolean resistent(DamageSource s) {
        return s.is(DamageTypes.LIGHTNING_BOLT) || schule(s, "lightning");
    }

    @Override
    protected boolean schwach(DamageSource s) {
        return eis(s);
    }

    @Override
    protected void phaseGewechselt(ServerLevel l, int neu) {
        windYaw = random.nextFloat() * 360f;
        // Sound-Akzent: Oeffnen des Auges mit Knall
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 5f, neu == 3 ? 1.2f : 0.8f);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3f, 0.6f);
    }

    // ------------------------------------------------------------------ Bewegung und Arme

    /** Zielpunkt der Bewegung je Phase. */
    private Vec3 zielPosition() {
        BlockPos o = kampf != null ? kampf.origin : blockPosition();
        int hoch = kampf != null && kampf.layout instanceof SturmaugeArena a && a.hoechsteInsel() > 0 ? a.hoechsteInsel() : 24;
        Vec3 m = Vec3.atBottomCenterOf(o);
        return switch (phase()) {
            case 1 -> m.add(Math.cos(kreisWinkel) * 14, hoch + 10, Math.sin(kreisWinkel) * 14);
            case 2 -> m.add(0, hoch * 0.5 + 6 + Math.sin(jetzt * 0.05) * 1.5, 0);
            default -> m.add(0, hoch * 0.5 + 3, 0);
        };
    }

    @Override
    protected void bewegen(ServerLevel l) {
        kreisWinkel += 0.008;
        gleite(zielPosition(), 0.3);
        blickeZumNaechsten(l);
    }

    /** Arme schweben um den Boss; ein liegender Arm oder ein schlagender Arm hat ein eigenes Ziel. */
    @Override
    protected void teileFuehren(ServerLevel l) {
        for (int i = 0; i < teile.size(); i++) {
            if (!(l.getEntity(teile.get(i)) instanceof SturmaugeArm a)) continue;
            if (a.liegt() || belegteArme.contains(a.getUUID())) continue;
            double w = Math.toRadians(i * 90 + jetzt * 0.6);
            a.bewege(position().add(Math.cos(w) * 7, -2, Math.sin(w) * 7), 0.5);
        }
    }

    /** Einmal pro Sekunde: Ladung am liegenden Arm, Phase 3 (Boden und Rueckleitung). */
    @Override
    protected void sekunde(ServerLevel l, List<ServerPlayer> lebende) {
        if (nahArm != null && l.getEntity(nahArm) instanceof SturmaugeArm a && a.liegt()) {
            for (ServerPlayer p : lebende) if (p.distanceTo(a) <= 4) Aufgeladen.laden(p, 0.15f);
        }
        if (phase() == 3) {
            float boden = KataklysmenConfig.BODEN_LADUNG_PRO_SEK.get().floatValue();
            for (ServerPlayer p : lebende) {
                float ladung = Debuffs.get(p).get(DebuffType.AUFGELADEN);
                if (ladung >= 0.5f && Blitzableiter.kontakt(l, p)) {
                    // Rueckleitung: die Ladung schlaegt ueber den Ableiter in den Boss
                    Debuffs.set(p, DebuffType.AUFGELADEN, 0f);
                    Blitz.sichtbar(l, position());
                    hurt(damageSources().magic(), ladung * KataklysmenConfig.ABLEITER_RUECKSCHLAG_SCHADEN.get().floatValue());
                } else if (p.onGround()) {
                    Aufgeladen.laden(p, boden);
                }
            }
        }
    }

    // ------------------------------------------------------------------ Basisangriffe

    @Override
    protected void angriffe(ServerLevel l, int ph, Optionen o) {
        o.add("blitzkreise", 3, () -> blitzkreise(l));
        o.add("windstoss", ph == 2 ? 3 : ph == 3 ? 2 : 1, () -> windstoss(l));
        o.add("armschlag", ph == 1 ? 1 : 2, () -> armschlag(l));
    }

    /** Blitzschlaege auf markierte Kreise mit kurzer Warnzeit (visualOnly, der Mod berechnet den Schaden). */
    void blitzkreise(ServerLevel l) {
        List<ServerPlayer> ziele = new ArrayList<>(lebende(l));
        java.util.Collections.shuffle(ziele, new java.util.Random(random.nextLong()));
        int n = Skalierung.maxZiele(ziele.size());
        List<Vec3> kreise = new ArrayList<>();
        for (int i = 0; i < n; i++) kreise.add(ziele.get(i).position());
        int warn = 30;
        for (int t = 0; t < warn; t += 5) spaeter(t, () -> kreise.forEach(k -> Telegraph.warnung(l, k, 2.5)));
        spaeter(warn, () -> {
            for (Vec3 k : kreise) Blitz.einschlag(l, k, schaden() * 0.75f, 2.5, 0.5f, 0.1f, 6);
        });
        basisangriff("blitzkreise", warn + 10);
    }

    /** Windstoss-Welle mit Rueckstoss. Phase 2: in Windrichtung, sonst vom Boss weg. */
    void windstoss(ServerLevel l) {
        int warn = 20;
        for (int t = 0; t < warn; t += 4) {
            int tt = t;
            spaeter(t, () -> Telegraph.warnung(l, new Vec3(getX(), kampfBodenY(), getZ()), 3 + tt * 0.8));
        }
        spaeter(warn, () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.ELYTRA_FLYING, SoundSource.HOSTILE, 3f, 0.5f);
            for (ServerPlayer p : lebende(l)) {
                if (Math.hypot(p.getX() - getX(), p.getZ() - getZ()) > 28) continue;
                Vec3 dir = phase() == 2
                        ? new Vec3(-Mth.sin(windYaw * Mth.DEG_TO_RAD), 0, Mth.cos(windYaw * Mth.DEG_TO_RAD))
                        : new Vec3(p.getX() - getX(), 0, p.getZ() - getZ()).normalize();
                p.push(dir.x * 1.3, 0.35, dir.z * 1.3);
                p.hurtMarked = true;
                p.hurt(schulSchaden(), schaden() * 0.4f);
            }
        });
        basisangriff("windstoss", warn + 10);
    }

    /** Armschlag auf die Stelle eines Spielers. */
    void armschlag(ServerLevel l) {
        List<ServerPlayer> ziele = lebende(l);
        SturmaugeArm a = freierArm(l);
        if (ziele.isEmpty() || a == null) {
            basisangriff("armschlag", 10);
            return;
        }
        Vec3 ziel = ziele.get(random.nextInt(ziele.size())).position();
        belegteArme.add(a.getUUID());
        a.bewege(ziel.add(0, 6, 0), 0.8);
        int warn = 25;
        for (int t = 0; t < warn; t += 5) spaeter(t, () -> Telegraph.warnung(l, ziel, 3));
        spaeter(warn, () -> a.bewege(ziel, 1.5));
        spaeter(warn + 4, () -> {
            l.sendParticles(ParticleTypes.EXPLOSION, ziel.x, ziel.y + 0.5, ziel.z, 3, 1, 0.2, 1, 0);
            for (ServerPlayer p : lebende(l)) {
                if (p.position().distanceTo(ziel) > 3) continue;
                p.hurt(damageSources().mobAttack(this), schaden());
                p.push((p.getX() - ziel.x) * 0.4, 0.5, (p.getZ() - ziel.z) * 0.4);
                p.hurtMarked = true;
                Aufgeladen.laden(p, 0.25f);
            }
        });
        spaeter(warn + 20, () -> belegteArme.remove(a.getUUID()));
        basisangriff("armschlag", warn + 20);
    }

    // ------------------------------------------------------------------ Aufgaben (Abschnitt 17.3)

    /**
     * 2 Blitzlanze (Blocken + Buffen auf denselben Spieler), 3 Wolkenauge (Fernkampf + Debuffen + Nahkampf),
     * 4 Gewitterwand (Debuffen + Buffen + Fernkampf + Nahkampf), 5 Auge des Sturms (alle fuenf).
     */
    @Override
    protected List<Aufgabe> koopFolge(int stufe) {
        return switch (stufe) {
            case 2 -> List.of(Aufgabe.BLOCKEN, Aufgabe.BUFFEN);
            case 3 -> List.of(Aufgabe.FERNKAMPF, Aufgabe.DEBUFFEN, Aufgabe.NAHKAMPF);
            case 4 -> List.of(Aufgabe.DEBUFFEN, Aufgabe.BUFFEN, Aufgabe.FERNKAMPF, Aufgabe.NAHKAMPF);
            default -> List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN, Aufgabe.BUFFEN, Aufgabe.NAHKAMPF, Aufgabe.FERNKAMPF);
        };
    }

    @Override
    @Nullable
    protected UUID koopZiel(int stufe, Aufgabe a, List<AufgabeFenster> bisher) {
        if (stufe != 2 || a != Aufgabe.BUFFEN) return null;
        for (AufgabeFenster f : bisher) if (f.aufgabe == Aufgabe.BLOCKEN) return f.ziel;
        return null;
    }

    @Override
    protected void koopBeginnt(ServerLevel l, int stufe) {
        if (stufe >= 4) l.playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 5f, 0.5f);
    }

    @Override
    protected void fensterTick(ServerLevel l, AufgabeFenster f, long now) {
        if (f.aufgabe == Aufgabe.BLOCKEN && now == f.ende - 1) {
            ServerPlayer t = ziel(l, f);
            if (t != null) Blitz.sichtbar(l, t.position());
            ServerPlayer getroffen = lanze(l, f, 1.2f);
            if (getroffen != null) Aufgeladen.laden(getroffen, 1f);
        }
        if (f.aufgabe == Aufgabe.BUFFEN && jetzt % 5 == 0) {
            ServerPlayer t = ziel(l, f);
            if (t != null && Blitzableiter.kontakt(l, t)) kampf.beitrag(Aufgabe.BUFFEN, t);
        }
    }

    @Override
    protected void start(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 2f, 1.4f);
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t != null) {
                    t.addEffect(new MobEffectInstance(ModRegistry.UEBERLADEN, (int) (f.ende - f.start) + 20, 0), this);
                    Debuffs.set(t, DebuffType.AUFGELADEN, Debuffs.maxStage(t, DebuffType.AUFGELADEN) - 0.5f);
                }
            }
            case FERNKAMPF -> flag(LEUCHTET, true);
            case NAHKAMPF -> {
                SturmaugeArm a = freierArm(l);
                List<ServerPlayer> ziele = lebende(l);
                if (a != null && !ziele.isEmpty()) {
                    Vec3 bei = ziele.get(random.nextInt(ziele.size())).position();
                    Vec3 platz = kampf.layout instanceof SturmaugeArena ar && !ar.inseln().isEmpty() ? ar.naechsteInsel(bei).oben() : bei;
                    a.setLiegt(true);
                    a.bewege(platz, 0.9);
                    nahArm = a.getUUID();
                }
            }
            case DEBUFFEN -> {
                panzerAn(f);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 3f, 0.5f);
            }
        }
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
                // Linie vom Boss zum Ziel: woher die Lanze kommt
                Vec3 von = lanzenUrsprung(t), d = t.position().add(0, 1, 0).subtract(von);
                for (int i = 0; i < 6; i++) l.sendParticles(Telegraph.farbe(Telegraph.ROT, 0.8f), von.x + d.x * i / 6, von.y + d.y * i / 6, von.z + d.z * i / 6, 1, 0, 0, 0, 0);
            }
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t == null) return;
                l.sendParticles(ParticleTypes.ELECTRIC_SPARK, t.getX(), t.getY() + t.getBbHeight() + 0.6, t.getZ(), 4, 0.2, 0.1, 0.2, 0.05);
                Telegraph.fortschritt(l, t, rest, Telegraph.VIOLETT);
            }
            case FERNKAMPF -> {
                l.sendParticles(ParticleTypes.END_ROD, getX(), getY() + getBbHeight() / 2, getZ(), 6, 0.6, 0.6, 0.6, 0.02);
                if (jetzt % 8 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE, 3f, 2f);
            }
            case NAHKAMPF -> {
                if (nahArm != null && l.getEntity(nahArm) instanceof SturmaugeArm a)
                    Telegraph.ring(l, a.position(), 2.0 + 0.4 * Mth.sin(jetzt * 0.6f), Telegraph.GRUEN);
            }
            case DEBUFFEN -> l.sendParticles(ParticleTypes.CLOUD, getX(), getY() + getBbHeight() / 2, getZ(), 6, 2.2, 2.2, 2.2, 0.01);
        }
    }

    @Override
    protected void erfolgExtra(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2f, 0.8f);
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t != null) {
                    effektWeg(t, ModRegistry.UEBERLADEN);
                    Debuffs.set(t, DebuffType.AUFGELADEN, 0f);
                }
            }
            case DEBUFFEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 3f, 0.6f);
            default -> {}
        }
    }

    /** Misserfolg: Gruppenschaden und Ladung, nie ein sofortiger Tod (Schaden stoppt bei debuffMinLeben). */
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
                    effektWeg(t, ModRegistry.UEBERLADEN);
                    Aufgeladen.entladen(t);
                }
            }
            default -> {
                for (ServerPlayer p : lebende(l)) {
                    Debuffs.hurt(p, schulSchaden(), dmg);
                    Aufgeladen.laden(p, 0.5f);
                }
            }
        }
        aufraeumen(l, f);
    }

    @Override
    protected void aufraeumenExtra(ServerLevel l, AufgabeFenster f) {
        if (f.aufgabe == Aufgabe.NAHKAMPF) {
            if (nahArm != null && l.getEntity(nahArm) instanceof SturmaugeArm a) a.setLiegt(false);
            nahArm = null;
        }
    }

    // ------------------------------------------------------------------ Was zaehlt (KataklysmusBoss)

    @Override
    public boolean zaehltTreffer(Aufgabe a, Entity getroffen, DamageSource s) {
        if (a == Aufgabe.FERNKAMPF) return getroffen == this;
        return nahArm != null && getroffen.getUUID().equals(nahArm);
    }

    /** Eis-Treffer: Verlangsamung (Wurftrank), Iron's chilled, frostbite, slowed. */
    @Override
    public boolean zaehltDebuffEffekt(Holder<MobEffect> effekt) {
        if (effekt.is(MobEffects.MOVEMENT_SLOWDOWN)) return true;
        return effekt.unwrapKey().map(k -> k.location().getNamespace().equals("irons_spellbooks")
                && Set.of("chilled", "frostbite", "slowed").contains(k.location().getPath())).orElse(false);
    }

    @Override
    public boolean zaehltDebuffTreffer(DamageSource s) {
        return eis(s);
    }

    @Override
    public boolean zaehltHeilung() {
        return false;
    }

    /** Schutz: Resistenz, Absorption oder Iron's fortify. */
    @Override
    public boolean zaehltBuffEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        if (effekt.is(MobEffects.DAMAGE_RESISTANCE) || effekt.is(MobEffects.ABSORPTION)) return true;
        return effekt.unwrapKey().map(k -> k.location().toString().equals("irons_spellbooks:fortify")).orElse(false);
    }

    @Override
    public boolean zaehltEntfernterEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return effekt.is(ModRegistry.UEBERLADEN);
    }

    // ------------------------------------------------------------------ Rest

    @Override
    public void die(DamageSource s) {
        super.die(s);
        if (level() instanceof ServerLevel l) l.playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 6f, 0.5f);
    }

    @Nullable
    private SturmaugeArm freierArm(ServerLevel l) {
        for (UUID id : teile) {
            if (l.getEntity(id) instanceof SturmaugeArm a && !a.liegt() && !belegteArme.contains(id)) return a;
        }
        return null;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "auge", 10, s -> s.setAndContinue(phase() >= 3 ? WIRBEL : RUHIG)));
        controllers.add(abschnittRegler("sturmauge"));
    }

    @Override
    protected ParticleOptions abschnittPartikel() {
        return ParticleTypes.CLOUD;
    }
}
