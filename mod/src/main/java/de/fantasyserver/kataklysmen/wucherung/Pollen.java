package de.fantasyserver.kataklysmen.wucherung;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.compat.Origins;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.item.Pollenmaske;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;

/**
 * Debuff Pollen (Abschnitt 5 und 9, Wucherung): steigt in der Oberwelt ausser im Kolonie-Gebiet (Framework).
 * <ul>
 * <li>Niesen ab {@code niesenAb}: zufaellig, kurz langsamer, der Sprint endet.</li>
 * <li>Sichtstoerung ab {@code sichtAb}: Schleier und kuerzere Sicht, nur auf dem Client (liest den Debuff-Wert).</li>
 * <li>Atemnot im Wald ab {@code atemnotAb}: in Wald-, Dschungel- und Taiga-Biomen kein Sprint und langsamer.</li>
 * </ul>
 * Gegenmittel: Pollenmaske (Curios-Slot head, Faktor auf den Anstieg) und Raeucherwerk (Effekt Raeucherduft: kein
 * Anstieg, Abbau). Beides gilt auch fuer die Pollenwolken des Urwuchses ({@link #belasten}).
 */
public final class Pollen {
    private static final ResourceLocation ATEMNOT = Kataklysmen.id("pollen_atemnot");
    private static final RandomSource RANDOM = RandomSource.create();

    private Pollen() {}

    public static int stufe(ServerPlayer p) {
        return Debuffs.stage(p, DebuffType.POLLEN);
    }

    public static float wert(ServerPlayer p) {
        return Debuffs.get(p).get(DebuffType.POLLEN);
    }

    public static boolean geraeuchert(ServerPlayer p) {
        return p.hasEffect(ModRegistry.RAEUCHERDUFT);
    }

    /** Faktor auf den Anstieg: Pollenmaske. */
    public static double anstiegFaktor(ServerPlayer p) {
        return Pollenmaske.traegt(p) ? KataklysmenConfig.MASKE_FAKTOR.get() : 1.0;
    }

    /**
     * Pollen aus einer Quelle im Kampf (Pollenwolke, Sporenstoss): Raeucherduft schuetzt ganz, Maske und Origin-Faktor
     * wie beim normalen Anstieg.
     */
    public static void belasten(ServerPlayer p, float menge) {
        if (menge <= 0 || geraeuchert(p) || p.isCreative() || p.isSpectator()) return;
        double f = anstiegFaktor(p) * Origins.factor(p, DebuffType.POLLEN).rate();
        Debuffs.add(p, DebuffType.POLLEN, (float) (menge * f));
    }

    /** Wald im Sinne der Atemnot: Wald, Dschungel, Taiga. */
    public static boolean wald(Holder<Biome> b) {
        return b.is(BiomeTags.IS_FOREST) || b.is(BiomeTags.IS_JUNGLE) || b.is(BiomeTags.IS_TAIGA);
    }

    public static boolean atemnot(ServerPlayer p) {
        return stufe(p) >= KataklysmenConfig.ATEMNOT_AB.get() && wald(p.level().getBiome(p.blockPosition()));
    }

    /** Einmal pro Sekunde: Niesen, Atemnot. */
    public static void anwenden(ServerPlayer p) {
        boolean atemnot = !p.isCreative() && !p.isSpectator() && atemnot(p);
        modifier(p.getAttribute(Attributes.MOVEMENT_SPEED), atemnot ? -KataklysmenConfig.ATEMNOT_LANGSAM.get() : 0.0);
        if (atemnot) p.setSprinting(false);
        int st = stufe(p);
        if (st < KataklysmenConfig.NIESEN_AB.get() || p.isCreative() || p.isSpectator()) return;
        if (RANDOM.nextDouble() < KataklysmenConfig.NIESEN_CHANCE.get() * st) niesen(p);
    }

    /** Jeden Tick: bei Atemnot bleibt der Sprint aus. */
    public static void sprintSperre(ServerPlayer p) {
        if (p.isSprinting() && p.getAttribute(Attributes.MOVEMENT_SPEED) != null && p.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(ATEMNOT) != null)
            p.setSprinting(false);
    }

    public static boolean atemnotAktiv(ServerPlayer p) {
        AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED);
        return a != null && a.getModifier(ATEMNOT) != null;
    }

    /** Niesen: Geraeusch, Partikel, kurz langsamer, Sprint endet. */
    public static void niesen(ServerPlayer p) {
        p.setSprinting(false);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 3, false, false, false));
        if (p.level() instanceof ServerLevel l) {
            Vec3 v = p.getLookAngle();
            l.sendParticles(ParticleTypes.SNEEZE, p.getX() + v.x * 0.6, p.getEyeY() - 0.1, p.getZ() + v.z * 0.6, 6, 0.1, 0.05, 0.1, 0.02);
            l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PANDA_SNEEZE, SoundSource.PLAYERS, 0.8f, 1.3f + RANDOM.nextFloat() * 0.2f);
        }
    }

    private static void modifier(AttributeInstance a, double wert) {
        if (a == null) return;
        if (Math.abs(wert) < 1e-6) {
            a.removeModifier(ATEMNOT);
            return;
        }
        AttributeModifier alt = a.getModifier(ATEMNOT);
        if (alt == null || Math.abs(alt.amount() - wert) > 1e-6)
            a.addOrUpdateTransientModifier(new AttributeModifier(ATEMNOT, wert, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}
