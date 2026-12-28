package de.fantasyserver.kataklysmen.zauberdeko;

import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import de.fantasyserver.kataklysmen.net.KampfEffekt;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.registries.MobEffectRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Je Kataklysmus ein Zauber, der zeigt, was sein Boss kann, in der Groesse eines Spielers. Nur mit Iron's geladen. */
final class Zauberliste {
    private static final DeferredRegister<AbstractSpell> ZAUBER = DeferredRegister.create(SpellRegistry.SPELL_REGISTRY_KEY, ZauberDeko.MODID);

    private static final Map<EventType, java.util.function.Supplier<? extends AbstractSpell>> JE_EVENT = new java.util.EnumMap<>(EventType.class);

    private Zauberliste() {}

    /** Boss-Beute: der Zauber seines Kataklysmus auf einer Schriftrolle, Stufe 1 bis 3. */
    static net.minecraft.world.item.ItemStack rolle(EventType t, net.minecraft.util.RandomSource r) {
        var s = new net.minecraft.world.item.ItemStack(io.redspace.ironsspellbooks.registries.ItemRegistry.SCROLL.get());
        io.redspace.ironsspellbooks.api.spells.ISpellContainer.createScrollContainer(JE_EVENT.get(t).get(), 1 + r.nextInt(3), s);
        return s;
    }

    static void register(IEventBus bus) {
        JE_EVENT.put(EventType.EWIGER_WINTER, ZAUBER.register("herzschlag_des_winters", HerzschlagDesWinters::new));
        JE_EVENT.put(EventType.ASCHESOMMER, ZAUBER.register("schlackenregen", Schlackenregen::new));
        JE_EVENT.put(EventType.STURMFRONT, ZAUBER.register("auge_des_sturms", AugeDesSturms::new));
        JE_EVENT.put(EventType.WUCHERUNG, ZAUBER.register("dornengang", Dornengang::new));
        JE_EVENT.put(EventType.EWIGE_NACHT, ZAUBER.register("lichtfrass", Lichtfrass::new));
        ZAUBER.register(bus);
    }

    /** Zeichen am Boden fuer alle, die es sehen koennen. */
    private static void zeichen(ServerLevel l, KampfEffekt.Art art, int farbe, Vec3 o, double a, double b, int ticks, int wen) {
        new KampfEffekt(art, farbe, (float) o.x, (float) o.y, (float) o.z, (float) a, (float) b, 0f, ticks, wen).an(l.getPlayers(p -> p.distanceToSqr(o) < 64 * 64));
    }

    /** Haelt fest, solange es kein Boss ist. */
    private static void festhalten(LivingEntity z, int ticks) {
        if (!EigenerZauber.standhaft(z)) z.addEffect(new MobEffectInstance(ModRegistry.FESTGEHALTEN, ticks, 0, false, true));
    }

    // ------------------------------------------------------------------ Ewiger Winter

    static final class HerzschlagDesWinters extends EigenerZauber {
        private static final int SCHLAEGE = 4, ABSTAND = 16;

        HerzschlagDesWinters() {
            super("herzschlag_des_winters", SchoolRegistry.ICE_RESOURCE, CastType.LONG, SpellRarity.RARE, 5, 45, 60, 12, 5, 1, 20);
        }

        private static double radius(int stufe) {
            return 5 + 0.5 * stufe;
        }

        @Override
        protected void wirke(ServerLevel l, int stufe, LivingEntity wer, MagicData daten) {
            float k = kraft(stufe, wer);
            double r = radius(stufe);
            Map<UUID, Integer> treffer = new HashMap<>();
            ZauberFeld.neu(l, wer.position(), SCHLAEGE * ABSTAND).takt(f -> {
                if (!f.da(wer)) {
                    f.discard();
                    return;
                }
                f.setPos(wer.position());
                if (f.tickCount % ABSTAND != 1) return;
                Vec3 o = f.position();
                boolean letzter = f.tickCount / ABSTAND == SCHLAEGE - 1;
                zeichen(l, KampfEffekt.Art.WELLE, 0x9CEEF7, o.add(0, 0.05, 0), 0.75, r, (int) (r / 0.75), -1);
                Funken.wolke(l, ParticleTypes.SNOWFLAKE, o.add(0, 0.4, 0), 40, r * 0.45, 0.2, 0.04);
                klang(l, o, SoundEvents.WARDEN_HEARTBEAT, 2f, 1.1f);
                klang(l, o, SoundEvents.GLASS_BREAK, 0.7f, letzter ? 0.6f : 1.4f);
                for (LivingEntity z : gegnerUm(l, wer, o, r, 2.5)) {
                    if (!schade(wer, z, k)) continue;
                    Utils.addFreezeTicks(z, 60);
                    z.addEffect(new MobEffectInstance(MobEffectRegistry.CHILLED, 60, 0));
                    if (treffer.merge(z.getUUID(), 1, Integer::sum) < SCHLAEGE) continue;
                    festhalten(z, 50);
                    Funken.wolke(l, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()), z.getBoundingBox().getCenter(), 24, 0.3, 0.5, 0.05);
                }
            }).los();
        }

