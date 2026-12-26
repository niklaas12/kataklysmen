package de.fantasyserver.kataklysmen.sturm;

import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.arena.Arena;
import de.fantasyserver.kataklysmen.arena.ArenaLayout;
import de.fantasyserver.kataklysmen.boss.BossFight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Wolkenwand des Sturmauges (Abschnitt 17.3), Platzhalter bis zur Strukturvorlage: spiralfoermig angeordnete
 * Wolkeninseln (weisse Wolle). Windstroemungen (Effektzonen) zwischen den Inseln tragen die Spieler nach oben.
 * Wer abstuerzt, landet mit Schaden und Ladung auf der untersten Insel. Whitelist: Blitzableiter (Block-Tag).
 * <p>
 * Mit eigener Vorlage gilt: Jeder gewachste oxidierte Kupferblock ist die Mitte einer Insel. Die Insel reicht so weit,
 * wie man auf derselben Hoehe zusammenhaengend stehen kann (hoechstens {@link #MAX_INSEL_R}). Die Inseln werden nach
 * Hoehe geordnet, zwischen je zwei aufeinanderfolgenden entsteht eine Stroemung wie im Platzhalter.
 */
public class SturmaugeArena implements ArenaLayout {
    /** Mittelpunkt und Radius einer Insel. */
    public record Insel(BlockPos mitte, int radius) {
        public Vec3 oben() {
            return Vec3.atBottomCenterOf(mitte.above());
        }
    }

    /** Senkrechte Windstroemung von unten nach oben. */
    public record Stroemung(Vec3 fuss, double hoehe, double radius, Vec3 ziel) {}

    static final int INSELN = 8;
    /** Marker fuer Inselmitten in einer Vorlage. */
    public static final net.minecraft.world.level.block.Block MARKER = Blocks.WAXED_OXIDIZED_COPPER;
    /** Groesster Inselradius und Suchbereich (waagrecht, nach unten, nach oben) in einer Vorlage. */
    static final int MAX_INSEL_R = 12, SUCHE_R = 40, SUCHE_UNTEN = 8, SUCHE_OBEN = 64;
    /** So weit waagrecht vom Ursprung beginnt die Sturmwand: Wer hineingeraet, gilt als abgestuerzt. */
    static final double STURMWAND = 30;
    private final List<Insel> inseln = new ArrayList<>();
    private final List<Stroemung> stroemungen = new ArrayList<>();
    private BlockPos o = BlockPos.ZERO;
    private int tick;

    public List<Insel> inseln() {
        return inseln;
    }

    public List<Stroemung> stroemungen() {
        return stroemungen;
    }

    /** Hoehe der hoechsten Insel ueber dem Ursprung (fuer die Flughoehe des Bosses in Phase 1). */
    public int hoechsteInsel() {
        return inseln.isEmpty() ? 0 : inseln.get(inseln.size() - 1).mitte.getY() - o.getY();
    }

    @Override
    public void bauePlatzhalter(ServerLevel arena, BlockPos o) {
        planen(o);
        for (Insel i : inseln) {
            for (int x = -i.radius; x <= i.radius; x++) {
                for (int z = -i.radius; z <= i.radius; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > i.radius + 0.4) continue;
                    arena.setBlock(i.mitte.offset(x, 0, z), Blocks.WHITE_WOOL.defaultBlockState(), 2);
                    if (d < i.radius - 1.2) arena.setBlock(i.mitte.offset(x, -1, z), Blocks.LIGHT_GRAY_WOOL.defaultBlockState(), 2);
                }
            }
        }
        ArenaLayout.gong(arena, inseln.get(0).mitte.offset(0, 1, -inseln.get(0).radius + 1));
    }

    @Override
    public void vorlageGebaut(ServerLevel arena, BlockPos o) {
        this.o = o;
        List<Insel> gefunden = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-SUCHE_R, -SUCHE_UNTEN, -SUCHE_R), o.offset(SUCHE_R, SUCHE_OBEN, SUCHE_R))) {
            if (arena.getBlockState(p).is(MARKER)) gefunden.add(new Insel(p.immutable(), inselRadius(arena, p.immutable())));
        }
        if (gefunden.isEmpty()) {
            de.fantasyserver.kataklysmen.Kataklysmen.LOGGER.warn("Kataklysmen: Sturmauge-Vorlage ohne Inselmarker ({}), keine Stroemungen", MARKER);
        }
        // Nach Hoehe ordnen, bei gleicher Hoehe nach Abstand zum Ursprung
        gefunden.sort(java.util.Comparator.<Insel>comparingInt(i -> i.mitte.getY())
                .thenComparingDouble(i -> i.mitte.distSqr(new BlockPos(o.getX(), i.mitte.getY(), o.getZ()))));
        setzen(gefunden);
    }

    /** Radius einer Insel in der Vorlage: zusammenhaengende Bloecke auf der Hoehe des Markers, ueber denen Luft ist (Mauern am Rand zaehlen nicht). */
    static int inselRadius(ServerLevel arena, BlockPos m) {
        java.util.Set<BlockPos> gesehen = new java.util.HashSet<>(List.of(m));
        java.util.ArrayDeque<BlockPos> offen = new java.util.ArrayDeque<>(List.of(m));
        double weit = 0;
        while (!offen.isEmpty()) {
            BlockPos c = offen.poll();
            weit = Math.max(weit, Math.sqrt(c.distSqr(m)));
            for (BlockPos n : List.of(c.north(), c.south(), c.east(), c.west())) {
                if (n.distSqr(m) > MAX_INSEL_R * MAX_INSEL_R || !gesehen.add(n)) continue;
                if (!arena.getBlockState(n).isAir() && arena.getBlockState(n.above()).isAir()) offen.add(n);
            }
        }
        return Math.max(1, (int) Math.round(weit));
    }

    /**
     * Legt Inseln und Stroemungen fest: die grosse Insel in der Mitte, die anderen steigen als Wendel darum herum an, beginnend
     * rechts vorn vom Eingang gesehen, damit der Blick nach Sueden frei bleibt. Der
     * Abstand von Insel zu Insel (12 bis 13 Bloecke) laesst die Stroemung frei an der naechsten Insel vorbeifuehren.
     * gen/arena_sturmauge.py rechnet genauso.
     */
    public void planen(BlockPos o) {
        this.o = o;
        List<Insel> plan = new ArrayList<>();
        for (int i = 0; i < INSELN; i++) {
            double a = Math.toRadians(140 + (i - 1) * 47.0);
            double r = i == 0 ? 0 : 16 + i * 0.2;
            BlockPos m = o.offset((int) Math.round(Math.cos(a) * r), i * 5, (int) Math.round(Math.sin(a) * r));
            plan.add(new Insel(m, i == 0 ? 7 : 4));
        }
        setzen(plan);
    }

    /** Uebernimmt die (nach Hoehe geordneten) Inseln und legt die Stroemungen dazwischen. */
    private void setzen(List<Insel> neu) {
        inseln.clear();
        stroemungen.clear();
        inseln.addAll(neu);
        for (int i = 0; i + 1 < inseln.size(); i++) {
            Insel u = inseln.get(i), v = inseln.get(i + 1);
            Vec3 a = Vec3.atBottomCenterOf(u.mitte.above()), b = Vec3.atBottomCenterOf(v.mitte.above());
            // Fuss am Rand der unteren Insel in Richtung der naechsten, knapp neben der Insel
            Vec3 dir = new Vec3(b.x - a.x, 0, b.z - a.z).normalize();
            Vec3 fuss = a.add(dir.scale(u.radius + 1.5)).add(0, -1, 0);
            stroemungen.add(new Stroemung(fuss, b.y - fuss.y + 3.5, 1.6, b));
        }
    }

    @Override
    public BlockPos spawn(BlockPos o) {
        if (inseln.isEmpty()) return o.above();
        Insel i = inseln.get(0);
        return i.mitte.offset(0, 1, Math.min(2, i.radius - 1));
    }

    @Override
    public void tick(ServerLevel arena, BossFight f) {
        tick++;
        for (ServerPlayer p : Arena.spielerImSlot(arena, f)) {
            for (Stroemung s : stroemungen) {
                double dx = p.getX() - s.fuss.x, dz = p.getZ() - s.fuss.z;
                double dy = p.getY() - s.fuss.y;
                if (dx * dx + dz * dz > s.radius * s.radius || dy < -1 || dy > s.hoehe) continue;
                Vec3 v = p.getDeltaMovement();
                // Oben angekommen: sanft zur naechsten Insel schieben
                Vec3 seit = dy > s.hoehe - 4 ? new Vec3(s.ziel.x - p.getX(), 0, s.ziel.z - p.getZ()).normalize().scale(0.25) : Vec3.ZERO;
                p.setDeltaMovement(v.x * 0.8 + seit.x, Math.max(v.y, 0.6), v.z * 0.8 + seit.z);
                p.fallDistance = 0;
                p.hurtMarked = true;
            }
            if (p.getY() < absturzHoehe() || Math.hypot(p.getX() - o.getX() - 0.5, p.getZ() - o.getZ() - 0.5) > STURMWAND) absturz(p);
        }
        if (tick % 6 == 0) {
            for (Stroemung s : stroemungen) {
                for (int k = 0; k < 3; k++) {
                    double y = s.fuss.y + arena.random.nextDouble() * s.hoehe;
                    double a = arena.random.nextDouble() * Math.PI * 2;
                    arena.sendParticles(ParticleTypes.CLOUD, s.fuss.x + Math.cos(a) * s.radius * 0.8, y, s.fuss.z + Math.sin(a) * s.radius * 0.8,
                            1, 0, 0.4, 0, 0.05);
                }
            }
        }
    }

    /** Unter dieser Hoehe gilt ein Spieler als abgestuerzt: 12 Bloecke unter der untersten Insel. */
    public double absturzHoehe() {
        return (inseln.isEmpty() ? o.getY() : inseln.get(0).mitte.getY()) - 12;
    }

    /** Absturz: auf die unterste Insel, bis zum Sieg mit Schaden und Ladung. */
    public void absturz(ServerPlayer p) {
        BlockPos s = spawn(o);
        p.teleportTo(p.serverLevel(), s.getX() + 0.5, s.getY(), s.getZ() + 0.5, p.getYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        p.hurtMarked = true;
        BossFight f = Arena.kampf(p.level());
        if (f != null && f.istBesiegt()) return;
        p.hurt(p.damageSources().fall(), KataklysmenConfig.STURZ_SCHADEN.get().floatValue());
        Aufgeladen.laden(p, 0.5f);
    }

    /** Insel, die einem Punkt am naechsten liegt (fuer die Wolkenarme). */
    public Insel naechsteInsel(Vec3 pos) {
        Insel best = null;
        double bd = Double.MAX_VALUE;
        for (Insel i : inseln) {
            double d = i.oben().distanceToSqr(pos);
            if (d < bd) {
                bd = d;
                best = i;
            }
        }
        return best != null ? best : new Insel(o, 4);
    }

    public BlockPos ursprung() {
        return o;
    }
}
