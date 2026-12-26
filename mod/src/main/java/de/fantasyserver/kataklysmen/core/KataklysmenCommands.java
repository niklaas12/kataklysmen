package de.fantasyserver.kataklysmen.core;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.KampfBericht;
import de.fantasyserver.kataklysmen.season.SeasonBridge;
import de.fantasyserver.kataklysmen.weather.WeatherControl;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Arrays;

/**
 * Admin-Befehle (OP, Abschnitt 2): status, start &lt;event&gt;, stop, omen &lt;event&gt;, phase &lt;zustand&gt;, zum Ansehen
 * der Kaempfe arena (ohne Weg zum Riss), boss &lt;prozent&gt; (Leben setzen, 0 = besiegt) und bericht (letzter Kampf).
 * Ausgaben sind Admin-Werkzeug und daher schlicht deutsch ohne Sprachdatei.
 */
public final class KataklysmenCommands {
    private static final DynamicCommandExceptionType UNKNOWN = new DynamicCommandExceptionType(o -> Component.literal("Unbekannt: " + o));

    private KataklysmenCommands() {}

    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("kataklysmen").requires(s -> s.hasPermission(2))
                .then(Commands.literal("status").executes(KataklysmenCommands::status))
                .then(Commands.literal("start").then(Commands.argument("event", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(EventType.values()).map(EventType::id), b))
                        .executes(KataklysmenCommands::start)))
                .then(Commands.literal("stop").executes(KataklysmenCommands::stop))
                .then(Commands.literal("puls")
                        .then(Commands.literal("sturm").executes(c -> puls(c, "sturm")))
                        .then(Commands.literal("ruhe").executes(c -> puls(c, "ruhe")))
                        .then(Commands.literal("plan").executes(c -> puls(c, "plan"))))
                .then(Commands.literal("arena").executes(KataklysmenCommands::arena))
                .then(Commands.literal("boss").then(Commands.argument("prozent", IntegerArgumentType.integer(0, 100))
                        .executes(KataklysmenCommands::boss)))
                .then(Commands.literal("bericht").executes(KataklysmenCommands::bericht))
                .then(Commands.literal("omen").then(Commands.argument("event", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(EventType.values()).map(EventType::id), b))
                        .executes(KataklysmenCommands::omen)))
                .then(Commands.literal("phase").then(Commands.argument("zustand", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Phase.values()).map(Phase::id), b))
                        .executes(KataklysmenCommands::phase))));
    }

    private static EventType event(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        String id = StringArgumentType.getString(c, "event");
        EventType t = EventType.byId(id);
        if (t == null) throw UNKNOWN.create(id);
        return t;
    }

    private static void say(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), true);
    }

    private static int status(CommandContext<CommandSourceStack> c) {
        MinecraftServer server = c.getSource().getServer();
        CataclysmData d = CataclysmManager.data(server);
        ServerLevel ow = server.overworld();
        int day = SeasonBridge.day(ow);
        int termLen = SeasonBridge.termLength(ow);
        int seasonLen = termLen * SeasonBridge.TERMS_PER_SEASON;
        StringBuilder b = new StringBuilder("§6Kataklysmen§r\n");
        b.append("Zustand: §e").append(d.phase.id()).append("§r, Event: §e").append(d.eventType == null ? "-" : d.eventType.id()).append("§r\n");
        switch (d.phase) {
            case COOLDOWN -> b.append("Zufallszeit: ").append(hours(d.cooldownLeft)).append(" Online-Stunden\n");
            case ARMED -> b.append("Scharf: ").append(d.forcedType == null ? "Wurf am Fensterbeginn" : d.forcedType.id())
                    .append(d.armedByOmen ? " (Omen)" : "").append("\n");
            case WARNING -> b.append("Vorzeichen bis Tag ").append(d.windowEndDay)
                    .append(d.warningOverrideLeft >= 0 ? " (per Befehl: noch " + d.warningOverrideLeft / 20 + " s)"
                            : ", mindestens noch " + hours(Math.max(0, CataclysmManager.vorzeichenMindestens() - d.phaseTicks)) + " Online-Stunden").append("\n");
            case ACTIVE -> b.append("Laufzeit: ").append(hours(d.runtime)).append(" / ").append(hours(CataclysmManager.maxDuration()))
                    .append(" h, Hinweis ").append(String.format("%.2f", CataclysmManager.hintStrength(d))).append("\n");
            case FADING -> b.append("Nachwirkung: ").append(d.phaseTicks / 20).append(" / ").append(KataklysmenConfig.NACHWIRKUNG_SEKUNDEN.get()).append(" s\n");
        }
        b.append("Omen vorgemerkt: ").append(d.omen == null ? "-" : d.omen.id()).append("\n");
        b.append("Kalender: Tag ").append(day).append(", Term ").append(SeasonBridge.termName(ow))
                .append(", Jahreszeit ").append(SeasonBridge.seasonOf(day, seasonLen))
                .append(SeasonBridge.inWindow(day, termLen) ? " (Vorzeichen-Fenster)" : "")
                .append(", festgehalten: ").append(d.isHolding() ? "Tag " + d.holdDay : "nein")
                .append(SeasonBridge.holdAvailable() ? "" : " §c[Festhalten abgeschaltet: " + SeasonBridge.problem() + "]§r").append("\n");
        b.append("Wetter: Soll ").append(CataclysmManager.sollWetter(d)).append(", Ist ")
                .append(ow.isThundering() ? "Gewitter" : ow.isRaining() ? "Regen" : "klar")
                .append(", uebernommen: ").append(d.weatherTaken ? "ja" : "nein")
                .append(", Puls: ").append(d.phase == Phase.ACTIVE ? (d.pulseStorm ? "Sturm" : "Ruhe") + " noch " + d.pulseLeft / 20 + " s" : "-")
                .append(WeatherControl.available() ? "" : " §c[Wettersteuerung abgeschaltet: " + WeatherControl.problem() + "]§r").append("\n");
        b.append("Bruch: ").append(d.riss == null ? (d.rissPending ? "wird gewuerfelt" : "-")
                : d.riss.getX() + " " + (d.riss.getY() == Integer.MIN_VALUE ? "?" : d.riss.getY()) + " " + d.riss.getZ()).append("\n");
        BossFight f = Arena.kampf();
        b.append("Arena: Slotzaehler ").append(d.slotCounter).append(", aktiver Slot ").append(d.activeSlot < 0 ? "-" : d.activeSlot);
        if (f != null) b.append(", N = ").append(f.n()).append(", Stufe ").append(f.hoechsteStufe())
                .append(f.istBesiegt() ? ", Boss besiegt" : f.wach() ? ", Boss wach" : ", Boss schlaeft");
        String text = b.toString();
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static String hours(long ticks) {
        return String.format("%.1f", ticks / 72000.0);
    }

    private static int start(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        EventType t = event(c);
        MinecraftServer server = c.getSource().getServer();
        CataclysmData d = CataclysmManager.data(server);
        if (d.phase == Phase.ACTIVE) CataclysmManager.fade(server, d, false);
        ServerLevel ow = server.overworld();
        int day = SeasonBridge.day(ow);
        d.omen = null;
        CataclysmManager.startWarning(server, d, t, SeasonBridge.lastDayOfSeason(day, SeasonBridge.seasonLength(ow)),
                KataklysmenConfig.START_VORZEICHEN_SEKUNDEN.get() * 20L);
        say(c, "Kataklysmus " + t.id() + " gestartet (Vorzeichen " + KataklysmenConfig.START_VORZEICHEN_SEKUNDEN.get() + " s).");
        return 1;
    }

    private static int stop(CommandContext<CommandSourceStack> c) {
        MinecraftServer server = c.getSource().getServer();
        CataclysmData d = CataclysmManager.data(server);
        if (d.phase == Phase.ACTIVE) {
            CataclysmManager.fade(server, d, false);
            say(c, "Kataklysmus beendet, Nachwirkung laeuft.");
        } else {
            CataclysmManager.toCooldown(server, d);
            d.omen = null;
            say(c, "Zurueck in den Cooldown.");
        }
        return 1;
    }

    /** Zum Ansehen: Sturm oder Ruhe fuer zehn Minuten erzwingen, "plan" kehrt zum Pulsplan zurueck. */
    private static int puls(CommandContext<CommandSourceStack> c, String was) {
        CataclysmData d = CataclysmManager.data(c.getSource().getServer());
        if (d.phase != Phase.ACTIVE) {
            c.getSource().sendFailure(Component.literal("Pulsphasen gibt es nur im Ausbruch (Zustand active)."));
            return 0;
        }
        boolean plan = was.equals("plan");
        d.pulsBefehlSturm = was.equals("sturm");
        d.pulsBefehlBis = plan ? -1 : d.runtime + 12000;
        CataclysmManager.pulsNeu(c.getSource().getServer());
        say(c, plan ? "Pulsphasen laufen wieder nach Plan." : "Pulsphase " + was + " fuer 10 Minuten.");
        return 1;
    }

    private static int arena(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (CataclysmManager.data(p.server).phase != Phase.ACTIVE) {
            c.getSource().sendFailure(Component.literal("Die Arena steht nur im Ausbruch offen (Zustand active)."));
            return 0;
        }
        Arena.enter(p);
        return 1;
    }

    /** Leben des Bosses in Prozent setzen, um Phasenwechsel und Tod anzusehen. Ein schlafender Boss erwacht zuerst. */
    private static int boss(CommandContext<CommandSourceStack> c) {
        BossFight f = Arena.kampf();
        ServerLevel arena = c.getSource().getServer().getLevel(Arena.DIMENSION);
        if (f != null && arena != null && !f.istBesiegt()) f.gong(arena);
        LivingEntity b = f == null || arena == null || f.istBesiegt() ? null : f.bossEntity(arena);
        if (b == null) {
            c.getSource().sendFailure(Component.literal("Kein Boss da. Erst /kataklysmen arena."));
            return 0;
        }
        int prozent = IntegerArgumentType.getInteger(c, "prozent");
        if (prozent == 0) b.kill();
        else b.setHealth(b.getMaxHealth() * prozent / 100f);
        say(c, "Boss bei " + prozent + " %.");
        return 1;
    }

    private static int bericht(CommandContext<CommandSourceStack> c) {
        String b = KampfBericht.letzter();
        c.getSource().sendSuccess(() -> Component.literal(b == null ? "Seit dem Serverstart endete noch kein Kampf." : b.stripTrailing()), false);
        return b == null ? 0 : 1;
    }

    private static int omen(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        EventType t = event(c);
        CataclysmManager.OmenResult r = CataclysmManager.useOmen(c.getSource().getServer(), t);
        say(c, switch (r) {
            case BELEGT -> "Ein Unheil steht bereits am Horizont.";
            case SCHARF -> "Omen " + t.id() + ": scharf.";
            case VORGEMERKT -> "Omen " + t.id() + ": vorgemerkt bis zu seiner Jahreszeit.";
        });
        return 1;
    }

    private static int phase(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        String id = StringArgumentType.getString(c, "zustand");
        Phase p = Phase.byId(id);
        if (p == null) throw UNKNOWN.create(id);
        MinecraftServer server = c.getSource().getServer();
        CataclysmData d = CataclysmManager.data(server);
        ServerLevel ow = server.overworld();
        int day = SeasonBridge.day(ow);
        switch (p) {
            case COOLDOWN -> CataclysmManager.toCooldown(server, d);
            case ARMED -> {
                if (d.phase == Phase.ACTIVE) CataclysmManager.fade(server, d, false);
                CataclysmManager.arm(server, d, null, false);
                d.armedInWindow = false; // ein laufendes Fenster zaehlt sofort (zum Testen)
            }
            case WARNING -> {
                EventType t = d.eventType != null ? d.eventType : EventType.forSeason(SeasonBridge.currentSeason(ow));
                if (t == null) t = EventType.EWIGE_NACHT;
                CataclysmManager.startWarning(server, d, t, SeasonBridge.lastDayOfSeason(day, SeasonBridge.seasonLength(ow)), -1);
            }
            case ACTIVE -> {
                if (d.eventType == null) {
                    EventType t = EventType.forSeason(SeasonBridge.currentSeason(ow));
                    d.eventType = t == null ? EventType.EWIGE_NACHT : t;
                }
                CataclysmManager.activate(server, d);
            }
            case FADING -> CataclysmManager.fade(server, d, false);
        }
        CataclysmManager.requestSync();
        say(c, "Zustand: " + d.phase.id());
        return 1;
    }
}
