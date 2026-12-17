package com.iobflight;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.minecraft.world.entity.Entity;

import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/** Reads the Variant Loader's variant name of a dragon (by reflection) and maps it to a HybridsPlus line. */
public final class DragonVariants {
    private static final Map<String, String> GROUP = new HashMap<>();
    private static final Map<Class<?>, Method> METHODS = new HashMap<>();
    private static final Method NONE;
    static {
        Method n = null;
        try { n = Object.class.getMethod("toString"); } catch (NoSuchMethodException ignored) { }
        NONE = n;
        try (InputStreamReader r = new InputStreamReader(DragonVariants.class.getResourceAsStream("/hybrid_groups.json"))) {
            Map<String, String> m = new Gson().fromJson(r, new TypeToken<Map<String, String>>() { }.getType());
            if (m != null) GROUP.putAll(m);
        } catch (Exception ignored) { }
    }
    private DragonVariants() {}

    public static String variantName(Entity e) {
        Method m = METHODS.get(e.getClass());
        if (m == null) {
            try { m = e.getClass().getMethod("getVariantName"); } catch (NoSuchMethodException ex) { m = NONE; }
            METHODS.put(e.getClass(), m);
        }
        if (m == NONE) return "";
        try {
            Object o = m.invoke(e);
            return o == null ? "" : o.toString();
        } catch (Exception ex) {
            return "";
        }
    }

    /** "divinestepper", "waverender", ... or "" if this dragon isn't one of the hybrid lines */
    public static String group(Entity e) {
        String v = variantName(e);
        if (v.isEmpty()) return "";
        int c = v.indexOf(':');
        if (c >= 0) v = v.substring(c + 1);
        return GROUP.getOrDefault(v, "");
    }

    public static String groupLabel(String g) {
        return switch (g) {
            case "divinestepper" -> "Divine Stepper";
            case "voidwalker" -> "Voidwalker";
            case "stalkingbloom" -> "Stalking Bloom";
            case "waverender" -> "Waverender";
            case "shadowsnatcher" -> "Shadowsnatcher";
            case "shatteredspark" -> "Shatteredspark";
            case "galechaser" -> "Galechaser";
            case "seethinghowl" -> "Seething Howl";
            default -> "";
        };
    }

    public static String abilityName(String g) {
        return switch (g) {
            case "divinestepper" -> "Divine Healing";
            case "voidwalker" -> "Void Pulse";
            case "stalkingbloom" -> "Bloom Burst";
            case "waverender" -> "Tidal Surge";
            case "shadowsnatcher" -> "Shadow Snatch";
            case "shatteredspark" -> "Spark Barrage";
            case "galechaser" -> "Cyclone";
            case "seethinghowl" -> "Seething Howl";
            default -> "";
        };
    }

    public static String passiveText(String g) {
        return switch (g) {
            case "divinestepper" -> "Regeneration for dragon and rider";
            case "voidwalker" -> "Slow falling for the rider, wither-proof dragon";
            case "stalkingbloom" -> "Regeneration for the dragon, saturation for the rider";
            case "waverender" -> "Water breathing for both, dolphin's grace in water";
            case "shadowsnatcher" -> "Night vision for the rider";
            case "shatteredspark" -> "Immune to lightning, speed boost for the rider";
            case "galechaser" -> "+10% flight speed, slow falling for the rider";
            case "seethinghowl" -> "Fire immune dragon and rider";
            default -> "";
        };
    }
}
