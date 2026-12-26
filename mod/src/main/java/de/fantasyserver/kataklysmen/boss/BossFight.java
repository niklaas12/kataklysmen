package de.fantasyserver.kataklysmen.boss;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.arena.ArenaLayout;
import de.fantasyserver.kataklysmen.compat.Weltstufe;
import de.fantasyserver.kataklysmen.core.EventType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/**
 * Ein Kampf in einem Arena-Slot (Abschnitt 6 und 16). Lebt nur im Arbeitsspeicher: Nach einem Neustart ist die
 * Arena geloescht und der Kampf beginnt neu.
 * <ul>
 * <li>N = Zahl der verschiedenen Spieler, die die Arena seit Kampfbeginn betreten haben (UUID). Tod, Verlassen und
 * Logout senken N nicht. Zuschauer, Beschwoerungen und Tiere zaehlen nicht.</li>
 * <li>Der Boss erwacht {@code bossErwachenSekunden} nach dem ersten Spieler oder frueher per Gong.</li>
 * <li>Aufgaben laufen ueber {@link #oeffne}. Das Ziel von Blocken und Buffen rotiert.</li>
 * </ul>
 * Die Bosse selbst (Modelle, Phasen, Angriffe) kommen mit M2 bis M6 und melden sich ueber {@link #SPAWNER} an.
 */
public final class BossFight {
    /** Erzeugt den Boss eines Events in der Arena. Bis ein Boss gebaut ist, gibt es keinen Eintrag. */
    public static final Map<EventType, BiFunction<ServerLevel, BossFight, @Nullable LivingEntity>> SPAWNER = new EnumMap<>(EventType.class);

    public final int slot;
    public final EventType type;
    public final BlockPos origin;
    /** Aufbau der Arena (Platzhalter oder Vorlage): Spawn, Inseln, Effektzonen. */
    public final ArenaLayout layout;
    private final Set<UUID> teilnehmer = new LinkedHashSet<>();
    private final List<AufgabeFenster> fenster = new ArrayList<>();
    /** Boss und seine Teil-Entities (Saeulen, Arme usw.). */
    private final Set<UUID> bossTeile = new HashSet<>();
    @Nullable private UUID boss;
    @Nullable private UUID letztesZiel;
    private long ticks;
    private long ersterSpieler = -1;
    private boolean wach;
    /** Zeitpunkt des Siegs in Kampf-Ticks, -1 = noch nicht besiegt. */
    private long siegAb = -1;
    /** Nach dem Sieg: Der Riss nach draussen steht. */
    public boolean ausgangOffen;
    @Nullable private KampfBericht bericht;
    /** Hoechste Weltstufe unter den Teilnehmern, sinkt nicht. */
    private int stufe;

    public BossFight(int slot, EventType type, BlockPos origin) {
        this(slot, type, origin, ArenaLayout.STANDARD);
    }

    public BossFight(int slot, EventType type, BlockPos origin, ArenaLayout layout) {
        this.slot = slot;
        this.type = type;
        this.origin = origin;
        this.layout = layout;
    }

    public long now() {
        return ticks;
    }

    // ------------------------------------------------------------------ Teilnehmer (16.1)

    public void betritt(ServerPlayer p) {
        if (p.isSpectator() || istBesiegt()) return;
        if (teilnehmer.add(p.getUUID())) {
            if (ersterSpieler < 0) ersterSpieler = ticks;
            stufe = Math.max(stufe, Weltstufe.von(p));
            Kataklysmen.LOGGER.info("Kataklysmen: {} nimmt am Kampf in Slot {} teil, N = {}, Weltstufe {}", p.getGameProfile().getName(), slot, n(), Weltstufe.name(stufe));
            staerkeGeaendert(p.serverLevel());
        }
    }

    public int n() {
        return teilnehmer.size();
    }

    public Set<UUID> teilnehmer() {
        return teilnehmer;
    }

    public int hoechsteStufe() {
        return Skalierung.hoechsteStufe(n());
    }

    /** Weltstufe des Kampfes: 0 Haven bis 4 Pinnacle (Apotheosis), die hoechste unter den Teilnehmern. */
    public int weltstufe() {
        return stufe;
    }

