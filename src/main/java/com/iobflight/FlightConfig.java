package com.iobflight;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** Tunables. Edit config/iobelytraflight.toml (generated on first launch). */
public class FlightConfig {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.DoubleValue THRUST_MULT, CRUISE_MULT, MAX_MULT, BRAKE, ASCEND, DESCEND, STRAFE, HP_PER_LEVEL, DMG_PER_LEVEL, ALPHA_HP, ALPHA_DMG, XP_MULT;
    private static final ForgeConfigSpec.DoubleValue AIM_ASSIST, AIM_RANGE;
    private static final ForgeConfigSpec.BooleanValue AIM_ON, HOVER, GLIDE_POSE, ALPHA_AURA, AUTO_CRUISE, WATER_FX, WIND_LINES, AERO_ON, LOOP_FLIP;
    private static final ForgeConfigSpec.IntValue COOLDOWN, BOOST_COOLDOWN, BOOST_XP;
    private static final java.util.Map<String, ForgeConfigSpec.IntValue> UNLOCK = new java.util.HashMap<>();
    private static final ForgeConfigSpec.IntValue LAND_DELAY, MAX_LEVEL, WILD_MIN, WILD_MAX;
    private static final ForgeConfigSpec.DoubleValue STAT_STRENGTH;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> EXCLUDED, WATER_KW, FIRE_KW;
    private static final ForgeConfigSpec.IntValue SLOW_FALL, TRAIN_SEC, TRAIN_CAP, FORAGE_SEC, ABILITY_CD;
    private static final ForgeConfigSpec.BooleanValue CMD_OP, HYBRID_ON, LIFE_ON, BODY_ON, BOND_ON, HUD_ON, FEEL_ON;
    private static final ForgeConfigSpec.EnumValue<Preset> PRESET;
    public enum Preset { CUSTOM, LITE, FULL }
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> HYBRIDS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("flight");
        THRUST_MULT = b.comment("Forward thrust while holding W, as a multiple of the dragon's own speed (1.0 = comparable to Isle of Berk's original).")
                .defineInRange("thrustMultiplier", 1.0, 0.0, 10.0);
        CRUISE_MULT = b.comment("Thrust stops adding speed past this cruise speed (1.0 = the dragon's original top speed). Dives can exceed it.")
                .defineInRange("cruiseMultiplier", 1.0, 0.1, 10.0);
        MAX_MULT = b.comment("Hard speed cap as a multiple of cruise speed (room for dive speed).")
                .defineInRange("diveSpeedCap", 1.5, 1.0, 10.0);
        AUTO_CRUISE = b.comment("If true, the dragon thrusts forward by itself like Isle of Berk's original (S still brakes). If false, hold W.")
                .define("autoCruise", false);
        BRAKE = b.comment("Air brake strength while holding S (fraction of speed lost per tick).")
                .defineInRange("brake", 0.07, 0.0, 0.5);
        ASCEND = b.comment("Extra upward push per tick while holding the ascend (jump) key. No stamina.")
                .defineInRange("ascendPower", 0.05, 0.0, 1.0);
        DESCEND = b.comment("Extra downward push per tick while holding Isle of Berk's descend key.")
                .defineInRange("descendPower", 0.06, 0.0, 1.0);
        STRAFE = b.comment("Sideways push per tick from A/D.")
                .defineInRange("strafePower", 0.02, 0.0, 0.5);
        HOVER = b.comment("If true, a dragon that is nearly stationary and has no input hovers instead of dropping.")
                .define("hoverWhenIdle", true);
        GLIDE_POSE = b.comment("Show the wings-spread glide pose when coasting (flap only while thrusting/climbing).")
                .define("glidePose", true);
        LAND_DELAY = b.comment("Ticks the dragon must be continuously on the ground before flight ends and it lands.")
                .defineInRange("landingDelayTicks", 5, 1, 40);
        EXCLUDED = b.comment("Isle of Berk dragons that keep the ORIGINAL flight (entity ids without the namespace).",
                        "Default: gronckle (boulder class). Ground-only dragons are never affected anyway.")
                .defineList("excludedDragons", List.of("gronckle"), o -> o instanceof String);
        b.pop();
        b.push("aerobatics");
        AERO_ON = b.comment("Barrel roll / loop / tumble turn keys (Z / V / B by default, rebind in Controls).")
                .define("enabled", true);
        COOLDOWN = b.comment("Ticks between manoeuvres.").defineInRange("cooldownTicks", 20, 0, 400);
        LOOP_FLIP = b.comment("Set true if the dragon visually loops the wrong way (nose-down while flying up).")
                .define("invertLoopVisual", false);
        b.pop();
        b.push("unlocks");
        for (String[] u : new String[][]{{"roll","1"},{"loop","5"},{"tumble","10"},{"backflip","15"},{"boost","8"},{"cheer","3"},{"roar","6"},{"flare","12"}})
            UNLOCK.put(u[0], b.comment("Dragon level needed for: " + u[0]).defineInRange(u[0], Integer.parseInt(u[1]), 1, 200));
        BOOST_COOLDOWN = b.comment("Ticks between boosts.").defineInRange("boostCooldownTicks", 200, 20, 6000);
        BOOST_XP = b.comment("XP a Dragon Experience Bottle gives.").defineInRange("bottleXp", 150, 1, 100000);
        b.pop();
        b.push("perks");
        WATER_KW = b.comment("Dragons whose entity id CONTAINS one of these get water breathing (infinite for the dragon, while riding for the rider).")
                .defineList("waterKeywords", List.of("water", "aqua", "tidal", "ocean", "hydro", "scald", "leviathan", "seashock", "tide"), o -> o instanceof String);
        FIRE_KW = b.comment("Dragons whose entity id CONTAINS one of these get fire resistance (dragon always, rider while riding).")
                .defineList("fireKeywords", List.of("monstrous_nightmare", "zippleback", "deadly_nadder", "terrible_terror", "nightmare", "fire", "flame", "lava", "magma", "inferno", "ember", "blaze"), o -> o instanceof String);
        SLOW_FALL = b.comment("Seconds of Slow Falling given to the rider after dismounting a dragon.")
                .defineInRange("dismountSlowFallSeconds", 10, 0, 120);
        CMD_OP = b.comment("true = /iobflight commands need op / cheats. false = anyone can use them.")
                .define("commandsNeedOp", false);
        b.pop();
        b.push("tasks");
        TRAIN_SEC = b.comment("Seconds a sitting dragon must train for +1 gene.").defineInRange("trainSeconds", 300, 10, 100000);
        TRAIN_CAP = b.comment("Training can't raise a gene above this (breeding can).").defineInRange("trainCap", 15, 1, 20);
        FORAGE_SEC = b.comment("Seconds between forage finds.").defineInRange("forageSeconds", 120, 10, 100000);
        ABILITY_CD = b.comment("Ticks between species abilities.").defineInRange("abilityCooldownTicks", 300, 20, 100000);
        UNLOCK.put("ability", b.comment("Dragon level needed for the species ability.").defineInRange("abilityLevel", 12, 1, 200));
        b.pop();
        b.push("hybrids");
        HYBRID_ON = b.comment("Allow cross-species hybrid breeding using the recipes below.").define("enabled", true);
        HYBRIDS = b.comment("Recipes 'parentA+parentB=hybrid' using entity ids (without namespace). The hybrid's egg entity must be named '<hybrid>_egg'.",
                        "A hybrid can also breed with either parent species: 50% hybrid egg, 50% parent egg. Hybrid x hybrid gives its own species.",
                        "Night Fury + Light Fury is already handled by Isle of Berk itself.")
                .defineList("recipes", List.of("night_fury+light_fury=night_light"), o -> o instanceof String);
        b.pop();
        b.push("life");
        LIFE_ON = b.comment("Personalities and their idle behaviour (hops, yawns, nuzzles, roars...).").define("personalities", true);
        BODY_ON = b.comment("Client-side body motion: banking into turns, breathing, hover bob. Turn off if it looks wrong.").define("bodyMotion", true);
        BOND_ON = b.comment("Bond between rider and dragon (grows by riding and feeding meat; small speed/damage bonuses).").define("bond", true);
        HUD_ON = b.comment("Show the ride HUD (level, bond, boost and ability cooldowns) while mounted.").define("hud", true);
        FEEL_ON = b.comment("Extra flight feel: wing-beat lift, speed loss in hard turns, landing flare.").define("flightFeel", true);
        PRESET = b.comment("CUSTOM = use the toggles. LITE = switches off personalities, body motion, bond, flight feel and aerobatics. FULL = everything on.")
                .defineEnum("preset", Preset.CUSTOM);
        b.pop();
        b.push("effects");
        WATER_FX = b.comment("Ripples, wake lines and spray on the water when flying low.")
                .define("waterEffects", true);
        WIND_LINES = b.comment("White streaks trailing from the wingtips at high speed.")
                .define("windLines", true);
        b.pop();
        b.push("levels");
        MAX_LEVEL = b.comment("Level at which a dragon ascends to its Alpha form.")
                .defineInRange("alphaLevel", 30, 2, 200);
        XP_MULT = b.comment("Multiplier on all dragon XP (kills and flight).")
                .defineInRange("xpMultiplier", 1.0, 0.0, 1000.0);
        HP_PER_LEVEL = b.comment("Max health gained per level, as a fraction of base health (0.02 = +2%).")
                .defineInRange("healthPerLevel", 0.02, 0.0, 1.0);
        DMG_PER_LEVEL = b.comment("Damage dealt gained per level, as a fraction (0.02 = +2%).")
                .defineInRange("damagePerLevel", 0.02, 0.0, 1.0);
        ALPHA_HP = b.comment("Extra max health fraction for Alpha form (0.5 = +50%).")
                .defineInRange("alphaHealthBonus", 0.5, 0.0, 10.0);
        ALPHA_DMG = b.comment("Extra damage fraction for Alpha form (0.5 = +50%).")
                .defineInRange("alphaDamageBonus", 0.5, 0.0, 10.0);
        ALPHA_AURA = b.comment("Soul-fire aura particles around Alpha dragons.")
                .define("alphaAura", true);
        b.pop();
        b.push("aiming");
        AIM_ON = b.comment("Aim bolts and breath at the exact point under your crosshair instead of straight along the camera direction.")
                .define("crosshairAiming", true);
        AIM_ASSIST = b.comment("Aim assist cone in degrees: if nothing is under the crosshair, shots snap to the nearest hostile inside this cone. 0 = off.")
                .defineInRange("aimAssistDegrees", 5.0, 0.0, 30.0);
        AIM_RANGE = b.comment("How far the crosshair is traced (blocks).")
                .defineInRange("aimRange", 128.0, 16.0, 512.0);
        b.pop();
        b.push("genes");
        STAT_STRENGTH = b.comment("Effect of each gene point (stat 7 is neutral). 0.04 = +/-4% per point.")
                .defineInRange("statStrength", 0.04, 0.0, 0.2);
        WILD_MIN = b.comment("Lowest starting gene for wild / spawned dragons (1-20).")
                .defineInRange("wildGeneMin", 4, 1, 20);
        WILD_MAX = b.comment("Highest starting gene for wild / spawned dragons (1-20).")
                .defineInRange("wildGeneMax", 10, 1, 20);
        b.pop();
        SPEC = b.build();
    }

    private static double d(ForgeConfigSpec.DoubleValue v, double fallback) {
        try { return v.get(); } catch (IllegalStateException e) { return fallback; }
    }

    public static double thrustMult() { return d(THRUST_MULT, 1.0); }
    public static double cruiseMult() { return d(CRUISE_MULT, 1.0); }
    public static double diveCap()    { return d(MAX_MULT, 1.5); }
    public static boolean autoCruise(){ try { return AUTO_CRUISE.get(); } catch (IllegalStateException e) { return false; } }
    public static boolean waterEffects(){ try { return WATER_FX.get(); } catch (IllegalStateException e) { return true; } }
    public static boolean windLines() { try { return WIND_LINES.get(); } catch (IllegalStateException e) { return true; } }
    public static double brake()      { return d(BRAKE, 0.07); }
    public static double ascend()     { return d(ASCEND, 0.05); }
    public static double descend()    { return d(DESCEND, 0.06); }
    public static double strafe()     { return d(STRAFE, 0.02); }
    public static boolean glidePose() { try { return GLIDE_POSE.get(); } catch (IllegalStateException e) { return true; } }
    public static boolean hover()     { try { return HOVER.get(); } catch (IllegalStateException e) { return true; } }
    public static int landDelay()     { try { return LAND_DELAY.get(); } catch (IllegalStateException e) { return 5; } }

    public static int alphaLevel()      { try { return MAX_LEVEL.get(); } catch (IllegalStateException e) { return 30; } }
    public static double xpMult()       { return d(XP_MULT, 1.0); }
    public static double hpPerLevel()   { return d(HP_PER_LEVEL, 0.02); }
    public static double dmgPerLevel()  { return d(DMG_PER_LEVEL, 0.02); }
    public static double alphaHp()      { return d(ALPHA_HP, 0.5); }
    public static double alphaDmg()     { return d(ALPHA_DMG, 0.5); }
    public static boolean alphaAura()   { try { return ALPHA_AURA.get(); } catch (IllegalStateException e) { return true; } }

    public static boolean isExcluded(String entityId) {
        try { return EXCLUDED.get().contains(entityId); } catch (IllegalStateException e) { return "gronckle".equals(entityId); }
    }

    public static double statStrength() { return d(STAT_STRENGTH, 0.04); }
    public static int wildMin()         { try { return WILD_MIN.get(); } catch (IllegalStateException e) { return 4; } }
    public static int wildMax()         { try { return WILD_MAX.get(); } catch (IllegalStateException e) { return 10; } }

    public static boolean aimEnabled()  { try { return AIM_ON.get(); } catch (IllegalStateException e) { return true; } }
    public static double aimAssist()    { return d(AIM_ASSIST, 5.0); }
    public static double aimRange()     { return d(AIM_RANGE, 128.0); }

    public static boolean aeroEnabled() { try { return pre(true, AERO_ON.get()); } catch (IllegalStateException e) { return true; } }
    public static int maneuverCooldown(){ try { return COOLDOWN.get(); } catch (IllegalStateException e) { return 20; } }
    public static boolean loopFlip()    { try { return LOOP_FLIP.get(); } catch (IllegalStateException e) { return false; } }
    public static int unlock(String id) {
        try { return UNLOCK.get(id).get(); } catch (RuntimeException e) { return 1; }
    }
    public static int boostCooldown() { try { return BOOST_COOLDOWN.get(); } catch (IllegalStateException e) { return 200; } }
    public static int bottleXp()      { try { return BOOST_XP.get(); } catch (IllegalStateException e) { return 150; } }
    private static boolean matches(ForgeConfigSpec.ConfigValue<List<? extends String>> v, String id, List<String> def) {
        List<? extends String> l;
        try { l = v.get(); } catch (IllegalStateException e) { l = def; }
        for (String k : l) if (!k.isEmpty() && id.contains(k)) return true;
        return false;
    }
    public static boolean waterDragon(String id) { return matches(WATER_KW, id, List.of("water", "aqua", "tidal", "ocean", "hydro", "scald")); }
    public static boolean fireDragon(String id)  { return matches(FIRE_KW, id, List.of("monstrous_nightmare", "zippleback", "deadly_nadder", "terrible_terror", "nightmare", "fire")); }
    public static int slowFallSeconds() { try { return SLOW_FALL.get(); } catch (IllegalStateException e) { return 10; } }
    public static boolean commandsNeedOp() { try { return CMD_OP.get(); } catch (IllegalStateException e) { return false; } }
    public static int trainSeconds() { try { return TRAIN_SEC.get(); } catch (IllegalStateException e) { return 300; } }
    public static int trainCap()     { try { return TRAIN_CAP.get(); } catch (IllegalStateException e) { return 15; } }
    public static int forageSeconds(){ try { return FORAGE_SEC.get(); } catch (IllegalStateException e) { return 120; } }
    public static int abilityCooldown(){ try { return ABILITY_CD.get(); } catch (IllegalStateException e) { return 300; } }
    public static boolean hybridsEnabled() { try { return HYBRID_ON.get(); } catch (IllegalStateException e) { return true; } }
    public static List<? extends String> hybridRecipes() { try { return HYBRIDS.get(); } catch (IllegalStateException e) { return List.of("night_fury+light_fury=night_light"); } }
    public static boolean lifeEnabled() { try { return pre(true, LIFE_ON.get()); } catch (IllegalStateException e) { return true; } }
    public static boolean bodyMotion()  { try { return pre(true, BODY_ON.get()); } catch (IllegalStateException e) { return true; } }
    private static boolean pre(boolean dflt, boolean val) {
        Preset p = preset();
        return p == Preset.LITE ? false : p == Preset.FULL ? true : val;
    }
    public static Preset preset() { try { return PRESET.get(); } catch (IllegalStateException e) { return Preset.CUSTOM; } }
    public static boolean bondEnabled() { try { return pre(true, BOND_ON.get()); } catch (IllegalStateException e) { return true; } }
    public static boolean hud() { try { return HUD_ON.get(); } catch (IllegalStateException e) { return true; } }
    public static boolean flightFeel() { try { return pre(true, FEEL_ON.get()); } catch (IllegalStateException e) { return true; } }
}
