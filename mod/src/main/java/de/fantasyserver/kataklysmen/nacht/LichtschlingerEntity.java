package de.fantasyserver.kataklysmen.nacht;

import de.fantasyserver.kataklysmen.Kataklysmen;
import de.fantasyserver.kataklysmen.KataklysmenConfig;
import de.fantasyserver.kataklysmen.ModRegistry;
import de.fantasyserver.kataklysmen.arena.ArenaEvents;
import de.fantasyserver.kataklysmen.boss.Aufgabe;
import de.fantasyserver.kataklysmen.boss.AufgabeFenster;
import de.fantasyserver.kataklysmen.boss.AufgabenBoss;
import de.fantasyserver.kataklysmen.boss.Boden;
import de.fantasyserver.kataklysmen.boss.BossFight;
import de.fantasyserver.kataklysmen.boss.Ebenen;
import de.fantasyserver.kataklysmen.boss.EffektEntity;
import de.fantasyserver.kataklysmen.boss.Grossangriff;
import de.fantasyserver.kataklysmen.boss.Skalierung;
import de.fantasyserver.kataklysmen.boss.Takt;
import de.fantasyserver.kataklysmen.boss.Telegraph;
import de.fantasyserver.kataklysmen.core.EventType;
import de.fantasyserver.kataklysmen.debuff.DebuffType;
import de.fantasyserver.kataklysmen.debuff.Debuffs;
import de.fantasyserver.kataklysmen.net.KampfEffekt.Art;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Der Lichtschlinger (Abschnitt 17.5): hoher, schmaler Schatten mit ueberlangen Armen und einer goldenen Sonnenmaske, die laengs
 * gespalten ist: Der Spalt ist sein Maul. In der Brust sitzt als Kern ein gestohlenes Licht. Je mehr Licht er frisst, desto
 * groesser und staerker ist er (Anzeige "Gefressenes Licht"). Schule Eldritch, schwach gegen Heilig.
 * <p>
 * Er nutzt den ganzen Tempel: Er zerfliesst in seine Pfuetze, kriecht als Schatten ueber die Stufen und kommt auf einer anderen Ebene
 * wieder hervor; er haengt kopfueber unter dem Balken ueber der Grube, spuckt Dunkelheit und stuerzt sich auf sein Ziel.
 * <ul>
 * <li>Phase 1: Die Altaere brennen und halten ihn schwach, jeder dunkle schuetzt ihn ({@link #altarFaktor}). Er geht zu ihnen und saugt sie
 * aus. Wer ihn dabei oft genug trifft, dem verschluckt er sich: Der Altar brennt weiter, er ist kurz verwundbar.</li>
 * <li>Phase 2: Er stuerzt durch die Bruecke in die Grube, alle Lampen und Fackeln gehen aus.</li>
 * <li>Phase 3: Er saugt den Sonnenring und alle Altaere leer. Der Kern liegt frei (Schwachpunkt fuer Geschosse).</li>
 * </ul>
 * Aufgaben: Zunge aus Schatten (Blocken), Schattenhaut bricht durch Leuchten-Treffer (Debuffen: Spektralpfeil, Iron's
 * Heilig-Zauber wie {@code sunbeam} und {@code guiding_bolt}), er stiehlt einem das Licht aus den Augen (Buffen: Nachtsicht
 * oder Darkness entfernen, Milch, {@code cleanse}), der Kern liegt kurz frei (Fernkampf), Schattenhaende halten fest
 * (Nahkampf: nur Nahkampf zerschlaegt sie).
 */
public class LichtschlingerEntity extends AufgabenBoss {
    private static final EntityDataAccessor<Float> HUNGER = SynchedEntityData.defineId(LichtschlingerEntity.class, EntityDataSerializers.FLOAT);
    private static final ResourceLocation HUNGER_MOD = Kataklysmen.id("gefressenes_licht");
    /**
     * Zusatz-Flags: Maul offen (Blocken), saugt Licht, grosser Hunger, geht, ist nur noch eine Pfuetze, haengt am Balken, blendet
     * jemanden (Buffen), haelt jemanden (Nahkampf), ganz weg (im Schatten auf dem Weg nach oben).
     */
    public static final int MAUL = 8, FRISST = 16, GIER = 32, GEHT = 64, VERSUNKEN = 128, HAENGT = 256, BLENDET = 512, GREIFT = 1024, WEG = 2048;
    static final BlockState[] SCHWARZ = {Blocks.BLACK_CONCRETE.defaultBlockState(), Blocks.SCULK.defaultBlockState(), Blocks.CRYING_OBSIDIAN.defaultBlockState()};
    private static final BlockState SPEER = Blocks.CRYING_OBSIDIAN.defaultBlockState(), KLECKS = Blocks.SCULK.defaultBlockState(), LICHT = Blocks.SHROOMLIGHT.defaultBlockState();

    /** Ausgespuckte Dunkelheit liegt eine Weile am Boden. */
    private record Klecks(Vec3 mitte, long bis) {}

    protected final ServerBossEvent lichtLeiste;
    private final List<UUID> altaere = new ArrayList<>();
    private final Map<AufgabeFenster, List<UUID>> haende = new IdentityHashMap<>();
    private final List<Klecks> kleckse = new ArrayList<>();
    /** Zu diesem Altar ist er unterwegs, oder er saugt schon an ihm. */
    @Nullable private UUID frassZiel;
    private boolean saugt;
    private int stoerung;
    private long naechsterFrass, stehtBis, gierBis;
    @Nullable private SchattenstrangEntity lichtstrang;
    /** Der Balken, an dem er haengt; der Platz, auf dem er beim Auftritt landet (null = schon gelandet). */
    @Nullable private Vec3 balken, landung;

    public LichtschlingerEntity(EntityType<? extends LichtschlingerEntity> type, Level level) {
        super(type, level, Component.translatable("entity.kataklysmen.lichtschlinger"), BossEvent.BossBarColor.PURPLE,
                Component.translatable("kataklysmen.boss.schattenhaut"));
        lichtLeiste = new ServerBossEvent(Component.translatable("kataklysmen.boss.gefressenes_licht"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
        lichtLeiste.setProgress(0f);
        setNoGravity(true);
        noPhysics = true;
    }

    @Override
    protected String figur() {
        return "lichtschlinger";
    }

    public static AttributeSupplier.Builder attribute() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0)
                .add(Attributes.ATTACK_DAMAGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(HUNGER, 0f);
    }

    public static void registriere() {
        BossFight.SPAWNER.put(EventType.EWIGE_NACHT, LichtschlingerEntity::spawn);
    }

    /** Er quillt aus dem Schatten unter dem Balken, entfaltet sich kopfueber und laesst sich in den Hof fallen. */
    @Nullable
    public static LichtschlingerEntity spawn(ServerLevel level, BossFight f) {
        LichtschlingerEntity b = ModRegistry.LICHTSCHLINGER.get().create(level);
        if (b == null) return null;
        b.setKampf(f);
        b.skaliere(f.n(), f.weltstufe());
        LichtschlingerArena a = b.arena();
        Vec3 unten = a == null ? Vec3.atBottomCenterOf(f.origin.above()) : a.ort("auftritt"), p = unten;
        if (a != null) {
            b.landung = unten;
            b.balken = a.ort("decke");
            b.flag(HAENGT, true);
            p = b.haengeOrt(b.balken);
        }
        b.moveTo(p.x, p.y, p.z, 180f, 0f);
        level.addFreshEntity(b);
        if (a != null) for (Vec3 pos : a.altaere()) {
            AltarEntity al = AltarEntity.erzeuge(level, pos, b.getUUID());
            if (al == null) continue;
            al.nr = b.altaere.size();
            b.altaere.add(al.getUUID());
            b.teile.add(al.getUUID());
            f.registriereTeil(al);
        }
        b.naechsterFrass = 20L * KataklysmenConfig.ALTAR_FRASS_SEK.get();
        level.playSound(null, p.x, p.y, p.z, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 5f, 0.6f);
        int los = b.abschnittMarke("los"), landet = b.abschnittMarke("landet");
        for (int i = b.abschnittMarke("quillt"); i < los; i += 5) b.spaeterFest(i, () -> b.tropfen(level, b.balken));
        b.spaeterFest(los, () -> {
            // In GameTests ohne Abschnitte steht er laengst unten
            if (b.landung == null) return;
            b.flag(HAENGT, false);
            b.springe(b.landung, 1, landet - los, () -> b.aufprall(level, b.landung, 1.2));
        });
        b.spaeterFest(b.abschnittMarke("bruellt"), () -> b.bruelle(level, 0.6f));
        return b;
    }

    @Override
    protected KataklysmenConfig.BossWerte werte() {
        return KataklysmenConfig.LICHTSCHLINGER_WERTE;
    }

    @Override
    protected double phase2Ab() {
        return KataklysmenConfig.LICHTSCHLINGER_PHASE2_AB.get();
    }

    @Override
    protected double phase3Ab() {
        return KataklysmenConfig.LICHTSCHLINGER_PHASE3_AB.get();
    }

    @Override
    protected String schule() {
        return "eldritch";
    }

    @Override
    protected boolean resistent(DamageSource s) {
        return schule(s, "eldritch");
    }

    /** Heilig: Iron's Heilig-Schule (sunbeam, guiding_bolt ...). Er wird von Licht geschwaecht. */
    @Override
    protected boolean schwach(DamageSource s) {
        return schule(s, "holy");
    }

    /** Alle Altaere brennen: Er nimmt mehr Schaden als sonst. Alle sind dunkel: Er nimmt nur einen Bruchteil. Dazwischen gleichmaessig. */
    public double altarFaktor(ServerLevel l) {
        if (altaere.isEmpty()) return 1;
        return Mth.lerp(brennende(l) / (double) altaere.size(), KataklysmenConfig.ALTAR_DUNKEL.get(), KataklysmenConfig.ALTAR_HELL.get());
    }

    /** Im Dunkeln haelt er auch gegen die staerkste Gruppe laenger durch. Schneller als vorgesehen faellt er durch Altaere nie. */
    @Override
    protected double vorratFaktor() {
        return level() instanceof ServerLevel l ? Math.min(1, altarFaktor(l)) : 1;
    }

    @Override
    protected double mindestFaktor() {
        return 1 + KataklysmenConfig.HUNGER_STAERKE.get() * hunger();
    }

    /** Brennende Altaere halten ihn schwach, dunkle schuetzen ihn; in Phase 3 ist der freie Kern ein Schwachpunkt fuer Geschosse. */
    @Override
    protected float schadenFaktor(DamageSource s) {
        float f = 1f;
        if (level() instanceof ServerLevel l) f = (float) altarFaktor(l);
        if (phase() == 3 && kernGetroffen(s)) f *= KataklysmenConfig.KERN_FAKTOR.get().floatValue();
        return f;
    }

    /** Der Kern sitzt in der Brust, zwischen 40 und 75 % seiner Hoehe (haengt er, von oben gezaehlt). */
    boolean kernGetroffen(DamageSource s) {
        if (!(s.getDirectEntity() instanceof Projectile pr) || pr == s.getEntity()) return false;
        double y = pr.getY() - getY(), h = (hat(HAENGT) ? haengtTief() - y : y) / Math.max(0.1, getBbHeight());
        return h >= 0.4 && h <= 0.75;
    }

    @Nullable
    LichtschlingerArena arena() {
        return kampf != null && kampf.layout instanceof LichtschlingerArena a ? a : null;
    }

    // ------------------------------------------------------------------ Haltung

    /** Er zerfliesst vor jedem Phasenwechsel; danach stuerzt er vom Balken (2) oder saugt am Gipfel den Sonnenring leer (3). */
    @Override
    protected String abschnittClip(Ablauf a) {
        return a == Ablauf.WECHSEL ? "wechsel" + phase() : super.abschnittClip(a);
    }

    /** Die Aufgaben bestimmen die Haltung, solange kein Schlag laeuft: So stimmt sie auch, wenn sich Fenster ueberlappen. */
    @Override
    protected String grundhaltung() {
        return hat(VERSUNKEN) ? "unten" : hat(HAENGT) ? "haengt" : hat(GREIFT) ? "greift" : hat(LEUCHTET) || hat(GIER) ? "offen" : hat(BLENDET) ? "blendet" : hat(FRISST) ? "saugt" : hat(GEHT) ? "gehen" : "ruhe";
    }

    /** Zwei der gestohlenen Laternen brennen immer, die anderen erst mit dem gefressenen Licht. */
    @Override
    public boolean zeigt(String knochen) {
        return !knochen.startsWith("licht") || knochen.charAt(5) - '0' < 2 + Math.round(hunger() * 4);
    }

    @Override
    public boolean verborgen() {
        return hat(WEG);
    }

    @Override
    public boolean kopfueber() {
        return hat(HAENGT);
    }

    /** Haengt er, ist der Kopf unten. */
    @Override
    protected double augen() {
        return hat(HAENGT) ? 0.5 * getScale() : super.augen();
    }

    @Override
    public boolean isPickable() {
        return !hat(VERSUNKEN) && super.isPickable();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource s) {
        return super.isInvulnerableTo(s) || hat(VERSUNKEN) && !s.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    /** So tief unter dem Balken sind seine Fuesse im Spiel, wenn er haengt (das Modell steht dann auf dem Kopf). */
    private double haengtTief() {
        return takt().clip("haengt").werte().get("tief") * getScale();
    }

    private Vec3 haengeOrt(Vec3 balken) {
        return balken.subtract(0, haengtTief(), 0);
    }

    /** Wo gerade sein Maul ist. */
    private Vec3 maul() {
        return ort(hat(HAENGT) ? takt().clip("spuckt").orte().get("los") : takt().clip("saugt").orte().get("maul"));
    }

    private Vec3 kern() {
        return position().add(0, hat(HAENGT) ? haengtTief() - getBbHeight() * 0.62 : getBbHeight() * 0.62, 0);
    }

    // ------------------------------------------------------------------ Gefressenes Licht

    public float hunger() {
        return entityData.get(HUNGER);
    }

    /** Gefressenes Licht 0-1: mehr Laternen brennen an ihm, er ist groesser (scale) und staerker (Schaden). */
    public void setHunger(float h) {
        h = Mth.clamp(h, 0f, 1f);
        entityData.set(HUNGER, h);
        getAttribute(Attributes.SCALE).setBaseValue(1.0 + KataklysmenConfig.HUNGER_WACHSTUM.get() * h);
        AttributeInstance a = getAttribute(Attributes.ATTACK_DAMAGE);
        if (a != null) {
            a.removeModifier(HUNGER_MOD);
            if (h > 0f) a.addTransientModifier(new AttributeModifier(HUNGER_MOD, KataklysmenConfig.HUNGER_STAERKE.get() * h, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        lichtLeiste.setProgress(h);
    }

    public List<UUID> altaere() {
        return altaere;
    }

    /** Leben einer Schattenhand in diesem Kampf. */
    double handLeben() {
        return teilLeben(KataklysmenConfig.HAND_LEBEN);
    }

    public List<AltarEntity> altarListe(ServerLevel l) {
        List<AltarEntity> out = new ArrayList<>();
        for (UUID id : altaere) if (l.getEntity(id) instanceof AltarEntity a) out.add(a);
        return out;
    }

    public int brennende(ServerLevel l) {
        int n = 0;
        for (AltarEntity a : altarListe(l)) if (a.brennt()) n++;
        return n;
    }

    /** Der Altar, zu dem er unterwegs ist oder an dem er saugt. */
    @Nullable
    public UUID frassZiel() {
        return frassZiel;
    }

    public List<UUID> haende(AufgabeFenster f) {
        return haende.getOrDefault(f, List.of());
    }

    /** Licht fliegt von dieser Stelle in sein Maul. */
    private void fliegt(ServerLevel l, Vec3 von, float groesse) {
        EffektEntity.wurf(l, von, maul(), 14, 1.5, LICHT, groesse);
    }

    private static final double ALTAR_UMKREIS = 10;

    /** Ein brennender Altar erlischt, und mit ihm die Lampen ringsum: Das gefressene Licht steigt. */
    public void altarFressen(ServerLevel l, AltarEntity a) {
        if (!a.brennt()) return;
        Vec3 sonne = a.sonne();
        if (a.getUUID().equals(frassZiel)) saugenEnde(l);
        else if (ablauf() != Ablauf.WECHSEL) SchattenstrangEntity.erzeuge(l, true, () -> sonne, this::maul, 7, 8, 1f);
        a.loeschen();
        LichtschlingerArena ar = arena();
        if (ar != null) ar.lampen(l, a.position(), 0, ALTAR_UMKREIS, false);
        setHunger(hunger() + KataklysmenConfig.ALTAR_LICHT.get().floatValue());
        // Ein laufender Schlag geht vor: Eine neue Animation wuerde ihn abbrechen
        if (angreifbar() && !hat(HAENGT) && !hat(VERSUNKEN) && aktionName().isEmpty()) aktion("schluckt");
        ton(l, SoundEvents.GENERIC_EAT, 4f, 0.6f);
        ton(l, SoundEvents.SCULK_CATALYST_BLOOM, 4f, 0.6f);
        altarStand(l, "aus");
    }

    // ------------------------------------------------------------------ Hinweise zu den Altaeren

    private static final int MAHNUNG_SEK = 12;
    /** Sekunden, die schon alle Altaere dunkel sind. */
    private int dunkelSek;
    /** Diese Spieler haben in dieser Phase schon Licht oder eine Fackel bekommen. */
    private final Set<UUID> versorgt = new HashSet<>();

    private void hinweis(ServerLevel l, String was, ChatFormatting farbe, Object... werte) {
        Component c = Component.translatable("kataklysmen.altar." + was, werte).withStyle(farbe, ChatFormatting.BOLD);
        for (ServerPlayer p : lebende(l)) p.displayClientMessage(c, true);
    }

    /** Ein Altar ging an oder aus: Wie viele brennen noch? */
    private void altarStand(ServerLevel l, String was) {
        int n = brennende(l);
        dunkelSek = 0;
        if (n == 0) hinweis(l, "alle_dunkel", ChatFormatting.LIGHT_PURPLE);
        else hinweis(l, was, was.equals("an") ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE, n, altaere.size());
    }

    /** Wer gar kein Licht dabeihat, bekommt eine Fackel: Ohne sie waere er gegen die Dunkelheit machtlos. */
    private void fackelGeben(ServerPlayer p) {
        if (p.isSpectator() || AltarEntity.hatLicht(p)) return;
        ItemStack s = new ItemStack(Items.TORCH);
        if (!p.getInventory().add(s)) p.drop(s, false);
        p.sendSystemMessage(Component.translatable("kataklysmen.altar.fackel").withStyle(ChatFormatting.GOLD));
    }

    /** Ueber dunklen Altaeren steigen blaue Funken auf, damit man sie auf jeder Ebene findet. */
    private void dunkleZeigen(ServerLevel l) {
        if (ablauf() != Ablauf.KAMPF) return;
        for (AltarEntity a : altarListe(l)) if (!a.brennt())
            for (int i = 0; i < 4; i++) l.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, a.getX() + random.nextGaussian() * 0.12, a.getY() + 1.2 + random.nextDouble() * 7, a.getZ() + random.nextGaussian() * 0.12, 0, 0, 1, 0, 0.04);
    }

    /** Ein Spieler hat einen Altar neu entzuendet: Das Licht ist zurueck, auch in den Lampen ringsum. */
    void altarEntzuendet(AltarEntity a, ServerPlayer p) {
        setHunger(hunger() - KataklysmenConfig.ALTAR_LICHT.get().floatValue());
        if (!(level() instanceof ServerLevel l)) return;
        LichtschlingerArena ar = arena();
        if (ar != null) for (int i = 0; i < 5; i++) {
            int n = i;
            spaeterFest(1 + i * 2, () -> ar.lampen(l, a.position(), n * ALTAR_UMKREIS / 5, (n + 1) * ALTAR_UMKREIS / 5, a.brennt()));
        }
        ton(l, SoundEvents.WARDEN_HURT, 3f, 1.2f);
        altarStand(l, "an");
    }

    /**
     * Lichtfrass: Lichtquellen der Spieler (Whitelist der Arena) im Umkreis werden abgebaut, nur in der Halle, und die Lampen der
     * Kulisse gehen aus; mit {@code altaereAuch} erloeschen auch die Altaere darin. Jede gefressene Quelle laesst das gefressene
     * Licht steigen.
     * @return Zahl der abgebauten Lichtquellen
     */
    public int lichtfrass(ServerLevel l, Vec3 mitte, double radius, boolean altaereAuch) {
        return fressen(l, mitte, radius, -2, 6, altaereAuch);
    }

    /** Das ganze Licht des Tempels auf allen Ebenen (Phase 2: ohne die Altaere; Grosser Hunger: auch sie). */
    public int allesLicht(ServerLevel l, boolean altaereAuch) {
        LichtschlingerArena a = arena();
        return a == null ? 0 : fressen(l, Vec3.atBottomCenterOf(a.ursprung()), a.weite() + 1, LichtschlingerArena.UNTEN, LichtschlingerArena.OBEN, altaereAuch);
    }

    private int fressen(ServerLevel l, Vec3 mitte, double radius, int tief, int hoch, boolean altaereAuch) {
        int n = 0;
        LichtschlingerArena a = arena();
        if (a != null) {
            TagKey<Block> licht = ArenaEvents.whitelist(EventType.EWIGE_NACHT.boss);
            BlockPos c = BlockPos.containing(mitte);
            int ri = (int) Math.ceil(radius);
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-ri, tief, -ri), c.offset(ri, hoch, ri))) {
                if (Math.hypot(p.getX() + 0.5 - mitte.x, p.getZ() + 0.5 - mitte.z) > radius || !l.getBlockState(p).is(licht) || !a.inHalle(p)) continue;
                l.removeBlock(p, false);
                l.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.1, 0.1, 0.1, 0.01);
                if (n < 16) fliegt(l, Vec3.atCenterOf(p), 0.3f);
                n++;
            }
        }
        if (n > 0) setHunger(hunger() + n * KataklysmenConfig.FACKEL_LICHT.get().floatValue());
        if (altaereAuch) for (AltarEntity al : altarListe(l)) {
            double y = al.getY() - mitte.y;
            if (al.brennt() && y >= tief && y <= hoch && Math.hypot(al.getX() - mitte.x, al.getZ() - mitte.z) <= radius) altarFressen(l, al);
        }
        l.playSound(null, mitte.x, mitte.y, mitte.z, SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.HOSTILE, 3f, 0.5f);
        return n;
    }

    /** Die Lampen der Kulisse gehen nacheinander aus (oder an), von dieser Stelle nach aussen, beginnend nach {@code ab} Ticks. */
    private void lichterwelle(ServerLevel l, Vec3 mitte, int ab, boolean an) {
        LichtschlingerArena a = arena();
        if (a != null) for (int i = 0; i < 30; i++) {
            int n = i;
            spaeterFest(ab + i, () -> a.lampen(l, mitte, n * 2, n * 2 + 2, an));
        }
    }

    // ------------------------------------------------------------------ Altaere aussaugen

    /** Waehlt einen brennenden Altar und saugt ihn aus. */
    @Nullable
    public AltarEntity altarAnvisieren(ServerLevel l) {
        List<AltarEntity> brennen = altarListe(l).stream().filter(AltarEntity::brennt).toList();
        if (brennen.isEmpty() || arena() == null) return null;
        AltarEntity a = brennen.get(random.nextInt(brennen.size()));
        anvisieren(l, a);
        return a;
    }

    /** Er kriecht als Schatten zu diesem Altar und saugt ihn aus. Eine Lichtsaeule darueber zeigt auf jeder Ebene, welcher es ist. */
    public void anvisieren(ServerLevel l, AltarEntity a) {
        LichtschlingerArena ar = arena();
        frassZiel = a.getUUID();
        ton(l, SoundEvents.WARDEN_SNIFF, 4f, 0.6f);
        hinweis(l, "sucht", ChatFormatting.LIGHT_PURPLE);
        schleiche(l, "altar", ar.frassOrt(a.nr), a.position(), KataklysmenConfig.ALTAR_FRASS_WARNUNG_TICKS.get(), () -> saugen(l, a));
    }

    /** Er beugt sich ueber den Altar, dessen Licht stroemt in sein Maul. */
    private void saugen(ServerLevel l, AltarEntity a) {
        if (!a.getUUID().equals(frassZiel) || !a.brennt()) {
            saugenEnde(l);
            return;
        }
        int warn = KataklysmenConfig.ALTAR_FRASS_WARNUNG_TICKS.get();
        aktionAus();
        flag(FRISST, true);
        saugt = true;
        stoerung = 0;
        wende(a.position());
        blickFest(warn);
        a.saugen(true);
        lichtstrang = SchattenstrangEntity.erzeuge(l, true, a::sonne, this::maul, 10, warn - 10, 1.3f);
        kreis(a.position(), 2.4, Telegraph.VIOLETT, warn);
        ton(l, SoundEvents.WARDEN_SONIC_CHARGE, 4f, 0.7f);
        basisangriff("altar", warn + 1);
        hinweis(l, "saugt", ChatFormatting.GOLD, stoerTreffer(l));
        spaeter(warn, () -> {
            if (saugt) altarFressen(l, a);
        });
    }

    /** Er hoert auf zu saugen, der Altar brennt weiter (ausser er erlischt im selben Augenblick). */
    private void saugenEnde(ServerLevel l) {
        if (frassZiel != null && l.getEntity(frassZiel) instanceof AltarEntity a) a.saugen(false);
        frassZiel = null;
        saugt = false;
        flag(FRISST, false);
        if (lichtstrang != null) lichtstrang.loslassen();
        lichtstrang = null;
    }

    /** So viele Treffer der Spieler braucht es, bis er sich beim Saugen verschluckt. */
    public int stoerTreffer(ServerLevel l) {
        return Math.round(KataklysmenConfig.ALTAR_STOER_TREFFER.get() * (1 + 0.5f * Math.max(0, lebende(l).size() - 1)));
    }

    /** Treffer beim Saugen: Nach genug davon verschluckt er sich. Jeder klingt hoeher als der letzte. */
    @Override
    public boolean hurt(DamageSource s, float amount) {
        boolean getroffen = super.hurt(s, amount);
        if (!getroffen || !saugt || !(s.getEntity() instanceof ServerPlayer) || !(level() instanceof ServerLevel l)) return getroffen;
        int noetig = stoerTreffer(l);
        stoerung++;
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 4f, 0.6f + stoerung / (float) noetig);
        Vec3 m = maul();
        l.sendParticles(ParticleTypes.END_ROD, m.x, m.y, m.z, 4 + stoerung * 2, 0.3, 0.3, 0.3, 0.12);
        if (stoerung < noetig) hinweis(l, "saugt", ChatFormatting.GOLD, noetig - stoerung);
        else if (isAlive()) {
            hinweis(l, "gerettet", ChatFormatting.GREEN);
            saugenEnde(l);
            schlage("verschluckt", 0);
            blickFest(marke("frei"));
            verwundbarMachen();
            ton(l, SoundEvents.WARDEN_HURT, 5f, 0.6f);
            l.sendParticles(ParticleTypes.END_ROD, m.x, m.y, m.z, 60, 0.4, 0.4, 0.4, 0.3);
        }
        return getroffen;
    }

    // ------------------------------------------------------------------ Bewegung, Teile

    /** Zwischen den Angriffen schleicht er auf seiner Ebene auf das Ziel zu. Waehrend einer Aufgabe bleibt er stehen. */
    @Override
    protected void bewegen(ServerLevel l) {
        if (hat(HAENGT) && balken != null) setPos(haengeOrt(balken));
        ServerPlayer p = gegenueber(l);
        boolean geht = false;
        if (p != null && !hat(VERSUNKEN)) {
            if (!saugt) blicke(p.getEyePosition());
            double weit = Math.hypot(p.getX() - getX(), p.getZ() - getZ());
            boolean steht = !aktionName().isEmpty() || jetzt < stehtBis || (flags() & (MAUL | FRISST | GIER | HAENGT | BLENDET | GREIFT | LEUCHTET)) != 0;
            if (angreifbar() && !steht && Math.abs(p.getY() - getY()) < 3 && weit > 3.2 * getScale())
                geht = gehe(p.position(), takt().clip("gehen").werte().get("tempo") * getScale() * (phase() == 3 ? 1.25 : 1), false);
        }
        if (!geht && ablauf() == Ablauf.KAMPF && (flags() & (VERSUNKEN | HAENGT | WEG)) == 0) stehe(false);
        if (geht != hat(GEHT)) flag(GEHT, geht);
        if (geht && jetzt % 18 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.SCULK_BLOCK_STEP, SoundSource.HOSTILE, 2.5f, 0.5f);
        if (geht && jetzt % 4 == 0) schwaerze(l, position(), 3, 1);
    }

    /** Ein Ton von ihm, je mehr Licht er gefressen hat, desto tiefer. */
    private void ton(ServerLevel l, SoundEvent s, float laut, float hoehe) {
        l.playSound(null, getX(), getY() + 2, getZ(), s, SoundSource.HOSTILE, laut, hoehe * tonhoehe());
    }

    float tonhoehe() {
        return 1f - 0.4f * hunger();
    }

    private void bruelle(ServerLevel l, float hoehe) {
        ton(l, SoundEvents.WARDEN_ROAR, 5f, hoehe);
        beben(1.3, 60, 30);
    }

    private static void schwaerze(ServerLevel l, Vec3 m, int zahl, double breit) {
        l.sendParticles(ParticleTypes.SQUID_INK, m.x, m.y + 0.1, m.z, zahl, breit * 0.5, 0.05, breit * 0.5, 0.02);
    }

    /** Unter dem Balken sammelt sich Dunkelheit: Hier kommt er gleich heraus. */
    private void tropfen(ServerLevel l, @Nullable Vec3 balken) {
        if (balken == null) return;
        l.sendParticles(ParticleTypes.FALLING_OBSIDIAN_TEAR, balken.x, balken.y - 0.2, balken.z, 12, 1, 0.05, 1, 0);
        l.sendParticles(ParticleTypes.SQUID_INK, balken.x, balken.y - 0.3, balken.z, 8, 0.8, 0.1, 0.8, 0.02);
    }

    /** Etwas Schweres schlaegt hier auf. */
    private void aufprall(ServerLevel l, Vec3 m, double staerke) {
        l.playSound(null, m.x, m.y, m.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 5f, 0.4f);
        l.playSound(null, m.x, m.y, m.z, SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.HOSTILE, 5f, 0.5f);
        EffektEntity.truemmer(l, m, 12, 0.5, SCHWARZ);
        schwaerze(l, m, 40, 4);
        beben(staerke, 40, 16);
    }

    @Override
    protected void teileFuehren(ServerLevel l) {
        nebelFuehren(l);
        if (landung != null && ablauf() == Ablauf.KAMPF) {
            // Der Auftritt ist vorbei, spaetestens jetzt steht er unten
            flag(HAENGT, false);
            if (!unterwegs()) setPos(landung);
            landung = null;
            balken = null;
        }
        if (hat(GIER) && jetzt >= gierBis) flag(GIER, false);
        // Als Pfuetze folgt er dem Boden, ueber Stufen und Kanten
        if (hat(VERSUNKEN) && !hat(WEG) && unterwegs()) {
            double y = Boden.unter(l, getX(), getY() + 1.2, getZ(), 10);
            if (Double.isNaN(y)) y = Boden.unter(l, getX(), getY() + 14, getZ(), 16);
            if (!Double.isNaN(y)) setPos(getX(), y, getZ());
            schwaerze(l, position(), 5, 1.6);
            if (jetzt % 5 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 3f, 0.5f);
        }
        if (frassZiel != null && jetzt % 2 == 0 && l.getEntity(frassZiel) instanceof AltarEntity a)
            for (int i = 0; i < 9; i++) l.sendParticles(ParticleTypes.END_ROD, a.getX() + random.nextGaussian() * 0.15, a.getY() + 2 + random.nextDouble() * 18, a.getZ() + random.nextGaussian() * 0.15, 0, 0, 1, 0, 0.12);
        kleckse.removeIf(k -> jetzt >= k.bis);
        if (jetzt % 4 == 0) dunkleZeigen(l);
        if (jetzt % 4 == 0) for (Klecks k : kleckse) schwaerze(l, k.mitte, 8, KLECKS_R);
        if (angriffeAus || phase() > 2 || !angreifbar() || jetzt < pauseBis) return;
        // Nur in einer Angriffspause: Der Weg zum Altar hat eigene Animationen
        if (jetzt >= naechsterFrass && !angriffLaeuft() && aktionName().isEmpty()) {
            naechsterFrass = jetzt + 20L * KataklysmenConfig.ALTAR_FRASS_SEK.get();
            altarAnvisieren(l);
        }
    }

    // ------------------------------------------------------------------ Phasen, Sekunde

    @Override
    protected void phaseGewechselt(ServerLevel l, int neu) {
        flag(GEHT, false);
        versorgt.clear();
        naechsterFrass = Math.max(naechsterFrass, pauseBis + 40);
        LichtschlingerArena a = arena();
        boolean bild = !abschnitteAus && a != null;
        if (bild) {
            saugenEnde(l);
            kleckse.clear();
            // Haengt er, faellt er erst herunter; steckt er im Schatten (nur wenn das Leben von aussen gesetzt wurde), kommt er hier heraus
            if (hat(HAENGT)) fahre(fuss(), 5, STUERZEND, () -> {});
            else if (hat(VERSUNKEN)) fahre(a.naechster("schatten", position()), 1, GLEICH, () -> {});
            for (int f : new int[]{HAENGT, VERSUNKEN, WEG}) flag(f, false);
            balken = null;
        }
        ton(l, SoundEvents.WARDEN_DIG, 5f, 0.6f);
        if (neu == 2) zurGrube(l, bild ? a : null);
        else zumGipfel(l, bild ? a : null);
        spaeterFest(abschnittMarke("bruellt"), () -> bruelle(l, neu == 2 ? 0.5f : 0.4f));
    }

    /** Zweite Phase: Er quillt aus dem Balken, stuerzt durch die Bruecke in die Grube, und das Licht geht aus, von dort nach aussen. */
    private void zurGrube(ServerLevel l, @Nullable LichtschlingerArena a) {
        int platzt = abschnittMarke("platzt");
        Vec3 grube = a == null ? fuss() : a.ort("kern");
        if (a != null) {
            int kommt = abschnittMarke("kommt"), los = abschnittMarke("los");
            Vec3 oben = a.ort("decke");
            einsturzZeichen(a, "bruecke", platzt);
            spaeterFest(kommt - 3, () -> fahre(haengeOrt(oben), 2, GLEICH, () -> {}));
            for (int i = 4; i < kommt + 6; i += 4) spaeterFest(i, () -> tropfen(l, oben));
            spaeterFest(kommt, () -> {
                flag(HAENGT, true);
                balken = oben;
                ton(l, SoundEvents.WARDEN_EMERGE, 5f, 0.8f);
            });
            spaeterFest(los, () -> {
                flag(HAENGT, false);
                balken = null;
                fahre(grube, platzt - los, STUERZEND, () -> {});
            });
            spaeterFest(platzt - 2, () -> {
                if (a.einsturz(l, "bruecke") > 0) l.playSound(null, oben.x, oben.y - 14, oben.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4f, 0.6f);
            });
            lichterwelle(l, grube, platzt, false);
        }
        spaeterFest(platzt, () -> {
            allesLicht(l, false);
            aufprall(l, grube, 1.8);
        });
    }

    /** Dritte Phase: Am Gipfel stroemt alles Licht in ihn, aus dem Sonnenring und den Altaeren, bis die Brust aufreisst. Der Ring bricht. */
    private void zumGipfel(ServerLevel l, @Nullable LichtschlingerArena a) {
        int platzt = abschnittMarke("platzt");
        if (a != null) {
            int kommt = abschnittMarke("kommt"), sog = abschnittMarke("sog");
            Vec3 gipfel = a.ort("gipfel"), ring = a.ort("ring");
            spaeterFest(kommt - 3, () -> fahre(gipfel, 2, GLEICH, () -> {}));
            spaeterFest(sog, () -> {
                ton(l, SoundEvents.WARDEN_SONIC_CHARGE, 6f, 0.5f);
                for (AltarEntity al : altarListe(l)) if (al.brennt()) {
                    al.saugen(true);
                    SchattenstrangEntity.erzeuge(l, true, al::sonne, this::maul, 12, platzt - sog - 12, 1.4f);
                }
                if (!a.orte("ring").isEmpty()) for (int s = -1; s <= 1; s += 2) {
                    Vec3 rand = ring.add(s * 7.5, -2, 0);
                    SchattenstrangEntity.erzeuge(l, true, () -> rand, this::maul, 8, platzt - sog - 8, 1.8f);
                }
            });
            // Ein Stueck Sonne nach dem anderen verglimmt und fliegt ihm ins Maul
            List<Vec3> sonne = new ArrayList<>(a.orte("sonne"));
            Collections.shuffle(sonne, new Random(random.nextLong()));
            for (int i = 0; i < sonne.size(); i++) {
                Vec3 p = sonne.get(i);
                boolean sichtbar = i % 2 == 0;
                spaeterFest(sog + 2 + i * Math.max(1, platzt - sog - 6) / sonne.size(), () -> {
                    a.verglimmen(l, p);
                    if (sichtbar) fliegt(l, p, 0.6f);
                });
            }
            lichterwelle(l, gipfel, sog, false);
        }
        spaeterFest(platzt, () -> {
            // Alle Altaere erloeschen, der Kern liegt frei
            for (AltarEntity al : altarListe(l)) altarFressen(l, al);
            Vec3 k = kern();
            ton(l, SoundEvents.WARDEN_SONIC_BOOM, 5f, 0.5f);
            l.sendParticles(ParticleTypes.END_ROD, k.x, k.y, k.z, 120, 0.4, 0.4, 0.4, 0.4);
            l.sendParticles(ParticleTypes.FLASH, k.x, k.y, k.z, 1, 0, 0, 0, 0);
            beben(1.8, 60, 24);
            if (a != null && a.einsturz(l, "ring") > 0) l.playSound(null, getX(), getY() + 10, getZ(), SoundEvents.ANVIL_DESTROY, SoundSource.HOSTILE, 6f, 0.4f);
        });
    }

    @Override
    protected void sekunde(ServerLevel l, List<ServerPlayer> lebende) {
        for (ServerPlayer p : List.copyOf(lichtLeiste.getPlayers())) if (!lebende.contains(p)) lichtLeiste.removePlayer(p);
        for (ServerPlayer p : lebende) lichtLeiste.addPlayer(p);
        for (ServerPlayer p : lebende) if (kleckse.stream().anyMatch(k -> aufEbene(p, k.mitte.y) && Math.hypot(p.getX() - k.mitte.x, p.getZ() - k.mitte.z) <= KLECKS_R + 0.2)) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1), this);
            treffeSicher(p, schaden() * 0.12f);
        }
        if (ablauf() == Ablauf.KAMPF) for (ServerPlayer p : lebende) if (versorgt.add(p.getUUID())) fackelGeben(p);
        if (ablauf() != Ablauf.KAMPF || altaere.isEmpty() || brennende(l) > 0) dunkelSek = 0;
        else if (++dunkelSek % MAHNUNG_SEK == 0) hinweis(l, "alle_dunkel", ChatFormatting.LIGHT_PURPLE);
        if (hat(VERSUNKEN)) return;
        // Der Kern leuchtet heller, je mehr Licht er gefressen hat
        Vec3 k = kern();
        l.sendParticles(ParticleTypes.END_ROD, k.x, k.y, k.z, 1 + Math.round(hunger() * 6), 0.2, 0.3, 0.2, 0.005);
        // Leiser Herzschlag und Fluestern (Platzhalter-Sounds), die Tonhoehe faellt mit dem gefressenen Licht
        if (tickCount % 40 < 20) ton(l, SoundEvents.WARDEN_HEARTBEAT, 1.5f, 1f);
        if (random.nextInt(4) == 0) ton(l, ModRegistry.SOUND_FLUESTERN.get(), 2f, 1f);
    }

    // ------------------------------------------------------------------ Schwarzer Nebel

    /** Hoehen ueber dem Ursprung: So weit steigt er ueber dem Boden und ueber der mittleren Ebene, darunter ist er versunken. */
    private static final double NEBEL_BODEN = 3.2, NEBEL_MITTE = 9.7, NEBEL_AUS = -8, NEBEL_TEMPO = 0.09;
    /** Ab diesem Blocklicht weicht der Nebel: neben Altaeren, Fackeln und Laternen. */
    public static final int NEBEL_LICHT = 9;
    private double nebel = NEBEL_AUS, nebelZiel = NEBEL_AUS;

    /** Wo der Nebel steht oder gleich steht, wirft kein Sprungfeld hin, auch wenn die Ebene schon wieder frei ist. */
    @Override
    protected boolean unbrauchbar(Vec3 q) {
        double hoch = Math.max(phase() == 3 ? NEBEL_BODEN : NEBEL_AUS, Math.max(nebel, nebelZiel));
        return hoch > NEBEL_AUS && q.y + 1 < kampf.origin.getY() + hoch;
    }

    /** Der Nebel quillt aus der Grube: Mit dem Boden ist auch sie verloren. */
    @Override
    protected boolean grubeMit() {
        return true;
    }

    /** Ab Phase 2 quillt er aus der Grube ueber jede Ebene, die gesperrt ist. In Phase 3 faellt er nicht mehr unter den Boden. */
    private void nebelFuehren(ServerLevel l) {
        LichtschlingerArena a = arena();
        if (a == null || !a.mitEbenen()) return;
        boolean unten = phase() == 3 && jetzt >= pauseBis || phase() >= 2 && ebenen().sperrt(Ebenen.Stock.BODEN);
        double soll = !unten ? NEBEL_AUS : ebenen().sperrt(Ebenen.Stock.MITTE) ? NEBEL_MITTE : NEBEL_BODEN;
        nebelZiel = soll;
        nebel += Mth.clamp(soll - nebel, -NEBEL_TEMPO, NEBEL_TEMPO);
        if (nebel <= NEBEL_AUS || jetzt % 10 != 0 || !kampf.alleFenster().stream().allMatch(AufgabeFenster::beendet)) return;
        for (ServerPlayer p : lebende(l)) {
            if (!imNebel(p) || l.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, BlockPos.containing(p.getEyePosition())) >= NEBEL_LICHT) continue;
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 50, 1, false, false, true), this);
            if (jetzt % 20 == 0) Debuffs.add(p, DebuffType.SCHLAFLOS, 0.04f);
            if (jetzt % 40 == 0) p.playNotifySound(ModRegistry.SOUND_FLUESTERN.get(), SoundSource.HOSTILE, 1.5f, 0.6f);
        }
    }

    /** Steckt dieser Spieler bis ueber die Augen im schwarzen Nebel? */
    public boolean imNebel(ServerPlayer p) {
        return nebel > NEBEL_AUS && p.getEyeY() < kampf.origin.getY() + nebel;
    }

    @Override
    protected double schwarzerNebel() {
        return nebel <= NEBEL_AUS ? KEIN_NEBEL : nebel;
    }

    @Override
    public boolean nachwirkung() {
        return !kleckse.isEmpty();
    }

    // ------------------------------------------------------------------ Eigene Angriffe

    @Override
    public List<String> angriffsNamen() {
        return List.of("krallen", "schattenhaende", "verschlingen", "dunkelheitspuls", "versinken", "sturz", "speere", "lichtfrass", "schere", "hatz", "faecher", "flut", "finsternis");
    }

    @Override
    public void starteAngriff(ServerLevel l, String name, ServerPlayer t) {
        switch (name) {
            case "krallen" -> krallen(l, t);
            case "schattenhaende" -> schattenhaende(l, t);
            case "verschlingen" -> verschlingen(l, t);
            case "dunkelheitspuls" -> dunkelheitspuls(l);
            case "versinken" -> versinken(l, t);
            case "sturz" -> sturz(l, t);
            case "speere" -> speere(l, t);
            case "lichtfrass" -> lichtfrassAngriff(l, t);
            case "schere" -> schere(l, t);
            case "hatz" -> hatz(l, t);
            case "faecher" -> lichtfaecher(l, t);
            case "flut" -> nachtflut(l, t);
            case "finsternis" -> finsternis(l);
            default -> super.starteAngriff(l, name, t);
        }
    }

    private final Ebenen ebenen = new Ebenen(this, ParticleTypes.SCULK_SOUL, SoundEvents.SCULK_SHRIEKER_SHRIEK);

    @Override
    public Ebenen ebenen() {
        return ebenen;
    }

    @Override
    protected void geheZu(ServerLevel l, Vec3 ort) {
        schleiche(l, "versinken", ort, null, 0, () -> {});
    }

    @Override
    protected Set<String> wandert() {
        return Set.of("versinken", "sturz", "hatz");
    }

    /** Die Auswahl richtet sich danach, wo das Ziel steht: vor ihm, weit weg oder auf einer anderen Ebene. */
    @Override
    protected void angriffe(ServerLevel l, int ph, Optionen o) {
        ServerPlayer t = o.ziel;
        double weit = Math.hypot(t.getX() - getX(), t.getZ() - getZ()) / getScale();
        boolean eben = Math.abs(t.getY() - getY()) < 2.5;
        o.add("krallen", eben && weit < 6 ? 3.5 : 0, 0);
        o.add("verschlingen", eben && weit < 10 ? 2 : 0, 9);
        o.add("dunkelheitspuls", eben && weit < 10 ? 2 : 0, 7);
        o.add("schattenhaende", !eben ? 3 : 2, 6);
        o.add("speere", weit > 5 || !eben ? 2.5 : 0.6, 4);
        o.add("versinken", schattenBei(t) == null ? 0 : !eben || weit > 9 ? 5 : 1, 7);
        o.add("sturz", ph == 1 ? 1.2 : 2, 16);
        o.add("schere", !eben ? 3 : weit > 4 ? 2.5 : 1, 6);
        o.add("hatz", weit > 5 || !eben ? 3 : 1, 12);
        o.add("faecher", eben && weit < 16 ? 2.5 : 0, 9);
        o.add("flut", ph >= 2 ? 2.5 : 0, 10);
        o.add("finsternis", ph == 3 ? 5 : 0, 45);
        o.add("lichtfrass", !lichtBei(l, t) ? 0.4 : ph == 1 ? 1.5 : 3, 10);
    }

    /** Ein Ziel und so viele weitere, wie die Teilnehmerzahl erlaubt, in zufaelliger Folge. */
    private List<ServerPlayer> ziele(ServerLevel l, @Nullable ServerPlayer zuerst) {
        List<ServerPlayer> alle = new ArrayList<>(lebende(l));
        Collections.shuffle(alle, new Random(random.nextLong()));
        if (zuerst != null && alle.remove(zuerst)) alle.add(0, zuerst);
        return List.copyOf(alle.subList(0, Math.min(alle.size(), Skalierung.maxZiele(alle.size()))));
    }

    private static final double KRALLEN_WEIT = 4.8, KRALLEN_HALB = 70, KRALLEN_SCHRITT = 2.2, BISS_R = 2.6, AUFTAUCH_R = 2.6, STURZ_R = 3.4, KLECKS_R = 2.2, SPEER_R = 1.4;

    /** Zwei Hiebe mit den ueberlangen Armen, dazwischen setzt er einen Schritt nach vorn. */
    public void krallen(ServerLevel l, ServerPlayer t) {
        wende(t.position());
        schlage("krallen", 0);
        int t1 = marke("treffer1"), setzt = marke("setzt"), t2 = marke("treffer2");
        blickFest(t2 + 6);
        float yaw = getYRot();
        Vec3 m = fuss(), v = Vec3.directionFromRotation(0, yaw).scale(KRALLEN_SCHRITT * getScale());
        double y = stand(m.x + v.x, m.z + v.z, false);
        Vec3 vor = Double.isNaN(y) || Math.abs(y - m.y) > 1.1 ? m : new Vec3(m.x + v.x, y, m.z + v.z);
        zeichen(Art.KEGEL, Telegraph.WEISS, m, KRALLEN_WEIT * getScale(), KRALLEN_HALB, yaw, t1);
        bei("treffer1", () -> {
            hieb(l, m, yaw, 0.7);
            zeichen(Art.KEGEL, Telegraph.WEISS, vor, KRALLEN_WEIT * getScale(), KRALLEN_HALB, yaw, t2 - t1);
        });
        bei("setzt", () -> fahre(vor, Math.max(3, t2 - setzt - 4), WEICH, () -> {}));
        bei("treffer2", () -> hieb(l, vor, yaw, 0.8));
    }

    private void hieb(ServerLevel l, Vec3 m, float yaw, double staerke) {
        double weit = KRALLEN_WEIT * getScale();
        l.playSound(null, m.x, m.y + 1, m.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 3f, 0.5f);
        for (int i = -2; i <= 2; i++) {
            Vec3 q = m.add(Vec3.directionFromRotation(0, yaw + i * 28).scale(weit * 0.7));
            l.sendParticles(ParticleTypes.SWEEP_ATTACK, q.x, q.y + 1, q.z, 1, 0, 0, 0, 0);
            schwaerze(l, q.add(0, 0.6, 0), 5, 1);
        }
        for (ServerPlayer p : imKegel(l, m, weit, KRALLEN_HALB, yaw)) {
            treffe(p, (float) (schaden() * staerke));
            stosse(p, m, 0.5, 0.25);
        }
    }

    /**
     * Er stoesst die Arme in seine Pfuetze. Unter den Zielen lauern Fingerspitzen, wenn er die Arme hochreisst, schnappen die Haende
     * zu. Ab Phase 2 kommt eine zweite, in Phase 3 eine dritte Welle, sie folgen den Zielen.
     */
    public void schattenhaende(ServerLevel l, ServerPlayer t) {
        Takt.Clip c = takt().clip("haende");
        int warn = KataklysmenConfig.HAND_WARNUNG_TICKS.get();
        wende(t.position());
        // Die Haende brauchen in jeder Phase gleich lang: Die Animation richtet sich nach der Warnzeit
        basisangriff("schattenhaende", aktion("haende", (c.marke("reisst") - c.marke("greift")) / (float) warn) + (phase() - 1) * HAND_ABSTAND);
        blickFest(marke("reisst"));
        List<ServerPlayer> ziele = ziele(l, t);
        bei("greift", () -> {
            Vec3 m = Boden.auf(l, ort("greift").add(0, 1.5, 0));
            schwaerze(l, m, 30, 2);
            l.playSound(null, m.x, m.y, m.z, SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.HOSTILE, 4f, 0.5f);
        });
        for (int i = 0; i < phase(); i++) spaeter(marke("greift") + i * HAND_ABSTAND, () -> {
            for (ServerPlayer z : ziele) if (z.isAlive()) schnapper(l, Boden.auf(l, z.position()), warn, 0.6f);
        });
    }

    private static final int HAND_ABSTAND = 15;

    /** Er laesst einem keine Ruhe: Haende greifen nach jedem, erst wo er steht, dann wohin er laeuft. */
    @Override
    protected void fuelleLuecke(ServerLevel l, List<ServerPlayer> ziele) {
        int warn = KataklysmenConfig.HAND_WARNUNG_TICKS.get() * 3 / 4;
        for (int i = 0; i < 3; i++) {
            boolean voraus = i > 0;
            spaeter(1 + i * 9, () -> {
                for (ServerPlayer p : ziele) if (p.isAlive()) schnapper(l, voraus ? voraus(l, p, warn) : Boden.auf(l, p.position()), warn, 0.45f);
            });
        }
    }

    private void schnapper(ServerLevel l, Vec3 m, int warn, float staerke) {
        double r = KataklysmenConfig.HAND_RADIUS.get();
        kreis(m, r, Telegraph.WEISS, warn);
        SchattenhandEntity.schnappend(l, m, position(), getUUID(), warn, () -> {
            l.playSound(null, m.x, m.y, m.z, SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.HOSTILE, 2f, 1.3f);
            schwaerze(l, m.add(0, 0.6, 0), 20, r);
            for (ServerPlayer p : imKreis(l, m, r)) {
                treffe(p, schaden() * staerke);
                // Die kleinen Haende bremsen nicht, sonst traefe jede naechste von selbst
                if (staerke > 0.5f) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2), this);
            }
        });
    }

    /**
     * Verschlingen: Die Maske klappt auf und zieht alles heran, was er sieht (Pfeiler und Mauern geben Deckung). Dann schnappt sie
     * zu, im roten Kreis vor ihm.
     */
    public void verschlingen(ServerLevel l, ServerPlayer t) {
        Takt.Clip c = takt().clip("verschlingen");
        wende(t.position());
        basisangriff("verschlingen", aktion("verschlingen", tempo() * (c.marke("biss") - c.marke("sog")) / KataklysmenConfig.SOG_TICKS.get()));
        int biss = marke("biss");
        blickFest(biss + 6);
        double weit = KataklysmenConfig.SOG_RADIUS.get(), r = BISS_R * getScale();
        Vec3 m = Boden.auf(l, ort("biss"));
        zeichen(Art.RING, Telegraph.VIOLETT, fuss(), weit, weit - 0.6, 0, biss);
        kreis(m, r, Telegraph.ROT, biss);
        bei("sog", () -> ton(l, SoundEvents.WARDEN_SONIC_CHARGE, 5f, 0.6f));
        zwischen("sog", "biss", 1, n -> sog(l, ort(c.orte().get("sog")), weit, n));
        bei("biss", () -> {
            ton(l, SoundEvents.EVOKER_FANGS_ATTACK, 5f, 0.4f);
            schwaerze(l, m.add(0, 1, 0), 40, r * 1.4);
            beben(0.8, 24, 8);
            for (ServerPlayer p : imKreis(l, m, r)) {
                treffe(p, schaden() * 1.2f);
                stosse(p, position(), 0.9, 0.4);
            }
        });
    }

    /** Zug zum Maul, je naeher, desto staerker: Im roten Kreis kommt man nur noch rennend davon. */
    private void sog(ServerLevel l, Vec3 maul, double weit, int tick) {
        double st = KataklysmenConfig.SOG_STAERKE.get();
        for (ServerPlayer p : lebende(l)) {
            Vec3 d = maul.subtract(p.getEyePosition());
            double w = d.horizontalDistance();
            if (d.length() > weit || w < 1 || !freieSicht(maul, p)) continue;
            double k = st * (1.4 - 0.8 * d.length() / weit) / w;
            p.push(d.x * k, 0, d.z * k);
            p.hurtMarked = true;
        }
        for (int i = 0; i < 4; i++) {
            double w = random.nextDouble() * Math.PI * 2, r = 2 + random.nextDouble() * (weit - 2);
            zieht(l, i == 0 ? ParticleTypes.END_ROD : ParticleTypes.SMOKE, new Vec3(getX() + Math.cos(w) * r, getY() + 0.3 + random.nextDouble() * 2, getZ() + Math.sin(w) * r), maul);
        }
        if (tick % 8 == 0) ton(l, SoundEvents.ENDERMAN_STARE, 1.5f, 0.5f);
    }

    /** Ein Teilchen fliegt von hier zum Ziel (es bremst unterwegs von selbst ab). */
    private static void zieht(ServerLevel l, ParticleOptions p, Vec3 von, Vec3 nach) {
        Vec3 d = nach.subtract(von).scale(0.085);
        l.sendParticles(p, von.x, von.y, von.z, 0, d.x, d.y, d.z, 1);
    }

    private static final int PULS_ABSTAND = 13;

    /** Dunkelheitspuls: Aus dem Kern schlagen Wellen ueber seine Ebene. Darueber springen oder eine Stufe hoeher stehen. */
    public void dunkelheitspuls(ServerLevel l) {
        schlage("puls", (phase() - 1) * PULS_ABSTAND);
        int los = marke("los");
        blickFest(los + 4);
        Vec3 m = fuss();
        kreis(m, 2.4 * getScale(), Telegraph.VIOLETT, los);
        for (int i = 0; i < phase(); i++) spaeter(los + i * PULS_ABSTAND, () -> {
            ton(l, SoundEvents.WARDEN_HEARTBEAT, 5f, 0.5f);
            schwaerze(l, kern(), 40, 1.5);
            dunkelwelle(m, 0.35f);
        });
    }

    private void dunkelwelle(Vec3 m, float staerke) {
        welle(m, 0.5, KataklysmenConfig.DUNKELHEIT_RADIUS.get(), Telegraph.VIOLETT, p -> {
            if (staerke > 0) treffe(p, schaden() * staerke);
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, KataklysmenConfig.DUNKELHEIT_SEK.get() * 20, 0), this);
        });
    }

    private static final int SPEER_FLUG = 9;

    /** Schattenspeere: Er zieht sie aus dem eigenen Leib. Sie schlagen bei den Zielen ein, spaeter ein ganzer Faecher. */
    public void speere(ServerLevel l, ServerPlayer t) {
        wende(t.position());
        schlage("speere", 0);
        int los = marke("los");
        blickFest(los + 4);
        List<Vec3> orte = new ArrayList<>();
        for (ServerPlayer z : ziele(l, t)) {
            Vec3 m = Boden.auf(l, z.position()), quer = m.subtract(position()).multiply(1, 0, 1).normalize().yRot(Mth.HALF_PI);
            orte.add(m);
            for (int i = 1; i <= Math.min(2, phase()); i++) for (int s = -1; s <= 1; s += 2) {
                Vec3 q = m.add(quer.scale(s * i * 2.6));
                double y = Boden.unter(l, q.x, m.y + 1.2, q.z, 3);
                if (!Double.isNaN(y)) orte.add(new Vec3(q.x, y, q.z));
            }
        }
        for (Vec3 m : orte) kreis(m, SPEER_R, Telegraph.WEISS, los + SPEER_FLUG);
        bei("los", () -> {
            Vec3 von = ort("los");
            l.playSound(null, von.x, von.y, von.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.HOSTILE, 4f, 0.5f);
            for (Vec3 m : orte) EffektEntity.speer(l, von, m, SPEER_FLUG, 1, SPEER, 1.2f);
        });
        spaeter(los + SPEER_FLUG, () -> {
            for (Vec3 m : orte) {
                l.playSound(null, m.x, m.y, m.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 2f, 0.5f);
                EffektEntity.stachel(l, m, 0, 24, SPEER, 1.5f);
                schwaerze(l, m, 10, 1);
            }
            for (ServerPlayer p : lebende(l)) if (orte.stream().anyMatch(m -> aufEbene(p, m.y) && Math.hypot(p.getX() - m.x, p.getZ() - m.z) <= SPEER_R + 0.2)) treffe(p, schaden() * 0.5f);
        });
    }

    private static final int SAUG_TICKS = 36;

    /** Brennt in der Naehe dieses Spielers etwas, das er fressen kann? */
    private boolean lichtBei(ServerLevel l, ServerPlayer t) {
        double r = KataklysmenConfig.LICHTFRASS_RADIUS.get();
        for (AltarEntity a : altarListe(l)) if (a.brennt() && Math.abs(a.getY() - t.getY()) < 3 && Math.hypot(a.getX() - t.getX(), a.getZ() - t.getZ()) <= r) return true;
        TagKey<Block> licht = ArenaEvents.whitelist(EventType.EWIGE_NACHT.boss);
        BlockPos c = t.blockPosition();
        int ri = (int) r;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-ri, -1, -ri), c.offset(ri, 3, ri))) if (l.getBlockState(p).is(licht)) return true;
        return false;
    }

    /**
     * Lichtfrass um ein Ziel: Er saugt das Licht aus dem Kreis, auch das aus den Augen. Danach sind Fackeln, Laternen, Lampen und
     * Altaere darin aus, und wer noch darin steht, sieht eine Weile nichts.
     */
    public void lichtfrassAngriff(ServerLevel l, ServerPlayer t) {
        double r = KataklysmenConfig.LICHTFRASS_RADIUS.get();
        Vec3 m = Boden.auf(l, t.position());
        wende(m);
        aktion("saugt");
        basisangriff("lichtfrass", SAUG_TICKS + 30);
        blickFest(SAUG_TICKS + 4);
        kreis(m, r, Telegraph.VIOLETT, SAUG_TICKS);
        ton(l, SoundEvents.WARDEN_SONIC_CHARGE, 4f, 0.8f);
        for (int i = 4; i < SAUG_TICKS; i += 2) spaeter(i, () -> {
            for (int k = 0; k < 4; k++) {
                double w = random.nextDouble() * Math.PI * 2, d = Math.sqrt(random.nextDouble()) * r;
                zieht(l, ParticleTypes.END_ROD, m.add(Math.cos(w) * d, 0.3 + random.nextDouble() * 1.5, Math.sin(w) * d), maul());
            }
        });
        spaeter(SAUG_TICKS, () -> {
            aktion("schluckt");
            lichtfrass(l, m, r, true);
            LichtschlingerArena a = arena();
            if (a != null) a.lampen(l, m, 0, r, false);
            for (ServerPlayer p : imKreis(l, m, r)) {
                fliegt(l, p.getEyePosition(), 0.25f);
                treffe(p, schaden() * 0.4f);
                p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0), this);
            }
        });
    }

    private static final double SCHERE_LANG = 10, SCHERE_BREIT = 1.2, HATZ_R = 2.6, FAECHER_WEIT = 20, FAECHER_BREIT = 1.2, FLUT_LANG = 32, FLUT_BREIT = 9, LICHT_R = 3;

    /** Schere: Beide Arme schlagen gekreuzt ueber dem Ziel zusammen, dann noch einmal gerade. Sie reichen auf jede Ebene. */
    public void schere(ServerLevel l, ServerPlayer t) {
        flag(GEHT, false);
        wende(t.position());
        schlage("schere", 0);
        int eins = marke("eins"), zwei = marke("zwei");
        kreuz(l, t, eins, 45);
        spaeter(Math.max(1, eins + 1), () -> kreuz(l, t, zwei - eins - 1, 0));
    }

    private void kreuz(ServerLevel l, ServerPlayer t, int in, float dreh) {
        if (!t.isAlive()) return;
        Vec3 m = Boden.auf(l, t.position());
        float yaw = (float) (Mth.atan2(m.z - getZ(), m.x - getX()) * Mth.RAD_TO_DEG) - 90f + dreh;
        List<Vec3[]> bahnen = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            Vec3 v = Vec3.directionFromRotation(0, yaw + i * 90).scale(SCHERE_LANG / 2);
            bahnen.add(new Vec3[]{m.subtract(v), m.add(v)});
            zeichen(Art.STREIFEN, Telegraph.WEISS, m.subtract(v), SCHERE_LANG, SCHERE_BREIT, yaw + i * 90, in);
        }
        spaeter(Math.max(1, in - 3), () -> {
            for (String s : new String[]{"r", "l"}) EffektEntity.strang(l, ort(takt().clip("schere").orte().get(s)), m.add(0, 0.5, 0), 3, 4, 6, 1.5, KLECKS, 1.5f);
            ton(l, SoundEvents.WARDEN_ATTACK_IMPACT, 3f, 0.7f);
        });
        spaeter(in, () -> {
            Set<UUID> getroffen = new HashSet<>();
            for (int i = 0; i < 2; i++) {
                Vec3[] b = bahnen.get(i);
                EffektEntity.strang(l, b[0].add(0, 0.4, 0), b[1].add(0, 0.4, 0), 1, 4, 5, 0.5, KLECKS, 1.2f);
                for (int k = 0; k <= 4; k++) schwaerze(l, b[0].lerp(b[1], k / 4.0).add(0, 0.4, 0), 5, 0.8);
                for (ServerPlayer p : imStreifen(l, b[0], SCHERE_LANG, SCHERE_BREIT, yaw + i * 90)) if (getroffen.add(p.getUUID())) {
                    treffe(p, schaden() * 0.55f);
                    stosse(p, m, 0.4, 0.3);
                }
            }
            l.playSound(null, m.x, m.y, m.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 4f, 0.4f);
        });
    }

    private static final int HATZ_REISE = 18;

    /** Schattenhatz: Er zerfliesst und jagt als Schatten durch sein Ziel hindurch. Zweimal greifen nur Klauen heraus, beim dritten Mal kommt er selbst. */
    public void hatz(ServerLevel l, ServerPlayer t) {
        LichtschlingerArena a = arena();
        int weg = zerfliesse(l), n = 2;
        basisangriff("hatz", weg + (n + 1) * HATZ_REISE + Math.round((UEBERGANG + takt().clip("auftauchen").dauer()) / tempo()) + 4);
        bei("weg", () -> {
            flag(VERSUNKEN, true);
            aktion("unten");
        });
        for (int i = 0; i < n; i++) spaeter(weg + 1 + i * HATZ_REISE, () -> {
            Vec3 m = Boden.auf(l, t.position());
            kreis(m, HATZ_R, Telegraph.ROT, HATZ_REISE - 1);
            fahre(m, HATZ_REISE - 2, WEICH, () -> {});
            ton(l, SoundEvents.SCULK_CATALYST_BLOOM, 4f, 0.5f);
            spaeter(HATZ_REISE - 1, () -> {
                for (int k = 0; k < 7; k++) {
                    double w = k * 0.9, r = k == 0 ? 0 : 1 + random.nextDouble();
                    EffektEntity.stachel(l, m.add(Math.cos(w) * r, 0, Math.sin(w) * r), 0, 12, SPEER, 1.6f + random.nextFloat());
                }
                schwaerze(l, m.add(0, 1, 0), 30, 1.8);
                l.playSound(null, m.x, m.y, m.z, SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 3f, 0.5f);
                for (ServerPlayer p : imKreis(l, m, HATZ_R)) {
                    treffe(p, schaden() * 0.5f);
                    p.push(0, 0.5, 0);
                    p.hurtMarked = true;
                }
            });
        });
        spaeter(weg + 1 + n * HATZ_REISE, () -> {
            Vec3 ziel = platzBei(l, Boden.auf(l, t.position()));
            if (ziel == null) ziel = a == null ? fuss() : a.naechster("schatten", t.position());
            Vec3 z = ziel;
            kreis(z, AUFTAUCH_R * getScale(), Telegraph.ROT, HATZ_REISE + vorlauf("auftauchen", "bricht"));
            fahre(z, HATZ_REISE, WEICH, () -> tauchtAuf(l, z, null, () -> {}));
        });
    }

    /** Wo er bei dieser Stelle ganz herauskommen kann, ohne in etwas zu stecken. */
    @Nullable
    private Vec3 platzBei(ServerLevel l, Vec3 m) {
        for (double r : new double[]{0, 1.5, 3, 4.5}) for (int i = 0; i < (r == 0 ? 1 : 10); i++) {
            double x = m.x + Math.cos(i * 0.628) * r, z = m.z + Math.sin(i * 0.628) * r, y = stand(x, z, m.y);
            if (!Double.isNaN(y) && frei(new Vec3(x, y, z))) return new Vec3(x, y, z);
        }
        return null;
    }

    /** Ebener Boden unter seinen ganzen Fuessen bei dieser Hoehe, sonst NaN. */
    private double stand(double x, double z, double y) {
        double mitte = Boden.unter(level(), x, y + 1.2, z, 2), halb = getBbWidth() * 0.35;
        for (int i = 0; i < 4; i++) {
            double e = Boden.unter(level(), x + (i < 2 ? halb : -halb), y + 1.2, z + (i % 2 == 0 ? halb : -halb), 3);
            if (Double.isNaN(e) || Math.abs(e - mitte) > 1.1) return Double.NaN;
        }
        return mitte;
    }

    /** Lichtfaecher: Er speit gestohlenes Licht in Bahnen ueber seine Ebene, beim zweiten Mal genau dorthin, wo vorher Platz war. */
    public void lichtfaecher(ServerLevel l, ServerPlayer t) {
        flag(GEHT, false);
        wende(t.position());
        schlage("faecher", 0);
        blickFest(marke("zwei") + 8);
        int eins = marke("eins"), zwei = marke("zwei");
        float yaw = getYRot();
        Vec3 m = fuss();
        faecher(l, m, yaw, new float[]{-72, -36, 0, 36, 72}, eins);
        spaeter(eins + 2, () -> faecher(l, m, yaw, new float[]{-54, -18, 18, 54}, zwei - eins - 2));
    }

    private void faecher(ServerLevel l, Vec3 m, float yaw, float[] winkel, int in) {
        for (float w : winkel) zeichen(Art.STREIFEN, Telegraph.WEISS, m, FAECHER_WEIT, FAECHER_BREIT, yaw + w, in);
        spaeter(in, () -> {
            Vec3 maul = ort(takt().clip("faecher").orte().get("maul"));
            ton(l, SoundEvents.WARDEN_SONIC_BOOM, 4f, 1.4f);
            beben(0.8, 30, 8);
            Set<UUID> getroffen = new HashSet<>();
            for (float w : winkel) {
                Vec3 v = Vec3.directionFromRotation(0, yaw + w);
                EffektEntity.strang(l, maul, m.add(v.scale(FAECHER_WEIT)).add(0, 0.6, 0), 2, 4, 6, 0, LICHT, 1f);
                for (int i = 2; i < FAECHER_WEIT; i += 2) l.sendParticles(ParticleTypes.END_ROD, m.x + v.x * i, m.y + 0.8, m.z + v.z * i, 2, 0.4, 0.3, 0.4, 0.02);
                for (ServerPlayer p : imStreifen(l, m, FAECHER_WEIT, FAECHER_BREIT, yaw + w)) if (getroffen.add(p.getUUID())) {
                    treffe(p, schaden() * 0.6f);
                    stosse(p, m, 0.6, 0.3);
                }
            }
        });
    }

    /** Nachtflut (ab Phase 2): Die Nacht rollt erst ueber die eine Haelfte der Ebene des Ziels, dann ueber die andere. Die Grenze laeuft dicht am Ziel vorbei. */
    public void nachtflut(ServerLevel l, ServerPlayer t) {
        flag(GEHT, false);
        wende(t.position());
        schlage("flut", 0);
        blickFest(marke("zwei") + 6);
        int eins = marke("eins"), zwei = marke("zwei");
        float yaw = getYRot();
        Vec3 vor = Vec3.directionFromRotation(0, yaw), seite = Vec3.directionFromRotation(0, yaw + 90).scale(random.nextBoolean() ? 1 : -1);
        // Die Grenze liegt zwei Schritte neben dem Ziel
        Vec3 ab = Boden.auf(l, t.position()).add(seite.scale(-2)).subtract(vor.scale(FLUT_LANG / 2));
        flut(l, ab.add(seite.scale(FLUT_BREIT)), yaw, eins);
        spaeter(eins + 2, () -> flut(l, ab.subtract(seite.scale(FLUT_BREIT)), yaw, zwei - eins - 2));
    }

    private void flut(ServerLevel l, Vec3 ab, float yaw, int in) {
        zeichen(Art.STREIFEN, Telegraph.ROT, ab, FLUT_LANG, FLUT_BREIT, yaw, in);
        Vec3 v = Vec3.directionFromRotation(0, yaw), quer = Vec3.directionFromRotation(0, yaw + 90);
        spaeter(in, () -> {
            ton(l, SoundEvents.WARDEN_SONIC_BOOM, 4f, 0.6f);
            beben(0.9, 40, 10);
            for (int i = 0; i < 60; i++) {
                Vec3 q = ab.add(v.scale(random.nextDouble() * FLUT_LANG)).add(quer.scale((random.nextDouble() * 2 - 1) * FLUT_BREIT));
                schwaerze(l, q.add(0, 0.6, 0), 3, 0.8);
                double y = i % 3 == 0 ? Boden.unter(l, q.x, q.y + 1.3, q.z, 2) : Double.NaN;
                if (!Double.isNaN(y)) EffektEntity.stachel(l, new Vec3(q.x, y, q.z), 0, 12, SPEER, 1.2f + random.nextFloat());
            }
            for (ServerPlayer p : imStreifen(l, ab, FLUT_LANG, FLUT_BREIT, yaw)) {
                treffe(p, schaden() * 0.7f);
                p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0), this);
            }
        });
    }

    /**
     * Finsternis (Phase 3): Er wuergt Lichter hervor, eines nahe bei jedem Spieler, dann verschlingt er alles uebrige. Sicher ist nur,
     * wer in einem Licht oder an einem brennenden Altar steht. Danach ist er uebervoll und wehrlos.
     */
    public void finsternis(ServerLevel l) {
        flag(GEHT, false);
        schlage("finsternis", 0);
        int speit = marke("speit"), treffer = marke("treffer"), flug = 14;
        blickFest(treffer + 20);
        gefahrUeberall(l, treffer);
        List<Vec3> lichter = new ArrayList<>();
        for (AltarEntity al : altarListe(l)) if (al.brennt()) {
            lichter.add(al.position());
            zeichen(Art.RING, Telegraph.GRUEN, al.position(), LICHT_R, LICHT_R - 0.6, 0, treffer);
        }
        spaeter(speit, () -> {
            Vec3 maul = ort(takt().clip("finsternis").orte().get("maul"));
            ton(l, SoundEvents.WARDEN_DEATH, 4f, 1.4f);
            for (ServerPlayer p : lebende(l)) {
                Vec3 q = sichererOrt(l, p), m = q == null ? Boden.auf(l, p.position()) : q;
                lichter.add(m);
                zeichen(Art.RING, Telegraph.GRUEN, m, LICHT_R, LICHT_R - 0.6, 0, treffer - speit);
                EffektEntity.wurf(l, maul, m.add(0, 0.6, 0), flug, 5, LICHT, 1.1f);
                spaeter(flug, () -> l.playSound(null, m.x, m.y, m.z, SoundEvents.FROGLIGHT_PLACE, SoundSource.HOSTILE, 3f, 0.8f));
            }
        });
        for (int i = speit + flug; i < treffer; i += 3) spaeter(i, () -> {
            for (Vec3 m : lichter) l.sendParticles(ParticleTypes.END_ROD, m.x, m.y + 0.6, m.z, 6, 0.8, 0.6, 0.8, 0.03);
            for (ServerPlayer p : lebende(l)) for (int k = 0; k < 3; k++) {
                double w = random.nextDouble() * Math.PI * 2, r = 3 + random.nextDouble() * 6;
                zieht(l, ParticleTypes.SMOKE, p.position().add(Math.cos(w) * r, 0.4 + random.nextDouble() * 2, Math.sin(w) * r), maul());
            }
        });
        spaeter(Math.max(1, treffer - 30), () -> ton(l, SoundEvents.WARDEN_SONIC_CHARGE, 8f, 0.5f));
        bei("treffer", () -> {
            ton(l, SoundEvents.WARDEN_SONIC_BOOM, 8f, 0.4f);
            ton(l, SoundEvents.WARDEN_ROAR, 6f, 0.6f);
            beben(2.0, 90, 40);
            LichtschlingerArena a = arena();
            if (a != null) a.lampen(l, fuss(), 0, 30, false);
            for (ServerPlayer p : lebende(l)) {
                schwaerze(l, p.position().add(0, 1, 0), 60, 7);
                if (!gewarnt(p) || lichter.stream().anyMatch(m -> aufEbene(p, m.y) && Math.hypot(p.getX() - m.x, p.getZ() - m.z) <= LICHT_R + 0.3)) continue;
                treffe(p, schaden() * 1.2f);
                p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0), this);
            }
        });
        bei("frei", this::verwundbarMachen);
    }

    // ------------------------------------------------------------------ Versinken, Haengen, Stuerzen

    /** So weit ist es fuer ihn von dieser Stelle zu dem Spieler; eine andere Ebene zaehlt mehr als ein paar Schritte. */
    private static double entfernt(Vec3 ort, ServerPlayer t) {
        return Math.hypot(ort.x - t.getX(), ort.z - t.getZ()) + 2.5 * Math.abs(ort.y - t.getY());
    }

    /** Die Stelle zum Auftauchen, die dem Spieler deutlich naeher ist als er jetzt; {@code null} = keine. */
    @Nullable
    private Vec3 schattenBei(ServerPlayer t) {
        LichtschlingerArena a = arena();
        Vec3 best = null;
        double weit = entfernt(position(), t) - 2;
        if (a != null) for (Vec3 q : a.orte("schatten")) {
            double w = entfernt(q, t);
            if (w >= weit || !frei(q) || ebenen.meidet(q) || kleinUndBesetzt(q)) continue;
            weit = w;
            best = q;
        }
        return best;
    }

    /** Er versinkt und schiesst mit offenem Maul bei seinem Ziel aus dem Boden, auch auf einer anderen Ebene. */
    public void versinken(ServerLevel l, ServerPlayer t) {
        LichtschlingerArena a = arena();
        Vec3 stelle = schattenBei(t), ziel = stelle != null || a == null ? stelle : a.naechster("schatten", t.position());
        if (ziel == null) speere(l, t);
        else schleiche(l, "versinken", ziel, null, 0, () -> {});
    }

    /** Er zerfliesst in seine Pfuetze. @return Ticks, bis nur noch sie uebrig ist */
    private int zerfliesse(ServerLevel l) {
        flag(GEHT, false);
        aktion("versinken");
        int weg = marke("weg");
        blickFest(weg);
        ton(l, SoundEvents.WARDEN_DIG, 4f, 0.8f);
        for (int i = 4; i < weg; i += 4) spaeter(i, () -> schwaerze(l, fuss(), 8, 1.8));
        return weg;
    }

    /**
     * Er kriecht als Schatten ueber den Boden zu dieser Stelle und kommt dort wieder hervor; der rote Kreis zeigt, wo.
     * @param blick    dorthin schaut er dann, null = zum Ziel
     * @param nachlauf so lange dauert der Angriff danach noch
     * @param danach   wenn er wieder steht
     */
    private void schleiche(ServerLevel l, String name, Vec3 ziel, @Nullable Vec3 blick, int nachlauf, Runnable danach) {
        int weg = zerfliesse(l), reise = (int) Mth.clamp(position().distanceTo(ziel) * 1.3, 14, 40), bricht = vorlauf("auftauchen", "bricht");
        basisangriff(name, weg + reise + Math.round((UEBERGANG + takt().clip("auftauchen").dauer()) / tempo()) + nachlauf);
        bei("weg", () -> {
            flag(VERSUNKEN, true);
            aktion("unten");
            kreis(ziel, AUFTAUCH_R * getScale(), Telegraph.ROT, reise + bricht);
            fahre(ziel, reise, WEICH, () -> tauchtAuf(l, ziel, blick, danach));
        });
    }

    private void tauchtAuf(ServerLevel l, Vec3 m, @Nullable Vec3 blick, Runnable danach) {
        ServerPlayer t = gegenueber(l);
        if (blick != null) wende(blick);
        else if (t != null) wende(t.position());
        setPos(m);
        flag(VERSUNKEN, false);
        aktion("auftauchen");
        blickFest(marke("steht"));
        double r = AUFTAUCH_R * getScale();
        bei("bricht", () -> {
            aufprall(l, m, 0.9);
            ton(l, SoundEvents.WARDEN_ROAR, 3f, 1.1f);
            for (ServerPlayer p : imKreis(l, m, r)) {
                treffe(p, schaden());
                stosse(p, m, 0.7, 0.8);
            }
        });
        bei("steht", danach);
    }

    /**
     * Er kriecht unter den Balken, quillt oben kopfueber wieder heraus, spuckt Dunkelheit und stuerzt sich auf sein Ziel. Danach
     * stecken seine Klauen kurz im Boden: Zeit, zuzuschlagen.
     */
    public void sturz(ServerLevel l, ServerPlayer t) {
        LichtschlingerArena a = arena();
        Vec3 oben = a == null ? null : a.naechster("decke", t.position());
        if (oben == null) {
            versinken(l, t);
            return;
        }
        double boden = Boden.unter(l, oben.x, oben.y - 1, oben.z, 30);
        Vec3 unten = Double.isNaN(boden) ? fuss() : new Vec3(oben.x, boden, oben.z);
        int weg = zerfliesse(l), reise = (int) Mth.clamp(position().distanceTo(unten) * 1.2, 6, 30);
        basisangriff("sturz", weg + reise + 40);
        bei("weg", () -> {
            flag(VERSUNKEN, true);
            aktion("unten");
            for (int i = 0; i < reise + 8; i += 4) spaeter(i, () -> tropfen(l, oben));
            fahre(unten, reise, WEICH, () -> {
                flag(WEG, true);
                // Der Schatten steigt zum Balken auf
                for (int i = 0; i < 8; i++) {
                    double y = Mth.lerp(i / 7.0, unten.y, oben.y);
                    spaeter(i, () -> l.sendParticles(ParticleTypes.SQUID_INK, unten.x, y, unten.z, 14, 0.4, 0.8, 0.4, 0.02));
                }
                fahre(haengeOrt(oben), 8, GLEICH, () -> haenge(l, oben));
            });
        });
    }

    private void haenge(ServerLevel l, Vec3 oben) {
        flag(WEG, false);
        flag(VERSUNKEN, false);
        flag(HAENGT, true);
        balken = oben;
        ServerPlayer t = gegenueber(l);
        if (t != null) wende(t.position());
        ton(l, SoundEvents.WARDEN_EMERGE, 4f, 1f);
        tropfen(l, oben);
        int d = aktion("quillt");
        basisangriff("sturz", d + 5);
        spaeter(d, () -> spucke(l, ziele(l, t), phase() + 1));
    }

    private static final int SPUCK_FLUG = 14;

    /** Vom Balken spuckt er Dunkelheit auf die Ziele, dann laesst er los. */
    private void spucke(ServerLevel l, List<ServerPlayer> ziele, int noch) {
        ServerPlayer t = ziele.isEmpty() ? null : ziele.get(noch % ziele.size());
        if (noch <= 0 || t == null || !t.isAlive()) {
            stuerze(l);
            return;
        }
        blickZiel(t);
        wende(t.position());
        int d = aktion("spuckt"), los = marke("los");
        basisangriff("sturz", d + 5);
        Vec3 m = Boden.auf(l, t.position());
        kreis(m, KLECKS_R, Telegraph.VIOLETT, los + SPUCK_FLUG);
        bei("los", () -> {
            Vec3 von = maul();
            EffektEntity.wurf(l, von, m.add(0, 0.3, 0), SPUCK_FLUG, 1.2, KLECKS, 0.9f);
            ton(l, SoundEvents.WARDEN_SONIC_BOOM, 1.5f, 1.8f);
        });
        spaeter(los + SPUCK_FLUG, () -> {
            l.playSound(null, m.x, m.y, m.z, SoundEvents.SCULK_BLOCK_BREAK, SoundSource.HOSTILE, 3f, 0.5f);
            schwaerze(l, m, 40, KLECKS_R * 1.4);
            kleckse.add(new Klecks(m, jetzt + 60));
            for (ServerPlayer p : imKreis(l, m, KLECKS_R)) treffe(p, schaden() * 0.4f);
        });
        spaeter(d, () -> spucke(l, ziele, noch - 1));
    }

    private void stuerze(ServerLevel l) {
        Vec3 ziel = landeplatz(l, gegenueber(l));
        wende(ziel);
        aktion("faellt");
        int los = marke("los"), flug = Math.round(15 / tempo()), auf = los + flug;
        double r = STURZ_R * getScale();
        basisangriff("sturz", auf + Math.round((UEBERGANG + takt().clip("landet").dauer()) / tempo()));
        blickFest(auf);
        kreis(ziel, r, Telegraph.ROT, auf);
        ton(l, SoundEvents.WARDEN_ANGRY, 5f, 0.7f);
        bei("los", () -> {
            flag(HAENGT, false);
            balken = null;
            springe(ziel, 1.5, flug, () -> {});
        });
        spaeter(auf - vorlauf("landet", "treffer"), () -> {
            aktion("landet");
            blickFest(marke("frei"));
        });
        spaeter(auf, () -> {
            aufprall(l, ziel, 1.3);
            for (ServerPlayer p : imKreis(l, ziel, r)) {
                treffe(p, schaden() * 1.2f);
                stosse(p, ziel, 0.9, 0.6);
            }
        });
    }

    /** Wo er beim Ziel landen kann: so nah wie moeglich, mit Platz und freier Bahn vom Balken aus. */
    private Vec3 landeplatz(ServerLevel l, @Nullable ServerPlayer t) {
        LichtschlingerArena a = arena();
        if (t == null || a == null) return fuss();
        Vec3 z = Boden.auf(l, t.position());
        for (double weit : new double[]{0, 1.5, 3}) for (int i = 0; i < (weit == 0 ? 1 : 8); i++) {
            Vec3 q = z.add(Vec3.directionFromRotation(0, i * 45).scale(weit));
            double y = Boden.unter(l, q.x, z.y + 1.2, q.z, 2);
            if (Double.isNaN(y)) continue;
            Vec3 p = new Vec3(q.x, y, q.z);
            if (frei(p) && bahnFrei(l, p)) return p;
        }
        return a.orte("schatten").stream().filter(p -> frei(p) && bahnFrei(l, p)).min(Comparator.comparingDouble(p -> entfernt(p, t))).orElse(fuss());
    }

    private boolean bahnFrei(ServerLevel l, Vec3 p) {
        double h = getBbHeight() * 0.5;
        return l.clip(new ClipContext(position().add(0, h, 0), p.add(0, h, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    // ------------------------------------------------------------------ Aufgaben

    /**
     * 2 Verschlingen (Blocken + Buffen), 3 Lichtraub (Buffen + Debuffen + Fernkampf), 4 Finsternis (Blocken + Buffen +
     * Fernkampf + Nahkampf), 5 Der grosse Hunger (alle fuenf, Reihenfolge wie in der Aufgaben-Tabelle).
     */
    @Override
    protected List<Aufgabe> koopFolge(int stufe) {
        return switch (stufe) {
            case 2 -> List.of(Aufgabe.BLOCKEN, Aufgabe.BUFFEN);
            case 3 -> List.of(Aufgabe.BUFFEN, Aufgabe.DEBUFFEN, Aufgabe.FERNKAMPF);
            case 4 -> List.of(Aufgabe.BLOCKEN, Aufgabe.BUFFEN, Aufgabe.FERNKAMPF, Aufgabe.NAHKAMPF);
            default -> List.of(Aufgabe.BLOCKEN, Aufgabe.DEBUFFEN, Aufgabe.BUFFEN, Aufgabe.FERNKAMPF, Aufgabe.NAHKAMPF);
        };
    }

    /** Lichtraub: ein Altar erlischt; Finsternis: alle Altaere; Der grosse Hunger: alles Licht der Arena. */
    @Override
    protected void koopBeginnt(ServerLevel l, int stufe) {
        switch (stufe) {
            case 2 -> dunkelwelle(fuss(), 0);
            case 3 -> {
                List<AltarEntity> brennen = altarListe(l).stream().filter(AltarEntity::brennt).toList();
                if (!brennen.isEmpty()) altarFressen(l, brennen.get(random.nextInt(brennen.size())));
            }
            case 4 -> {
                for (AltarEntity a : altarListe(l)) altarFressen(l, a);
            }
            default -> {
                allesLicht(l, true);
                lichterwelle(l, fuss(), 1, false);
                long ende = 0;
                for (AufgabeFenster f : kampf.alleFenster()) ende = Math.max(ende, f.ende);
                gierBis = jetzt + Math.max(40, ende - kampf.now()) + 10;
                flag(GIER, true);
                bruelle(l, 0.4f);
            }
        }
    }

    /** So lange braucht die Zunge vom Maul zum Ziel. */
    private static final int ZUNGE_LAUF = 5;

    @Override
    protected Grossangriff.Stoff stoff() {
        return new Grossangriff.Stoff(SCHWARZ[2], SCHWARZ, SCHWARZ[1], ParticleTypes.SCULK_SOUL, SoundEvents.WARDEN_HEARTBEAT, SoundEvents.WARDEN_ATTACK_IMPACT, SoundEvents.AMETHYST_CLUSTER_BREAK);
    }

    @Override
    protected Grossangriff.Bild grossangriff(ServerLevel l, AufgabeFenster f) {
        return switch (f.aufgabe) {
            // Eine schwarze Sonne ueber dem Kopf, Haende, die gleich zudruecken, und das gestohlene Licht in seiner Klaue
            case FERNKAMPF -> ladungAnMir(7.4, 0.6, 1.8, "schmettern", "los", 7);
            case NAHKAMPF -> new Grossangriff.Bild(null, null, 0, null, "zerdruecken", "los", 0);
            case BUFFEN -> new Grossangriff.Bild(this, takt().clip("blendet").orte().get("hand"), 0.9f * getScale(), Blocks.GLOWSTONE.defaultBlockState(), "zerdruecken", "los", 0);
            default -> super.grossangriff(l, f);
        };
    }

    @Override
    protected String abbruchClip() {
        return "verschluckt";
    }

    @Override
    protected void start(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> {
                flag(MAUL, true);
                ton(l, SoundEvents.WARDEN_ROAR, 2f, 1.3f);
            }
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t == null) return;
                flag(BLENDET, true);
                blickZiel(t);
                t.addEffect(new MobEffectInstance(MobEffects.DARKNESS, (int) (f.ende - f.start) + 40, 0), this);
                l.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2f, 0.6f);
            }
            case FERNKAMPF -> {
                flag(LEUCHTET, true);
                ton(l, SoundEvents.BEACON_ACTIVATE, 3f, 1.4f);
            }
            case NAHKAMPF -> {
                flag(GREIFT, true);
                haende.put(f, greife(l));
            }
            case DEBUFFEN -> {
                panzerAn(f);
                if (f.stufe == 1 || aktionName().isEmpty()) aktion("panzer");
                ton(l, SoundEvents.SCULK_SHRIEKER_SHRIEK, 3f, 0.5f);
            }
        }
    }

    /** Unter jedem Ziel waechst eine Hand aus dem Boden und haelt es fest. */
    private List<UUID> greife(ServerLevel l) {
        List<UUID> hs = new ArrayList<>();
        for (ServerPlayer t : ziele(l, null)) {
            SchattenhandEntity h = SchattenhandEntity.haltend(l, Boden.auf(l, t.position()), position(), getUUID(), t.getUUID());
            if (h == null) continue;
            teile.add(h.getUUID());
            if (kampf != null) kampf.registriereTeil(h);
            hs.add(h.getUUID());
        }
        return hs;
    }

    @Override
    protected List<? extends Entity> nahkampfOrte(ServerLevel l, AufgabeFenster f) {
        List<Entity> r = new ArrayList<>();
        for (UUID id : haende(f)) if (l.getEntity(id) instanceof SchattenhandEntity h && h.isAlive()) r.add(h);
        return r;
    }

    @Override
    protected void telegraph(ServerLevel l, AufgabeFenster f, long now) {
        switch (f.aufgabe) {
            case BLOCKEN -> {
                Vec3 m = maul();
                l.sendParticles(ParticleTypes.SQUID_INK, m.x, m.y, m.z, 3, 0.3, 0.3, 0.3, 0.02);
            }
            case BUFFEN -> {
                ServerPlayer t = ziel(l, f);
                if (t == null) return;
                // Das Licht aus seinen Augen fliegt in die Klaue. Ueber dem Kopf, sonst naehme es dem Betroffenen die ganze Sicht
                Vec3 k = t.position().add(0, t.getBbHeight() + 0.5, 0);
                for (int i = 0; i < 3; i++) zieht(l, ParticleTypes.END_ROD, k.add(random.nextDouble() * 0.6 - 0.3, 0, random.nextDouble() * 0.6 - 0.3), ort(takt().clip("blendet").orte().get("hand")));
                l.sendParticles(ParticleTypes.SQUID_INK, k.x, k.y + 0.3, k.z, 2, 0.2, 0.1, 0.2, 0.01);
            }
            case FERNKAMPF -> {
                Vec3 k = kern();
                l.sendParticles(ParticleTypes.END_ROD, k.x, k.y, k.z, 6, 0.3, 0.3, 0.3, 0.05);
                if (jetzt % 8 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE, 3f, 2f);
            }
            case NAHKAMPF -> {
                if (jetzt % 12 == 0) for (UUID id : haende(f)) if (l.getEntity(id) instanceof SchattenhandEntity h) zeichen(Art.RING, Telegraph.GRUEN, h.position(), 1.9, 1.4, 0, 12);
            }
            case DEBUFFEN -> l.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + getBbHeight() / 2, getZ(), 4, 0.6, 1.5, 0.6, 0.01);
        }
    }

    @Override
    protected void fensterTick(ServerLevel l, AufgabeFenster f, long now) {
        if (f.aufgabe == Aufgabe.BLOCKEN) zunge(l, f, now);
        // Zerschlagene Haende greifen neu zu, bis die Aufgabe erfuellt oder das Fenster zu ist
        if (f.aufgabe == Aufgabe.NAHKAMPF && now % 10 == 0) {
            List<UUID> hs = haende.computeIfAbsent(f, k -> new ArrayList<>());
            hs.removeIf(id -> !(l.getEntity(id) instanceof SchattenhandEntity h) || !h.isAlive());
            if (hs.isEmpty()) hs.addAll(greife(l));
        }
    }

    /** Die Zunge schiesst aus dem Maul und kommt mit dem Fensterende beim Ziel an. Ungeblockt reisst sie es bis vor seine Fuesse. */
    private void zunge(ServerLevel l, AufgabeFenster f, long now) {
        ServerPlayer t = ziel(l, f);
        long los = f.ende - 1 - ZUNGE_LAUF;
        if (t != null && now == Math.max(f.start + 1, los - vorlauf("zunge", "los"))) {
            blickZiel(t);
            stehtBis = jetzt + (f.ende - now);
            aktion("zunge");
        }
        if (t != null && now == los) {
            Vec3 k = takt().clip("zunge").orte().get("los");
            SchattenstrangEntity.erzeuge(l, false, () -> ort(k), () -> t.position().add(0, 0.9, 0), ZUNGE_LAUF, 5, 1f);
            ton(l, SoundEvents.WARDEN_ATTACK_IMPACT, 4f, 1.3f);
        }
        if (now != f.ende - 1) return;
        ServerPlayer opfer = lanze(l, f, 1.2f);
        if (opfer == null) return;
        Vec3 zu = position().subtract(opfer.position());
        double weit = Math.max(0.1, zu.horizontalDistance()), hoch = Mth.clamp(zu.y * 0.12, 0.35, 1.1);
        // So weit traegt ein Stoss je Block pro Tick: vom Boden aus bremst ihn der erste Schritt, in der Luft nicht
        double traegt = opfer.onGround() ? 4.2 + 2.2 * hoch : 7.5 + 2.7 * hoch, k = Mth.clamp((weit - 3.5 * getScale()) / traegt, 0, 2.4) / weit;
        opfer.push(zu.x * k, hoch, zu.z * k);
        opfer.hurtMarked = true;
    }

    @Override
    protected void erfolgExtra(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> ton(l, SoundEvents.SHIELD_BLOCK, 2f, 0.8f);
            case DEBUFFEN -> {
                EffektEntity.truemmer(l, position().add(0, getBbHeight() * 0.5, 0), 14, 0.5, SCHWARZ);
                ton(l, SoundEvents.AMETHYST_CLUSTER_BREAK, 4f, 0.6f);
            }
            default -> {}
        }
    }

    /** Misserfolg: Gruppenschaden und Schlaflos, nie ein sofortiger Tod. */
    @Override
    protected void misserfolg(AufgabeFenster f) {
        ServerLevel l = (ServerLevel) level();
        float dmg = schaden() * 0.5f;
        ServerPlayer t = ziel(l, f);
        switch (f.aufgabe) {
            case BLOCKEN -> mitreissen(l, t, dmg);
            case BUFFEN -> {
                if (t != null) {
                    treffeSicher(t, dmg * 1.5f);
                    Debuffs.add(t, DebuffType.SCHLAFLOS, 1f);
                }
            }
            default -> {
                for (ServerPlayer p : lebende(l)) {
                    treffeSicher(p, dmg);
                    Debuffs.add(p, DebuffType.SCHLAFLOS, 0.5f);
                }
            }
        }
        aufraeumen(l, f);
    }

    @Override
    protected void aufraeumenExtra(ServerLevel l, AufgabeFenster f) {
        switch (f.aufgabe) {
            case BLOCKEN -> flag(MAUL, false);
            case BUFFEN -> {
                flag(BLENDET, false);
                ServerPlayer t = ziel(l, f);
                if (t != null) effektWeg(t, MobEffects.DARKNESS);
            }
            case NAHKAMPF -> {
                flag(GREIFT, false);
                List<UUID> hs = haende.remove(f);
                if (hs != null) for (UUID id : hs) if (l.getEntity(id) instanceof SchattenhandEntity h) {
                    befreie(l, h);
                    h.loslassen();
                }
            }
            default -> {}
        }
    }

    private void befreie(ServerLevel l, SchattenhandEntity h) {
        if (h.ziel() != null && l.getEntity(h.ziel()) instanceof ServerPlayer p) effektWeg(p, ModRegistry.FESTGEHALTEN);
    }

    /** Eine Hand wurde im Nahkampf zerschlagen: Ihr Spieler ist frei. */
    void handZerschlagen(SchattenhandEntity h) {
        if (level() instanceof ServerLevel l) befreie(l, h);
    }

    // ------------------------------------------------------------------ Was zaehlt (KataklysmusBoss)

    /** Fernkampf trifft den Kern (den Boss), Nahkampf die Schattenhaende. */
    @Override
    public boolean zaehltTreffer(Aufgabe a, Entity getroffen, DamageSource s) {
        return a == Aufgabe.NAHKAMPF ? getroffen instanceof SchattenhandEntity : getroffen == this;
    }

    /** Leuchten-Treffer: Spektralpfeil (Leuchtpfeil) oder Iron's Heilig-Schule (sunbeam, guiding_bolt). */
    @Override
    public boolean zaehltDebuffTreffer(DamageSource s) {
        return s.getDirectEntity() instanceof SpectralArrow || schule(s, "holy");
    }

    /** Effekte zaehlen nicht (Leuchten ist neutral, der Treffer zaehlt). */
    @Override
    public boolean zaehltDebuffEffekt(Holder<MobEffect> effekt) {
        return false;
    }

    @Override
    public boolean zaehltHeilung() {
        return false;
    }

    /** Nachtsicht-Trank gegen das Blenden. */
    @Override
    public boolean zaehltBuffEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return effekt.is(MobEffects.NIGHT_VISION);
    }

    /** Darkness entfernt (Milch, cleanse). */
    @Override
    public boolean zaehltEntfernterEffekt(ServerPlayer ziel, Holder<MobEffect> effekt) {
        return effekt.is(MobEffects.DARKNESS);
    }

    // ------------------------------------------------------------------ Rest

    /** Alles gestohlene Licht bricht aus ihm heraus, dann kehrt es in den Tempel zurueck, von ihm aus nach aussen. */
    @Override
    protected void stirbt(ServerLevel l) {
        LichtschlingerArena a = arena();
        Vec3 unten = hat(VERSUNKEN) && a != null ? a.naechster("schatten", position()) : fuss();
        for (int f : new int[]{MAUL, FRISST, GIER, GEHT, VERSUNKEN, HAENGT, BLENDET, GREIFT, WEG}) flag(f, false);
        kleckse.clear();
        if (lichtstrang != null) lichtstrang.loslassen();
        ton(l, SoundEvents.WARDEN_DEATH, 6f, 0.6f);
        int bricht = abschnittMarke("bricht"), faellt = abschnittMarke("faellt"), zerrinnt = abschnittMarke("zerrinnt"), fall = Math.min(6, bricht);
        // Im Sterben laufen nur noch Bahnen: Sie dienen hier als Uhr
        fahre(unten, fall, STUERZEND, () -> fahre(unten, bricht - fall, GLEICH, () -> {
            licht(l, a, unten, 0, 16);
            fahre(unten, faellt - bricht, GLEICH, () -> {
                aufprall(l, unten, 0.8);
                licht(l, a, unten, 16, 32);
                fahre(unten, zerrinnt - faellt, GLEICH, () -> licht(l, a, unten, 32, 80));
            });
        }));
    }

    private void licht(ServerLevel l, @Nullable LichtschlingerArena a, Vec3 m, double von, double bis) {
        l.sendParticles(ParticleTypes.END_ROD, m.x, m.y + 2.5, m.z, 90, 0.5, 1, 0.5, 0.35);
        l.playSound(null, m.x, m.y + 2, m.z, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 6f, 1.2f);
        if (a != null) a.lampen(l, m, von, bis, true);
    }

    @Override
    public void remove(RemovalReason reason) {
        lichtLeiste.removeAllPlayers();
        super.remove(reason);
    }

    private static final String N = "animation.lichtschlinger.";
    private static final RawAnimation ZU = RawAnimation.begin().thenLoop(N + "kern_zu"), HALB = RawAnimation.begin().thenLoop(N + "kern_halb"), FREI = RawAnimation.begin().thenLoop(N + "kern_frei");

    /** Die kleinen Haende um den Kern haben einen eigenen Regler: Sie oeffnen sich, waehrend der Koerper etwas anderes tut. */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(koerperRegler());
        controllers.add(new AnimationController<>(this, "kern", 8, s -> s.setAndContinue(
                ablauf() == Ablauf.STERBEN || phase() >= 3 || hat(LEUCHTET) || hat(GIER) ? FREI : phase() == 2 ? HALB : ZU)));
    }

    @Override
    protected ParticleOptions abschnittPartikel() {
        return ParticleTypes.SQUID_INK;
    }
}
