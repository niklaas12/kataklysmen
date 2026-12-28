package de.fantasyserver.kataklysmen.arena;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.KampfBericht;
import de.fantasyserver.kataklysmen.compat.Colonies;
import de.fantasyserver.kataklysmen.core.CataclysmData;
import de.fantasyserver.kataklysmen.core.CataclysmManager;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.core.Phase;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Arena-Dimension und Riss (Abschnitt 6).
 * <ul>
 * <li>Dimension {@code kataklysmen:riss} kommt per Datapack (leer, ohne Wetter, ohne Spawns, feste Tageszeit).</li>
 * <li>Der Riss ist eine nicht gespeicherte Entity; die Position steht in {@link CataclysmData}, die Entity wird
 * beim Laden des Chunks neu erzeugt. Es entstehen keine Bloecke in der Oberwelt.</li>
 * <li>Jeder Versuch baut die Arena an einem neuen Slot (x = n * arenaSlotAbstand). Alte Slots sind "tot".</li>
 * <li>Die Arenen kommen nie auf die Platte (mixin/ArenaSpeicherMixin): Solange gekaempft wird, bleibt der ganze Slot geladen,
 * danach vergisst ihn das Spiel. Den Ordner der Dimension mit den Daten anderer Mods loescht der Mod beim Start und beim Beenden.</li>
 * </ul>
 */
