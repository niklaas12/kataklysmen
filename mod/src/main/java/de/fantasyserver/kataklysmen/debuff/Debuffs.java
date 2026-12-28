package de.fantasyserver.kataklysmen.debuff;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.compat.Colonies;
import de.fantasyserver.kataklysmen.compat.Origins;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import de.fantasyserver.kataklysmen.net.DebuffPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/**
 * Debuff-Framework (Abschnitt 5). Jeder Debuff ist ein Wert pro Spieler, der mit einer Anstiegsrate waechst,
 * solange die Bedingung seines Events gilt, und abbaut, wenn sie wegfaellt.
 * <ul>
 * <li>Kolonie-Gebiet plus Puffer: kein Anstieg; in Gebaeuden mit Waerme- oder Lichtquelle Abbau.</li>
 * <li>Geschlossener Raum ({@link Schutzraum}): dasselbe wie in der Kolonie, ueberall in der Oberwelt.</li>
 * <li>Nether und End: langsamer Abbau.</li>
 * <li>Origin-Faktor wirkt auf die Anstiegsrate und kann die Hoechststufe deckeln.</li>
 * <li>Kein Tod durch den Debuff allein: {@link #hurt} stoppt bei debuffMinLeben.</li>
 * </ul>
 * Die Bedingungen und Wirkungen je Stufe kommen mit den Events (M2 bis M6) ueber {@link #setCondition}.
 */
public final class Debuffs {
    /** Bedingung je Debuff, unter der er in der Oberwelt steigt. Bis die Events sie setzen: immer. */
    private static final Map<DebuffType, Predicate<ServerPlayer>> CONDITIONS = new EnumMap<>(DebuffType.class);
    /** Faktor auf den Anstieg je Debuff (Ausruestung, Talisman). Bis die Events ihn setzen: 1. */
    private static final Map<DebuffType, ToDoubleFunction<ServerPlayer>> RISE_FACTORS = new EnumMap<>(DebuffType.class);

    private Debuffs() {}

    public static void setCondition(DebuffType type, Predicate<ServerPlayer> condition) {
        CONDITIONS.put(type, condition);
    }

    public static void setRiseFactor(DebuffType type, ToDoubleFunction<ServerPlayer> factor) {
        RISE_FACTORS.put(type, factor);
    }

    public static DebuffData get(ServerPlayer p) {
        return p.getData(ModRegistry.DEBUFFS);
    }

    public static int stage(ServerPlayer p, DebuffType type) {
        return get(p).stage(type);
    }

    /** Hoechste Stufe dieses Debuffs fuer den Spieler (Config, gedeckelt durch den Origin-Faktor). */
    public static int maxStage(ServerPlayer p, DebuffType type) {
        return Math.min(KataklysmenConfig.DEBUFF_MAX_STUFE.get(), Origins.factor(p, type).maxStage());
    }

    /** Erhoeht einen Debuff direkt (z. B. Misserfolg einer Boss-Aufgabe), gedeckelt auf die Hoechststufe. */
    public static void add(ServerPlayer p, DebuffType type, float stages) {
        DebuffData d = get(p);
        d.set(type, Math.min(maxStage(p, type), d.get(type) + stages));
        p.setData(ModRegistry.DEBUFFS, d);
        send(p, d);
    }

    /** Setzt einen Debuff auf einen Wert (0 bis Hoechststufe). */
    public static void set(ServerPlayer p, DebuffType type, float value) {
        DebuffData d = get(p);
        d.set(type, Math.max(0f, Math.min(maxStage(p, type), value)));
        p.setData(ModRegistry.DEBUFFS, d);
        send(p, d);
    }

    /** Wirkt gerade ein Effekt aus diesem Tag? So gelten auch Traenke anderer Mods, ohne dass es sie geben muss. */
    public static boolean hatEffekt(LivingEntity e, TagKey<MobEffect> tag) {
        for (MobEffectInstance i : e.getActiveEffects()) if (i.getEffect().is(tag)) return true;
        return false;
    }

    /** Debuff-Schaden: stoppt bei debuffMinLeben, toetet nie. */
    public static void hurt(ServerPlayer p, DamageSource source, float amount) {
        float min = KataklysmenConfig.DEBUFF_MIN_LEBEN.get().floatValue();
        float allowed = Math.min(amount, p.getHealth() - min);
        if (allowed <= 0f) return;
        ServerPlayer vorher = nieToedlich;
        nieToedlich = p;
        try {
            p.hurt(source, allowed);
        } finally {
            nieToedlich = vorher;
        }
    }