    /** Fuer GameTests und Vorschau: ein Kampf auf dieser Weltstufe. */
    public void setWeltstufe(ServerLevel level, int stufe) {
        this.stufe = stufe;
        staerkeGeaendert(level);
    }

    /** Das Leben bleibt bei steigendem N oder steigender Weltstufe prozentual gleich, der absolute Wert steigt (16.1). */
    private void staerkeGeaendert(ServerLevel level) {
        LivingEntity b = bossEntity(level);
        if (b instanceof KataklysmusBoss kb) kb.skaliere(n(), stufe);
    }

    // ------------------------------------------------------------------ Ablauf

    public void tick(ServerLevel arena) {
        ticks++;
        if (!wach && ersterSpieler >= 0 && ticks - ersterSpieler >= KataklysmenConfig.BOSS_ERWACHEN_SEKUNDEN.get() * 20L) erwache(arena);
        for (Iterator<AufgabeFenster> it = fenster.iterator(); it.hasNext(); ) {
            AufgabeFenster f = it.next();
            if (!f.beendet() && ticks >= f.ende) f.ablauf();
            if (f.beendet()) it.remove();
        }
    }

    /** Gong in der Arena: Der Boss erwacht sofort. */
    public void gong(ServerLevel arena) {
        if (!wach && ersterSpieler >= 0) erwache(arena);
    }

    public boolean wach() {
        return wach;
    }

