package com.iobflight;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Cross-species hybrid breeding, driven by config recipes "a+b=hybrid".
 *  - a x b            -> hybrid egg
 *  - hybrid x a / b   -> hybrid egg or the parent species' egg (50/50)
 *  - hybrid x hybrid  -> handled natively (same species)
 * Mixins let the pair find and accept each other; this event swaps in the right egg.
 */
@Mod.EventBusSubscriber(modid = "iobelytraflight")
public final class HybridBreeding {
    private static final Random RNG = new Random();
    private static final Map<String, EntityType<?>> EGGS = new HashMap<>();

    private HybridBreeding() {}

    private record Recipe(String a, String b, String hybrid) {}

    private static String path(Entity e) {
        ResourceLocation k = ForgeRegistries.ENTITIES.getKey(e.getType());
        return k == null ? "" : k.getPath();
    }

    private static boolean family(String p) { return p.equals("night_fury") || p.equals("light_fury") || p.equals("night_light"); }

    private static List<Recipe> recipes() {
        List<Recipe> out = new ArrayList<>();
        for (String s : FlightConfig.hybridRecipes()) {
            try {
                String[] eq = s.trim().toLowerCase().split("=");
                String[] ab = eq[0].split("\\+");
                out.add(new Recipe(ab[0].trim(), ab[1].trim(), eq[1].trim()));
            } catch (RuntimeException ignored) { }
        }
        return out;
    }

    /** the hybrid result species path for this pair, or null */
    private static Recipe match(String x, String y) {
        if (x.equals(y)) return null;
        for (Recipe r : recipes()) {
            boolean ab = (x.equals(r.a) && y.equals(r.b)) || (x.equals(r.b) && y.equals(r.a));
            boolean hx = (x.equals(r.hybrid) && (y.equals(r.a) || y.equals(r.b)));
            boolean hy = (y.equals(r.hybrid) && (x.equals(r.a) || x.equals(r.b)));
            if (ab || hx || hy) return r;
        }
        return null;
    }

    /** Used by the canMate mixin: can these two (both in love) hybridise? */
    public static boolean canHybridise(Animal self, Animal other) {
        if (!FlightConfig.hybridsEnabled() || self == other) return false;
        if (!DragonLevels.isIoB(self) || !DragonLevels.isIoB(other)) return false;
        String x = path(self), y = path(other);
        if (family(x) && family(y)) return false;           // Isle of Berk handles Fury x Light Fury itself
        return match(x, y) != null && self.isInLove() && other.isInLove();
    }

    private static EntityType<?> eggType(String speciesPath) {
        EntityType<?> cached = EGGS.get(speciesPath);
        if (cached != null) return cached;
        for (Map.Entry<net.minecraft.resources.ResourceKey<EntityType<?>>, EntityType<?>> en : ForgeRegistries.ENTITIES.getEntries()) {
            if (en.getKey().location().getPath().equals(speciesPath + "_egg")) {
                EGGS.put(speciesPath, en.getValue());
                return en.getValue();
            }
        }
        return null;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onBaby(BabyEntitySpawnEvent e) {
        if (e.getParentA().level.isClientSide || !(e.getParentA().level instanceof ServerLevel sl)) return;
        if (!(e.getParentA() instanceof Animal a) || !(e.getParentB() instanceof Animal b)) return;
        if (!FlightConfig.hybridsEnabled() || !DragonLevels.isIoB(a) || !DragonLevels.isIoB(b)) return;
        String x = path(a), y = path(b);
        if (family(x) && family(y)) return;
        Recipe r = match(x, y);
        if (r == null) return;

        String result;
        if (x.equals(r.hybrid) || y.equals(r.hybrid)) {     // hybrid x parent: hybrid or that parent
            String parent = x.equals(r.hybrid) ? y : x;
            result = RNG.nextBoolean() ? r.hybrid : parent;
        } else {
            result = r.hybrid;
        }
        EntityType<?> t = eggType(result);
        if (t == null) return;
        Entity egg = t.create(sl);
        if (egg == null || !DragonGenes.isEggEntity(egg)) return;

        egg.moveTo(a.getX(), a.getY(), a.getZ(), 0.0F, 0.0F);
        egg.getPersistentData().put(DragonGenes.KEY, DragonGenes.inherit(a, b));
        e.setCanceled(true);                // Isle of Berk then only resets love/cooldowns and doesn't spawn its own egg
        sl.addFreshEntity(egg);
    }
}
