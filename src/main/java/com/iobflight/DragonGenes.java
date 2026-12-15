package com.iobflight;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.Random;

/**
 * Heritable stats ("genes") for Isle of Berk dragons.
 * <pre>
 *   speed  - flight speed
 *   fire   - damage dealt (bites and breath)
 *   vit    - max health
 *   res    - damage resistance
 * </pre>
 * Each is 1..20. 7 is neutral (x1.0); every point is worth {@code statStrength} (default 4%).
 * Stored as NBT under {@link #KEY} on the dragon, on its egg entity and on the egg item.
 */
public class DragonGenes {
    public static final String KEY = "iobelytraflight_genes";
    public static final int MAX = 20;
    public static final int NEUTRAL = 7;
    public static final String[] NAMES = {"speed", "fire", "vit", "res"};
    private static final String[] LABELS = {"Speed", "Fire", "Vitality", "Resilience"};
    private static final Random RNG = new Random();

    private static final String EGG_ENTITY = "com.GACMD.isleofberk.entity.eggs.entity.base.ADragonEggBase";
    private static final String EGG_ITEM = "com.GACMD.isleofberk.items.DragonEggItem";

    // ------------------------------------------------------------------ identification (no compile dependency on IoB)
    public static boolean isEggEntity(Entity e) {
        for (Class<?> c = e.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getName().equals(EGG_ENTITY)) return true;
        }
        return false;
    }

    public static boolean isEggItem(ItemStack s) {
        return !s.isEmpty() && s.getItem().getClass().getName().equals(EGG_ITEM);
    }

    // ------------------------------------------------------------------ access
    public static boolean has(Entity e) {
        return e.getPersistentData().contains(KEY, 10);
    }

    public static CompoundTag get(Entity e) {
        return e.getPersistentData().getCompound(KEY);
    }

    public static int stat(Entity e, String name) {
        CompoundTag t = get(e);
        return t.contains(name) ? Mth.clamp(t.getInt(name), 1, MAX) : NEUTRAL;
    }

    public static double factor(int stat) {
        return 1.0 + (stat - NEUTRAL) * FlightConfig.statStrength();
    }

    public static double factor(Entity e, String name) {
        return factor(stat(e, name));
    }

    // ------------------------------------------------------------------ creation
    /** Wild / spawned dragons: each stat uniformly random in [wildGeneMin, wildGeneMax]. */
    public static CompoundTag roll() {
        int lo = Math.min(FlightConfig.wildMin(), FlightConfig.wildMax());
        int hi = Math.max(FlightConfig.wildMin(), FlightConfig.wildMax());
        CompoundTag t = new CompoundTag();
        for (String n : NAMES) t.putInt(n, Mth.clamp(lo + RNG.nextInt(hi - lo + 1), 1, MAX));
        return t;
    }

    private static int mutation() {
        int r = RNG.nextInt(100);
        return r < 20 ? -1 : r < 55 ? 0 : r < 85 ? 1 : r < 97 ? 2 : 3;   // slightly favours improvement
    }

    /**
     * Child stats from two parents. Per stat: 30% take the better parent's value, otherwise the average;
     * then a small random mutation (-1 .. +3); +1 if either parent is an Alpha. Clamped to 1..20.
     */
    public static CompoundTag inherit(Entity a, Entity b) {
        CompoundTag ga = has(a) ? get(a) : roll();
        CompoundTag gb = has(b) ? get(b) : roll();
        boolean alphaBonus = DragonLevels.isAlpha(a) || DragonLevels.isAlpha(b);
        CompoundTag child = new CompoundTag();
        for (String n : NAMES) {
            int x = ga.contains(n) ? ga.getInt(n) : NEUTRAL;
            int y = gb.contains(n) ? gb.getInt(n) : NEUTRAL;
            double base = RNG.nextInt(100) < 30 ? Math.max(x, y) : (x + y) / 2.0D;
            int v = (int) Math.round(base) + mutation() + (alphaBonus ? 1 : 0);
            child.putInt(n, Mth.clamp(v, 1, MAX));
        }
        return child;
    }

    // ------------------------------------------------------------------ display
    public static String describe(CompoundTag t) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < NAMES.length; i++) {
            if (i > 0) sb.append("  ");
            int v = t.contains(NAMES[i]) ? Mth.clamp(t.getInt(NAMES[i]), 1, MAX) : NEUTRAL;
            sb.append(LABELS[i]).append(' ').append(v);
        }
        return sb.toString();
    }

    public static String describe(Entity e) {
        return describe(get(e));
    }

    /** Longer form with the resulting multipliers, for /iobflight stats. */
    public static String describeDetailed(Entity e) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < NAMES.length; i++) {
            int v = stat(e, NAMES[i]);
            if (i > 0) sb.append('\n');
            sb.append(LABELS[i]).append(": ").append(v).append("/").append(MAX)
              .append("  (x").append(String.format("%.2f", factor(v))).append(')');
        }
        return sb.toString();
    }
}