    private void erwache(ServerLevel arena) {
        wach = true;
        BiFunction<ServerLevel, BossFight, LivingEntity> s = SPAWNER.get(type);
        LivingEntity b = s == null ? null : s.apply(arena, this);
        if (b != null) {
            boss = b.getUUID();
            bossTeile.add(boss);
            bericht = new KampfBericht(this);
            if (b instanceof KataklysmusBoss kb) kb.skaliere(n(), stufe);
        } else {
            for (ServerPlayer p : Arena.spielerImSlot(arena, this))
                p.sendSystemMessage(Component.translatable("kataklysmen.arena.boss_platzhalter", Component.translatable(type.translationKey()))
                        .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        Kataklysmen.LOGGER.info("Kataklysmen: Boss in Slot {} erwacht (N = {}, Stufe {}, Weltstufe {})", slot, n(), hoechsteStufe(), Weltstufe.name(stufe));
    }

    public void registriereTeil(Entity e) {
        bossTeile.add(e.getUUID());
    }

    public boolean istBoss(@Nullable Entity e) {
        return e != null && bossTeile.contains(e.getUUID());
    }

    @Nullable
    public LivingEntity bossEntity(ServerLevel level) {
        if (boss == null) return null;
        return level.getEntity(boss) instanceof LivingEntity l ? l : null;
    }

    /** Der Boss ist besiegt. Die Arena bleibt danach noch offen ({@link Arena#nachlauf}). */
    public void besiegt() {
        if (siegAb < 0) siegAb = ticks;
    }

    /** Ticks seit dem Sieg, -1 = noch nicht besiegt. */
    public long seitSieg() {
        return siegAb < 0 ? -1 : ticks - siegAb;
    }

    /** Protokoll des Kampfes, null solange der Boss schlaeft. */
    @Nullable
    public KampfBericht bericht() {
        return bericht;
    }

    /** Schliesst das Protokoll ab (nur der erste Aufruf zaehlt). */
    public void berichten(@Nullable ServerLevel arena, KampfBericht.Ausgang ausgang) {
        if (bericht == null) return;
        LivingEntity b = arena == null ? null : bossEntity(arena);
        double leben = b == null ? 0 : b.getMaxHealth(), faktor = b instanceof KataklysmusBoss kb ? kb.lebenFaktor() : 1;
        bericht.abschliessen(ausgang, leben, faktor, leben <= 0 ? 0 : b.getHealth() / leben);
    }

    /** Kampf vorbei (Sieg, Zuruecksetzen, Event-Ende): Boss und Teile verschwinden. */
    public void beenden(@Nullable ServerLevel arena) {
        berichten(arena, KampfBericht.Ausgang.ABGEBROCHEN);
        if (arena != null) {
            for (UUID id : bossTeile) {
                Entity e = arena.getEntity(id);
                if (e != null) e.discard();
            }
        }
        bossTeile.clear();
        fenster.clear();
    }

    public boolean istBesiegt() {
        return siegAb >= 0;
    }

    // ------------------------------------------------------------------ Aufgaben (16.3)

    /**
     * Oeffnet ein Aufgaben-Fenster. {@code verzoegerung} = Versatz in einem Koop-Angriff (gestaffelt).
     * Blocken und Buffen bekommen ein rotierendes Ziel unter den lebenden Spielern.
     */
    public AufgabeFenster oeffne(ServerLevel arena, Aufgabe a, int stufe, int verzoegerung, int benoetigt,
                                 @Nullable Consumer<AufgabeFenster> beiErfolg, @Nullable Consumer<AufgabeFenster> beiMisserfolg) {
        return oeffne(arena, a, stufe, verzoegerung, benoetigt, null, beiErfolg, beiMisserfolg);
    }

    /** Wie oben, mit vorgegebenem Ziel (z. B. Blitzlanze und Ladung auf denselben Spieler). null = rotieren. */
    public AufgabeFenster oeffne(ServerLevel arena, Aufgabe a, int stufe, int verzoegerung, int benoetigt, @Nullable UUID zielVorgabe,
                                 @Nullable Consumer<AufgabeFenster> beiErfolg, @Nullable Consumer<AufgabeFenster> beiMisserfolg) {
        UUID ziel = !a.hasTarget() ? null : zielVorgabe != null ? zielVorgabe : waehleZiel(arena);
        long start = ticks + Math.max(0, verzoegerung);
        AufgabeFenster f = new AufgabeFenster(a, stufe, ziel, start, start + Skalierung.fensterTicks(a), benoetigt, beiErfolg, beiMisserfolg);
        fenster.add(f);
        return f;
    }

    /**
     * Koop-Angriff der Stufe k: k verschiedene Aufgaben gestaffelt, nahezu gleichzeitig. Gilt erst ab der naechsten
     * Angriffsauswahl, nie mitten in einem Angriff (das stellt der Boss sicher, indem er hier nur bei der Auswahl aufruft).
     */
    public List<AufgabeFenster> koopAngriff(ServerLevel arena, int stufe, List<Aufgabe> aufgaben, int benoetigt,
                                            @Nullable Consumer<AufgabeFenster> beiErfolg, @Nullable Consumer<AufgabeFenster> beiMisserfolg) {
        int versatz = KataklysmenConfig.aufgabeVersatzTicks(stufe);
        List<AufgabeFenster> out = new ArrayList<>();
        for (int i = 0; i < aufgaben.size(); i++)
            out.add(oeffne(arena, aufgaben.get(i), stufe, i * versatz, benoetigt, beiErfolg, beiMisserfolg));
        return out;
    }

    /** Ziel rotiert: derselbe Spieler nicht zweimal hintereinander, solange mehrere leben. */
    @Nullable
    private UUID waehleZiel(ServerLevel arena) {
        List<ServerPlayer> lebende = Arena.spielerImSlot(arena, this);
        if (lebende.isEmpty()) return null;
        List<ServerPlayer> wahl = new ArrayList<>(lebende);
        if (wahl.size() > 1 && letztesZiel != null) wahl.removeIf(p -> p.getUUID().equals(letztesZiel));
        ServerPlayer p = wahl.get(RandomSource.create().nextInt(wahl.size()));
        letztesZiel = p.getUUID();
        return letztesZiel;
    }

    /** Ein Spieler hat etwas getan, das zur Aufgabe passt: zaehlt fuer das erste offene passende Fenster. */
    public boolean beitrag(Aufgabe a, ServerPlayer p) {
        for (AufgabeFenster f : fenster) {
            if (f.aufgabe != a || !f.offen(ticks)) continue;
            if (f.ziel != null && !f.ziel.equals(p.getUUID())) continue;
            f.beitrag();
            return true;
        }
        return false;
    }

    /** Alle noch nicht beendeten Fenster, auch gestaffelte, die noch nicht offen sind. */
    public List<AufgabeFenster> alleFenster() {
        return List.copyOf(fenster);
    }

    public List<AufgabeFenster> offeneFenster() {
        List<AufgabeFenster> out = new ArrayList<>();
        for (AufgabeFenster f : fenster) if (f.offen(ticks)) out.add(f);
        return out;
    }
}