        @Override
        public List<MutableComponent> getUniqueInfo(int stufe, LivingEntity wer) {
            return List.of(zeile("schaden", kraft(stufe, wer) * SCHLAEGE), zeile("radius", radius(stufe)));
        }

        @Override
        public Optional<SoundEvent> getCastStartSound() {
            return Optional.of(SoundEvents.POWDER_SNOW_PLACE);
        }
    }

    // ------------------------------------------------------------------ Aschesommer

    static final class Schlackenregen extends EigenerZauber {
        private static final double RADIUS = 2.4, STREUUNG = 3.5;

        Schlackenregen() {
            super("schlackenregen", SchoolRegistry.FIRE_RESOURCE, CastType.LONG, SpellRarity.UNCOMMON, 6, 30, 55, 10, 9, 1, 25);
        }

        private static int brocken(int stufe) {
            return 4 + stufe;
        }

        @Override
        protected void wirke(ServerLevel l, int stufe, LivingEntity wer, MagicData daten) {
            float k = kraft(stufe, wer);
            Vec3 mitte = bodenpunkt(l, wer, 32);
            int n = brocken(stufe), flug = 16;
            Map<Integer, Vec3> ziele = new HashMap<>();
            ZauberFeld.neu(l, mitte, n * 7 + flug + 2).takt(f -> {
                int t = f.tickCount - 1;
                if (t % 7 == 0 && t / 7 < n) {
                    // jeder zweite Brocken gilt einem Feind in der Flaeche, der Rest faellt, wohin er will
                    List<LivingEntity> da = gegnerUm(l, wer, mitte, STREUUNG + 1, 4);
                    double a = l.random.nextDouble() * Math.PI * 2, w = Math.sqrt(l.random.nextDouble()) * STREUUNG;
                    Vec3 o = t / 7 % 2 == 0 && !da.isEmpty() ? da.get(l.random.nextInt(da.size())).position() : mitte.add(Math.cos(a) * w, 0, Math.sin(a) * w);
                    o = Utils.moveToRelativeGroundLevel(l, o.add(0, 0.5, 0), 3, 8);
                    ziele.put(t + flug, o);
                    zeichen(l, KampfEffekt.Art.KREIS, 0xEC6A14, o.add(0, 0.05, 0), RADIUS, 0, flug, -1);
                    EffektEntity.wurf(l, o.add(l.random.nextDouble() * 6 - 3, 15, l.random.nextDouble() * 6 - 3), o, flug, 0, Blocks.MAGMA_BLOCK.defaultBlockState(), 0.8f);
                }
                Vec3 o = ziele.remove(t);
                if (o == null) return;
                klang(l, o, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.3f);
                Funken.wolke(l, ParticleTypes.LAVA, o.add(0, 0.3, 0), 6, 0.5, 0.1, 0);
                Funken.wolke(l, ParticleTypes.FLAME, o.add(0, 0.3, 0), 18, 0.7, 0.2, 0.06);
                EffektEntity.truemmer(l, o, 3, 0.4, Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.BLACKSTONE.defaultBlockState());
                for (LivingEntity z : gegnerUm(l, wer, o, RADIUS, 2.5)) if (schade(wer, z, k)) z.igniteForSeconds(3);
            }).los();
        }

        @Override
        public List<MutableComponent> getUniqueInfo(int stufe, LivingEntity wer) {
            return List.of(zeile("schaden", kraft(stufe, wer)), zeile("brocken", brocken(stufe)));
        }

        @Override
        public Optional<SoundEvent> getCastStartSound() {
            return Optional.of(SoundEvents.FIRECHARGE_USE);
        }
    }

    // ------------------------------------------------------------------ Sturmfront

    static final class AugeDesSturms extends EigenerZauber {
        private static final double INNEN = 2.4, AUSSEN = 5.0;

        AugeDesSturms() {
            super("auge_des_sturms", SchoolRegistry.LIGHTNING_RESOURCE, CastType.LONG, SpellRarity.EPIC, 5, 60, 80, 15, 6, 1, 20);
        }

        private static int dauer(int stufe) {
            return (6 + stufe) * 20;
        }

        @Override
        protected void wirke(ServerLevel l, int stufe, LivingEntity wer, MagicData daten) {
            float k = kraft(stufe, wer);
            Map<UUID, Integer> zuletzt = new HashMap<>();
            zeichen(l, KampfEffekt.Art.RING, 0x5FA8F0, wer.position().add(0, 0.05, 0), AUSSEN, INNEN, 24, wer.getId());
            ZauberFeld.neu(l, wer.position(), dauer(stufe)).takt(f -> {
                if (!f.da(wer)) {
                    f.discard();
                    return;
                }
                f.setPos(wer.position());
                Vec3 o = f.position();
                int t = f.tickCount;
                // drei Arme drehen sich um die Mitte, nach oben weiter
                for (int arm = 0; arm < 3; arm++) {
                    double h = (t * 0.13 + arm * 0.9) % 2.8, a = t * 0.42 + arm * Math.PI * 2 / 3, r = INNEN + 0.6 + h * 0.55;
                    Vec3 p = o.add(Math.cos(a) * r, 0.2 + h, Math.sin(a) * r), v = new Vec3(-Math.sin(a) * 0.32, 0.02, Math.cos(a) * 0.32);
                    Funken.strahl(l, ParticleTypes.CLOUD, p, v);
                    Funken.strahl(l, Funken.staub(0x5F7F92, 1.6f), o.add(Math.cos(a + 0.5) * r, 0.1 + h, Math.sin(a + 0.5) * r), v);
                    if (t % 3 == 0) Funken.strahl(l, ParticleTypes.ELECTRIC_SPARK, p, v.scale(1.5));
                }
                if (t % 20 == 1) klang(l, o, SoundEvents.ELYTRA_FLYING, 0.35f, 1.5f);
                for (Projectile g : l.getEntitiesOfClass(Projectile.class, f.getBoundingBox().inflate(AUSSEN + 1.5, 4, AUSSEN + 1.5), g -> g.getOwner() != wer && !(g.getOwner() != null && wer.isAlliedTo(g.getOwner())))) {
                    Vec3 weg = g.position().subtract(o).multiply(1, 0, 1), v = g.getDeltaMovement();
                    if (v.dot(weg) >= 0 || weg.lengthSqr() < 0.01) continue;
                    weg = weg.normalize();
                    g.setDeltaMovement(new Vec3(-weg.z, 0.25, weg.x).add(weg.scale(0.6)).scale(0.6));
                    g.hurtMarked = true;
                    Funken.wolke(l, ParticleTypes.GUST, g.position(), 1, 0, 0, 0);
                }
                for (LivingEntity z : gegnerUm(l, wer, o, AUSSEN, 3)) {
                    Vec3 weg = z.position().subtract(o).multiply(1, 0, 1);
                    if (weg.length() < INNEN || t - zuletzt.getOrDefault(z.getUUID(), -99) < 15) continue;
                    zuletzt.put(z.getUUID(), t);
                    if (!schade(wer, z, k)) continue;
                    Funken.blitz(l, ParticleTypes.ELECTRIC_SPARK, z.position().add(0, 4, 0), z.getBoundingBox().getCenter());
                    klang(l, z.position(), SoundEvents.TRIDENT_THUNDER.value(), 0.25f, 1.9f);
                    if (standhaft(z)) continue;
                    weg = weg.normalize();
                    z.push(-weg.z * 0.5 + weg.x * 0.55, 0.28, weg.x * 0.5 + weg.z * 0.55);
                    z.hurtMarked = true;
                }
            }).los();
        }

        @Override
        public List<MutableComponent> getUniqueInfo(int stufe, LivingEntity wer) {
            return List.of(zeile("schaden", kraft(stufe, wer)), zeile("radius", AUSSEN), zeile("dauer", dauer(stufe) / 20.0));
        }

        @Override
        public Optional<SoundEvent> getCastStartSound() {
            return Optional.of(SoundEvents.BREEZE_INHALE);
        }

        @Override
        public Optional<SoundEvent> getCastFinishSound() {
            return Optional.of(SoundEvents.BREEZE_WIND_CHARGE_BURST.value());
        }
    }

    // ------------------------------------------------------------------ Wucherung

    static final class Dornengang extends EigenerZauber {
        Dornengang() {
            super("dornengang", SchoolRegistry.NATURE_RESOURCE, CastType.INSTANT, SpellRarity.UNCOMMON, 6, 16, 30, 6, 7, 1, 0);
        }

        private static int laenge(int stufe) {
            return 7 + stufe;
        }

        @Override
        protected void wirke(ServerLevel l, int stufe, LivingEntity wer, MagicData daten) {
            float k = kraft(stufe, wer);
            Vec3 vor = Vec3.directionFromRotation(0, wer.getYRot());
            int n = laenge(stufe);
            Set<UUID> getroffen = new HashSet<>();
            BlockState[] holz = {Blocks.MANGROVE_ROOTS.defaultBlockState(), Blocks.MANGROVE_WOOD.defaultBlockState(), Blocks.MOSS_BLOCK.defaultBlockState()};
            ZauberFeld.neu(l, wer.position(), n + 2).takt(f -> {
                int i = f.tickCount;
                if (i > n) return;
                // der Weg folgt dem Boden, Stufe fuer Stufe
                Vec3 o = Utils.moveToRelativeGroundLevel(l, f.position().add(vor).add(0, 0.5, 0), 2, 4);
                f.setPos(o);
                double seite = Math.sin(i * 1.7) * 0.45;
                Vec3 p = o.add(-vor.z * seite, -0.1, vor.x * seite);
                EffektEntity.stachel(l, p, 0, 26, holz[i % 2], 1.5f + l.random.nextFloat() * 0.6f);
                if (i % 2 == 0) EffektEntity.stachel(l, p.add(vor.z * 0.7, 0, -vor.x * 0.7), 2, 22, holz[2], 0.9f);
                Funken.wolke(l, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), o.add(0, 0.2, 0), 8, 0.4, 0.1, 0.1);
                klang(l, o, SoundEvents.MANGROVE_ROOTS_BREAK, 0.9f, 0.8f + i * 0.03f);
                for (LivingEntity z : gegnerUm(l, wer, o, 1.4, 2.2)) if (getroffen.add(z.getUUID()) && schade(wer, z, k)) festhalten(z, 30 + stufe * 6);
            }).los();
        }

        @Override
        public List<MutableComponent> getUniqueInfo(int stufe, LivingEntity wer) {
            return List.of(zeile("schaden", kraft(stufe, wer)), zeile("laenge", laenge(stufe)));
        }

        @Override
        public Optional<SoundEvent> getCastFinishSound() {
            return Optional.of(SoundEvents.ROOTED_DIRT_BREAK);
        }
    }

    // ------------------------------------------------------------------ Ewige Nacht

    static final class Lichtfrass extends EigenerZauber {
        private static final double WEIT = 12;

        Lichtfrass() {
            super("lichtfrass", SchoolRegistry.ELDRITCH_RESOURCE, CastType.LONG, SpellRarity.EPIC, 4, 40, 90, 20, 8, 2, 25);
        }

        private static int ziele(int stufe) {
            return 2 + stufe;
        }

        @Override
        protected void wirke(ServerLevel l, int stufe, LivingEntity wer, MagicData daten) {
            float k = kraft(stufe, wer);
            List<LivingEntity> opfer = gegnerUm(l, wer, wer.position(), WEIT, 6).stream().filter(wer::hasLineOfSight)
                    .sorted(Comparator.comparingDouble(wer::distanceToSqr)).limit(ziele(stufe)).toList();
            Vec3 brust = wer.position().add(0, wer.getBbHeight() * 0.6, 0);
            Funken.wolke(l, ParticleTypes.SCULK_SOUL, brust, 14, 0.4, 0.5, 0.02);
            for (LivingEntity z : opfer)
                EffektEntity.strang(l, brust, z.getBoundingBox().getCenter(), 5, 12, 6, 0.8, Blocks.CRYING_OBSIDIAN.defaultBlockState(), 0.22f);
            ZauberFeld.neu(l, wer.position(), 20).takt(f -> {
                if (f.tickCount != 5 && f.tickCount != 17 || !f.da(wer)) return;
                float genommen = 0;
                for (LivingEntity z : opfer) {
                    if (!z.isAlive() || z.level() != l) continue;
                    // wer im Hellen steht, hat mehr zu verlieren
                    float m = k / 2 * (1 + 0.5f * l.getMaxLocalRawBrightness(z.blockPosition()) / 15f);
                    if (!schade(wer, z, m)) continue;
                    genommen += m;
                    Funken.wolke(l, ParticleTypes.SCULK_SOUL, z.getBoundingBox().getCenter(), 6, 0.3, 0.4, 0.02);
                }
                if (genommen > 0) wer.heal(genommen * 0.25f);
            }).los();
        }

        @Override
        public List<MutableComponent> getUniqueInfo(int stufe, LivingEntity wer) {
            return List.of(zeile("schaden", kraft(stufe, wer)), zeile("ziele", ziele(stufe)));
        }

        @Override
        public Optional<SoundEvent> getCastStartSound() {
            return Optional.of(SoundEvents.SCULK_SHRIEKER_SHRIEK);
        }

        @Override
        public Optional<SoundEvent> getCastFinishSound() {
            return Optional.of(SoundEvents.SCULK_CATALYST_BLOOM);
        }
    }
}
