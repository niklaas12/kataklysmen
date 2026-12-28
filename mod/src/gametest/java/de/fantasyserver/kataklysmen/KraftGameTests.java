package de.fantasyserver.kataklysmen;

import com.mojang.authlib.GameProfile;
import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.core.EventType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Kraftprobe: echte Spielerdateien (Ordner in -Dkataklysmen.spieler) gegen einen Boss auf ihrer Weltstufe. Misst, was ihre Ausruestung
 * wirklich austeilt, aushaelt und heilt, und laesst sie ganze Kaempfe fuehren. Die Grundlage der Werte in der Config: {@code werkzeuge/kraft.sh}.
 */
@GameTestHolder(Kataklysmen.MODID + "_kraft")
@PrefixGameTestTemplate(false)
public final class KraftGameTests {
    private static final int EINLEBEN = 60, SCHLAGEN = 200, STECKEN = 60;

    private KraftGameTests() {}

    private static final class Messung {
        String datei;
        ServerPlayer p;
        final List<Integer> waffen = new ArrayList<>();
        int nr, t = -EINLEBEN, schlaege;
        double heilung;
        final List<Float> treffer = new ArrayList<>(), erlitten = new ArrayList<>();
        final Map<String, Double> arten = new TreeMap<>();
    }

    @GameTest(template = "leer", batch = "kraft", timeoutTicks = 100000)
    public static void kraft(GameTestHelper h) throws IOException {
        if (Boolean.getBoolean("kataklysmen.kraftnurkampf")) {
            h.succeed();
            return;
        }
        MinecraftServer s = h.getLevel().getServer();
        KataklysmenGameTests.reset(s);
        KataklysmenGameTests.alteMocksWeg(s);
        ServerLevel l = h.getLevel();
        BlockPos o = h.absolutePos(new BlockPos(2, 1, 2));
        List<Path> dateien;
        try (Stream<Path> d = Files.walk(Path.of(System.getProperty("kataklysmen.spieler")))) {
            dateien = new ArrayList<>(d.filter(f -> f.toString().endsWith(".dat")).sorted().toList());
        }
        Messung[] m = new Messung[1];
        AufgabenBoss[] boss = new AufgabenBoss[1];
        BossFight[] kampf = new BossFight[1];
        // Vor den eigenen Kampfregeln (LOWEST): der volle Schaden ohne die Grenze je Treffer
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, LivingDamageEvent.Pre.class, e -> {
            if (m[0] == null) return;
            if (e.getEntity() == boss[0]) {
                m[0].treffer.add(e.getNewDamage());
                m[0].arten.merge(e.getSource().getMsgId(), (double) e.getNewDamage(), Double::sum);
            } else if (e.getEntity() == m[0].p) {
                m[0].erlitten.add(e.getNewDamage());
                e.setNewDamage(0);
            }
        });
        h.onEachTick(() -> {
            if (m[0] == null) {
                if (dateien.isEmpty()) {
                    Arena.testKampf = null;
                    h.succeed();
                    return;
                }
                m[0] = new Messung();
                m[0].datei = dateien.remove(0).toString();
                try {
                    m[0].p = lade(s, l, Path.of(m[0].datei), o);
                } catch (Exception x) {
                    Kataklysmen.LOGGER.error("Kraft: {} nicht geladen", m[0].datei, x);
                    m[0] = null;
                    return;
                }
                BossFight f = new BossFight(97, EventType.ASCHESOMMER, o);
                Arena.testKampf = kampf[0] = f;
                f.betritt(m[0].p);
                f.gong(l);
                AufgabenBoss b = (AufgabenBoss) f.bossEntity(l);
                b.angriffeAus = b.ortsfest = b.abschnitteAus = true;
                boss[0] = b;
            }
            Messung k = m[0];
            ServerPlayer p = k.p;
            AufgabenBoss b = boss[0];
            kampf[0].tick(l);
            // Phase 3: kein Panzer mehr
            b.setHealth(b.getMaxHealth() * 0.3f);
            p.teleportTo(l, b.getX() + 2.5, b.getY(), b.getZ(), 90f, 0f);
            p.setOnGround(true);
            p.setDeltaMovement(Vec3.ZERO);
            p.getFoodData().setFoodLevel(18);
            if (p.isDeadOrDying()) p.setHealth(p.getMaxHealth());
            p.doTick();
            k.t++;
            if (k.t == 0) {
                Kataklysmen.LOGGER.info("KRAFT === {} Weltstufe {} Boss {} Leben {} Schaden", k.datei, kampf[0].weltstufe(), b.getMaxHealth() * b.lebenFaktor(), b.schaden());
                for (int i = 0; i < 9; i++) {
                    double[] summe = {0};
                    p.getInventory().getItem(i).forEachModifier(EquipmentSlot.MAINHAND, (a, x) -> {
                        if (a.is(Attributes.ATTACK_DAMAGE)) summe[0] += x.amount();
                    });
                    if (summe[0] >= 5) k.waffen.add(i);
                }
                if (k.waffen.isEmpty()) k.waffen.add(p.getInventory().selected);
            }
            if (k.t < 0) return;
            if (k.nr < k.waffen.size()) {
                int u = k.t - k.nr * (SCHLAGEN + 20);
                if (u == 0) p.getInventory().selected = k.waffen.get(k.nr);
                if (u == 19) {
                    werte(p, p.getMainHandItem());
                    k.treffer.clear();
                    k.arten.clear();
                    k.schlaege = 0;
                    k.heilung = 0;
                }
                if (u < 20) return;
                p.setHealth(p.getMaxHealth() * 0.5f);
                if (p.getAttackStrengthScale(0.5f) >= 1) {
                    k.schlaege++;
                    p.attack(b);
                }
                k.heilung += Math.max(0, p.getHealth() - p.getMaxHealth() * 0.5f);
                if (u == SCHLAGEN + 19) {
                    double sum = k.treffer.stream().mapToDouble(x -> x).sum(), sek = SCHLAGEN / 20.0;
                    k.treffer.sort(null);
                    Kataklysmen.LOGGER.info(String.format(Locale.ROOT, "KRAFT   Schaden/s %.0f = %.2f %% des Bosses, Schwuenge/s %.2f, Treffer/s %.2f, staerkster %.0f, Mitte %.0f, Heilung/s %.1f = %.0f %% des Lebens, Arten %s", sum / sek,
                            100 * sum / sek / (b.getMaxHealth() * b.lebenFaktor()), k.schlaege / sek, k.treffer.size() / sek, k.treffer.isEmpty() ? 0 : k.treffer.get(k.treffer.size() - 1), k.treffer.isEmpty() ? 0 : k.treffer.get(k.treffer.size() / 2),
                            k.heilung / sek, 100 * k.heilung / sek / p.getMaxHealth(), k.arten.entrySet().stream().map(e -> e.getKey() + "=" + Math.round(e.getValue() / sek)).toList()));
                    k.nr++;
                    k.erlitten.clear();
                    k.schlaege = 0;
                }
                return;
            }
            // Einstecken: ein voller Schlag des Bosses (Faktor 1), je zwei Schadensarten
            p.invulnerableTime = 0;
            p.setHealth(p.getMaxHealth());
            b.treffe(p, b.schaden());
            if (++k.schlaege < STECKEN) return;
            double sum = k.erlitten.stream().mapToDouble(x -> x).sum() / STECKEN;
            Kataklysmen.LOGGER.info(String.format(Locale.ROOT, "KRAFT   Schlag %.0f kommt an mit %.1f = %.0f %% von %.0f Leben (+%.0f Absorption), %d von %d Teilen kamen an", b.schaden(), sum, 100 * sum / p.getMaxHealth(), p.getMaxHealth(),
                    p.getAbsorptionAmount(), k.erlitten.size(), 2 * STECKEN));
            kampf[0].beenden(l);
            b.discard();
            s.getPlayerList().remove(p);
            m[0] = null;
        });
    }

    /** Ein ganzer Kampf in der echten Arena. {@code weicht}: laeuft um den Boss herum und geht aus den meisten Zeichen heraus ({@code AUSWEICHEN}), sonst steht er neben dem Boss und schlaegt zu. */
    /** So oft kommt er rechtzeitig aus einem Zeichen heraus. */
    private static final double AUSWEICHEN = Double.parseDouble(System.getProperty("kataklysmen.ausweichen", "0.8"));

    private record Kampf(Path datei, boolean weicht, boolean alteRegeln) {}

    /** Bosskampf mit echter Ausruestung bis zum Sieg, Tod oder nach acht Minuten. */
    @GameTest(template = "leer", batch = "zweikampf", timeoutTicks = 400000)
    public static void zweikampf(GameTestHelper h) throws IOException {
        MinecraftServer s = h.getLevel().getServer();
        KataklysmenGameTests.reset(s);
        KataklysmenGameTests.alteMocksWeg(s);
        ServerLevel l = h.getLevel();
        EventType typ = EventType.valueOf(System.getProperty("kataklysmen.kraftboss", "ASCHESOMMER"));
        de.fantasyserver.kataklysmen.arena.PlanArena a = switch (typ) {
            case ASCHESOMMER -> new de.fantasyserver.kataklysmen.asche.GlutfuerstArena();
            case EWIGER_WINTER -> new de.fantasyserver.kataklysmen.winter.WinterherzArena();
            case STURMFRONT -> new de.fantasyserver.kataklysmen.sturm.SturmaugeArena();
            case WUCHERUNG -> new de.fantasyserver.kataklysmen.wucherung.UrwuchsArena();
            case EWIGE_NACHT -> new de.fantasyserver.kataklysmen.nacht.LichtschlingerArena();
        };
        java.util.Random wo = new java.util.Random();
        BlockPos o = new BlockPos(100_000 + wo.nextInt(4000) * 400, 150, 100_000 + wo.nextInt(250) * 4000);
        KampfprobeGameTests.chunks(l, o, true);
        List<Kampf> plan = new ArrayList<>();
        try (Stream<Path> d = Files.walk(Path.of(System.getProperty("kataklysmen.spieler")))) {
            for (Path f : d.filter(f -> f.toString().endsWith(".dat")).sorted().toList()) for (boolean w : Boolean.getBoolean("kataklysmen.kraftsteht") ? new boolean[]{false} : new boolean[]{true}) for (int i = Integer.getInteger("kataklysmen.kraftmal", 2); i > 0; i--) plan.add(new Kampf(f, w, Boolean.getBoolean("kataklysmen.kraftalt")));
        }
        java.util.Random z = new java.util.Random();
        Kampf[] k = new Kampf[1];
        BossFight[] f = new BossFight[1];
        ServerPlayer[] sp = new ServerPlayer[1];
        AufgabenBoss[] boss = new AufgabenBoss[1];
        int[] t = new int[8];
        double[] erlitten = {0, 0, 0};
        Map<String, Double> quellen = new TreeMap<>();
        int[] schritt = {0};
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LivingDamageEvent.Pre.class, e -> {
            if (sp[0] != null && e.getEntity() == sp[0]) {
                erlitten[0] += e.getNewDamage();
                if (Boolean.getBoolean("kataklysmen.krafttreffer") && e.getNewDamage() > sp[0].getMaxHealth() * 0.15) {
                    AufgabenBoss b = boss[0];
                    StringBuilder zz = new StringBuilder();
                    b.zeichenProtokoll.forEach(x -> zz.append(String.format(Locale.ROOT, " %s a=%.1f weit=%.1f alt=%d/%d", x.getValue().art(), x.getValue().a(), Math.hypot(x.getValue().x() - sp[0].getX(), x.getValue().z() - sp[0].getZ()), b.uhr() - x.getKey(), x.getValue().ticks())));
                    Kataklysmen.LOGGER.info(String.format(Locale.ROOT, "KRAFT    Treffer %.1f s: %s %.0f von %.0f Leben, Angriff %s, letzter Schritt vor %d Ticks,%s", t[5] / 20.0, e.getSource().getMsgId(), e.getNewDamage(), sp[0].getHealth(), b.angriffName(), t[5] - schritt[0], zz));
                }
                boolean sicher = StackWalker.getInstance().walk(x -> x.anyMatch(y -> y.getMethodName().equals("treffeSicher")));
                quellen.merge(e.getSource().getMsgId() + (sicher ? " (Aufgabe oder Zone)" : e.getSource().getEntity() == null ? " (Umgebung)" : ""), (double) e.getNewDamage(), Double::sum);
                if (e.getSource().is(AufgabenBoss.BEDRAENGT)) erlitten[1]++;
                if (e.getSource().is(AufgabenBoss.ZERMALMT)) erlitten[2] += e.getNewDamage();
            }
        });
        Runnable naechster = () -> {
            k[0] = plan.remove(0);
            regeln(k[0].alteRegeln);
            Arena.vorlageSetzen(l, typ, o, a);
            f[0] = new BossFight(97, typ, o, a);
            Arena.testKampf = f[0];
            try {
                sp[0] = lade(s, l, k[0].datei, o.above(2));
            } catch (IOException x) {
                throw new IllegalStateException(x);
            }
            Vec3 start = a.ort("start");
            sp[0].teleportTo(l, start.x, start.y, start.z, 0, 0);
            f[0].betritt(sp[0]);
            f[0].gong(l);
            boss[0] = (AufgabenBoss) f[0].bossEntity(l);
            boss[0].protokoll = true;
            java.util.Arrays.fill(t, 0);
            java.util.Arrays.fill(erlitten, 0);
            quellen.clear();
            // Die staerkste Waffe der Leiste (Schaden mal Tempo)
            double best = -1;
            for (int i = 0; i < 9; i++) {
                double[] w = {1, 4, 0};
                sp[0].getInventory().getItem(i).forEachModifier(EquipmentSlot.MAINHAND, (at, x) -> {
                    if (at.is(Attributes.ATTACK_DAMAGE) && x.operation().id() == 0) w[0] += x.amount();
                    if (at.is(Attributes.ATTACK_SPEED) && x.operation().id() == 0) w[1] += x.amount();
                    if (at.is(net.minecraft.resources.ResourceLocation.parse("apothic_attributes:current_hp_damage"))) w[2] += x.amount();
                });
                double wert = w[0] * Math.max(0.5, w[1]) * (1 + 20 * w[2]);
                if (wert > best) {
                    best = wert;
                    sp[0].getInventory().selected = i;
                }
            }
        };
        h.onEachTick(() -> {
            if (k[0] == null) return;
            ServerPlayer p = sp[0];
            AufgabenBoss b = boss[0];
            f[0].tick(l);
            a.tick(l, f[0]);
            if (b.ablauf() == AufgabenBoss.Ablauf.KAMPF) t[0]++;
            boolean tot = p.isDeadOrDying() || p.isRemoved(), sieg = f[0].istBesiegt();
            if (tot || sieg || ++t[5] > 7200) {
                Kataklysmen.LOGGER.info(String.format(Locale.ROOT, "KRAFT %s %s %-12s %-5s nach %d s, Boss bei %.0f %%, erlitten %.0f (%.0f Mal stehen geblieben, Mindesttreffer %.0f) bei %.0f Leben, %d Schlaege", k[0].datei.getFileName(), k[0].alteRegeln ? "0.3.0" : "040".equals(System.getProperty("kataklysmen.kraftalt")) ? "0.4.0" : "neu  ",
                        k[0].weicht ? "weicht aus" : "steht", sieg ? "SIEG" : tot ? "TOD" : "offen", t[5] / 20, 100 * b.getHealth() / b.getMaxHealth(), erlitten[0], erlitten[1], erlitten[2], p.getMaxHealth(), t[4]));
                StringBuilder q = new StringBuilder();
                quellen.forEach((n, x) -> q.append(String.format(Locale.ROOT, "  %s %.0f", n, x)));
                Kataklysmen.LOGGER.info("KRAFT   Schaden:{}", q);
                f[0].beenden(l);
                b.discard();
                s.getPlayerList().remove(p);
                sp[0] = null;
                k[0] = null;
                if (plan.isEmpty()) {
                    regeln(false);
                    Arena.testKampf = null;
                    KampfprobeGameTests.chunks(l, o, false);
                    h.succeed();
                } else naechster.run();
                return;
            }
            p.getFoodData().setFoodLevel(18);
            p.setDeltaMovement(Vec3.ZERO);
            p.setOnGround(true);
            p.fallDistance = 0;
            p.doTick();
            // Abgelaufene Zeichen sieht er nicht mehr
            b.zeichenProtokoll.removeIf(x -> b.uhr() - x.getKey() > x.getValue().ticks() + 5);
            // Er beginnt gesund, und unter halbem Leben isst er einen goldenen Apfel, wenn er welche hat (gut 1,5 s ohne Schlag)
            if (t[5] == 5) p.setHealth(p.getMaxHealth());
            if (t[6] > 0 && --t[6] == 0) {
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 100, 1));
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.ABSORPTION, 2400, 0));
                t[7] = 200;
            }
            if (t[7] > 0) t[7]--;
            else if (t[6] == 0 && t[5] > 5 && k[0].weicht && p.getHealth() < p.getMaxHealth() / 2 && p.getInventory().countItem(net.minecraft.world.item.Items.GOLDEN_APPLE) > 0) t[6] = 32;
            boolean fern = Math.hypot(p.getX() - b.getX(), p.getZ() - b.getZ()) > b.getBbWidth() / 2 + 3.2 || Math.abs(p.getY() - b.getY()) > 4;
            t[1] = fern ? t[1] + 1 : 0;
            // Ist der Boss auf einer anderen Ebene, nimmt er nach zwei Sekunden den naechsten Wurfwind
            // Ebenso, wenn seine Ebene violett wird
            boolean weg = b.ebenen() != null && b.ebenen().meidet(p.position());
            if ((t[1] > 0 && Math.abs(p.getY() - b.getY()) > 4 || weg) && t[5] % 40 == 0 && a instanceof de.fantasyserver.kataklysmen.arena.PlanArena st)
                st.wurfwinde().stream().filter(w -> w.ort().distanceTo(p.position()) < de.fantasyserver.kataklysmen.boss.Ebenen.WIND_NAH + 1 && (b.ebenen() == null || !b.ebenen().meidet(w.ziel()))).min(java.util.Comparator.comparingDouble(w -> w.ort().distanceToSqr(p.position())))
                        .ifPresent(w -> p.teleportTo(l, w.ziel().x, w.ziel().y, w.ziel().z, 0, 0));
            // Er laeuft ihm nach (gut eine Sekunde)
            if (t[1] > 25) {
                Vec3 q = platz(l, b.position(), b.getBbWidth() / 2 + 1.6, b, z);
                if (q != null) p.teleportTo(l, q.x, q.y, q.z, 0, 0);
                t[1] = 0;
            }
            if (k[0].weicht && t[2]-- <= 0 && AngriffGameTests.angesagt(b, p.position())) {
                t[2] = 12;
                if (z.nextDouble() < AUSWEICHEN) {
                    Vec3 q = platz(l, p.position(), 5, b, z);
                    if (q != null) {
                        p.teleportTo(l, q.x, q.y, q.z, 0, 0);
                        schritt[0] = t[5];
                    }
                }
            }
            // Ausser Reichweite bleibt er auch nicht stehen
            if (k[0].weicht && fern && t[5] % 45 == 0) {
                Vec3 q = platz(l, p.position(), 4, b, z);
                if (q != null) p.teleportTo(l, q.x, q.y, q.z, 0, 0);
            }
            // Beim Schlagen laeuft er um den Boss herum
            if (k[0].weicht && !fern && t[5] % 45 == 0) {
                Vec3 q = null;
                // Ein richtiger Schritt zur Seite, nicht zurueck auf denselben Fleck
                for (int i = 0; i < 8 && (q == null || q.distanceTo(p.position()) < 3); i++) q = platz(l, b.position(), b.getBbWidth() / 2 + 1.8, b, z);
                if (q != null) p.teleportTo(l, q.x, q.y, q.z, 0, 0);
            }
            // Diener in Reichweite schlaegt er weg: immer, wenn der Boss weit weg ist, sonst jeden zweiten Schlag
            net.minecraft.world.entity.Mob nah = l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(3), m -> m.isAlive() && de.fantasyserver.kataklysmen.boss.Diener.ist(m)).stream().findFirst().orElse(null);
            if (nah != null && t[6] == 0 && p.getAttackStrengthScale(0.5f) >= 1 && (fern || z.nextBoolean())) p.attack(nah);
            else if (!fern && t[6] == 0 && b.angreifbar() && p.getAttackStrengthScale(0.5f) >= 1) {
                t[4]++;
                p.attack(b);
            }
        });
        KataklysmenGameTests.sobaldTickend(h, l, o, 40, naechster);
    }

    private static void regeln(boolean alt) {
        // Vergleich mit 0.4.0 (ALT=040): nur die damaligen Werte, die Hinrichtung bleibt gesperrt
        boolean v4 = "040".equals(System.getProperty("kataklysmen.kraftalt"));
        KataklysmenConfig.PROZENT_SCHADEN_LEBEN.set(alt ? 1e9 : KataklysmenConfig.PROZENT_SCHADEN_LEBEN.getDefault());
        KataklysmenConfig.STUFE_KAMPF_MINDEST_SEK.set(alt ? List.of(0.0) : List.copyOf(KataklysmenConfig.STUFE_KAMPF_MINDEST_SEK.getDefault()));
        KataklysmenConfig.STUFE_ANGRIFF_PAUSE_SEK.set(alt ? List.of(1.5) : v4 ? List.of(1.5, 1.4, 1.3, 1.2, 1.1) : List.copyOf(KataklysmenConfig.STUFE_ANGRIFF_PAUSE_SEK.getDefault()));
        KataklysmenConfig.STUFE_MINDEST_TREFFER.set(alt ? List.of(0.0) : v4 ? List.of(0.0, 0.0, 0.02, 0.04, 0.06) : List.copyOf(KataklysmenConfig.STUFE_MINDEST_TREFFER.getDefault()));
        KataklysmenConfig.STUFE_NACHSETZEN_SEK.set(alt || v4 ? List.of(0.0) : List.copyOf(KataklysmenConfig.STUFE_NACHSETZEN_SEK.getDefault()));
        KataklysmenConfig.STUFE_WUNDE.set(alt ? List.of(1.0) : List.copyOf(KataklysmenConfig.STUFE_WUNDE.getDefault()));
        KataklysmenConfig.STEHEN_SEK.set(alt ? 0.0 : KataklysmenConfig.STEHEN_SEK.getDefault());
    }

    /** Ein Platz zum Stehen in diesem Abstand, ohne Zeichen am Boden. */
    private static Vec3 platz(ServerLevel l, Vec3 m, double weit, AufgabenBoss b, java.util.Random z) {
        double w = z.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 16; i++) {
            double x = m.x + Math.cos(w + i * 0.4) * weit, zz = m.z + Math.sin(w + i * 0.4) * weit, y = de.fantasyserver.kataklysmen.boss.Boden.unter(l, x, m.y + 1.5, zz, 4);
            if (Double.isNaN(y)) continue;
            Vec3 q = new Vec3(x, y, zz);
            if (l.getBlockState(BlockPos.containing(q)).getCollisionShape(l, BlockPos.containing(q)).isEmpty() && l.getFluidState(BlockPos.containing(q)).isEmpty() && !AngriffGameTests.angesagt(b, q)) return q;
        }
        return null;
    }

    private static void werte(ServerPlayer p, ItemStack w) {
        Map<String, String> r = new TreeMap<>();
        BuiltInRegistries.ATTRIBUTE.holders().forEach(a -> {
            AttributeInstance i = p.getAttribute(a);
            if (i == null || Math.abs(i.getValue() - a.value().getDefaultValue()) < 1e-4) return;
            r.put(a.key().location().getPath().replace("generic.", ""), String.format(Locale.ROOT, "%.2f", i.getValue()));
        });
        Kataklysmen.LOGGER.info("KRAFT  Waffe {} Werte {}", BuiltInRegistries.ITEM.getKey(w.getItem()), r);
        for (var a : List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS)) herkunft(p, a);
    }

    /** Woher ein Wert kommt: jeder Zuschlag einzeln, je Ausruestungsplatz und dazu alles Uebrige (Schmuck, Herkunft, Effekte). */
    private static void herkunft(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a) {
        AttributeInstance i = p.getAttribute(a);
        if (i == null) return;
        String name = a.unwrapKey().map(k -> k.location().getPath()).orElse("?");
        java.util.Set<net.minecraft.resources.ResourceLocation> vonTeilen = new java.util.HashSet<>();
        for (EquipmentSlot s : EquipmentSlot.values()) p.getItemBySlot(s).getAttributeModifiers().forEach(s, (h, m) -> {
            if (!h.equals(a)) return;
            vonTeilen.add(m.id());
            Kataklysmen.LOGGER.info("KRAFT    {} {} {} {} {}", name, s.getName(), m.operation().getSerializedName(), String.format(Locale.ROOT, "%.3f", m.amount()), m.id());
        });
        for (var m : i.getModifiers()) if (!vonTeilen.contains(m.id()))
            Kataklysmen.LOGGER.info("KRAFT    {} sonst {} {} {}", name, m.operation().getSerializedName(), String.format(Locale.ROOT, "%.3f", m.amount()), m.id());
        Kataklysmen.LOGGER.info("KRAFT    {} Grundwert {} Ergebnis {}", name, i.getBaseValue(), i.getValue());
    }

    /** Der Spieler meldet sich mit seiner Datei an, so bekommen alle Mods ihre gewohnten Ereignisse. */
    private static ServerPlayer lade(MinecraftServer s, ServerLevel l, Path datei, BlockPos o) throws IOException {
        CompoundTag t = NbtIo.readCompressed(datei, NbtAccounter.unlimitedHeap());
        UUID id = UUID.randomUUID();
        t.putUUID("UUID", id);
        t.putString("Dimension", l.dimension().location().toString());
        ListTag wo = new ListTag();
        for (double d : new double[]{o.getX() + 0.5, o.getY() + 1, o.getZ() + 0.5}) wo.add(DoubleTag.valueOf(d));
        t.put("Pos", wo);
        t.remove("RootVehicle");
        Path ziel = s.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id + ".dat");
        Files.createDirectories(ziel.getParent());
        NbtIo.writeCompressed(t, ziel);
        CommonListenerCookie c = CommonListenerCookie.createInitial(new GameProfile(id, "kraft" + Math.abs(id.hashCode() % 1000)), false);
        ServerPlayer p = new ServerPlayer(s, l, c.gameProfile(), c.clientInformation());
        Connection con = new Connection(PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(con);
        NetworkRegistry.configureMockConnection(con);
        s.getPlayerList().placeNewPlayer(con, p, c);
        p.setGameMode(GameType.SURVIVAL);
        // Vergleich: was der Schild in der Nebenhand ausmacht (seine Zuschlaege gelten auch ohne Blocken)
        if (Boolean.getBoolean("kataklysmen.ohneschild")) p.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        try {
            java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            f.setAccessible(true);
            f.setInt(p, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return p;
    }
}
