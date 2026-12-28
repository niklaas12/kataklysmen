package de.fantasyserver.kataklysmen.boss;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.core.EventMobs;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.net.KampfEffekt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobSplitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Diener: Ein paar Wesen, die zum Event passen, stehen dem Boss bei.
 * <ul>
 * <li>Welche, steht im Entity-Tag {@code kataklysmen:boss_diener/<event>}. Ein leerer Tag = keine.</li>
 * <li>Sie kommen in kleinen Wellen nahe bei den Spielern, vorher liegt gut eine Sekunde ein Ring am Boden. Waehrend Aufgaben,
 * Atempause und Finale kommen keine.</li>
 * <li>Zahl, Abstand der Wellen, Leben und Mindestschaden haengen an der Weltstufe ({@code stufeDiener...}).</li>
 * <li>Eigene Kreaturen kommen dreimal so oft wie jede andere Art. Die grossen gibt es erst ab Ascent und nur einmal gleichzeitig.</li>
 * <li>Sie lassen nichts fallen und schaden weder dem Boss noch einander. Wer die Spieler nicht mehr erreicht, verschwindet.</li>
 * </ul>
 */
public final class Diener {
    public static final String MARKE = "kataklysmen_diener";
    private static final int WARNUNG = 24, ERSTE_WELLE = 300, TAKT = 10, GEDULD = 140, HOECHSTENS = 8, GROSSE_AB = 2;

    private final AufgabenBoss boss;
    /** Je Diener: so viele Ticks schon ausser Reichweite aller Spieler. */
    private final Map<UUID, Integer> alle = new HashMap<>();
    private long naechste = -1;

    Diener(AufgabenBoss boss) {
        this.boss = boss;
    }

    public static TagKey<EntityType<?>> tag(EventType type) {
        return TagKey.create(Registries.ENTITY_TYPE, Kataklysmen.id("boss_diener/" + type.id()));
    }

    public static boolean ist(@Nullable Entity e) {
        return e instanceof Mob && e.getTags().contains(MARKE);
    }

    /** So viele stehen auf dieser Weltstufe hoechstens gleichzeitig da: je weiterem Spieler einer mehr. */
    public static int anzahl(int stufe, int spieler) {
        int n = (int) Math.round(Skalierung.dienerAnzahl(stufe));
        return n <= 0 ? 0 : Math.min(HOECHSTENS, n + Math.max(0, spieler - 1));
    }

    public int lebendig() {
        return alle.size();
    }

    // ------------------------------------------------------------------ Ablauf

    /** Jeden Tick im Kampf. {@code ruht} = gerade nichts Neues obendrauf. */
    void tick(ServerLevel l, long jetzt, boolean ruht) {
        if (jetzt % TAKT == 0) fuehren(l);
        if (naechste < 0) naechste = jetzt + ERSTE_WELLE;
        if (ruht) {
            naechste = Math.max(naechste, jetzt + 40);
            return;
        }
        if (jetzt < naechste) return;
        double sek = Skalierung.dienerSek(boss.stufe());
        if (sek <= 0) return;
        naechste = jetzt + Math.round(sek * 20);
        welle(l);
    }

