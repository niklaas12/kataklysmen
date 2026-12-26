package de.fantasyserver.kataklysmen.winter;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.compat.Colonies;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.lang.reflect.Method;

/**
 * Ewiger Winter in der Oberwelt (Abschnitt 9). Laeuft je Spieler einmal pro Sekunde, Sprintsperre jeden Tick.
 * <ul>
 * <li>Unterkuehlung steigt ueberall in der Oberwelt, solange dem Spieler nicht warm ist ({@link Unterkuehlung#warm}).
 * Kolonie-Gebiet, Nether und End regelt das Debuff-Framework.</li>
 * <li>Warme Mahlzeit (Tag {@code warme_mahlzeit}) senkt eine Stufe. Beim Winterherz zaehlt sie fuer Buffen.</li>
 * <li>Iron's Spellbooks (weich, per Reflection): Feuer-Zauber waermen kurz, ab Erfrierung kann ein Zauber verpuffen
 * ({@code SpellPreCastEvent} ist abbrechbar).</li>
 * <li>Pfeile von unterkuehlten Spielern streuen mehr.</li>
 * <li>Feldfruechte (Abschnitt 8): ausserhalb von Kolonien kein Wachstum, im Kolonie-Gebiet {@code koloniewachstumWinter}.
 * Handler mit niedrigster Prioritaet, damit er das Ergebnis von Ecliptic Seasons ueberschreibt.</li>
 * <li>Vorzeichen: Tiere in der Naehe von Spielern ziehen weg.</li>
 * </ul>
 */
public final class EwigerWinter {
    private static final RandomSource RANDOM = RandomSource.create();
    private static Method onCastSchule, schuleId;

    private EwigerWinter() {}

    public static void init() {
        Debuffs.setCondition(DebuffType.UNTERKUEHLUNG, p -> !Unterkuehlung.warm(p));
        Debuffs.setRiseFactor(DebuffType.UNTERKUEHLUNG, Unterkuehlung::anstiegFaktor);
        ironsAnbinden();
    }

    static boolean aktiv(MinecraftServer server) {
        CataclysmData d = CataclysmData.get(server);
        return d.phase == Phase.ACTIVE && d.eventType == EventType.EWIGER_WINTER;
    }

