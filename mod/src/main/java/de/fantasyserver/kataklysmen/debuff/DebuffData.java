package de.fantasyserver.kataklysmen.debuff;

import com.mojang.serialization.Codec;

import java.util.ArrayList;
import java.util.List;

/**
 * Debuff-Werte eines Spielers (NeoForge Data Attachment, Abschnitt 5). Der Wert ist eine Kommazahl, die volle
 * Stufe ist der abgerundete Wert (0 bis debuffMaxStufe). Wird beim Tod nicht kopiert: Wer stirbt, faengt bei 0 an.
 * {@code cleanse} wirkt hierauf nicht, nur auf MobEffects.
 */
public class DebuffData {
    public final float[] level = new float[DebuffType.values().length];

    public static final Codec<DebuffData> CODEC = Codec.FLOAT.listOf().xmap(DebuffData::fromList, DebuffData::toList);

    public float get(DebuffType t) {
        return level[t.ordinal()];
    }

    public int stage(DebuffType t) {
        return (int) Math.floor(level[t.ordinal()] + 1e-4f);
    }

    public void set(DebuffType t, float v) {
        level[t.ordinal()] = Math.max(0f, v);
    }

    public boolean isEmpty() {
        for (float f : level) if (f > 0f) return false;
        return true;
    }

    private static DebuffData fromList(List<Float> l) {
        DebuffData d = new DebuffData();
        for (int i = 0; i < Math.min(l.size(), d.level.length); i++) d.level[i] = l.get(i);
        return d;
    }

    private List<Float> toList() {
        List<Float> l = new ArrayList<>(level.length);
        for (float f : level) l.add(f);
        return l;
    }
}
