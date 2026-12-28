package de.fantasyserver.kataklysmen.asche;

import de.fantasyserver.kataklysmen.arena.PlanArena;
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
import de.fantasyserver.kataklysmen.boss.Telegraph;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.net.KampfEffekt.Art;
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
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.HashMap;
import java.util.function.Predicate;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Der Aschenschmied (Boss des Aschesommers, Id glutfuerst, Abschnitt 17.2). Er geht durch seine Giesserei, watet durch Lava und
 * springt auf Tuerme und Amboss: Keine Ebene ist auf Dauer sicher. Die Lava flutet den Hallenboden (Phase 1 einzelne Platten,
 * ab Phase 2 alles), in Phase 3 reisst er die Kranbruecke ein.
 * <p>
 * Jeder Schlag hat eine eigene Animation; wann und wo er trifft, steht im {@link de.fantasyserver.kataklysmen.boss.Takt}.
 */
public class GlutfuerstEntity extends AufgabenBoss {
    /** Zusatz-Flags: Fussplatten offen (Nahkampf), er geht. */
    public static final int FUESSE = 8, GEHT = 16;
    private static final int GLUT = 0xFF7A1E;
    private static final BlockState BROCKEN = Blocks.MAGMA_BLOCK.defaultBlockState();
    private static final BlockState[] TRUEMMER = {Blocks.BLACKSTONE.defaultBlockState(), Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState()};
    /** So lange ist ein Schlackenbolzen unterwegs. */
    private static final int BOLZEN_FLUG = 6;

    /** Ein Lavaschub: Warnung bis {@code lavaAb}, Lava bis {@code zurueckAb}. */
    record Schub(List<BlockPos> zellen, long lavaAb, long zurueckAb) {}

    record Feuerzone(Vec3 mitte, long bis) {}

    private final List<Schub> schuebe = new ArrayList<>();
    private final List<Feuerzone> zonen = new ArrayList<>();
    private long naechsterSchub = 200, stehtBis;
    /** Ab dann brennt die Hitzezone: eine Sekunde nachdem ihr Ring zu sehen war, auch nach jedem Sprung. */
    private long hitzeAb = -1;

    public GlutfuerstEntity(EntityType<? extends GlutfuerstEntity> type, Level level) {
        super(type, level, Component.translatable("entity.kataklysmen.glutfuerst"), BossEvent.BossBarColor.RED,
                Component.translatable("kataklysmen.boss.schlackenpanzer"));
        setNoGravity(true);
        noPhysics = true;
    }

    @Override
    protected String figur() {
        return "glutfuerst";
    }

