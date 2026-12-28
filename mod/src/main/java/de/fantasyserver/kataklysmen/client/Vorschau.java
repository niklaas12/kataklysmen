package de.fantasyserver.kataklysmen.client;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Nur fuer die Entwicklung: Vorschau-Bilder der Assets im Dev-Client. Aktiv nur mit der System-Property
 * {@code kataklysmen.vorschau=<Skriptdatei>} ({@code gradlew runClient -Pvorschau=<Datei>}), im normalen Spiel nie.
 * <p>
 * Das Skript hat eine Anweisung je Zeile ({@code #} = Kommentar):
 * <pre>
 * welt &lt;name&gt; &lt;seed&gt;        neue Welt anlegen (Zuschauer, Befehle an) oder vorhandene oeffnen
 * biom &lt;id&gt;                naechstes Biom suchen, Anker auf die Oberflaeche dort
 * anker &lt;x&gt; &lt;z&gt;             Anker auf die Oberflaeche bei x, z
 * befehl &lt;befehl&gt;           Serverbefehl (OP), {@code $x $y $z} = Anker
 * textur &lt;event|aus&gt; &lt;stufe&gt; Texturvariante auf dem Client setzen und Chunks neu bauen
 * kamera &lt;dx&gt; &lt;dy&gt; &lt;dz&gt; &lt;yaw&gt; &lt;pitch&gt;  Spieler relativ zum Anker setzen
 * blick &lt;abstand&gt; &lt;hoehe&gt; &lt;winkel&gt;  in der Arena: Kamera um den Boss, 0 = von vorn (ohne Boss: um die Mitte)
 * ort &lt;dx&gt; &lt;dy&gt; &lt;dz&gt; &lt;yaw&gt; &lt;pitch&gt;  in der Arena: feste Stelle, 0 0 0 = Mitte des Bodens, yaw 0 = vom Eingang zum Boss
 * halt &lt;dx&gt; &lt;dy&gt; &lt;dz&gt;     in der Arena: der Boss bleibt an dieser Stelle stehen und tut nichts von selbst (halt aus = frei)
 * angriff &lt;name&gt;           ein Angriff, eine Aufgabe oder eine Animation gegen den Spieler; - = nichts tun, aus = wieder von selbst
 * warte &lt;ticks&gt;             warten (danach zusaetzlich, bis alle Chunks gebaut sind)
 * bild &lt;name&gt;               Bildschirmfoto ohne HUD nach run/screenshots/vorschau_&lt;name&gt;.png
 * ende                       Spiel beenden
 * </pre>
 */
public final class Vorschau {
    private static final Deque<String> SKRIPT = new ArrayDeque<>();
    private static boolean gestartet;
    private static boolean hud;
    private static int warten;
    private static volatile BlockPos anker;
    private static volatile boolean ankerSuche;

    /** Vorschau-Modelle: Entity-Id -> Texturname (ueberschreibt die Auswahl der Renderer). */
    private static final java.util.Map<Integer, String> TEXTUR = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.List<net.minecraft.world.entity.Entity> MODELLE = new java.util.ArrayList<>();

    private Vorschau() {}

    /** Fuer die Renderer: Textur der Vorschau, sonst die normale Auswahl. */
    public static String textur(net.minecraft.world.entity.Entity e, String standard) {
        if (TEXTUR.isEmpty()) return standard;
        String t = TEXTUR.get(e.getId());
        return t != null ? t : standard;
    }

    public static void anbinden() {
        String datei = System.getProperty("kataklysmen.vorschau");
        if (datei == null || datei.isBlank()) return;
        try {
            for (String z : Files.readAllLines(Path.of(datei))) {
                z = z.strip();
                if (!z.isEmpty() && !z.startsWith("#")) SKRIPT.add(z);
            }
        } catch (IOException e) {
            Kataklysmen.LOGGER.error("Vorschau: Skript {} nicht lesbar", datei, e);
            return;
        }
        Kataklysmen.LOGGER.info("Vorschau: {} Anweisungen aus {}", SKRIPT.size(), datei);
        NeoForge.EVENT_BUS.register(Vorschau.class);
    }

    @SubscribeEvent
    public static void titel(ScreenEvent.Opening e) {
        if (gestartet || !(e.getNewScreen() instanceof TitleScreen) || SKRIPT.isEmpty() || !SKRIPT.peek().startsWith("welt ")) return;
        gestartet = true;
        String[] a = SKRIPT.poll().split("\\s+");
        Minecraft mc = Minecraft.getInstance();
        String name = a[1];
        long seed = a.length > 2 ? Long.parseLong(a[2]) : 1L;
        mc.execute(() -> {
            if (mc.getLevelSource().levelExists(name)) {
                mc.createWorldOpenFlows().openWorld(name, () -> Kataklysmen.LOGGER.error("Vorschau: Welt {} nicht ladbar", name));
            } else {
                GameRules regeln = new GameRules();
                regeln.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                regeln.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
                regeln.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                LevelSettings s = new LevelSettings(name, GameType.SPECTATOR, false, Difficulty.PEACEFUL, true, regeln, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(name, s, new WorldOptions(seed, true, false),
                        WorldPresets::createNormalWorldDimensions, new TitleScreen());
            }
        });
    }

    /** Rueckfrage beim Oeffnen einer vorhandenen Welt (eigene Dimension = "experimentell") ohne Sicherung bestaetigen. */
    @SubscribeEvent
    public static void rueckfrage(ScreenEvent.Init.Post e) {
        if (!gestartet || !(e.getScreen() instanceof BackupConfirmScreen)) return;
        for (var k : e.getListenersList())
            if (k instanceof Button b && b.getMessage().equals(Component.translatable("selectWorld.backupJoinSkipButton"))) {
                Minecraft.getInstance().execute(b::onPress);
                return;
            }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || SKRIPT.isEmpty()) return;
        if (ankerSuche) return;
        // Ohne Fokus pausiert das Spiel: Pause aus, Menues zu.
        mc.options.pauseOnLostFocus = false;
        mc.options.hideGui = !hud;
        if (mc.screen != null) mc.setScreen(null);
        if (warten > 0) {
            warten--;
            return;
        }
        if (warten == 0 && !mc.levelRenderer.hasRenderedAllSections()) return;
        String z = SKRIPT.poll();
        Kataklysmen.LOGGER.info("Vorschau: {}", z);
        String[] a = z.split("\\s+");
        MinecraftServer server = mc.getSingleplayerServer();
        try {
            switch (a[0]) {
                case "biom" -> {
                    ankerSuche = true;
                    ResourceLocation id = ResourceLocation.parse(a[1]);
                    server.execute(() -> {
                        ServerLevel l = server.overworld();
                        BlockPos b = biomSuchen(l, id);
                        if (b == null) Kataklysmen.LOGGER.error("Vorschau: Biom {} nicht gefunden", id);
                        oberflaeche(l, b == null ? 0 : b.getX(), b == null ? 0 : b.getZ());
                    });
                }
                case "anker" -> {
                    ankerSuche = true;
                    int x = Integer.parseInt(a[1]), zz = Integer.parseInt(a[2]);
                    server.execute(() -> oberflaeche(server.overworld(), x, zz));
                }
                case "befehl" -> befehl(server, z.substring(7));
                case "textur" -> {
                    EventType t = a[1].equals("aus") ? null : EventType.byId(a[1]);
                    ClientState.vorschauTextur(t, t == null ? 0 : Integer.parseInt(a[2]));
                    warten = 20;
                }
                case "kamera" -> {
                    // Hoehe relativ zum Gelaende unter der Kamera (sonst steckt sie in Huegeln oder Baeumen)
                    BlockPos b = anker == null ? BlockPos.ZERO : anker;
                    double x = b.getX() + 0.5 + Double.parseDouble(a[1]), zz = b.getZ() + 0.5 + Double.parseDouble(a[3]), dy = Double.parseDouble(a[2]);
                    float yaw = Float.parseFloat(a[4]), pitch = Float.parseFloat(a[5]);
                    server.execute(() -> {
                        ServerLevel l = server.overworld();
                        int bx = (int) Math.floor(x), bz = (int) Math.floor(zz);
                        l.getChunk(bx >> 4, bz >> 4);
                        int boden = Math.max(b.getY(), l.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz));
                        for (ServerPlayer p : server.getPlayerList().getPlayers()) p.teleportTo(l, x, boden + dy, zz, yaw, pitch);
                    });
                    warten = 40;
                }
                case "blick" -> {
                    // Der Spieler muss Teilnehmer sein (/kataklysmen arena, Kreativ), sonst gilt der Kampf als verlassen
                    double abstand = Double.parseDouble(a[1]), hoehe = Double.parseDouble(a[2]), winkel = Double.parseDouble(a[3]);
                    server.execute(() -> blick(server, abstand, hoehe, winkel));
                    warten = 4;
                }
                case "diener" -> server.execute(() -> {
                    // diener: der Boss haelt still und ruft eine Welle; diener zaehlen: schreibt ins Protokoll, wer da ist
                    ServerLevel l = server.getLevel(Arena.DIMENSION);
                    BossFight f = Arena.kampf();
                    if (l == null || f == null || !(f.bossEntity(l) instanceof de.fantasyserver.kataklysmen.boss.AufgabenBoss b)) {
                        Kataklysmen.LOGGER.error("Vorschau: Fehler, kein Boss da");
                        return;
                    }
                    if (a.length > 1) {
                        List<String> da = new java.util.ArrayList<>();
                        l.getAllEntities().forEach(w -> {
                            if (de.fantasyserver.kataklysmen.boss.Diener.ist(w)) da.add(net.minecraft.world.entity.EntityType.getKey(w.getType()) + " " + w.blockPosition().subtract(f.origin).toShortString());
                        });
                        Kataklysmen.LOGGER.info("Vorschau: Diener da: {}", da);
                        return;
                    }
                    b.angriffeAus = true;
                    Kataklysmen.LOGGER.info("Vorschau: Diener angekuendigt: {}", b.diener().welle(l));
                });
                case "angriff" -> server.execute(() -> {
                    // angriff <name>: der Boss haelt sonst still und beginnt genau diesen Angriff (oder diese Aufgabe) gegen den Spieler; aus = wieder von selbst
                    ServerLevel l = server.getLevel(Arena.DIMENSION);
                    BossFight f = Arena.kampf();
                    if (l == null || f == null || !(f.bossEntity(l) instanceof de.fantasyserver.kataklysmen.boss.AufgabenBoss b) || l.players().isEmpty()) {
                        Kataklysmen.LOGGER.error("Vorschau: Fehler, kein Boss da");
                        return;
                    }
                    b.angriffeAus = !a[1].equals("aus");
                    if (a[1].equals("aus") || a[1].equals("-")) return;
                    if (a[1].equals("ebene") && b.ebenen() != null) b.ebenen().wechsle(l);
                    else if (b.angriffsNamen().contains(a[1])) b.starteAngriff(l, a[1], l.players().get(0));
                    // altar0 bis altar3: Er saugt diesen Altar aus
                    else if (a[1].startsWith("altar") && b instanceof de.fantasyserver.kataklysmen.nacht.LichtschlingerEntity s) s.anvisieren(l, s.altarListe(l).get(a[1].charAt(5) - '0'));
                    else if (java.util.Arrays.stream(Aufgabe.values()).anyMatch(x -> x.id().equals(a[1]))) b.starteEinzeln(Aufgabe.valueOf(a[1].toUpperCase(java.util.Locale.ROOT)));
                    else b.aktion(a[1]);
                });
                case "halt" -> {
                    // halt <x> <y> <z>: der Boss bleibt genau hier (Fuesse, wie bei ort) und tut nichts von selbst; halt aus = wieder frei
                    double[] w = a[1].equals("aus") ? null : new double[]{Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3])};
                    server.execute(() -> {
                        ServerLevel l = server.getLevel(Arena.DIMENSION);
                        BossFight f = Arena.kampf();
                        if (l == null || f == null || !(f.bossEntity(l) instanceof de.fantasyserver.kataklysmen.boss.AufgabenBoss b)) return;
                        b.ortsfest = b.angriffeAus = w != null;
                        if (w != null) {
                            Vec3 p = Vec3.atBottomCenterOf(f.origin.above()).add(w[0], w[1], w[2]);
                            b.moveTo(p.x, p.y, p.z, 180f, 0f);
                            b.setYHeadRot(180f);
                        }
                    });
                    warten = 6;
                }
                case "ort" -> {
                    double[] w = new double[5];
                    for (int i = 0; i < 5; i++) w[i] = Double.parseDouble(a[i + 1]);
                    server.execute(() -> {
                        BossFight f = Arena.kampf();
                        if (f == null) Kataklysmen.LOGGER.error("Vorschau: Fehler, keine Arena offen");
                        else stelle(server, Vec3.atBottomCenterOf(f.origin.above()).add(w[0], w[1], w[2]), (float) w[3], (float) w[4]);
                    });
                    warten = 4;
                }
                case "modell" -> {
                    // modell <entity> <textur|-> <dx> <dz> <yaw> [dy]: nur auf dem Client, ohne Server-Logik
                    BlockPos b = anker == null ? BlockPos.ZERO : anker;
                    var typ = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(a[1]));
                    var ent = typ.create(mc.level);
                    if (ent != null) {
                        double ex = b.getX() + 0.5 + Double.parseDouble(a[3]), ez = b.getZ() + 0.5 + Double.parseDouble(a[4]);
                        int ey = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(ex), (int) Math.floor(ez));
                        double dy = a.length > 6 ? Double.parseDouble(a[6]) : 0;
                        ent.moveTo(ex, ey + dy, ez, Float.parseFloat(a[5]), 0);
                        ent.setYHeadRot(Float.parseFloat(a[5]));
                        ent.setYBodyRot(Float.parseFloat(a[5]));
                        ent.setNoGravity(true);
                        mc.level.addEntity(ent);
                        MODELLE.add(ent);
                        if (!a[2].equals("-")) TEXTUR.put(ent.getId(), a[2]);
                    }
                    warten = 10;
                }
                case "weg" -> {
                    for (var ent : MODELLE) ent.discard();
                    MODELLE.clear();
                    TEXTUR.clear();
                }
                case "buehne" -> {
                    // buehne <radius>: freie Grasflaeche um den Anker, darueber 40 Bloecke Luft
                    int rad = Integer.parseInt(a[1]);
                    BlockPos b = anker == null ? BlockPos.ZERO : anker;
                    ankerSuche = true;
                    server.execute(() -> {
                        ServerLevel l = server.overworld();
                        var luft = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                        var gras = net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState();
                        var erde = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
                        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
                        for (int dx = -rad; dx <= rad; dx++)
                            for (int dz = -rad; dz <= rad; dz++) {
                                for (int dy = -4; dy < 40; dy++) {
                                    m.set(b.getX() + dx, b.getY() + dy, b.getZ() + dz);
                                    l.setBlock(m, dy < -1 ? erde : dy == -1 ? gras : luft, 2 | 16);
                                }
                            }
                        ankerSuche = false;
                    });
                    warten = 40;
                }
                case "gesund" -> server.execute(() -> {
                    // Debuffs aus einem frueheren Lauf: Ihr Bildrand laege sonst ueber jedem Bild
                    for (ServerPlayer p : server.getPlayerList().getPlayers()) for (DebuffType d : DebuffType.values()) Debuffs.set(p, d, 0f);
                });
                // hud an|aus: Herzen, Bossleisten und Hinweise mit im Bild
                case "hud" -> hud = a[1].equals("an");
                // person 1|3: aus den Augen des Spielers oder von hinten auf ihn
                case "person" -> mc.options.setCameraType(a[1].equals("3") ? net.minecraft.client.CameraType.THIRD_PERSON_BACK : net.minecraft.client.CameraType.FIRST_PERSON);
                case "warte" -> warten = Integer.parseInt(a[1]);
                case "bild" -> {
                    Screenshot.grab(mc.gameDirectory, "vorschau_" + a[1] + ".png", mc.getMainRenderTarget(),
                            c -> Kataklysmen.LOGGER.info("Vorschau: {}", c.getString()));
                    warten = 2;
                }
                case "ende" -> mc.stop();
                default -> Kataklysmen.LOGGER.error("Vorschau: unbekannt: {}", z);
            }
        } catch (RuntimeException ex) {
            Kataklysmen.LOGGER.error("Vorschau: Fehler bei {}", z, ex);
        }
    }

    /** Spirale um 0,0 in 16er-Schritten: erstes Biom an der Oberflaeche (Hoehe aus dem Generator, ohne Chunks zu bauen). */
    @org.jetbrains.annotations.Nullable
    private static BlockPos biomSuchen(ServerLevel l, ResourceLocation id) {
        var gen = l.getChunkSource().getGenerator();
        var rs = l.getChunkSource().randomState();
        int x = 0, z = 0, dx = 32, dz = 0, schritt = 1, n = 0;
        for (int i = 0; i < 40000; i++) {
            int y = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, l, rs);
            Holder<Biome> h = gen.getBiomeSource().getNoiseBiome(x >> 2, y >> 2, z >> 2, rs.sampler());
            if (h.is(id)) return new BlockPos(x, y, z);
            x += dx;
            z += dz;
            if (++n == schritt) {
                n = 0;
                int t = dx;
                dx = -dz;
                dz = t;
                if (dz == 0) schritt++;
            }
        }
        return null;
    }

    /** Anker in der Naehe von x, z: Grasblock oben, kein Wasser im Umkreis von 6 Bloecken (sonst die Stelle selbst). */
    private static void oberflaeche(ServerLevel l, int x, int z) {
        BlockPos gut = null;
        suche:
        for (int r = 0; r <= 64; r += 8) {
            for (int ox = -r; ox <= r; ox += 8) {
                for (int oz = -r; oz <= r; oz += 8) {
                    if (Math.max(Math.abs(ox), Math.abs(oz)) != r) continue;
                    BlockPos p = boden(l, x + ox, z + oz);
                    if (!l.getBlockState(p.below()).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) continue;
                    boolean nass = false;
                    for (int dx = -6; dx <= 6 && !nass; dx += 3)
                        for (int dz = -6; dz <= 6 && !nass; dz += 3)
                            nass = !l.getFluidState(boden(l, p.getX() + dx, p.getZ() + dz).below()).isEmpty();
                    if (nass) continue;
                    gut = p;
                    break suche;
                }
            }
        }
        anker = gut != null ? gut : boden(l, x, z);
        Kataklysmen.LOGGER.info("Vorschau: Anker {}", anker);
        ankerSuche = false;
    }

    private static void blick(MinecraftServer server, double abstand, double hoehe, double winkel) {
        ServerLevel l = server.getLevel(Arena.DIMENSION);
        BossFight f = Arena.kampf();
        if (l == null || f == null) {
            Kataklysmen.LOGGER.error("Vorschau: Fehler, keine Arena offen");
            return;
        }
        LivingEntity b = f.bossEntity(l);
        Vec3 fuss = b != null ? b.position() : Vec3.atBottomCenterOf(f.origin.above());
        Vec3 ziel = fuss.add(0, b != null ? b.getBbHeight() * 0.5 : 1, 0);
        Vec3 ort = fuss.add(Vec3.directionFromRotation(0, (float) ((b != null ? b.yBodyRot : 180f) + winkel)).scale(abstand)).add(0, hoehe, 0);
        Vec3 r = ziel.subtract(ort.add(0, 1.62, 0));
        stelle(server, ort, (float) (Mth.atan2(r.z, r.x) * Mth.RAD_TO_DEG) - 90f, (float) -(Mth.atan2(r.y, r.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    /** Alle Spieler schwebend an eine Stelle der Arena. */
    private static void stelle(MinecraftServer server, Vec3 ort, float yaw, float pitch) {
        ServerLevel l = server.getLevel(Arena.DIMENSION);
        if (l == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.getAbilities().mayfly = true;
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.setDeltaMovement(Vec3.ZERO);
            p.teleportTo(l, ort.x, ort.y, ort.z, yaw, pitch);
        }
    }

    private static BlockPos boden(ServerLevel l, int x, int z) {
        l.getChunk(x >> 4, z >> 4);
        return new BlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    private static void befehl(MinecraftServer server, String cmd) {
        BlockPos b = anker == null ? BlockPos.ZERO : anker;
        String c = cmd.replace("$x", String.valueOf(b.getX())).replace("$y", String.valueOf(b.getY())).replace("$z", String.valueOf(b.getZ()));
        server.execute(() -> {
            List<ServerPlayer> ps = server.getPlayerList().getPlayers();
            var src = ps.isEmpty() ? server.createCommandSourceStack() : ps.get(0).createCommandSourceStack().withPermission(4);
            server.getCommands().performPrefixedCommand(src, c);
        });
    }
}