    /** Dieser Spieler nimmt gerade Schaden, der nicht toeten darf. */
    @Nullable private static ServerPlayer nieToedlich;

    /** Kritische Treffer und Verstaerkungen anderer Mods kommen nach der Rechnung in {@link #hurt} dazu: hier noch einmal begrenzen. */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void begrenzen(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre e) {
        if (nieToedlich == null || e.getEntity() != nieToedlich) return;
        e.setNewDamage(Math.min(e.getNewDamage(), Math.max(0f, nieToedlich.getHealth() - KataklysmenConfig.DEBUFF_MIN_LEBEN.get().floatValue())));
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        tickPlayer(p);
    }

    /** Eine Sekunde Debuff-Logik fuer einen Spieler. */
    public static void tickPlayer(ServerPlayer p) {
        CataclysmData cd = CataclysmData.get(p.server);
        EventType ev = cd.phase == Phase.ACTIVE ? cd.eventType : null;
        DebuffData d = get(p);
        if (ev == null && d.isEmpty()) return;
        int schutz = schutz(p, ev);

        float perSec = 1f / 60f;
        float rise = KataklysmenConfig.DEBUFF_ANSTIEG.get().floatValue() * perSec;
        float decay = KataklysmenConfig.DEBUFF_ABBAU.get().floatValue() * perSec;
        float decayOther = KataklysmenConfig.DEBUFF_ABBAU_ANDERE_DIM.get().floatValue() * perSec;
        int maxCfg = KataklysmenConfig.DEBUFF_MAX_STUFE.get();
        ResourceKey<Level> dim = p.level().dimension();
        boolean exempt = p.isCreative() || p.isSpectator();
        boolean changed = false;

        for (DebuffType t : DebuffType.values()) {
            float v = d.get(t), before = v;
            int max = maxCfg;
            if (ev != null && ev.debuff == t && dim == Level.OVERWORLD && !exempt) {
                if (schutz > 0) {
                    if (schutz == 2) v -= decay;
                } else if (CONDITIONS.getOrDefault(t, x -> true).test(p)) {
                    Origins.Factor f = Origins.factor(p, t);
                    max = Math.min(max, f.maxStage());
                    v += (float) (rise * f.rate() * Math.max(0.0, RISE_FACTORS.getOrDefault(t, x -> 1.0).applyAsDouble(p)));
                } else {
                    v -= decay;
                }
            } else if (dim == Level.NETHER || dim == Level.END) {
                v -= decayOther;
            } else if (dim == Arena.DIMENSION && ev != null && ev.debuff == t) {
                // In der Arena steigt der Debuff nur durch den Boss (Frostzonen usw.), passiv bleibt er stehen.
            } else {
                v -= decay;
            }
            v = Math.max(0f, Math.min(max, v));
            if (v != before) {
                d.set(t, v);
                changed = true;
            }
        }
        if (changed || schutz != GESENDET.getOrDefault(p, 0)) {
            p.setData(ModRegistry.DEBUFFS, d);
            send(p, d);
        }
    }

    /** Was der Client zuletzt als Schutz angezeigt hat. */
    private static final Map<ServerPlayer, Integer> GESENDET = new WeakHashMap<>();

    /** 0 = ungeschuetzt, 1 = Debuffs steigen nicht (Kolonie oder geschlossener Raum), 2 = sie bauen dazu ab (genug Licht). */
    public static int schutz(ServerPlayer p, @Nullable EventType ev) {
        if (ev == null || p.level().dimension() != Level.OVERWORLD || p.isCreative() || p.isSpectator()) return 0;
        if (!Colonies.isProtected(p.level(), p.blockPosition()) && !Schutzraum.in(p)) return 0;
        return inWarmBuilding(p) ? 2 : 1;
    }

    /** Kolonie-Gebaeude mit Waerme- oder Lichtquelle: kein freier Himmel und genug Blocklicht. */
    private static boolean inWarmBuilding(ServerPlayer p) {
        BlockPos pos = p.blockPosition();
        return !p.level().canSeeSky(pos.above())
                && p.level().getBrightness(LightLayer.BLOCK, pos) >= KataklysmenConfig.DEBUFF_GEBAEUDE_LICHT.get();
    }

    private static void send(ServerPlayer p, DebuffData d) {
        CataclysmData cd = CataclysmData.get(p.server);
        int schutz = schutz(p, cd.phase == Phase.ACTIVE ? cd.eventType : null);
        GESENDET.put(p, schutz);
        DebuffPayload.send(p, new DebuffPayload(d.level.clone(), KataklysmenConfig.DEBUFF_MAX_STUFE.get(), schutz));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) send(p, get(p));
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) send(p, get(p));
    }
}
