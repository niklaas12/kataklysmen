package de.fantasyserver.kataklysmen.kreatur;

import de.fantasyserver.kataklysmen.zauberdeko.Funken;
import de.fantasyserver.kataklysmen.zauberdeko.ZauberFeld;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Schneeball des Frostlings und Sporenballen des Sporenspeiers, zu unterscheiden am Gegenstand. */
public class Wurfgeschoss extends ThrowableItemProjectile {
    private static final int WOLKE = 100;
    private static final double RADIUS = 2.2;

    public Wurfgeschoss(EntityType<? extends Wurfgeschoss> t, Level l) {
        super(t, l);
    }

    static void wirf(Kreatur wer, LivingEntity ziel, ItemStack was, double tempo, float streuung) {
        Wurfgeschoss w = new Wurfgeschoss(Kreaturen.WURF.get(), wer.level());
        w.setOwner(wer);
        w.setItem(was);
        w.setPos(wer.getX(), wer.getEyeY() - 0.1, wer.getZ());
        double x = ziel.getX() - w.getX(), z = ziel.getZ() - w.getZ(), y = ziel.getY(0.5) - w.getY();
        // tempo = waagerechtes Tempo. Die Hoehe folgt aus Flugzeit und Schwerkraft, so trifft der Wurf auf jede Entfernung
        double t = Math.max(1, Math.sqrt(x * x + z * z) / tempo), luft = 1 + 0.005 * t;
        Vec3 v = new Vec3(x / t * luft, (y / t + w.getDefaultGravity() * t / 2) * luft, z / t * luft);
        w.shoot(v.x, v.y, v.z, (float) v.length(), streuung);
        wer.level().addFreshEntity(w);
    }

    private boolean schnee() {
        return getItem().is(Items.SNOWBALL);
    }

    @Override
    protected Item getDefaultItem() {
        return Items.SNOWBALL;
    }

    @Override
    protected void onHitEntity(EntityHitResult h) {
        super.onHitEntity(h);
        if (!(getOwner() instanceof Kreatur k) || !(h.getEntity() instanceof LivingEntity z) || !(z instanceof Player || z == k.getTarget())) return;
        if (!z.hurt(damageSources().thrown(this, k), (float) k.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE))) return;
        k.zustandVomEvent(z, 0.08f);
        if (schnee() && z.canFreeze()) z.setTicksFrozen(Math.min(z.getTicksRequiredToFreeze() + 40, z.getTicksFrozen() + 60));
    }

    @Override
    protected void onHit(HitResult h) {
        super.onHit(h);
        if (!(level() instanceof ServerLevel l)) return;
        l.sendParticles(schnee() ? ParticleTypes.ITEM_SNOWBALL : new ItemParticleOption(ParticleTypes.ITEM, getItem()), getX(), getY(), getZ(), 10, 0.1, 0.1, 0.1, 0.08);
        if (!schnee() && getOwner() instanceof Kreatur k) wolke(l, k, h.getLocation());
        discard();
    }

    private static void wolke(ServerLevel l, Kreatur k, Vec3 o) {
        l.playSound(null, o.x, o.y, o.z, SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.HOSTILE, 0.8f, 0.7f);
        ZauberFeld.neu(l, o, WOLKE).takt(f -> {
            if (f.tickCount % 3 == 0) Funken.wolke(l, Funken.staub(0xE8D060, 1.6f), o.add(0, 0.5, 0), 7, RADIUS * 0.4, 0.35, 0.01);
            if (f.tickCount % 5 == 0) Funken.wolke(l, ParticleTypes.SPORE_BLOSSOM_AIR, o.add(0, 0.6, 0), 4, RADIUS * 0.4, 0.4, 0);
            if (f.tickCount % 20 != 10) return;
            for (LivingEntity z : k.opferUm(l, o, RADIUS, 1.8)) if (z.hurt(l.damageSources().magic(), 1f)) k.zustandVomEvent(z, 0.05f);
        }).los();
    }
}