    /** Fuellt auf die Hoechstzahl auf. @return so viele sind angekuendigt */
    public int welle(ServerLevel l) {
        BossFight f = boss.kampf();
        List<ServerPlayer> spieler = boss.lebende(l);
        // Auf Friedlich loescht das Spiel Monster sofort wieder
        if (f == null || spieler.isEmpty() || l.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) return 0;
        List<EntityType<?>> arten = new ArrayList<>();
        for (Holder<EntityType<?>> h : BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(tag(f.type))) arten.add(h.value());
        if (arten.isEmpty()) return 0;
        alle.keySet().removeIf(id -> !(l.getEntity(id) instanceof Mob m) || !m.isAlive());
        RandomSource z = boss.getRandom();
        int n = 0;
        boolean grosse = boss.stufe() >= GROSSE_AB && alle.keySet().stream().noneMatch(id -> l.getEntity(id) instanceof Mob m && EventMobs.gross(m.getType()));
        for (int fehlt = anzahl(boss.stufe(), spieler.size()) - alle.size(); fehlt > 0; fehlt--) {
            EntityType<?> art = waehle(arten, grosse, z);
            if (art == null) break;
            Vec3 ort = platz(l, spieler.get(z.nextInt(spieler.size())), art, z);
            if (ort == null) continue;
            n++;
            grosse &= !EventMobs.gross(art);
            boss.zeichen(KampfEffekt.Art.RING, Telegraph.WEISS, ort, Math.max(1.1, art.getWidth()), 0.7, 0, WARNUNG);
            l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.TRIAL_SPAWNER_ABOUT_TO_SPAWN_ITEM, SoundSource.HOSTILE, 1.2f, 0.8f);
            boss.spaeter(WARNUNG, () -> erscheint(l, art, ort));
        }
        if (n > 0 && f.bericht() != null) f.bericht().angriff("diener");
        return n;
    }

    /** Eigene Kreaturen wiegen 3, die grossen 2, alle anderen 1. */
    @Nullable
    private static EntityType<?> waehle(List<EntityType<?>> arten, boolean grosse, RandomSource z) {
        List<EntityType<?>> lose = new ArrayList<>();
        for (EntityType<?> a : arten) {
            boolean gross = EventMobs.gross(a), eigen = BuiltInRegistries.ENTITY_TYPE.getKey(a).getNamespace().equals(Kataklysmen.MODID);
            for (int i = gross ? grosse ? 2 : 0 : eigen ? 3 : 1; i > 0; i--) lose.add(a);
        }
        return lose.isEmpty() ? null : lose.get(z.nextInt(lose.size()));
    }

    /** Ein freier Platz auf festem Boden, 5 bis 10 Bloecke neben dem Spieler und von ihm aus zu sehen. */
    @Nullable
    private Vec3 platz(ServerLevel l, ServerPlayer p, EntityType<?> art, RandomSource z) {
        for (int i = 0; i < 16; i++) {
            double w = z.nextDouble() * Math.PI * 2, weit = 5 + z.nextDouble() * 5, x = p.getX() + Math.cos(w) * weit, q = p.getZ() + Math.sin(w) * weit;
            double y = Boden.unter(l, x, p.getY() + 2.2, q, 6);
            if (Double.isNaN(y)) continue;
            Vec3 ort = new Vec3(x, y, q);
            if (!frei(l, art, ort) || boss.getBoundingBox().inflate(1).intersects(art.getSpawnAABB(x, y, q))) continue;
            if (l.clip(new ClipContext(p.getEyePosition(), ort.add(0, 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) continue;
            return ort;
        }
        return null;
    }

    private static boolean frei(ServerLevel l, EntityType<?> art, Vec3 ort) {
        AABB k = art.getSpawnAABB(ort.x, ort.y + 0.01, ort.z);
        return l.noCollision(k) && !l.containsAnyLiquid(k.expandTowards(0, -0.5, 0));
    }

    private void erscheint(ServerLevel l, EntityType<?> art, Vec3 ort) {
        // In der Zwischenzeit kann dort alles eingestuerzt sein
        if (!frei(l, art, ort) || Double.isNaN(Boden.unter(l, ort.x, ort.y + 0.6, ort.z, 2))) return;
        rufe(l, art, ort);
    }

    /** Stellt einen Diener dort hin. */
    @Nullable
    public Mob rufe(ServerLevel l, EntityType<?> art, Vec3 ort) {
        if (!(art.create(l) instanceof Mob m)) return null;
        m.moveTo(ort.x, ort.y, ort.z, boss.getRandom().nextFloat() * 360f, 0f);
        // Kein Kind und kein Reiter auf einem Huhn. Ohne das Spawn-Ereignis, sonst machen andere Mods daraus Anfuehrer mit Beute
        SpawnGroupData gruppe = m instanceof Zombie ? new Zombie.ZombieGroupData(false, false) : null;
        m.finalizeSpawn(l, l.getCurrentDifficultyAt(BlockPos.containing(ort)), MobSpawnType.MOB_SUMMONED, gruppe);
        for (Entity r : List.copyOf(m.getPassengers())) r.discard();
        if (m.isBaby()) m.setBaby(false);
        if (m instanceof Slime s) s.setSize(3, true);
        m.addTag(MARKE);
        m.setPersistenceRequired();
        m.setCanPickUpLoot(false);
        AttributeInstance hilfe = m.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE), leben = m.getAttribute(Attributes.MAX_HEALTH), weite = m.getAttribute(Attributes.FOLLOW_RANGE);
        if (hilfe != null) {
            hilfe.removeModifiers();
            hilfe.setBaseValue(0);
        }
        if (leben != null) leben.addOrReplacePermanentModifier(new AttributeModifier(Kataklysmen.id("diener"), Skalierung.dienerLeben(boss.stufe()) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        m.setHealth(m.getMaxHealth());
        if (weite != null) weite.setBaseValue(Math.max(40, weite.getBaseValue()));
        if (!l.addFreshEntity(m)) return null;
        alle.put(m.getUUID(), 0);
        hetze(m, naechster(l, m));
        double h = m.getBbHeight() / 2, b = m.getBbWidth() / 2;
        l.sendParticles(boss.abschnittPartikel(), ort.x, ort.y + h, ort.z, 24, b, h / 2, b, 0.05);
        l.sendParticles(ParticleTypes.POOF, ort.x, ort.y + h, ort.z, 10, b, h / 2, b, 0.03);
        l.playSound(null, ort.x, ort.y, ort.z, SoundEvents.TRIAL_SPAWNER_SPAWN_MOB, SoundSource.HOSTILE, 1.2f, 0.9f);
        return m;
    }

    @Nullable
    private ServerPlayer naechster(ServerLevel l, Mob m) {
        ServerPlayer r = null;
        for (ServerPlayer p : boss.lebende(l)) if (!p.isCreative() && (r == null || m.distanceToSqr(p) < m.distanceToSqr(r))) r = p;
        return r;
    }

    /** Wesen mit Gedaechtnis (Boee) lesen ihr Ziel nur dort. */
    private static void hetze(Mob m, @Nullable ServerPlayer p) {
        m.setTarget(p);
        if (p != null && m.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) m.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, p);
    }

    private void fuehren(ServerLevel l) {
        for (Iterator<Map.Entry<UUID, Integer>> it = alle.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Integer> e = it.next();
            if (!(l.getEntity(e.getKey()) instanceof Mob m) || !m.isAlive()) {
                it.remove();
                continue;
            }
            ServerPlayer p = naechster(l, m);
            if (p != null && !(m.getTarget() instanceof ServerPlayer t && t.isAlive() && m.distanceToSqr(t) < 24 * 24)) hetze(m, p);
            boolean weit = p == null || Math.abs(p.getY() - m.getY()) > 6 || m.distanceToSqr(p) > 20 * 20;
            e.setValue(weit ? e.getValue() + TAKT : 0);
            if (e.getValue() < GEDULD && m.getY() > boss.kampf().origin.getY() - 13) continue;
            verschwinde(l, m);
            it.remove();
            // Er kommt bald wieder, dann bei den Spielern
            naechste = Math.min(naechste, boss.uhr() + 60);
        }
    }

    private static void verschwinde(ServerLevel l, Entity m) {
        l.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + m.getBbHeight() / 2, m.getZ(), 12, m.getBbWidth() / 2, m.getBbHeight() / 4, m.getBbWidth() / 2, 0.03);
        m.discard();
    }

    /** Der Boss ist weg oder besiegt. */
    void alleWeg(ServerLevel l) {
        for (UUID id : alle.keySet()) {
            Entity e = l.getEntity(id);
            if (e != null) verschwinde(l, e);
        }
        alle.clear();
    }

    // ------------------------------------------------------------------ Regeln

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSchaden(LivingIncomingDamageEvent e) {
        LivingEntity wen = e.getEntity();
        Entity von = e.getSource().getEntity();
        if (wen.level().isClientSide() || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        BossFight f = Arena.kampf(wen.level());
        boolean opfer = ist(wen), taeter = ist(von);
        if (!opfer && !taeter) return;
        boolean gehoertZumBoss = opfer || wen instanceof AufgabenBoss || f != null && f.istBoss(wen);
        if (taeter && gehoertZumBoss) e.setCanceled(true);
        // Was der Boss anrichtet, trifft sie nicht, ebenso wenig Lava, Feuer und Stuerze in seiner Arena
        else if (opfer && (von instanceof AufgabenBoss || f != null && f.istBoss(von))) e.setCanceled(true);
        else if (opfer && von == null && (e.getSource().is(DamageTypeTags.IS_FIRE) || e.getSource().is(DamageTypeTags.IS_FALL))) e.setCanceled(true);
    }

    /** Auch durch sehr starke Ruestung spuert man sie ein wenig. Ein Schild haelt sie ganz ab. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onTreffer(LivingDamageEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !ist(e.getSource().getEntity())) return;
        if (e.getContainer().getOriginalDamage() <= 0 || e.getContainer().getBlockedDamage() > 0) return;
        BossFight f = Arena.kampf(p.level());
        if (f != null) e.setNewDamage((float) Math.max(e.getNewDamage(), Skalierung.dienerTreffer(f.weltstufe()) * p.getMaxHealth()));
    }

    @SubscribeEvent
    public static void onZiel(LivingChangeTargetEvent e) {
        LivingEntity neu = e.getNewAboutToBeSetTarget();
        if (neu == null || !ist(e.getEntity())) return;
        BossFight f = Arena.kampf(neu.level());
        if (neu instanceof AufgabenBoss || ist(neu) || f != null && f.istBoss(neu)) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBeute(LivingDropsEvent e) {
        if (ist(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onErfahrung(LivingExperienceDropEvent e) {
        if (ist(e.getEntity())) e.setCanceled(true);
    }

    /** Niemand zaehmt oder fuettert sich einen Diener (Frostwolf der Fremde). */
    @SubscribeEvent
    public static void onAnfassen(PlayerInteractEvent.EntityInteract e) {
        if (ist(e.getTarget())) e.setCanceled(true);
    }

    /** Magmawuerfel zerfallen nicht in kleine. */
    @SubscribeEvent
    public static void onTeilung(MobSplitEvent e) {
        if (ist(e.getParent())) e.setCanceled(true);
    }

    /** Sie zuenden nichts an und nehmen nichts mit. */
    @SubscribeEvent
    public static void onZerstoeren(EntityMobGriefingEvent e) {
        if (ist(e.getEntity())) e.setCanGrief(false);
    }
}
