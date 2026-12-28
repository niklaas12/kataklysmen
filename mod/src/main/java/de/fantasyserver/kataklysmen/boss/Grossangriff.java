package de.fantasyserver.kataklysmen.boss;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Der grosse Angriff hinter einer Aufgabe: Solange das Fenster offen ist, laedt ihn der Boss sichtbar auf. Geloest zerspringt er und
 * der Boss taumelt, verfehlt schlaegt genau er ein. Nur Bild und Ton: Was es kostet, sagt {@link AufgabenBoss#misserfolg}.
 */
public final class Grossangriff {
    /** Woraus der Boss seine Angriffe macht. @param stachel bricht aus dem Boden, null = nichts */
    public record Stoff(BlockState kern, BlockState[] splitter, @Nullable BlockState stachel, ParticleOptions funke, SoundEvent laedt, SoundEvent trifft, SoundEvent platzt) {}

    /**
     * Wie der Angriff hinter dieser Aufgabe aussieht.
     * @param an    daran haengt die wachsende Ladung, @param ort dort (beim Boss am Koerper, sonst in der Welt), null = keine Ladung
     * @param clip  mit dieser Bewegung schlaegt der Boss los, bei ihrer Marke. null = keine
     * @param flug  so lange fliegt die Ladung zum Ziel
     */
    public record Bild(@Nullable Entity an, @Nullable Vec3 ort, float groesse, @Nullable BlockState kern, @Nullable String clip, String marke, int flug) {}

    private final AufgabenBoss b;
    private final AufgabeFenster f;
    private final Stoff s;
    private final Bild bild;
    private final BlockState kern;
    private final long los;
    @Nullable private EffektEntity kugel;
    private final List<EffektEntity> flug = new ArrayList<>();

    Grossangriff(ServerLevel l, AufgabenBoss b, AufgabeFenster f) {
        this.b = b;
        this.f = f;
        s = b.stoff();
        bild = b.grossangriff(l, f);
        kern = bild.kern != null ? bild.kern : s.kern;
        los = f.ende - 1 - bild.flug;
        if (bild.an == null || bild.ort == null) return;
        kugel = EffektEntity.ladung(l, bild.an, bild.ort, (int) (f.ende - f.start) + 2, kern, bild.groesse, f.aufgabe == Aufgabe.FERNKAMPF);
        // Beim Spieler: Der Keim fliegt vom Boss zu ihm hin
        if (bild.an != b) EffektEntity.wurf(l, b.position().add(0, b.getBbHeight() * 0.6, 0), kugel.position(), 8, 1.5, kern, 0.4f);
    }

    private boolean darfBewegen() {
        return f.stufe == 1 || b.aktionName().isEmpty() || b.aktionName().equals(bild.clip);
    }

    void tick(ServerLevel l, long now) {
        if (f.aufgabe == Aufgabe.BLOCKEN || f.aufgabe == Aufgabe.DEBUFFEN) return;
        float k = (now - f.start) / (float) (f.ende - f.start);
        // Immer hoeher und schneller, je naeher der Schlag kommt
        if ((now - f.start) % (k < 0.6f ? 12 : 6) == 0) l.playSound(null, b.getX(), b.getY(), b.getZ(), s.laedt, SoundSource.HOSTILE, 2.5f, 0.5f + 1.2f * k);
        if (f.aufgabe == Aufgabe.NAHKAMPF && (now - f.start) % 6 == 3) for (ServerPlayer p : b.lebende(l)) vorboten(l, p, k);
        if (bild.clip != null && now == Math.max(f.start + 1, los - b.vorlauf(bild.clip, bild.marke)) && darfBewegen()) b.aktion(bild.clip);
        if (now == los && bild.flug > 0 && kugel != null) schiesse(l);
    }

    /** Der Boden um jeden Spieler verraet, was gleich aus ihm herausbricht. */
    private void vorboten(ServerLevel l, ServerPlayer p, float k) {
        for (int i = 0; i < 2; i++) {
            double w = b.getRandom().nextDouble() * Math.PI * 2, r = 1.3 + b.getRandom().nextDouble() * 1.6;
            Vec3 o = Boden.auf(l, p.position().add(Math.cos(w) * r, 0, Math.sin(w) * r));
            if (Math.abs(o.y - p.getY()) > 2) continue;
            if (s.stachel != null) EffektEntity.stachel(l, o, 0, 10, s.stachel, 0.3f + 0.6f * k);
            l.sendParticles(s.funke, o.x, o.y + 0.15, o.z, 3, 0.2, 0.1, 0.2, 0.02);
        }
    }

    private void schiesse(ServerLevel l) {
        Vec3 von = kugel.position();
        weg(kugel);
        kugel = null;
        if (f.aufgabe == Aufgabe.BUFFEN) {
            ServerPlayer t = b.ziel(l, f);
            if (t != null) flug.add(EffektEntity.wurf(l, von, t.position().add(0, 0.8, 0), bild.flug, 0, kern, bild.groesse));
        } else for (ServerPlayer p : b.lebende(l)) {
            Vec3 nach = p.position().add(p.getDeltaMovement().multiply(3, 0, 3)).add(0, 0.8, 0);
            flug.add(EffektEntity.wurf(l, von, nach, bild.flug, 0.8, kern, bild.groesse * 0.6f));
        }
        l.playSound(null, von.x, von.y, von.z, SoundEvents.WIND_CHARGE_THROW, SoundSource.HOSTILE, 4f, 0.5f);
    }

    /** Verfehlt: Er schlaegt ein. */
    void einschlag(ServerLevel l) {
        raeumen();
        ServerPlayer t = b.ziel(l, f);
        boolean einer = f.aufgabe == Aufgabe.BLOCKEN || f.aufgabe == Aufgabe.BUFFEN;
        for (ServerPlayer p : b.lebende(l)) {
            if (einer && p != t) continue;
            Vec3 o = Boden.auf(l, p.position());
            EffektEntity.truemmer(l, o.add(0, 0.3, 0), 9, 0.5, s.splitter);
            // Rings um die Fuesse, nie vor den Augen: Sonst sieht der Getroffene nur noch Weiss
            for (int i = 0; i < 10; i++) {
                double w = Math.PI * 2 * i / 10, x = o.x + Math.cos(w) * 2.4, z = o.z + Math.sin(w) * 2.4;
                l.sendParticles(ParticleTypes.POOF, x, o.y + 0.2, z, 0, Math.cos(w), 0.25, Math.sin(w), 0.22);
                l.sendParticles(s.funke, x, o.y + 0.3, z, 2, 0.3, 0.2, 0.3, 0.05);
            }
            l.playSound(null, p.getX(), p.getY(), p.getZ(), s.trifft, SoundSource.HOSTILE, 2f, 0.8f);
            if (s.stachel != null && f.aufgabe != Aufgabe.FERNKAMPF) for (int i = 0; i < 7; i++) {
                double w = Math.PI * 2 * i / 7 + p.getYRot(), r = i % 2 == 0 ? 1.4 : 2.1;
                Vec3 q = Boden.auf(l, o.add(Math.cos(w) * r, 0, Math.sin(w) * r));
                if (Math.abs(q.y - o.y) < 2) EffektEntity.stachel(l, q, i % 3, 18, s.stachel, i % 2 == 0 ? 1.7f : 2.4f);
            }
            b.schlaegtEin(l, f, p);
        }
        b.beben(0.7, 32, 12);
    }

    /** Geloest: Er zerspringt, bevor er trifft, und der Boss taumelt. */
    void abbruch(ServerLevel l) {
        ServerPlayer t = b.ziel(l, f);
        for (EffektEntity e : flug) EffektEntity.truemmer(l, e.position(), 5, 0.4, s.splitter);
        if (kugel != null) {
            Vec3 o = kugel.position();
            EffektEntity.truemmer(l, o, 14, 0.55, s.splitter);
            l.sendParticles(ParticleTypes.EXPLOSION, o.x, o.y, o.z, 2, 0.3, 0.3, 0.3, 0);
            l.sendParticles(s.funke, o.x, o.y, o.z, 40, 0.6, 0.6, 0.6, 0.2);
            // Was der Boss dem Spieler genommen hat, kommt zu ihm zurueck
            if (f.aufgabe == Aufgabe.BUFFEN && bild.an == b && t != null) EffektEntity.wurf(l, o, t.getEyePosition(), 8, 1, kern, 0.5f);
        }
        switch (f.aufgabe) {
            case BLOCKEN -> {
                // Das Geschoss zersplittert vor dem Schild
                if (t != null) {
                    Vec3 o = t.position().add(b.lanzenUrsprung(t).subtract(t.position()).multiply(0.3, 0, 0.3)).add(0, 1.1, 0);
                    EffektEntity.truemmer(l, o, 9, 0.4, s.splitter);
                    l.sendParticles(ParticleTypes.CRIT, o.x, o.y, o.z, 25, 0.3, 0.4, 0.3, 0.5);
                    l.sendParticles(s.funke, o.x, o.y, o.z, 15, 0.3, 0.4, 0.3, 0.1);
                }
            }
            case NAHKAMPF -> {
                for (Entity e : b.nahkampfOrte(l, f)) EffektEntity.truemmer(l, e.position().add(0, 0.4, 0), 8, 0.5, s.splitter);
            }
            default -> {}
        }
        l.playSound(null, b.getX(), b.getY(), b.getZ(), s.platzt, SoundSource.HOSTILE, 4f, 0.7f);
        raeumen();
        boolean taumelt = f.aufgabe != Aufgabe.BUFFEN && f.aufgabe != Aufgabe.BLOCKEN || b.aktionName().equals(bild.clip);
        if (taumelt && darfBewegen()) b.aktion(b.abbruchClip());
    }

    /** Alles Sichtbare verschwindet, ohne Wirkung. */
    void raeumen() {
        if (kugel != null) weg(kugel);
        kugel = null;
        flug.forEach(Grossangriff::weg);
        flug.clear();
    }

    private static void weg(EffektEntity e) {
        e.discard();
    }
}
