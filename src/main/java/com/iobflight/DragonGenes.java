package com.iobflight;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import java.util.ArrayList;
import java.util.List;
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

    /** Rare heritable traits (max 2 per dragon). */
    public static final String[] TRAITS = {"stormborn", "nightstalker", "ironhide", "berserker", "emberheart", "gale"};
    public static String traitLabel(String t) {
        return switch (t) {
            case "stormborn" -> "Stormborn (immune to lightning)";
            case "nightstalker" -> "Nightstalker (+25% flight speed at night)";
            case "ironhide" -> "Ironhide (-10% damage taken)";
            case "berserker" -> "Berserker (+15% damage below half health)";
            case "emberheart" -> "Emberheart (fire immune)";
            case "gale" -> "Gale (+10% flight speed)";
            default -> t;
        };
    }
    public static String traitShort(String t) { return t.isEmpty() ? t : Character.toUpperCase(t.charAt(0)) + t.substring(1); }

    public static List<String> traits(Entity e) {
        List<String> out = new ArrayList<>();
        ListTag l = get(e).getList("traits", 8);
        for (int i = 0; i < l.size(); i++) out.add(l.getString(i));
        return out;
    }
    public static boolean hasTrait(Entity e, String t) { return traits(e).contains(t); }
    private static void putTraits(CompoundTag t, List<String> traits) {
        ListTag l = new ListTag();
        for (String s : traits) l.add(StringTag.valueOf(s));
        t.put("traits", l);
    }
    private static List<String> traitsOf(CompoundTag g) {
        List<String> out = new ArrayList<>();
        ListTag l = g.getList("traits", 8);
        for (int i = 0; i < l.size(); i++) out.add(l.getString(i));
        return out;
    }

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
        if (RNG.nextInt(100) < 8) putTraits(t, List.of(TRAITS[RNG.nextInt(TRAITS.length)]));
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
        // traits: each parent trait has a 35% chance to pass on, plus a 4% chance of a brand-new mutation
        List<String> pool = new ArrayList<>();
        for (String x : traitsOf(ga)) if (RNG.nextInt(100) < 35 && !pool.contains(x)) pool.add(x);
        for (String x : traitsOf(gb)) if (RNG.nextInt(100) < 35 && !pool.contains(x)) pool.add(x);
        if (RNG.nextInt(100) < 4) { String x = TRAITS[RNG.nextInt(TRAITS.length)]; if (!pool.contains(x)) pool.add(x); }
        java.util.Collections.shuffle(pool, RNG);
        if (pool.size() > 2) pool = new ArrayList<>(pool.subList(0, 2));
        if (!pool.isEmpty()) putTraits(child, pool);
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
        for (String tr : traitsOf(t)) sb.append("  [").append(traitShort(tr)).append(']');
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
        for (String tr : traits(e)) sb.append('\n').append("Trait: ").append(traitLabel(tr));
        String pers = DragonPersonality.of(e);
        if (!pers.isEmpty()) sb.append('\n').append("Personality: ").append(DragonPersonality.label(pers)).append(" (").append(DragonPersonality.blurb(pers)).append(")  Bond: ").append(DragonBond.tierName(DragonBond.get(e))).append(' ').append(DragonBond.get(e)).append('%');
        String line = DragonVariants.group(e);
        if (!line.isEmpty()) sb.append('\n').append("Line: ").append(DragonVariants.groupLabel(line)).append(" - ").append(DragonVariants.abilityName(line)).append(" (").append(DragonVariants.passiveText(line)).append(')');
        String gear = DragonGear.id(e);
        if (!gear.isEmpty()) sb.append('\n').append("Gear: ").append(gear);
        return sb.toString();
    }
}
