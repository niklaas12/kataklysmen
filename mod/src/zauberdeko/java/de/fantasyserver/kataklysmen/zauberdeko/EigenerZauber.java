package de.fantasyserver.kataklysmen.zauberdeko;

import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Gemeinsames Geruest der eigenen Zauber. Alle Zahlen sind Startwerte, orientiert an den Zaubern von Iron's derselben Schule;
 * aendern lassen sie sich wie bei Iron's je Zauber in dessen Config. Was der Zauber tut, steht in {@link #wirke}, nur auf dem Server.
 */
public abstract class EigenerZauber extends AbstractSpell {
    private final ResourceLocation id;
    private final DefaultConfig vorgabe;
    private final CastType art;
    /** Groesser 0: braucht ein Ziel in dieser Reichweite. */
    protected int zielweite;

    /** @param zeit Wirkzeit in Ticks (LONG) oder hoechste Dauer (CONTINUOUS, wirkt alle 10 Ticks), sonst 0 */
    protected EigenerZauber(String name, ResourceLocation schule, CastType art, SpellRarity ab, int stufen, double pause, int mana, int manaJeStufe, int kraft, int kraftJeStufe, int zeit) {
        id = ZauberDeko.id(name);
        this.art = art;
        vorgabe = new DefaultConfig().setMinRarity(ab).setSchoolResource(schule).setMaxLevel(stufen).setCooldownSeconds(pause).build();
        baseManaCost = mana;
        manaCostPerLevel = manaJeStufe;
        baseSpellPower = kraft;
        spellPowerPerLevel = kraftJeStufe;
        castTime = zeit;
    }

    protected abstract void wirke(ServerLevel l, int stufe, LivingEntity wer, MagicData daten);

    @Override
    public ResourceLocation getSpellResource() {
        return id;
    }

    @Override
    public DefaultConfig getDefaultConfig() {
        return vorgabe;
    }

    @Override
    public CastType getCastType() {
        return art;
    }

    @Override
    public boolean checkPreCastConditions(Level l, int stufe, LivingEntity wer, MagicData daten) {
        return zielweite <= 0 || Utils.preCastTargetHelper(l, wer, daten, this, zielweite, 0.35f);
    }

    @Override
    public final void onCast(Level l, int stufe, LivingEntity wer, CastSource quelle, MagicData daten) {
        if (l instanceof ServerLevel s) wirke(s, stufe, wer, daten);
        super.onCast(l, stufe, wer, quelle, daten);
    }

    // ------------------------------------------------------------------ Werkzeuge

    protected float kraft(int stufe, @Nullable LivingEntity wer) {
        return getSpellPower(stufe, wer);
    }

    /** Das angepeilte Wesen (nur mit {@link #zielweite}). */
    @Nullable
    protected static LivingEntity ziel(ServerLevel l, MagicData daten) {
        return daten.getAdditionalCastData() instanceof TargetEntityCastData z ? z.getTarget(l) : null;
    }

    /** Wohin der Zauberer schaut: Wesen oder Block, auf den Boden gesetzt. */
    protected static Vec3 bodenpunkt(Level l, LivingEntity wer, float weite) {
        HitResult h = Utils.raycastForEntity(l, wer, weite, true);
        return Utils.moveToRelativeGroundLevel(l, h.getLocation().add(0, 0.2, 0), 3, 12);
    }

    /** Wesen, denen der Zauber schaden darf: nicht der Zauberer, keine Verbuendeten, keine eigenen Tiere. */
    protected static boolean gegner(@Nullable LivingEntity wer, Entity e) {
        return e instanceof LivingEntity z && z != wer && z.isAlive() && z.isPickable() && !z.isSpectator() && !(z instanceof Player p && p.isCreative())
                && !DamageSources.isFriendlyFireBetween(wer, z) && !(wer != null && z.isAlliedTo(wer));
    }

    protected static List<LivingEntity> gegnerUm(Level l, @Nullable LivingEntity wer, Vec3 mitte, double radius, double hoehe) {
        return l.getEntitiesOfClass(LivingEntity.class, new AABB(mitte, mitte).inflate(radius, hoehe, radius),
                e -> gegner(wer, e) && e.position().subtract(mitte).horizontalDistance() <= radius + e.getBbWidth() / 2);
    }

    /** Der Zauberer und Mitspieler in der Naehe. */
    protected static List<LivingEntity> freundeUm(Level l, LivingEntity wer, Vec3 mitte, double radius) {
        return l.getEntitiesOfClass(LivingEntity.class, new AABB(mitte, mitte).inflate(radius, 4, radius),
                e -> e.isAlive() && !e.isSpectator() && e.position().distanceTo(mitte) <= radius + 1 && (e == wer || wer instanceof Player && e instanceof Player || e.isAlliedTo(wer)));
    }

    /** Bosse lassen sich verletzen, aber nicht versetzen, festhalten oder versteinern. */
    protected static boolean standhaft(Entity e) {
        return e.getType().is(Tags.EntityTypes.BOSSES) || e instanceof LivingEntity l && l.getMaxHealth() >= 200;
    }

    /** Laehmt, solange es kein Boss ist. */
    protected static void laehmen(LivingEntity z, int ticks) {
        if (standhaft(z)) return;
        z.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 9, false, false, true));
        z.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 3, false, false, true));
        if (z instanceof Mob m) m.getNavigation().stop();
    }

    /** Das Wesen im Blick, auf das der Zauber wirken darf. */
    @Nullable
    protected static LivingEntity imBlick(Level l, LivingEntity wer, float weite) {
        return Utils.raycastForEntity(l, wer, weite, true, 0.3f) instanceof EntityHitResult h && gegner(wer, h.getEntity()) ? (LivingEntity) h.getEntity() : null;
    }

    protected boolean schade(@Nullable LivingEntity wer, LivingEntity ziel, float menge) {
        return DamageSources.applyDamage(ziel, menge, getDamageSource(wer));
    }

    protected static void klang(ServerLevel l, Vec3 ort, SoundEvent s, float laut, float hoch) {
        l.playSound(null, ort.x, ort.y, ort.z, s, SoundSource.PLAYERS, laut, hoch);
    }

    /** Zeile fuer die Beschreibung, Text aus {@code zauber.<modid>.<was>}. */
    protected static MutableComponent zeile(String was, double zahl) {
        String t = Math.abs(zahl - Math.rint(zahl)) < 0.05 ? String.valueOf((long) Math.rint(zahl)) : String.format(Locale.ROOT, "%.1f", zahl);
        return Component.translatable("zauber." + ZauberDeko.MODID + "." + was, t);
    }
}