    public static AttributeSupplier.Builder attribute() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0)
                .add(Attributes.ATTACK_DAMAGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    public static void registriere() {
        BossFight.SPAWNER.put(EventType.ASCHESOMMER, GlutfuerstEntity::spawn);
    }

    /** Er steigt mitten in der Halle aus dem Boden, der dafuer kurz zu Lava wird. */
    @Nullable
    public static GlutfuerstEntity spawn(ServerLevel level, BossFight f) {
        GlutfuerstEntity b = ModRegistry.GLUTFUERST.get().create(level);
        if (b == null) return null;
        b.setKampf(f);
        b.skaliere(f.n(), f.weltstufe());
        GlutfuerstArena a = b.arena();
        Vec3 p = a == null ? Vec3.atBottomCenterOf(f.origin.above()) : a.ort("mitte");
        b.moveTo(p.x, p.y, p.z, 180f, 0f);
        level.addFreshEntity(b);
        if (a != null && KataklysmenConfig.AUFTRITT_SEK.get() > 0) b.schuebe.add(new Schub(a.umkreis(p, 3.2), 1, 58));
        level.playSound(null, p.x, p.y, p.z, SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE, 4f, 0.5f);
        return b;
    }

    @Override
    protected KataklysmenConfig.BossWerte werte() {
        return KataklysmenConfig.GLUTFUERST_WERTE;
    }

    @Override
    protected double phase2Ab() {
        return KataklysmenConfig.GLUTFUERST_PHASE2_AB.get();
    }

    @Override
    protected double phase3Ab() {
        return KataklysmenConfig.GLUTFUERST_PHASE3_AB.get();
    }

    @Override
    protected String schule() {
        return "fire";
    }

    @Override
    protected boolean resistent(DamageSource s) {
        return feuer(s);
    }

    @Override
    protected boolean schwach(DamageSource s) {
        return eis(s);
    }

    @Nullable
    GlutfuerstArena arena() {
        return kampf != null && kampf.layout instanceof GlutfuerstArena a ? a : null;
    }

    static boolean geschuetzt(ServerPlayer p) {
        return p.hasEffect(MobEffects.FIRE_RESISTANCE) || hatEffekt(p, "fortify");
    }

    // ------------------------------------------------------------------ Bewegung

    /** Zwischen den Angriffen geht er auf den naechsten Spieler zu, quer durch die Rinnen. Bei offenen Fussplatten steht er. */
    @Override
    protected void bewegen(ServerLevel l) {
        ServerPlayer p = gegenueber(l);
        boolean geht = false;
        if (p != null) {
            blicke(p.getEyePosition());
            double weit = Math.hypot(p.getX() - getX(), p.getZ() - getZ());
            boolean oben = p.getY() - getY() > 3;
            if (angreifbar() && aktionName().isEmpty() && jetzt >= stehtBis && weit > (oben ? 2 : 4.5) && !ebenen.meidet(p.position()))
                geht = gehe(p.position(), takt().clip("gehen").werte().get("tempo") * laufTempo(), true);
        }
        if (!geht && ablauf() != Ablauf.AUFTRITT) stehe(true);
        if (geht != hat(GEHT)) flag(GEHT, geht);
        if (geht && jetzt % Math.round(14 / laufTempo()) == 0) {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_GOLEM_STEP, SoundSource.HOSTILE, 2f, 0.5f);
            beben(0.25, 14, 5);
        }
    }

    private final Ebenen ebenen = new Ebenen(this, ParticleTypes.FLAME, SoundEvents.FIRECHARGE_USE);

    @Override
    public Ebenen ebenen() {
        return ebenen;
    }

    @Override
    protected void geheZu(ServerLevel l, Vec3 ort) {
        ServerPlayer p = naechster(l);
        springeZu(l, ort, p == null ? ort : p.position());
    }

    @Override
    protected Set<String> wandert() {
        return Set.of("sprung");
    }

    private double laufTempo() {
        return phase() == 1 ? 1.25 : phase() == 2 ? 1.45 : 1.7;
    }

    @Override
    protected float grundTempo() {
        return hat(GEHT) && !hat(LEUCHTET) && !hat(FUESSE) ? (float) laufTempo() : 1f;
    }

    @Override
    protected String grundhaltung() {
        return hat(LEUCHTET) ? "laden" : hat(FUESSE) ? "stemmen" : hat(GEHT) ? "gehen" : "ruhe";
    }

    @Override
    public boolean zeigt(String knochen) {
        return !knochen.startsWith("nah_") || hat(FUESSE);
    }

    // ------------------------------------------------------------------ Jeder Tick: Lava, Wellen, Zonen

    @Override
    protected void teileFuehren(ServerLevel l) {
        if (unterwegs() && hitzeAb >= 0) hitzeAb = jetzt + 25;
        GlutfuerstArena a = arena();
        if (a != null && !angriffeAus && schuebe.isEmpty() && jetzt >= naechsterSchub && jetzt >= pauseBis) {
            if (phase() == 1) {
                List<BlockPos> z = new ArrayList<>();
                // Jede dritte Platte, immer andere
                for (int i = random.nextInt(3); i < a.platten(); i += 3) z.addAll(a.platte(i));
                lavaSchub(z);
            } else lavaSchub(a.alles());
        }
        for (Iterator<Schub> it = schuebe.iterator(); it.hasNext(); ) {
            Schub s = it.next();
            if (jetzt < s.lavaAb) {
                // gluehende Risse
                for (int i = 0; i < Math.min(16, s.zellen.size()); i++) {
                    BlockPos p = s.zellen.get(random.nextInt(s.zellen.size()));
                    l.sendParticles(random.nextInt(4) == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, p.getX() + random.nextDouble(), p.getY() + 1.05, p.getZ() + random.nextDouble(), 1, 0, 0.02, 0, 0);
                }
                if (jetzt % 20 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.LAVA_AMBIENT, SoundSource.HOSTILE, 3f, 0.6f);
            } else if (jetzt == s.lavaAb) {
                if (a != null) a.zuLava(l, s.zellen);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.LAVA_POP, SoundSource.HOSTILE, 4f, 0.5f);
            }
            if (jetzt >= s.zurueckAb) {
                if (a != null) a.zurueck(l, s.zellen);
                it.remove();
                naechsterSchub = Math.max(naechsterSchub, jetzt + 20L * (phase() == 1 ? KataklysmenConfig.LAVA_SCHUB_P1_SEK.get() : KataklysmenConfig.LAVA_SCHUB_P2_SEK.get()));
            }
        }
        if (a != null) ausDerLava(l, a);
        zonen.removeIf(z -> jetzt >= z.bis);
        if (jetzt % 4 == 0) for (Feuerzone z : zonen) {
            double r = KataklysmenConfig.FEUERZONE_RADIUS.get();
            l.sendParticles(ParticleTypes.FLAME, z.mitte.x, z.mitte.y + 0.1, z.mitte.z, 6, r * 0.5, 0.05, r * 0.5, 0.01);
            l.sendParticles(ParticleTypes.LARGE_SMOKE, z.mitte.x, z.mitte.y + 0.3, z.mitte.z, 1, r * 0.4, 0.1, r * 0.4, 0.01);
        }
    }

    /** So viele Ticks steckt dieser Spieler schon in der Lava. */
    private final Map<UUID, Integer> inLava = new HashMap<>();

    /**
     * Wer in der Lava steckt, kaeme zu Fuss kaum lebend heraus: Sie spuckt ihn nach kurzer Zeit auf den naechsten trockenen Platz.
     * Es brennt trotzdem, aber nicht mehr bis zum Tod.
     */
    private void ausDerLava(ServerLevel l, GlutfuerstArena a) {
        int frist = KataklysmenConfig.LAVA_AUSWURF_TICKS.get();
        if (frist <= 0) return;
        for (ServerPlayer p : lebende(l)) {
            if (!p.isInLava() && !l.getFluidState(p.blockPosition()).is(net.minecraft.tags.FluidTags.LAVA) || p.getAbilities().flying) {
                inLava.remove(p.getUUID());
                continue;
            }
            int t = inLava.merge(p.getUUID(), 1, Integer::sum);
            // Bahnen zu pruefen kostet Zeit: ohne Erfolg erst wieder nach einer halben Sekunde
            if (t < frist || (t - frist) % 10 != 0) continue;
            Predicate<Vec3> bleibt = q -> schuebe.stream().noneMatch(s -> s.zellen.contains(BlockPos.containing(q.x, q.y - 0.5, q.z)));
            if (!a.ausLava(l, p, q -> bleibt.test(q) && (ebenen() == null || !ebenen().meidet(q)), false) && !a.ausLava(l, p, bleibt, t >= frist + 20)) continue;
            p.setRemainingFireTicks(Math.min(p.getRemainingFireTicks(), LAVA_NACHBRENNEN));
            inLava.remove(p.getUUID());
        }
    }

    private static final int LAVA_NACHBRENNEN = 40;

    private static final double WELLE_WEIT = 36;

    private void welle(Vec3 mitte, float staerke) {
        welle(mitte, KataklysmenConfig.MAGMAWELLE_TEMPO.get(), WELLE_WEIT, GLUT, p -> treffe(p, schaden() * staerke));
    }

    /** Lavaschub ueber die Zellen mit den Zeiten aus der Config. */
    public void lavaSchub(List<BlockPos> zellen) {
        lavaSchub(zellen, KataklysmenConfig.LAVA_WARNUNG_TICKS.get(), KataklysmenConfig.LAVA_DAUER_TICKS.get());
    }

    public void lavaSchub(List<BlockPos> zellen, int warnung, int dauer) {
        // Steht die Halle schon unter Lava, gibt es nichts mehr zu ueberfluten
        if (zellen.isEmpty() || arena() != null && arena().geflutet()) return;
        schuebe.add(new Schub(List.copyOf(zellen), jetzt + warnung, jetzt + warnung + dauer));
    }

    @Override
    public boolean nachwirkung() {
        return !zonen.isEmpty();
    }

    public int schuebe() {
        return schuebe.size();
    }

    // ------------------------------------------------------------------ Phasen, Sekunde

    @Override
    protected void phaseGewechselt(ServerLevel l, int neu) {
        flag(GEHT, false);
        naechsterSchub = Math.max(naechsterSchub, pauseBis);
        hitzeAb = pauseBis + 25;
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE, 4f, 0.4f);
        int platzt = abschnittMarke("platzt");
        // Phase 2: Der Kran reisst ab und die Giesspfanne laeuft aus. Phase 3: Die Bogenbruecke faellt, der Boden bricht auf
        String teil = neu == 2 ? "kran" : "bruecke";
        if (arena() != null && platzt > 1) einsturzZeichen(arena(), teil, platzt);
        spaeterFest(platzt, () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 5f, 0.4f);
            l.sendParticles(ParticleTypes.LAVA, getX(), getY() + 3, getZ(), 60, 2, 2, 2, 0.2);
            EffektEntity.truemmer(l, position().add(0, 3, 0), neu == 3 ? 24 : 12, 0.6, neu == 3 ? Blocks.IRON_BLOCK.defaultBlockState() : TRUEMMER[0], TRUEMMER[1], TRUEMMER[2]);
            beben(1.4, 60, 30);
            GlutfuerstArena a = arena();
            if (a == null) return;
            if (a.einsturz(l, teil) > 0) l.playSound(null, getX(), getY() + 6, getZ(), SoundEvents.ANVIL_DESTROY, SoundSource.HOSTILE, 5f, 0.5f);
            if (neu != 2) return;
            for (Vec3 p : a.orte("pfanne")) {
                EffektEntity.truemmer(l, p.add(0, 1, 0), 20, 0.8, TRUEMMER);
                l.sendParticles(ParticleTypes.LAVA, p.x, p.y + 1, p.z, 80, 3, 0.5, 3, 0.2);
                if (schuebe.isEmpty()) lavaSchub(a.umkreis(p, 6.5), 1, 160);
            }
        });
    }

    /** Jedes Mal, wenn er eine Ebene sperrt, geht ein Stueck von ihr fuer immer verloren: unten zwei Platten, in der Mitte ein Steg, oben ein Stueck Bahn. */
    @Override
    protected void ebeneBricht(ServerLevel l, PlanArena pa, Ebenen.Stock s, int ticks) {
        GlutfuerstArena a = arena();
        if (a == null) return;
        if (s == Ebenen.Stock.BODEN) {
            if (a.geflutet() || phase() == 3) return;
            List<Integer> platten = new ArrayList<>(a.bruechig());
            Collections.shuffle(platten, new Random(random.nextLong()));
            for (int i : platten.subList(0, Math.min(2, platten.size()))) {
                int[] k = a.kasten(i);
                einsturzZeichen(a, k, ticks);
                Vec3 m = Vec3.atLowerCornerOf(a.ursprung()).add((k[0] + k[3] + 1) / 2.0, 1, (k[2] + k[5] + 1) / 2.0);
                spaeterFest(ticks, () -> {
                    if (a.versinke(l, i) > 0) bruch(l, m);
                });
            }
            return;
        }
        String vor = s == Ebenen.Stock.MITTE ? "steg" : "bahn";
        List<String> teile = new ArrayList<>();
        for (String n : a.plan().kaesten().keySet()) if (n.startsWith(vor) && !gefallen.contains(n)) teile.add(n);
        if (teile.isEmpty()) return;
        String n = teile.get(random.nextInt(teile.size()));
        gefallen.add(n);
        einsturzZeichen(a, n, ticks);
        int[] k = a.plan().kaesten().get(n).get(0);
        Vec3 m = Vec3.atLowerCornerOf(a.ursprung()).add((k[0] + k[3] + 1) / 2.0, k[1], (k[2] + k[5] + 1) / 2.0);
        spaeterFest(ticks, () -> {
            if (a.einsturz(l, n) > 0) bruch(l, m);
        });
    }

    private final Set<String> gefallen = new HashSet<>();

    private void bruch(ServerLevel l, Vec3 m) {
        l.sendParticles(ParticleTypes.LAVA, m.x, m.y + 0.5, m.z, 50, 4, 0.4, 4, 0.2);
        l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, m.x, m.y + 0.5, m.z, 30, 4, 0.5, 4, 0.03);
        l.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4f, 0.5f);
        l.playSound(null, m.x, m.y, m.z, SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE, 4f, 0.5f);
        beben(0.8, 50, 16);
    }

    @Override
    protected void sekunde(ServerLevel l, List<ServerPlayer> lebende) {
        float frf = KataklysmenConfig.FEUERRESISTENZ_FAKTOR.get().floatValue();
        double hitze = KataklysmenConfig.HITZEZONE_RADIUS.get();
        double boden = fuss().y;
        if (phase() >= 2 && hitzeAb < 0) hitzeAb = jetzt + 20;
        for (ServerPlayer p : lebende) {
            // Lava: auch feuerimmune Origins heizen auf und nehmen den magischen Anteil
            if (p.isInLava()) {
                Debuffs.add(p, DebuffType.HITZSCHLAG, KataklysmenConfig.LAVA_HITZSCHLAG_PRO_SEK.get().floatValue());
                p.invulnerableTime = 0;
                Debuffs.hurt(p, damageSources().indirectMagic(this, this), nebenSchaden(KataklysmenConfig.HITZEZONE_SCHADEN));
            }
            // Hitzezone ab Phase 2: Nahkaempfer brauchen Schutz
            if (phase() >= 2 && jetzt >= hitzeAb && !unterwegs() && Math.hypot(p.getX() - getX(), p.getZ() - getZ()) <= hitze && aufEbene(p, boden)) {
                boolean schutz = geschuetzt(p);
                Debuffs.add(p, DebuffType.HITZSCHLAG, KataklysmenConfig.HITZEZONE_PRO_SEK.get().floatValue() * (schutz ? frf : 1f));
                if (!schutz) {
                    p.invulnerableTime = 0;
                    treffeSicher(p, nebenSchaden(KataklysmenConfig.HITZEZONE_SCHADEN));
                    p.setRemainingFireTicks(Math.max(p.getRemainingFireTicks(), 40));
                }
            }
            for (Feuerzone z : zonen) {
                if (Math.hypot(p.getX() - z.mitte.x, p.getZ() - z.mitte.z) <= KataklysmenConfig.FEUERZONE_RADIUS.get() && aufEbene(p, z.mitte.y)) {
                    p.invulnerableTime = 0;
                    treffeSicher(p, schaden() * 0.2f);
                    Debuffs.add(p, DebuffType.HITZSCHLAG, 0.1f);
                    break;
                }
            }
        }
        if (phase() >= 2 && !unterwegs()) ringAnMir(GLUT, hitze, hitze - 0.75, 18);
    }

    // ------------------------------------------------------------------ Basisangriffe

    @Override
    public List<String> angriffsNamen() {
        return List.of("hammer", "schwung", "welle", "wurf", "hoch", "sprung", "amboss", "lauf", "haken", "wirbel", "regen", "guss");
    }

    @Override
    public void starteAngriff(ServerLevel l, String name, ServerPlayer t) {
        switch (name) {
            case "hammer" -> hammerschlag(l, t);
            case "schwung" -> schwung(l, t);
            case "welle" -> magmawelle(l);
            case "wurf" -> lavawurf(l);
            case "hoch" -> hieb(l, t);
            case "sprung" -> sprung(l, t);
            case "amboss" -> ambosslauf(l);
            case "lauf" -> sturmlauf(l, t);
            case "haken" -> kettenhaken(l, t);
            case "wirbel" -> wirbel(l, t);
            case "regen" -> schlackenregen(l);
            case "guss" -> letzterGuss(l);
            default -> super.starteAngriff(l, name, t);
        }
    }

    /** Die Auswahl richtet sich danach, wo das Ziel steht: vor ihm, weit weg oder auf einer anderen Ebene. */
    @Override
    protected void angriffe(ServerLevel l, int ph, Optionen o) {
        ServerPlayer t = o.ziel;
        double weit = Math.hypot(t.getX() - getX(), t.getZ() - getZ()), hoch = t.getY() - getY();
        boolean eben = Math.abs(hoch) < 3;
        o.add("hammer", eben && weit > 2.5 && weit < 9 ? 3 : 0, 0);
        o.add("schwung", eben && weit < 6.5 ? 3 : 0, 0);
        o.add("welle", eben ? 1.5 : 0, 9);
        o.add("wurf", weit > 5 || !eben ? 2.5 : 0.8, 4);
        o.add("hoch", hoch > 4 && weit < 5 ? 5 : 0, 0);
        // Auf eine Scholle, auf der schon jemand steht, springt er selten: Dort ist kein Platz fuer beide
        o.add("sprung", (!eben ? 4 : weit > 8 ? 2 : 0.5) * (kleinUndBesetzt(t.position()) ? 0.3 : 1), ph == 3 ? 5 : 8);
        o.add("amboss", 1.8, 30);
        o.add("lauf", eben && weit > 8 && strecke(t.position().subtract(position()), 9, true).weit() >= 8 ? 3 : 0, 9);
        o.add("haken", weit > 7 && weit < HAKEN_WEIT && freieSicht(position().add(0, 4, 0), t) ? 2 : 0, 14);
        if (ph >= 2) {
            o.add("wirbel", eben && weit < 11 ? 3 : 0, 10);
            o.add("regen", 2, 18);
        }
        // Der letzte Guss braucht den ganzen Hallenboden
        if (ph == 3) o.add("guss", schuebe.isEmpty() ? 2.5 : 0, 45);
    }

    /** Hammerschlag von oben, dorthin, wo das Ziel steht. Der Hammer steckt danach kurz fest. */
    public void hammerschlag(ServerLevel l, ServerPlayer t) {
        wende(t.position());
        schlage("hammer", 0);
        blickFest(marke("frei"));
        double r = KataklysmenConfig.HAMMER_RADIUS.get();
        Vec3 m = Boden.auf(l, ort("treffer").add(0, 0.5, 0));
        kreis(m, r, Telegraph.ROT, marke("treffer"));
        bei("treffer", () -> einschlag(l, m, r, 1f));
    }

    /** Ein Einschlag des Hammers: Schaden im Kreis, Truemmer, Beben. */
    private void einschlag(ServerLevel l, Vec3 m, double r, float staerke) {
        l.playSound(null, m.x, m.y, m.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 3f, 0.5f);
        l.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2f, 0.7f);
        l.sendParticles(ParticleTypes.LAVA, m.x, m.y + 0.2, m.z, 20, r * 0.3, 0.1, r * 0.3, 0.1);
        EffektEntity.truemmer(l, m, 10, 0.5, TRUEMMER);
        beben(1.2, 24, 14);
        for (ServerPlayer p : imKreis(l, m, r)) {
            treffe(p, schaden() * staerke);
            p.push(0, 0.5, 0);
            p.hurtMarked = true;
        }
    }

    /** Waagrechter Schwung: trifft fast rundum, ausser hinter ihm. */
    public void schwung(ServerLevel l, ServerPlayer t) {
        wende(t.position());
        schlage("schwung", 0);
        blickFest(marke("treffer") + 8);
        Vec3 m = fuss();
        float yaw = getYRot();
        zeichen(Art.KEGEL, Telegraph.WEISS, m, SCHWUNG_WEIT, SCHWUNG_HALB, yaw, marke("treffer"));
        bei("treffer", () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 3f, 0.5f);
            for (ServerPlayer p : imKegel(l, m, SCHWUNG_WEIT, SCHWUNG_HALB, yaw)) {
                treffe(p, schaden() * 0.8f);
                stosse(p, m, 1.1, 0.45);
            }
        });
    }

    private static final double SCHWUNG_WEIT = 6.5, SCHWUNG_HALB = 105;

    /** Magmawelle: Er stampft auf, ein Ring laeuft ueber den Boden seiner Ebene (springen hilft). */
    public void magmawelle(ServerLevel l) {
        schlage("welle", 14);
        blickFest(marke("treffer"));
        Vec3 m = Boden.auf(l, ort("treffer").add(0, 0.5, 0));
        kreis(m, 2.5, Telegraph.WEISS, marke("treffer"));
        bei("treffer", () -> {
            l.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.5f, 0.6f);
            beben(0.9, 24, 12);
            for (ServerPlayer p : imKreis(l, m, 2.5)) treffe(p, schaden() * 0.7f);
            welle(m, 0.7f);
        });
    }

    /** Er greift in seinen Ofen und wirft Glut auf bis zu drei Spieler, egal auf welcher Ebene. */
    public void lavawurf(ServerLevel l) {
        schlage("wurf", 6);
        List<ServerPlayer> ziele = new ArrayList<>(lebende(l));
        Collections.shuffle(ziele, new Random(random.nextLong()));
        for (ServerPlayer t : ziele.subList(0, Math.min(3, ziele.size()))) wurfAuf(l, Boden.auf(l, t.position()), marke("los"), 16, () -> ort("los"));
    }

    /** Ein Glutbrocken: Warnkreis ab sofort, Abwurf nach {@code warten}, Aufschlag {@code flug} Ticks spaeter mit Feuerstelle. */
    private void wurfAuf(ServerLevel l, Vec3 ort, int warten, int flug, java.util.function.Supplier<Vec3> hand) {
        double r = KataklysmenConfig.FEUERZONE_RADIUS.get();
        kreis(ort, r, Telegraph.WEISS, warten + flug);
        spaeter(warten, () -> {
            Vec3 von = hand.get();
            EffektEntity.wurf(l, von, ort.add(0, 0.4, 0), flug, Math.max(2.5, von.distanceTo(ort) * 0.22), BROCKEN, 0.9f);
            l.playSound(null, von.x, von.y, von.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 2f, 0.6f);
        });
        spaeter(warten + flug, () -> {
            l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2f, 1.2f);
            l.sendParticles(ParticleTypes.LAVA, ort.x, ort.y + 0.2, ort.z, 14, r * 0.4, 0.2, r * 0.4, 0.1);
            EffektEntity.truemmer(l, ort, 5, 0.35, BROCKEN);
            for (ServerPlayer p : imKreis(l, ort, r)) treffe(p, schaden() * 0.6f);
            zonen.add(new Feuerzone(ort, jetzt + KataklysmenConfig.FEUERZONE_TICKS.get()));
        });
    }

    /** Hieb nach oben: trifft, wer ueber ihm auf einem Steg oder Turm steht. */
    public void hieb(ServerLevel l, ServerPlayer t) {
        wende(t.position());
        schlage("hoch", 0);
        blickFest(marke("treffer") + 6);
        Vec3 hammer = ort("treffer"), m = Boden.auf(l, new Vec3(hammer.x, t.getY(), hammer.z));
        kreis(m, 3.4, Telegraph.ROT, marke("treffer"));
        bei("treffer", () -> {
            l.playSound(null, m.x, m.y, m.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 3f, 0.7f);
            EffektEntity.truemmer(l, m, 10, 0.55, TRUEMMER);
            beben(0.9, 20, 12);
            for (ServerPlayer p : imKreis(l, m, 3.4)) {
                treffe(p, schaden() * 0.8f);
                p.push((random.nextDouble() - 0.5) * 0.8, 0.9, (random.nextDouble() - 0.5) * 0.8);
                p.hurtMarked = true;
            }
        });
    }

    /** Sprung mit Einschlag. Am Boden landet er so, dass der Hammer das Ziel trifft, oben auf dem naechsten Turm. */
    public void sprung(ServerLevel l, ServerPlayer t) {
        GlutfuerstArena a = arena();
        Vec3 ziel = null;
        if (t.getY() - getY() > 3 && a != null) ziel = a.naechster("turm", t.position());
        else {
            // Hammerkopf im Einschlag: so weit vor den Fuessen
            double vor = -takt().clip("sprung").orte().get("auf").z;
            Vec3 boden = Boden.auf(l, t.position()), weg = boden.subtract(position()).multiply(1, 0, 1);
            if (weg.lengthSqr() < 1) weg = Vec3.directionFromRotation(0, getYRot());
            for (double w : new double[]{0, 40, -40, 80, -80, 180}) {
                Vec3 q = boden.subtract(weg.normalize().yRot((float) Math.toRadians(w)).scale(vor));
                double y = Boden.unter(l, q.x, boden.y + 1.2, q.z, 3);
                if (Double.isNaN(y) || Boden.lava(l, new Vec3(q.x, y, q.z)) || !frei(new Vec3(q.x, y, q.z))) continue;
                ziel = new Vec3(q.x, y, q.z);
                break;
            }
            if (ziel == null && a != null) ziel = a.naechster("boden", t.position());
        }
        springeZu(l, ziel == null ? position() : ziel, t.position());
    }

    /** @param sicht dorthin schlaegt der Hammer bei der Landung */
    public void springeZu(ServerLevel l, Vec3 ziel, Vec3 sicht) {
        flag(GEHT, false);
        schlage("sprung", 0);
        int ab = marke("ab"), auf = marke("auf");
        Vec3 d = sicht.subtract(ziel).multiply(1, 0, 1);
        float yaw = d.lengthSqr() < 0.5 ? getYRot() : (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
        blickFest(auf + 10);
        // Der Hammer schlaegt vor ihm auf; auf dem Turm bebt die ganze Plattform
        Vec3 hammer = takt().clip("sprung").orte().get("auf");
        Vec3 schlag = Boden.auf(l, ziel.add(Vec3.directionFromRotation(0, yaw).scale(-hammer.z)).add(0, 0.5, 0));
        boolean turm = Math.abs(schlag.y - ziel.y) > 0.6;
        Vec3 m = turm ? ziel : schlag;
        double r = turm ? 4.4 : KataklysmenConfig.HAMMER_RADIUS.get() + 0.5;
        kreis(m, r, Telegraph.ROT, auf);
        if (!turm) kreis(ziel, 2.2, Telegraph.WEISS, auf);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 3f, 0.6f);
        bei("ab", () -> {
            setYRot(yaw);
            EffektEntity.truemmer(l, position(), 6, 0.35, TRUEMMER);
            springe(ziel, Math.max(3, position().distanceTo(ziel) * 0.22 + Math.max(0, ziel.y - getY()) * 0.35), auf - ab, () -> {
                einschlag(l, m, r, 0.9f);
                if (!turm) for (ServerPlayer p : imKreis(l, ziel, 2.2)) treffe(p, schaden() * 0.5f);
            });
        });
    }

    private static final double AMBOSS_WEIT = 4.5;

    /** Er springt auf den Amboss und schlaegt dreimal im Takt: Jeder Schlag schickt eine Welle durch die Halle und Schlacke nach oben. */
    public void ambosslauf(ServerLevel l) {
        GlutfuerstArena a = arena();
        Vec3 oben = a == null ? null : a.naechster("amboss", position());
        if (oben == null) {
            magmawelle(l);
            return;
        }
        int weg = 0;
        if (position().distanceTo(oben) > 2.5) {
            springeZu(l, oben, a.ort("start"));
            weg = marke("auf") + 10;
        }
        int warten = weg;
        spaeter(warten, () -> {
            wende(a.ort("start"));
            int dauer = aktion("amboss");
            blickFest(dauer);
            Vec3 m = new Vec3(oben.x, kampfBodenY(), oben.z);
            for (String s : new String[]{"eins", "zwei", "drei"}) {
                int t = marke(s);
                // Das Zeichen zeigt genau, wo der Schlag trifft
                Vec3 schlag = position();
                kreis(schlag, AMBOSS_WEIT, Telegraph.ROT, t);
                bei(s, () -> {
                    l.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 5f, 0.4f);
                    beben(1.0, 50, 12);
                    for (ServerPlayer p : imKreis(l, schlag, AMBOSS_WEIT)) treffe(p, schaden() * 0.7f);
                    welle(m, 0.6f);
                    // Schlacke fuer die, die sich oben in Sicherheit waehnen
                    for (ServerPlayer p : lebende(l)) if (p.getY() - m.y > 3 && p.distanceTo(this) > 5) wurfAuf(l, Boden.auf(l, p.position()), 1, 18, () -> position().add(0, 2, 0));
                });
            }
        });
        basisangriff("amboss", warten + Math.round((UEBERGANG + takt().clip("amboss").dauer()) / tempo()) + 6);
    }

    // ------------------------------------------------------------------ Sturmlauf, Haken, Wirbel, Regen, Guss

    private static final double LAUF_WEIT = 26, LAUF_BREIT = 2.4;

    /** Er scharrt, dann rennt er mit der Schulter voran geradeaus. Lockt man ihn gegen einen Pfeiler, ist er danach benommen. */
    public void sturmlauf(ServerLevel l, ServerPlayer t) {
        flag(GEHT, false);
        wende(t.position());
        schlage("lauf", 0);
        blickFest(marke("frei"));
        int ab = marke("ab"), an = marke("an");
        float yaw = getYRot();
        Vec3 v = Vec3.directionFromRotation(0, yaw);
        Strecke s = strecke(v, Math.min(LAUF_WEIT, Math.max(12, Math.hypot(t.getX() - getX(), t.getZ() - getZ()) + 6)), true);
        // Der Streifen reicht so weit wie der Boss am Ende seines Laufs, und nur dort trifft er
        Vec3 beginn = fuss();
        double lang = s.weit() + LAUF_BREIT;
        zeichen(Art.STREIFEN, Telegraph.ROT, beginn, lang, LAUF_BREIT, yaw, ab + (an - ab) / 2);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_AMBIENT, SoundSource.HOSTILE, 4f, 0.5f);
        Set<UUID> getroffen = new HashSet<>();
        bei("ab", () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 4f, 0.8f);
            fahre(s.ende(), an - ab, GLEICH, () -> {
                if (!s.prallt()) return;
                // Gegen den Pfeiler: Er taumelt und ist eine Weile verwundbar
                Vec3 m = position().add(v.scale(1.6)).add(0, 2.5, 0);
                l.playSound(null, m.x, m.y, m.z, SoundEvents.ANVIL_DESTROY, SoundSource.HOSTILE, 4f, 0.6f);
                l.sendParticles(ParticleTypes.EXPLOSION, m.x, m.y, m.z, 4, 1, 1, 1, 0);
                EffektEntity.truemmer(l, m, 16, 0.6, TRUEMMER);
                beben(1.4, 40, 18);
                verwundbarMachen();
            });
        });
        zwischen("ab", "an", 1, n -> {
            if (n % 5 == 0) {
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_GOLEM_STEP, SoundSource.HOSTILE, 3f, 0.5f);
                beben(0.4, 20, 6);
            }
            l.sendParticles(ParticleTypes.LAVA, getX(), getY() + 0.3, getZ(), 2, 0.8, 0.1, 0.8, 0.05);
            l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.3, getZ(), 1, 0.6, 0.1, 0.6, 0.01);
            List<ServerPlayer> imWeg = imStreifen(l, beginn, lang, LAUF_BREIT, yaw);
            for (ServerPlayer p : imKreis(l, new Vec3(getX(), fuss().y, getZ()), LAUF_BREIT)) if (imWeg.contains(p) && getroffen.add(p.getUUID())) {
                treffe(p, schaden() * 0.9f);
                stosse(p, position().subtract(v.scale(2)), 1.3, 0.6);
            }
        });
    }

    private static final double HAKEN_WEIT = 30, HAKEN_RADIUS = 1.9;

    /** Der Kettenhaken fliegt auf jede Ebene. Wer im Kreis stehen bleibt, haengt daran und wird vor seine Fuesse gerissen. */
    public void kettenhaken(ServerLevel l, ServerPlayer t) {
        wende(t.position());
        schlage("haken", 0);
        blickFest(marke("zieht") + 6);
        int los = marke("los"), zieht = marke("zieht"), flug = Math.max(3, Math.min(8, zieht - los - 3));
        Vec3 m = Boden.auf(l, t.position());
        kreis(m, HAKEN_RADIUS, Telegraph.VIOLETT, los + flug);
        List<ServerPlayer> gefangen = new ArrayList<>();
        bei("los", () -> {
            Vec3 hand = ort("los");
            EffektEntity.strang(l, hand, m.add(0, 0.6, 0), flug, zieht - los - flug, 7, 0, Blocks.CHAIN.defaultBlockState(), 2.2f);
            l.playSound(null, hand.x, hand.y, hand.z, SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 4f, 0.5f);
        });
        spaeter(los + flug, () -> {
            l.playSound(null, m.x, m.y, m.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2f, 1.4f);
            EffektEntity.truemmer(l, m, 4, 0.3, BROCKEN);
            for (ServerPlayer p : imKreis(l, m, HAKEN_RADIUS)) {
                treffe(p, schaden() * 0.4f);
                gefangen.add(p);
            }
        });
        bei("zieht", () -> {
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 4f, 0.5f);
            Vec3 vor = position().add(Vec3.directionFromRotation(0, getYRot()).scale(3.5));
            for (ServerPlayer p : gefangen) {
                if (!p.isAlive()) continue;
                Vec3 d = vor.subtract(p.position());
                p.setDeltaMovement(d.x * 0.13, 0.42 + Mth.clamp(d.y * 0.08, -0.3, 0.8), d.z * 0.13);
                p.hurtMarked = true;
                p.fallDistance = 0;
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, false, false, false));
            }
        });
    }

    private static final double WIRBEL_R = 5.8;

    /** Drei Drehungen mit ausgestrecktem Hammer, jede ein Stueck naeher am Ziel. */
    public void wirbel(ServerLevel l, ServerPlayer t) {
        flag(GEHT, false);
        wende(t.position());
        schlage("wirbel", 0);
        blickFest(marke("aus"));
        int ab = Math.max(1, marke("eins") - 8), aus = marke("drei");
        Vec3 von = position(), nach = strecke(Vec3.directionFromRotation(0, getYRot()), Mth.clamp(Math.hypot(t.getX() - getX(), t.getZ() - getZ()) - 1, 0, 9), true).ende();
        spaeter(ab, () -> fahre(nach, aus - ab, GLEICH, () -> {}));
        for (String s : new String[]{"eins", "zwei", "drei"}) {
            Vec3 m = Boden.auf(l, von.lerp(nach, (marke(s) - ab) / (double) (aus - ab)).add(0, 0.5, 0));
            kreis(m, WIRBEL_R, Telegraph.ROT, marke(s));
            bei(s, () -> {
                l.playSound(null, m.x, m.y, m.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 4f, 0.4f);
                l.sendParticles(ParticleTypes.LAVA, m.x, m.y + 2, m.z, 16, 3, 0.5, 3, 0.1);
                for (ServerPlayer p : imKreis(l, m, WIRBEL_R)) {
                    treffe(p, schaden() * 0.55f);
                    stosse(p, m, 0.9, 0.4);
                }
            });
        }
    }

    private static final int TROPFEN_WARNUNG = 26;

    /** Der Druck im Ofen schiesst Schlacke aus den Schornsteinen. Sie faellt ueberall herab, wo kein Dach darueber ist. */
    public void schlackenregen(ServerLevel l) {
        schlage("regen", 18);
        blickFest(marke("schluss"));
        int los = marke("los"), schluss = marke("schluss");
        zwischen("los", "schluss", 2, n -> {
            Vec3 k = ort(n % 4 == 0 ? "los" : "links");
            EffektEntity.wurf(l, k, k.add(random.nextInt(13) - 6, 26, random.nextInt(13) - 6), 12, 0, BROCKEN, 0.7f);
            l.sendParticles(ParticleTypes.LAVA, k.x, k.y, k.z, 4, 0.3, 0.2, 0.3, 0.1);
            if (n % 4 == 0) l.playSound(null, k.x, k.y, k.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 3f, 0.5f);
        });
        bei("los", () -> beben(1.0, 40, 24));
        // Je Spieler alle acht Ticks ein Brocken dorthin, wo er gerade steht, dazu welche in seiner Naehe
        for (int n = 0; n < 6; n++) {
            int nr = n;
            spaeter(los + 2 + n * Math.max(4, (schluss - los) / 5), () -> {
                List<ServerPlayer> alle = lebende(l);
                for (ServerPlayer p : alle) {
                    if (nr % 2 == 0) tropfen(l, p.position());
                    double w = random.nextDouble() * Math.PI * 2, r = 3.5 + random.nextDouble() * 5;
                    tropfen(l, p.position().add(Math.cos(w) * r, 0, Math.sin(w) * r));
                }
            });
        }
    }

    /** Ein Brocken von oben auf das, was dort zuoberst liegt: Unter Stegen, Boegen und Buehnen ist man sicher. */
    private void tropfen(ServerLevel l, Vec3 wo) {
        double y = Boden.unter(l, wo.x, wo.y + 24, wo.z, 34);
        if (Double.isNaN(y)) return;
        Vec3 m = new Vec3(wo.x, y, wo.z);
        kreis(m, 2.3, Telegraph.WEISS, TROPFEN_WARNUNG);
        spaeter(TROPFEN_WARNUNG - 11, () -> EffektEntity.wurf(l, m.add(random.nextInt(9) - 4, 26, random.nextInt(9) - 4), m.add(0, 0.4, 0), 11, 0, BROCKEN, 0.9f));
        spaeter(TROPFEN_WARNUNG, () -> {
            l.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6f, 1.3f);
            l.sendParticles(ParticleTypes.LAVA, m.x, m.y + 0.2, m.z, 8, 0.8, 0.2, 0.8, 0.1);
            EffektEntity.truemmer(l, m, 3, 0.35, TRUEMMER);
            for (ServerPlayer p : imKreis(l, m, 2.3)) treffe(p, schaden() * 0.45f);
        });
    }

    /** So hoch ueber dem Hallenboden erreicht einen der letzte Guss nicht mehr. */
    private static final double GUSS_HOCH = 2.6;
    private long gussBis;

    /** Rollt gleich der letzte Guss, ist man auch auf den Schollen nicht sicher: Ihre Sprungfelder werfen dann hoeher. */
    @Override
    protected boolean unbrauchbar(Vec3 q) {
        return jetzt < gussBis && arena() != null && arena().geflutet() && q.y - kampf.origin.getY() < 3 + GUSS_HOCH + 0.4;
    }

    /**
     * Letzter Guss (Phase 3): ein Schlag auf den Amboss, und das Eisen rollt als Welle von der Esse durch die ganze Halle.
     * Barrenstapel sind zu niedrig, sicher ist man auf Buehnen, Amboss, Tuermen und Stegen. Danach steckt der Hammer fest.
     */
    public void letzterGuss(ServerLevel l) {
        GlutfuerstArena a = arena();
        Vec3 oben = a == null ? null : a.naechster("amboss", position());
        List<BlockPos> boden = a == null ? List.of() : a.alles();
        if (oben == null || boden.isEmpty()) {
            magmawelle(l);
            return;
        }
        naechsterSchub = jetzt + 400;
        int warten = 0;
        if (position().distanceTo(oben) > 2.5) {
            springeZu(l, oben, a.ort("start"));
            warten = marke("auf") + 10;
        }
        java.util.TreeMap<Integer, List<BlockPos>> reihen = new java.util.TreeMap<>(java.util.Comparator.reverseOrder());
        for (BlockPos p : boden) reihen.computeIfAbsent(p.getZ(), z -> new ArrayList<>()).add(p);
        int west = boden.stream().mapToInt(BlockPos::getX).min().getAsInt(), ost = boden.stream().mapToInt(BlockPos::getX).max().getAsInt(),
                sued = reihen.firstKey(), nord = reihen.lastKey();
        // Die Welle rollt auf der Lava, wenn sie schon in der Halle steht: Dann ist man erst weiter oben sicher
        double y = boden.get(0).getY() + (a.geflutet() ? 3 : 1);
        spaeter(warten, () -> {
            wende(a.ort("start"));
            blickFest(aktion("guss"));
            int schlag = marke("schlag");
            zeichen(Art.STREIFEN, Telegraph.VIOLETT, new Vec3((west + ost + 1) / 2.0, y, sued + 1), sued - nord + 1, (ost - west + 1) / 2.0, 180, schlag);
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 6f, 0.4f);
            zwischen("hebt", "schlag", 2, n -> {
                for (int i = 0; i < 16; i++) {
                    BlockPos p = boden.get(random.nextInt(boden.size()));
                    l.sendParticles(random.nextInt(4) == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, p.getX() + random.nextDouble(), p.getY() + 1.05, p.getZ() + random.nextDouble(), 1, 0, 0.03, 0, 0);
                }
                if (n % 20 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.LAVA_AMBIENT, SoundSource.HOSTILE, 6f, 0.4f);
            });
            bei("schlag", () -> {
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 8f, 0.3f);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 6f, 0.5f);
                EffektEntity.truemmer(l, ort("schlag"), 24, 0.9, TRUEMMER);
                beben(2.2, 90, 50);
                Set<UUID> getroffen = new HashSet<>();
                for (Map.Entry<Integer, List<BlockPos>> r : reihen.entrySet()) spaeter(1 + sued - r.getKey(), () -> gussReihe(l, r.getValue(), y, getroffen));
            });
            bei("frei", this::verwundbarMachen);
        });
        gussBis = jetzt + warten + marke("schlag") + sued - nord + 10;
        basisangriff("guss", warten + Math.round((UEBERGANG + takt().clip("guss").dauer()) / tempo()) + 6);
    }

    /** Eine Reihe der Welle: Die Zellen werden zu Lava, darueber schwappt sie bis {@link #GUSS_HOCH}. */
    private void gussReihe(ServerLevel l, List<BlockPos> zellen, double y, Set<UUID> getroffen) {
        int z = zellen.get(0).getZ();
        if (arena() == null || !arena().geflutet()) schuebe.add(new Schub(zellen, jetzt + 1, jetzt + 70));
        for (int i = 0; i < 3; i++) {
            BlockPos p = zellen.get(random.nextInt(zellen.size()));
            EffektEntity.stachel(l, new Vec3(p.getX() + 0.5, y - 0.2, p.getZ() + 0.5), 0, 9, BROCKEN, 3f);
            l.sendParticles(ParticleTypes.LAVA, p.getX() + 0.5, y + 1, p.getZ() + 0.5, 5, 1.5, 0.8, 0.3, 0.1);
        }
        if (z % 6 == 0) l.playSound(null, zellen.get(zellen.size() / 2), SoundEvents.LAVA_POP, SoundSource.HOSTILE, 5f, 0.4f);
        for (ServerPlayer p : lebende(l)) {
            if (p.getY() - y > GUSS_HOCH || p.getY() < y - 1.5 || Math.abs(p.getZ() - z - 0.5) > 1.1 || !getroffen.add(p.getUUID())) continue;
            treffe(p, schaden() * 1.2f);
            p.setRemainingFireTicks(Math.max(p.getRemainingFireTicks(), 80));
            Debuffs.add(p, DebuffType.HITZSCHLAG, 0.6f);
            p.push(0, 0.7, -0.6);
            p.hurtMarked = true;
        }
    }

    /** Dampf und Zischen bei Kaelte-Treffern. */
    public void zischen() {
        if (level() instanceof ServerLevel l) {
            l.sendParticles(ParticleTypes.CLOUD, getX(), getY() + getBbHeight() * 0.6, getZ(), 12, 0.8, 1, 0.8, 0.02);
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 2f, 1f);
        }
    }

    // ------------------------------------------------------------------ Aufgaben

    @Override
    protected List<Aufgabe> koopFolge(int stufe) {
        return switch (stufe) {
            case 2 -> List.of(Aufgabe.BLOCKEN, Aufgabe.NAHKAMPF);
            case 3 -> List.of(Aufgabe.DEBUFFEN, Aufgabe.FERNKAMPF, Aufgabe.BUFFEN);
            case 4 -> List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN, Aufgabe.BUFFEN, Aufgabe.NAHKAMPF);
            default -> List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN, Aufgabe.BUFFEN, Aufgabe.NAHKAMPF, Aufgabe.FERNKAMPF);
        };
    }

    /** Eruption (4): die halbe Halle wird Lava. Feuersbrunst (5): der ganze Hallenboden. */
    @Override
    protected void koopBeginnt(ServerLevel l, int stufe) {
        GlutfuerstArena a = arena();
        if (a == null || stufe < 4) return;
        List<BlockPos> z = new ArrayList<>();
        for (int i = random.nextInt(2); i < a.platten(); i += 2) z.addAll(a.platte(i));
        lavaSchub(stufe == 4 ? z : a.alles());
    }

    @Override
    protected void fensterTick(ServerLevel l, AufgabeFenster f, long now) {
        if (f.aufgabe == Aufgabe.BLOCKEN) {
            // Der Bolzen verlaesst die Hand so, dass er mit dem Fensterende ankommt
            ServerPlayer t = ziel(l, f);
            long los = f.ende - 1 - BOLZEN_FLUG;
            if (t != null && now == Math.max(f.start + 1, los - vorlauf("bolzen", "los"))) {
                blickZiel(t);
                stehtBis = jetzt + (f.ende - now);
                aktion("bolzen");
            }
            if (t != null && now == los) {
                Vec3 von = ort(takt().clip("bolzen").orte().get("los"));
                EffektEntity.speer(l, von, t.getEyePosition().add(t.getDeltaMovement().multiply(3, 0, 3)).add(0, -0.4, 0), BOLZEN_FLUG, 0.3, BROCKEN, 0.9f);
                l.playSound(null, von.x, von.y, von.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 3f, 1.2f);
            }
        }
        if (now != f.ende - 1) return;
        if (f.aufgabe == Aufgabe.BLOCKEN) {
            // Ein Teil ist magisch (Feuerimmunitaet), zusammen toetet der verpasste Block niemanden aus vollem Leben
            ServerPlayer getroffen = lanze(l, f, 0.8f);
            if (getroffen != null) {
                getroffen.invulnerableTime = 0;
                getroffen.hurt(damageSources().indirectMagic(this, this), schaden() * 0.5f * KataklysmenConfig.MAGIE_ANTEIL.get().floatValue());
                getroffen.setRemainingFireTicks(Math.max(getroffen.getRemainingFireTicks(), 60));
            }
        } else if (f.aufgabe == Aufgabe.BUFFEN) {
            // aktiver Schutz im Moment der Hitzewelle zaehlt
            ServerPlayer t = ziel(l, f);
            if (t != null && geschuetzt(t)) kampf.beitrag(Aufgabe.BUFFEN, t);
        }
    }

    @Override
    protected Grossangriff.Stoff stoff() {
        return new Grossangriff.Stoff(BROCKEN, TRUEMMER, BROCKEN, ParticleTypes.LAVA, SoundEvents.FIRE_AMBIENT, SoundEvents.GENERIC_EXPLODE.value(), SoundEvents.FIRE_EXTINGUISH);
    }

    @Override
    protected Grossangriff.Bild grossangriff(ServerLevel l, AufgabeFenster f) {
        return switch (f.aufgabe) {
            // Ein Feuerball ueber dem Kopf, eine Eruption aus dem Boden, eine Sonne ueber dem Ziel
            case FERNKAMPF -> ladungAnMir(8.1, 0.6, 1.9, "werfen", "los", 7);
            case NAHKAMPF -> new Grossangriff.Bild(null, null, 0, null, "eruption", "los", 0);
            case BUFFEN -> new Grossangriff.Bild(ziel(l, f), new Vec3(0, 3.8, 0), 1.2f, null, "eruption", "los", 4);
            default -> super.grossangriff(l, f);
        };
    }

    @Override
    protected void start(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2f, 0.8f);
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t != null) l.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.BLAZE_AMBIENT, SoundSource.HOSTILE, 2f, 0.5f);
            }
            case FERNKAMPF -> {
                flag(LEUCHTET, true);
                stehtBis = jetzt + (f.ende - f.start);
            }
            case NAHKAMPF -> {
                // Die Fussplatten springen auf, er steht solange
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.HOSTILE, 3f, 0.6f);
                l.sendParticles(ParticleTypes.LAVA, getX(), getY(), getZ(), 15, 1.5, 0.1, 1.5, 0.1);
                flag(FUESSE, true);
                stehtBis = jetzt + (f.ende - f.start);
            }
            case DEBUFFEN -> {
                panzerAn(f);
                if (f.stufe == 1 || aktionName().isEmpty()) aktion("panzer");
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.BASALT_PLACE, SoundSource.HOSTILE, 3f, 0.5f);
            }
        }
    }

    @Override
    protected void telegraph(ServerLevel l, AufgabeFenster f, long now) {
        switch (f.aufgabe) {
            case BLOCKEN -> {}
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t == null) return;
                l.sendParticles(ParticleTypes.FLAME, t.getX(), t.getY() + 0.6, t.getZ(), 3, 0.4, 0.3, 0.4, 0.01);
            }
            case FERNKAMPF -> {
                l.sendParticles(ParticleTypes.END_ROD, getX(), getY() + getBbHeight() * 0.85, getZ(), 6, 0.4, 0.2, 0.4, 0.02);
                if (jetzt % 8 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE, 3f, 2f);
            }
            case NAHKAMPF -> {
                if (jetzt % 12 == 0 && !unterwegs()) zeichen(Art.RING, Telegraph.GRUEN, fuss(), 2.6, 1.9, 0, 12);
            }
            case DEBUFFEN -> l.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + getBbHeight() / 2, getZ(), 4, 1, 1.5, 1, 0.01);
        }
    }

    @Override
    protected void erfolgExtra(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> l.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 2f, 0.8f);
            case DEBUFFEN -> {
                zischen();
                EffektEntity.truemmer(l, position().add(0, 3, 0), 14, 0.5, TRUEMMER);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.BASALT_BREAK, SoundSource.HOSTILE, 3f, 0.6f);
            }
            default -> {}
        }
    }

    /** Misserfolg: Gruppenschaden und Hitzschlag, nie ein sofortiger Tod. */
    @Override
    protected void misserfolg(AufgabeFenster f) {
        ServerLevel l = (ServerLevel) level();
        float dmg = schaden() * 0.5f;
        switch (f.aufgabe) {
            case BLOCKEN -> {
                ServerPlayer t = ziel(l, f);
                mitreissen(l, t, dmg);
            }
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t != null) {
                    t.setRemainingFireTicks(Math.max(t.getRemainingFireTicks(), KataklysmenConfig.HITZEWELLE_BRENN_SEK.get() * 20));
                    treffeSicher(t, dmg * 1.5f);
                    Debuffs.add(t, DebuffType.HITZSCHLAG, 1f);
                }
            }
            default -> {
                for (ServerPlayer p : lebende(l)) {
                    treffeSicher(p, dmg);
                    Debuffs.add(p, DebuffType.HITZSCHLAG, 0.5f);
                }
            }
        }
        aufraeumen(l, f);
    }

    @Override
    protected void aufraeumenExtra(ServerLevel l, AufgabeFenster f) {
        if (f.aufgabe == Aufgabe.NAHKAMPF) {
            flag(FUESSE, false);
            stehtBis = jetzt;
        }
    }

    // ------------------------------------------------------------------ Was zaehlt (KataklysmusBoss)

    @Override
    public boolean zaehltTreffer(Aufgabe a, Entity getroffen, DamageSource s) {
        return getroffen == this;
    }

    /** Kaelte-Effekte: Verlangsamung (Wurftrank), Iron's chilled, slowed, frostbite. */
    @Override
    public boolean zaehltDebuffEffekt(Holder<MobEffect> effekt) {
        if (effekt.is(MobEffects.MOVEMENT_SLOWDOWN)) return true;
        return effekt.unwrapKey().map(k -> k.location().getNamespace().equals("irons_spellbooks")
                && List.of("chilled", "slowed", "frostbite").contains(k.location().getPath())).orElse(false);
    }

    /** Kaelte-Treffer: Frostschaden, Iron's Eis-Schule (Schneebaelle zaehlen ueber {@link Aschesommer#onImpact}). */
    @Override
    public boolean zaehltDebuffTreffer(DamageSource s) {
        boolean kalt = eis(s);
        if (kalt) zischen();
        return kalt;
    }

    @Override
    public boolean zaehltHeilung() {
        return false;
    }

    @Override
    public boolean zaehltBuffEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return effekt.is(MobEffects.FIRE_RESISTANCE) || effekt.unwrapKey().map(k -> k.location().toString().equals("irons_spellbooks:fortify")).orElse(false);
    }

    @Override
    public boolean zaehltEntfernterEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return false;
    }

    // ------------------------------------------------------------------ Rest

    @Override
    public void die(DamageSource s) {
        super.die(s);
        if (level() instanceof ServerLevel l) {
            GlutfuerstArena a = arena();
            if (a != null) for (Schub sb : schuebe) a.zurueck(l, sb.zellen);
            schuebe.clear();
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE, 6f, 0.4f);
            l.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 3, getZ(), 150, 2, 3, 2, 0.1);
        }
    }

    private static final RawAnimation FLAMMEN = RawAnimation.begin().thenLoop("animation.glutfuerst.flammen");

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(koerperRegler());
        controllers.add(new AnimationController<>(this, "flammen", 0, s -> s.setAndContinue(FLAMMEN)));
    }

    @Override
    protected ParticleOptions abschnittPartikel() {
        return ParticleTypes.FLAME;
    }
}
