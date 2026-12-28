package de.fantasyserver.kataklysmen.beute;

import de.fantasyserver.kataklysmen.item.Talisman;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;

/**
 * Talismane aus den Kernen der Bosse. Getragen wie die anderen (Curios {@code charm}, Nebenhand, Schnellleiste), im Riss ruhen sie.
 * <ul>
 * <li>Firnsiegel: Wasser gefriert unter den Fuessen (schmilzt von selbst wieder), Schleichen laesst es sein.</li>
 * <li>Schlackenherz: faengt einen Sturz in Lava ab, danach muss es abkuehlen.</li>
 * <li>Keimherz: Feldfruechte ringsum wachsen etwa viermal so schnell. Nur Felder, damit in Bauwerken nichts wuchert.</li>
 * <li>Nachtauge: Nachtsicht, solange es dunkel ist.</li>
 * </ul>
 */
public class Fundstueck extends Talisman {
    private static final int LAVA_SCHUTZ = 15 * 20, LAVA_PAUSE = 120 * 20;
    private static final int FELD_WEITE = 5, FELD_VERSUCHE = 16;
    private static final int SICHT = 320, DUNKEL_BIS = 5, HELL_AB = 10;

    public Fundstueck(Properties p) {
        super(p);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, lines, flag);
        lines.add(Component.translatable("kataklysmen.beute.ruht").withStyle(ChatFormatting.DARK_GRAY));
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isSpectator() || !p.isAlive() || Bossbeute.ruht(p)) return;
        ServerLevel l = p.serverLevel();
        if (p.onGround() && !p.isShiftKeyDown() && p.tickCount % 2 == 0 && Talisman.traegt(p, Bossbeute.FIRNSIEGEL.get())) gefriere(l, p);
        if (p.tickCount % 20 != 0) return;
        if (Talisman.traegt(p, Bossbeute.KEIMHERZ.get())) wachse(l, p);
        if (Talisman.traegt(p, Bossbeute.NACHTAUGE.get())) sieh(l, p);
    }

    /** Wie die Verzauberung Eislaeufer: nur stille Quellen mit Luft darueber, und nur wo der Spieler bauen darf. */
    private static void gefriere(ServerLevel l, ServerPlayer p) {
        BlockState eis = Blocks.FROSTED_ICE.defaultBlockState();
        BlockPos m = p.blockPosition();
        for (BlockPos q : BlockPos.betweenClosed(m.offset(-2, -1, -2), m.offset(2, -1, 2))) {
            BlockState s = l.getBlockState(q);
            if (!s.is(Blocks.WATER) || s.getValue(LiquidBlock.LEVEL) != 0 || !l.getBlockState(q.above()).isAir()) continue;
            if (q.distToCenterSqr(p.getX(), q.getY() + 0.5, p.getZ()) > 6.3 || !l.mayInteract(p, q) || !l.isUnobstructed(eis, q, CollisionContext.empty())) continue;
            BlockPos ort = q.immutable();
            if (EventHooks.onBlockPlace(p, BlockSnapshot.create(l.dimension(), l, ort), Direction.UP)) continue;
            l.setBlockAndUpdate(ort, eis);
        }
    }

    private static void wachse(ServerLevel l, ServerPlayer p) {
        var r = l.random;
        for (int i = 0; i < FELD_VERSUCHE; i++) {
            BlockPos q = p.blockPosition().offset(r.nextInt(2 * FELD_WEITE + 1) - FELD_WEITE, r.nextInt(3) - 1, r.nextInt(2 * FELD_WEITE + 1) - FELD_WEITE);
            BlockState s = l.getBlockState(q);
            if (!s.isRandomlyTicking() || !s.is(BlockTags.CROPS) && !(s.getBlock() instanceof StemBlock)) continue;
            s.randomTick(l, q, r);
            if (l.getBlockState(q) != s) l.sendParticles(ParticleTypes.HAPPY_VILLAGER, q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 3, 0.25, 0.2, 0.25, 0);
        }
    }

    /** Zwei Schwellen, damit die Sicht am Rand eines Lichtkreises nicht flackert. Eine fremde, laengere Nachtsicht bleibt unberuehrt. */
    private static void sieh(ServerLevel l, ServerPlayer p) {
        int licht = l.getMaxLocalRawBrightness(BlockPos.containing(p.getEyePosition()));
        MobEffectInstance alt = p.getEffect(MobEffects.NIGHT_VISION);
        boolean unsere = alt != null && alt.isAmbient() && !alt.isVisible() && alt.getDuration() <= SICHT;
        if (alt != null && !unsere) return;
        if (licht <= DUNKEL_BIS || unsere && licht < HELL_AB) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, SICHT, 0, true, false, true));
        else if (unsere) p.removeEffect(MobEffects.NIGHT_VISION);
    }

    @SubscribeEvent
    public static void lava(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !e.getSource().is(DamageTypes.LAVA) || Bossbeute.ruht(p)) return;
        var herz = Bossbeute.SCHLACKENHERZ.get();
        if (p.getCooldowns().isOnCooldown(herz) || !Talisman.traegt(p, herz)) return;
        e.setCanceled(true);
        p.getCooldowns().addCooldown(herz, LAVA_PAUSE);
        p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, LAVA_SCHUTZ));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1f, 0.7f);
        p.displayClientMessage(Component.translatable("kataklysmen.beute.schlackenherz", LAVA_SCHUTZ / 20), true);
    }
}