    // ------------------------------------------------------------------ Spieler

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Pre e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (p.isSprinting() && Unterkuehlung.sprintGesperrt(Unterkuehlung.stufe(p))) p.setSprinting(false);
        if (p.tickCount % 20 == 11) sekunde(p);
    }

    /** Eine Sekunde: Wirkung je Stufe, Vorzeichen. */
    public static void sekunde(ServerPlayer p) {
        Unterkuehlung.anwenden(p);
        CataclysmData d = CataclysmData.get(p.server);
        if (d.eventType == EventType.EWIGER_WINTER && d.phase == Phase.WARNING && p.level().dimension() == Level.OVERWORLD && p.tickCount % 200 == 11)
            tiereZiehenWeg(p);
    }

    /** Vorzeichen: Tiere im Umkreis laufen vom Spieler weg (keine gezaehmten, keine angeleinten). */
    static void tiereZiehenWeg(ServerPlayer p) {
        int r = KataklysmenConfig.TIERE_FLIEHEN_RADIUS.get();
        if (r <= 0) return;
        for (Animal a : p.level().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(r))) {
            if (a.isLeashed() || (a instanceof TamableAnimal t && t.isTame()) || a.isVehicle()) continue;
            Vec3 weg = a.position().subtract(p.position()).multiply(1, 0, 1);
            if (weg.lengthSqr() < 1e-3) weg = new Vec3(RANDOM.nextDouble() - 0.5, 0, RANDOM.nextDouble() - 0.5);
            Vec3 ziel = a.position().add(weg.normalize().scale(16));
            a.getNavigation().moveTo(ziel.x, ziel.y, ziel.z, 1.1);
        }
    }

    @SubscribeEvent
    public static void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !e.getItem().is(Unterkuehlung.WARME_MAHLZEIT)) return;
        Unterkuehlung.mahlzeit(p);
        BossFight f = Arena.kampf(p.level());
        if (f != null && f.bossEntity(p.serverLevel()) instanceof WinterherzEntity) f.beitrag(Aufgabe.BUFFEN, p);
    }

    /** Kalte Bisse und Hiebe (Frostwolf, Firnbaer, Frostzauber) treiben die Unterkuehlung im Ewigen Winter hoch. */
    @SubscribeEvent
    public static void onEffekt(MobEffectEvent.Added e) {
        if (e.getEntity() instanceof ServerPlayer p && aktiv(p.server) && e.getEffectInstance() != null
                && e.getEffectInstance().getEffect().is(Unterkuehlung.FROSTBISS)) Unterkuehlung.gebissen(p);
    }

    /** Pfeile unterkuehlter Spieler streuen mehr (Vanilla: Gauss x 0,0075 x Streuung). */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || e.loadedFromDisk() || !(e.getEntity() instanceof AbstractArrow a)) return;
        if (!(a.getOwner() instanceof ServerPlayer p) || a.tickCount > 0) return;
        int st = Unterkuehlung.stufe(p);
        if (st <= 0) return;
        Vec3 v = a.getDeltaMovement();
        double speed = v.length();
        if (speed < 1e-3) return;
        double k = 0.0075 * KataklysmenConfig.BOGEN_STREUUNG_PRO_STUFE.get() * st;
        Vec3 n = v.scale(1 / speed).add(RANDOM.nextGaussian() * k, RANDOM.nextGaussian() * k, RANDOM.nextGaussian() * k);
        a.setDeltaMovement(n.normalize().scale(speed));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        Unterkuehlung.vergessen(e.getEntity().getUUID());
    }

    // ------------------------------------------------------------------ Feldfruechte (Abschnitt 8)

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCropGrow(CropGrowEvent.Pre e) {
        if (!(e.getLevel() instanceof ServerLevel l) || l.dimension() != Level.OVERWORLD || !aktiv(l.getServer())) return;
        e.setResult(wachstum(Colonies.inColony(l, e.getPos()), l.random));
    }

    /** Ergebnis fuer ein Feld im Ewigen Winter: im Kolonie-Gebiet je Tick mit koloniewachstumWinter gewuerfelt, sonst nie. */
    public static CropGrowEvent.Pre.Result wachstum(boolean kolonie, RandomSource r) {
        if (!kolonie) return CropGrowEvent.Pre.Result.DO_NOT_GROW;
        return r.nextDouble() < KataklysmenConfig.KOLONIEWACHSTUM_WINTER.get() ? CropGrowEvent.Pre.Result.DEFAULT : CropGrowEvent.Pre.Result.DO_NOT_GROW;
    }

    // ------------------------------------------------------------------ Iron's Spellbooks (weich)

    @SuppressWarnings("unchecked")
    private static void ironsAnbinden() {
        if (!ModList.get().isLoaded("irons_spellbooks")) return;
        try {
            Class<? extends Event> pre = (Class<? extends Event>) Class.forName("io.redspace.ironsspellbooks.api.events.SpellPreCastEvent");
            Class<? extends Event> onCast = (Class<? extends Event>) Class.forName("io.redspace.ironsspellbooks.api.events.SpellOnCastEvent");
            onCastSchule = onCast.getMethod("getSchoolType");
            schuleId = Class.forName("io.redspace.ironsspellbooks.api.spells.SchoolType").getMethod("getId");
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, (Class<Event>) pre, EwigerWinter::vorZauber);
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, (Class<Event>) onCast, EwigerWinter::beimZauber);
            Kataklysmen.LOGGER.info("Kataklysmen: Iron's Spellbooks angebunden (Verpuffen, Feuer-Zauber waermen).");
        } catch (Throwable t) {
            Kataklysmen.LOGGER.warn("Iron's Spellbooks gefunden, aber die Zauber-Events passen nicht ({}). Verpuffen und Feuer-Waerme abgeschaltet.", t.toString());
        }
    }

    /** Ab Erfrierung kann ein Zauber verpuffen. */
    private static void vorZauber(Event e) {
        if (!(e instanceof PlayerEvent pe) || !(pe.getEntity() instanceof ServerPlayer p) || !(e instanceof ICancellableEvent c)) return;
        if (Unterkuehlung.stufe(p) < KataklysmenConfig.ZAUBER_VERPUFFEN_AB.get()) return;
        if (RANDOM.nextDouble() >= KataklysmenConfig.ZAUBER_VERPUFFEN_CHANCE.get()) return;
        c.setCanceled(true);
        p.displayClientMessage(Component.translatable("kataklysmen.winter.verpufft"), true);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6f, 1.4f);
    }

    /** Feuer-Zauber waermen kurz. */
    private static void beimZauber(Event e) {
        if (!(e instanceof PlayerEvent pe) || !(pe.getEntity() instanceof ServerPlayer p)) return;
        try {
            Object id = schuleId.invoke(onCastSchule.invoke(e));
            if (id != null && id.toString().equals("irons_spellbooks:fire")) Unterkuehlung.waermen(p, KataklysmenConfig.FEUERZAUBER_WAERME_SEK.get());
        } catch (Throwable ignored) {
            // Schule nicht lesbar: keine Waerme
        }
    }

    /** Fuer GameTests: liegt ein Block im Kolonie-Gebiet (ohne MineColonies nie)? */
    public static boolean kolonie(ServerLevel l, BlockPos pos) {
        return Colonies.inColony(l, pos);
    }
}