public final class Arena {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, Kataklysmen.id("riss"));
    private static final RandomSource RANDOM = RandomSource.create();
    /** Radius um den Slot, in dem Spieler zum Kampf zaehlen. */
    private static final int SLOT_RADIUS = 256;

    @Nullable private static UUID rissEntity;
    @Nullable private static BossFight kampf;
    /** Nur fuer GameTests: ein Kampf ausserhalb der Arena-Dimension (Testwelt), sonst null. */
    @Nullable public static BossFight testKampf;

    /** Haelt die ganze Arena geladen, solange gekaempft wird: Von der Platte kaeme nichts zurueck. */
    private static final TicketType<BlockPos> TICKET = TicketType.create("kataklysmen_arena", Vec3i::compareTo);
    @Nullable private static BlockPos gehalten;
    private static int gehaltenWeit;

    private static void halten(ServerLevel arena, BlockPos o, int weit) {
        loslassen(arena);
        gehalten = o;
        gehaltenWeit = weit;
        arena.getChunkSource().addRegionTicket(TICKET, new ChunkPos(o), weit, o);
    }

    private static void loslassen(@Nullable ServerLevel arena) {
        if (gehalten != null && arena != null) arena.getChunkSource().removeRegionTicket(TICKET, new ChunkPos(gehalten), gehaltenWeit, gehalten);
        gehalten = null;
    }

    private Arena() {}

    @Nullable
    public static BossFight kampf() {
        return kampf;
    }

    /** Der laufende Kampf, wenn {@code level} die Arena-Dimension ist. */
    @Nullable
    public static BossFight kampf(Level level) {
        if (level.dimension() == DIMENSION) return kampf;
        return testKampf;
    }

    public static BlockPos slotOrigin(int slot) {
        return new BlockPos(slot * KataklysmenConfig.ARENA_SLOT_ABSTAND.get(), KataklysmenConfig.ARENA_HOEHE.get(), 0);
    }

    /** Liegt die Stelle hoechstens {@code r} Bloecke (waagerecht) neben der Mitte irgendeines Arenaplatzes? */
    public static boolean aufKampfplatz(BlockPos p, double r) {
        int a = KataklysmenConfig.ARENA_SLOT_ABSTAND.get();
        double dx = Math.floorMod(p.getX() + a / 2, a) - a / 2, dz = p.getZ();
        return dx * dx + dz * dz <= r * r;
    }

    // ------------------------------------------------------------------ Aufraeumen beim Start

    /** Vor dem Laden der Welten: Ordner der Riss-Dimension loeschen (Regionen, Entities, POI, DH-Daten). */
    public static void deleteDimensionFolder(MinecraftServer server) {
        Path root = server.getWorldPath(LevelResource.ROOT);
        Path dir = root.resolve("dimensions").resolve(DIMENSION.location().getNamespace()).resolve(DIMENSION.location().getPath());
        if (!Files.exists(dir)) return;
        try (Stream<Path> s = Files.walk(dir)) {
            s.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException e) {
                    Kataklysmen.LOGGER.warn("Riss-Dimension: {} nicht loeschbar ({})", p, e.toString());
                }
            });
            Kataklysmen.LOGGER.info("Riss-Dimension geloescht: {}", dir);
        } catch (IOException e) {
            Kataklysmen.LOGGER.error("Riss-Dimension konnte nicht geloescht werden: {}", e.toString());
        }
        rissEntity = null;
        kampf = null;
        gehalten = null;
    }

    // ------------------------------------------------------------------ Riss in der Oberwelt

    /**
     * Wuerfelt die Riss-Position: hoechstens rissAbstandMax um einen zufaelligen Spieler in der Oberwelt (sonst um
     * den Welt-Spawn), weit genug von jeder Kolonie, kein Ozean und kein Fluss (Biom-Abfrage ohne Chunk-Generierung).
     * Ist niemand online, wird das nachgeholt, sobald der erste Spieler da ist. Die Hoehe kommt beim Laden des Chunks.
     */
    public static void rollRiss(MinecraftServer server, CataclysmData d) {
        removeRissEntity(server);
        d.riss = null;
        if (server.getPlayerCount() == 0) {
            d.rissPending = true;
            d.setDirty();
            return;
        }
        ServerLevel ow = server.overworld();
        List<ServerPlayer> there = new ArrayList<>();
        for (ServerPlayer p : ow.players()) if (!p.isSpectator()) there.add(p);
        BlockPos center = there.isEmpty() ? ow.getSharedSpawnPos() : there.get(RANDOM.nextInt(there.size())).blockPosition();
        int max = KataklysmenConfig.RISS_ABSTAND_MAX.get();
        int minColony = KataklysmenConfig.RISS_ABSTAND_ZU_KOLONIE.get();
        var biomes = ow.getChunkSource().getGenerator().getBiomeSource();
        var sampler = ow.getChunkSource().randomState().sampler();
        for (int i = 0; i < 200; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2;
            double r = Math.sqrt(RANDOM.nextDouble()) * max;
            int x = center.getX() + Mth.floor(Math.cos(a) * r);
            int z = center.getZ() + Mth.floor(Math.sin(a) * r);
            BlockPos pos = new BlockPos(x, ow.getSeaLevel(), z);
            if (!ow.getWorldBorder().isWithinBounds(pos)) continue;
            if (!Colonies.farFromAll(Level.OVERWORLD, pos, minColony)) continue;
            Holder<Biome> b = biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(ow.getSeaLevel()), QuartPos.fromBlock(z), sampler);
            if (b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_DEEP_OCEAN) || b.is(BiomeTags.IS_RIVER)) continue;
            d.riss = new BlockPos(x, Integer.MIN_VALUE, z);
            d.rissPending = false;
            d.setDirty();
            Kataklysmen.LOGGER.info("Kataklysmen: Riss bei {} {} gewuerfelt", x, z);
            return;
        }
        d.rissPending = true;
        d.setDirty();
        Kataklysmen.LOGGER.warn("Kataklysmen: kein passender Ort fuer den Riss gefunden, neuer Versuch folgt.");
    }

    /** Laeuft jede Sekunde im Zustand ACTIVE mit Spielern online. */
    public static void tick(MinecraftServer server, CataclysmData d) {
        if (d.rissPending || d.riss == null) rollRiss(server, d);
        maintainRissEntity(server, d);
        ServerLevel arena = server.getLevel(DIMENSION);
        // Einen Sieg behandelt fightTick: Er zaehlt auch, wenn der letzte Spieler im selben Moment faellt wie der Boss.
        if (kampf != null && arena != null && !kampf.istBesiegt() && kampf.n() > 0 && spielerImSlot(arena, kampf).isEmpty()) {
            // Kampf ohne Sieg: alle tot oder draussen. Slot verwerfen, Teilnehmer leeren, Riss bleibt.
            Kataklysmen.LOGGER.info("Kataklysmen: Kampf in Slot {} ohne Sieg zurueckgesetzt", kampf.slot);
            kampf.berichten(arena, KampfBericht.Ausgang.ALLE_TOT);
            kampf.beenden(arena);
            kampf = null;
            loslassen(arena);
            d.activeSlot = -1;
            d.setDirty();
        }
    }

    /** Jeden Tick: Kampf (Erwachen, Aufgaben-Fenster) und Effektzonen, nach dem Sieg der Nachlauf. */
    public static void fightTick(MinecraftServer server) {
        if (kampf == null) return;
        ServerLevel arena = server.getLevel(DIMENSION);
        if (arena == null) return;
        kampf.tick(arena);
        if (kampf.istBesiegt()) nachlauf(server, arena);
        if (kampf != null) kampf.layout.tick(arena, kampf);
    }

    // ------------------------------------------------------------------ Nach dem Sieg

    /** So viele Bloecke unter dem Ursprung gilt ein Spieler nach dem Sieg als abgestuerzt und wird zurueckgeholt. */
    private static final int ABSTURZ = 12;
    /** So viele Ticks vor dem Schliessen kommt eine letzte Meldung. */
    private static final int LETZTE_MELDUNG = 200;

    /** Sieg: Der Eingang in der Oberwelt verschwindet, die Arena bleibt noch offen ({@link #nachlauf}). */
    public static void sieg(MinecraftServer server, CataclysmData d) {
        ServerLevel arena = server.getLevel(DIMENSION);
        if (arena == null || kampf == null) {
            end(server, d);
            return;
        }
        rissWeg(server, d);
        for (ServerPlayer p : spielerImSlot(arena, kampf)) {
            p.clearFire();
            p.setTicksFrozen(0);
            // Wer noch im Dunkeln steht oder festhaengt, soll den Boss zerfallen sehen
            for (var e : List.of(MobEffects.DARKNESS, ModRegistry.EINGEFROREN, ModRegistry.FESTGEHALTEN)) p.removeEffect(e);
        }
    }

    /**
     * Nach dem Sieg bleibt die Arena noch {@code arenaNachlaufSekunden} offen, ohne Schaden
     * ({@link de.fantasyserver.kataklysmen.boss.Kampfregeln}). Sobald der Boss zerfallen ist, fuehrt am Eintrittspunkt
     * ein Riss nach draussen. Sind alle weg oder ist die Zeit um, schliesst sie sich.
     */
    private static void nachlauf(MinecraftServer server, ServerLevel arena) {
        CataclysmData d = CataclysmData.get(server);
        if (d.phase == Phase.ACTIVE) CataclysmManager.fade(server, d, true);
        BossFight f = kampf;
        if (f == null) return;
        long offen = KataklysmenConfig.ARENA_NACHLAUF_SEKUNDEN.get() * 20L;
        long t = f.seitSieg() - Math.round(KataklysmenConfig.STERBEN_SEK.get() * 20);
        if (t >= offen || arena.players().isEmpty()) {
            end(server, d);
            return;
        }
        if (t >= 0 && !f.ausgangOffen) ausgangOeffnen(arena, f, (offen - t) / 20);
        if (t == offen - LETZTE_MELDUNG && offen >= 2 * LETZTE_MELDUNG) melde(arena, f, "kataklysmen.arena.schliesst", LETZTE_MELDUNG / 20);
        for (ServerPlayer p : spielerImSlot(arena, f)) {
            if (p.getY() >= f.origin.getY() - ABSTURZ) continue;
            BlockPos s = f.layout.spawn(f.origin);
            p.teleportTo(arena, s.getX() + 0.5, s.getY(), s.getZ() + 0.5, p.getYRot(), p.getXRot());
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance = 0;
            p.hurtMarked = true;
        }
    }

    private static void ausgangOeffnen(ServerLevel arena, BossFight f, long sekunden) {
        f.ausgangOffen = true;
        RissEntity r = ModRegistry.RISS_EINGANG.get().create(arena);
        if (r == null) return;
        BlockPos s = f.layout.spawn(f.origin);
        r.moveTo(s.getX() + 0.5, s.getY(), s.getZ() + 0.5, 0f, 0f);
        arena.addFreshEntity(r);
        f.registriereTeil(r);
        arena.playSound(null, s, SoundEvents.PORTAL_TRIGGER, SoundSource.AMBIENT, 1f, 1.4f);
        melde(arena, f, "kataklysmen.arena.ausgang", sekunden);
    }

    private static void melde(ServerLevel arena, BossFight f, String text, long sekunden) {
        for (ServerPlayer p : spielerImSlot(arena, f)) p.sendSystemMessage(Component.translatable(text, sekunden).withStyle(ChatFormatting.GRAY));
    }

    /** Rechtsklick am Riss in der Arena, der dort nur nach dem Sieg steht: zurueck an die gespeicherte Position. */
    public static void verlassen(ServerPlayer p) {
        if (kampf != null && kampf.istBesiegt()) returnPlayer(p, CataclysmData.get(p.server));
    }

    /** Ein neuer Ausbruch beginnt: Steht die Arena des letzten Sieges noch offen, schliesst sie sich sofort. */
    public static void nachlaufBeenden(MinecraftServer server, CataclysmData d) {
        if (kampf != null) end(server, d);
    }

    // ------------------------------------------------------------------ Eingang in der Oberwelt

    private static void maintainRissEntity(MinecraftServer server, CataclysmData d) {
        BlockPos r = d.riss;
        if (r == null) return;
        ServerLevel ow = server.overworld();
        BlockPos col = new BlockPos(r.getX(), ow.getSeaLevel(), r.getZ());
        // Geladener Chunk mit geladenen Entities reicht: Der Riss soll in Sichtweite stehen, nicht erst in Simulationsweite.
        if (!ow.hasChunkAt(col) || !ow.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(col))) return;
        if (r.getY() == Integer.MIN_VALUE) {
            int y = ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, r.getX(), r.getZ());
            r = new BlockPos(r.getX(), y, r.getZ());
            d.riss = r;
            d.setDirty();
        }
        Entity e = rissEntity == null ? null : ow.getEntity(rissEntity);
        if (e != null && e.isAlive()) return;
        RissEntity riss = ModRegistry.RISS_EINGANG.get().create(ow);
        if (riss == null) return;
        riss.moveTo(r.getX() + 0.5, r.getY(), r.getZ() + 0.5, 0f, 0f);
        ow.addFreshEntity(riss);
        rissEntity = riss.getUUID();
    }

    private static void removeRissEntity(MinecraftServer server) {
        if (rissEntity != null) {
            Entity e = server.overworld().getEntity(rissEntity);
            if (e != null) e.discard();
        }
        rissEntity = null;
    }

    // ------------------------------------------------------------------ Betreten und Verlassen

    /** Rechtsklick am Riss: in die Arena. Die Rueckkehrposition wird gespeichert. */
    public static void enter(ServerPlayer p) {
        MinecraftServer server = p.server;
        CataclysmData d = CataclysmData.get(server);
        if (d.phase != Phase.ACTIVE || d.eventType == null) return;
        ServerLevel arena = server.getLevel(DIMENSION);
        if (arena == null) {
            p.sendSystemMessage(Component.translatable("kataklysmen.arena.fehlt").withStyle(ChatFormatting.RED));
            Kataklysmen.LOGGER.error("Dimension {} fehlt (Datapack data/kataklysmen/dimension/riss.json)", DIMENSION.location());
            return;
        }
        if (d.activeSlot < 0 || kampf == null) buildSlot(d, arena);
        if (p.level().dimension() != DIMENSION)
            d.returns.put(p.getUUID(), new CataclysmData.ReturnPos(p.level().dimension(), p.getX(), p.getY(), p.getZ(), p.getYRot()));
        d.setDirty();
        BlockPos spawn = kampf.layout.spawn(kampf.origin);
        p.teleportTo(arena, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0f, 0f);
        kampf.betritt(p);
    }

    /**
     * Baut die Arena an einem neuen Slot. Fehlt die Vorlage, baut das Layout des Bosses einen Platzhalter mit Gong (Glocke).
     */
    private static void buildSlot(CataclysmData d, ServerLevel arena) {
        d.slotCounter++;
        d.activeSlot = d.slotCounter;
        BlockPos o = slotOrigin(d.activeSlot);
        ArenaLayout layout = ArenaLayout.fuer(d.eventType);
        Vec3i weit = arena.getStructureManager().get(Kataklysmen.id("arena/" + d.eventType.boss)).map(StructureTemplate::getSize).orElse(new Vec3i(96, 0, 96));
        halten(arena, o, Math.max(weit.getX(), weit.getZ()) / 32 + 2);
        boolean vorlage = vorlageSetzen(arena, d.eventType, o, layout);
        if (!vorlage) layout.bauePlatzhalter(arena, o);
        kampf = new BossFight(d.activeSlot, d.eventType, o, layout);
        d.setDirty();
        Kataklysmen.LOGGER.info("Kataklysmen: Arena {} in Slot {} bei {} gebaut{}", d.eventType.boss, d.activeSlot, o, vorlage ? "" : " (Platzhalter)");
    }

    /**
     * Setzt die Vorlage data/kataklysmen/structure/arena/&lt;boss&gt;.nbt (erzeugt von gen/arenen.py) mittig auf {@code o} und
     * laesst das Layout seine Plaetze suchen. @return false = es gibt keine Vorlage
     */
    public static boolean vorlageSetzen(ServerLevel l, EventType e, BlockPos o, ArenaLayout layout) {
        long ab = System.nanoTime();
        Optional<StructureTemplate> t = l.getStructureManager().get(Kataklysmen.id("arena/" + e.boss));
        if (t.isEmpty()) return false;
        Vec3i size = t.get().getSize();
        BlockPos corner = o.offset(-size.getX() / 2, -bodenSchicht(t.get()), -size.getZ() / 2);
        // Alle Chunks auf einmal anfordern: Sie entstehen dann gleichzeitig auf den Nebenthreads statt einer nach dem anderen,
        // gemessen in der halben Zeit
        long chunks = System.nanoTime();
        l.getChunkSource().addRegionTicket(TicketType.PORTAL, new ChunkPos(o), Math.max(size.getX(), size.getZ()) / 32 + 1, o);
        for (int x = corner.getX() >> 4; x <= corner.getX() + size.getX() - 1 >> 4; x++) for (int z = corner.getZ() >> 4; z <= corner.getZ() + size.getZ() - 1 >> 4; z++) l.getChunk(x, z);
        chunks = System.nanoTime() - chunks;
        // KNOWN_SHAPE: Verbindungen (Mauern, Gitter) rechnet placeInWorld am Ende in einem Durchgang aus. Ohne den Schalter fragt
        // zusaetzlich jeder einzelne Block seine Nachbarn, mit demselben Ergebnis, aber doppelt so lange
        t.get().placeInWorld(l, corner, corner, new StructurePlaceSettings(), l.random, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        layout.vorlageGebaut(l, o);
        Kataklysmen.LOGGER.info("Kataklysmen: Vorlage {} in {} ms gebaut, davon {} ms Chunks laden", e.boss, (System.nanoTime() - ab) / 1_000_000, chunks / 1_000_000);
        return true;
    }

    /**
     * Die Schicht einer Vorlage, auf der gekaempft wird: Auf ihr steht der Gong, also die unterste Glocke. So darf eine
     * Vorlage beliebig tief reichen (Lavasee, Unterseite von Inseln). Ohne Glocke ist es die zweite Schicht.
     */
    static int bodenSchicht(StructureTemplate t) {
        return t.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.BELL).stream().mapToInt(b -> b.pos().getY() - 1).min().orElse(1);
    }

    /** Lebende Spieler (keine Zuschauer) in der Arena-Dimension nahe dem Slot des Kampfes. */
    public static List<ServerPlayer> spielerImSlot(ServerLevel arena, BossFight f) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : arena.players()) {
            if (p.isSpectator() || !p.isAlive()) continue;
            if (p.blockPosition().distManhattan(f.origin) > SLOT_RADIUS * 2) continue;
            out.add(p);
        }
        return out;
    }

    /** Ende (Nachlauf vorbei oder Fallback ohne Sieg): alle zurueck, Riss weg, Slot tot. */
    public static void end(MinecraftServer server, CataclysmData d) {
        ServerLevel arena = server.getLevel(DIMENSION);
        if (arena != null) for (ServerPlayer p : new ArrayList<>(arena.players())) returnPlayer(p, d);
        rissWeg(server, d);
        d.activeSlot = -1;
        if (kampf != null) kampf.beenden(arena);
        kampf = null;
        loslassen(arena);
        d.setDirty();
    }

    private static void rissWeg(MinecraftServer server, CataclysmData d) {
        removeRissEntity(server);
        d.riss = null;
        d.rissPending = false;
        d.setDirty();
    }

    /** Setzt den Spieler an seine Rueckkehrposition (ohne gespeicherte Position: Welt-Spawn der Oberwelt). */
    public static void returnPlayer(ServerPlayer p, CataclysmData d) {
        CataclysmData.ReturnPos r = d.returns.remove(p.getUUID());
        d.setDirty();
        ServerLevel target = r == null ? null : p.server.getLevel(r.dim());
        if (target == null || target.dimension() == DIMENSION) {
            ServerLevel ow = p.server.overworld();
            BlockPos s = ow.getSharedSpawnPos();
            p.teleportTo(ow, s.getX() + 0.5, ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, s.getX(), s.getZ()), s.getZ() + 0.5, p.getYRot(), 0f);
            return;
        }
        p.teleportTo(target, r.x(), r.y(), r.z(), r.yRot(), 0f);
    }

    /** Wer ausgeloggt in einem toten Slot liegt (oder nach einem Neustart), kommt beim Einloggen zurueck. */
    public static void onLogin(ServerPlayer p) {
        if (p.level().dimension() != DIMENSION) return;
        CataclysmData d = CataclysmData.get(p.server);
        boolean alive = d.activeSlot >= 0 && kampf != null && (d.phase == Phase.ACTIVE || kampf.istBesiegt())
                && p.blockPosition().distManhattan(slotOrigin(d.activeSlot)) <= SLOT_RADIUS * 2;
        if (!alive) returnPlayer(p, d);
        else kampf.betritt(p);
    }
}
