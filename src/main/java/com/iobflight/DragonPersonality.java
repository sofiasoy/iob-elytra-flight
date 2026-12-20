package com.iobflight;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.util.Comparator;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

/**
 * Personalities: each tamed dragon gets one. They change small stats and drive idle behaviour that everyone can see
 * (hops, head turns, yawns, nuzzles, roars, huffs). All server-side, no model changes needed.
 */
public final class DragonPersonality {
    public static final String KEY = "iobelytraflight_personality";
    public static final String[] TYPES = {"playful", "curious", "lazy", "brave", "affectionate", "grumpy"};
    private static final Random RNG = new Random();
    private static final Map<Entity, long[]> LOOK = new WeakHashMap<>();   // {untilTick, targetEntityId}

    private DragonPersonality() {}

    public static String of(Entity e) { return e.getPersistentData().getString(KEY); }

    public static String ensure(Entity e) {
        String p = of(e);
        if (p.isEmpty()) {
            p = TYPES[RNG.nextInt(TYPES.length)];
            e.getPersistentData().putString(KEY, p);
        }
        return p;
    }

    public static String label(String p) { return p.isEmpty() ? "" : Character.toUpperCase(p.charAt(0)) + p.substring(1); }

    public static String blurb(String p) {
        return switch (p) {
            case "playful" -> "hops about, +5% flight speed";
            case "curious" -> "watches players and items, +10% XP";
            case "lazy" -> "yawns a lot, slowly heals when idle";
            case "brave" -> "roars at monsters, +5% damage";
            case "affectionate" -> "nuzzles you and heals you a little";
            case "grumpy" -> "huffs and snorts, +8% damage";
            default -> "";
        };
    }

    /** Called every tick for tamed dragons on the server. */
    public static void tick(TamableAnimal d) {
        if (!FlightConfig.lifeEnabled() || !(d.level instanceof ServerLevel sl)) return;
        String p = ensure(d);
        long now = d.tickCount;

        // keep head turned towards what a curious dragon is watching
        long[] look = LOOK.get(d);
        if (look != null) {
            Entity t = sl.getEntity((int) look[1]);
            if (now < look[0] && t != null && t.isAlive()) d.getLookControl().setLookAt(t, 40.0F, 40.0F);
            else LOOK.remove(d);
        }

        if (now % 20 != 9 || d.isVehicle() || d.isInWater()) return;
        Player owner = d.getOwner() instanceof Player o ? o : null;
        double dx = d.getX(), dy = d.getY() + d.getBbHeight() * 0.6, dz = d.getZ();

        switch (p) {
            case "playful" -> {
                if (d.isOnGround() && !d.isOrderedToSit() && RNG.nextInt(25) == 0) {
                    d.setDeltaMovement(d.getDeltaMovement().add((RNG.nextDouble() - 0.5) * 0.3, 0.45, (RNG.nextDouble() - 0.5) * 0.3));
                    d.playAmbientSound();
                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, dx, dy + 0.5, dz, 6, 0.4, 0.3, 0.4, 0.0);
                }
            }
            case "curious" -> {
                if (!LOOK.containsKey(d) && RNG.nextInt(4) == 0) {
                    Entity best = sl.getEntitiesOfClass(Entity.class, new AABB(d.blockPosition()).inflate(9.0),
                                    x -> x != d && (x instanceof Player || x instanceof ItemEntity))
                            .stream().min(Comparator.comparingDouble(d::distanceToSqr)).orElse(null);
                    if (best != null) {
                        LOOK.put(d, new long[]{now + 60 + RNG.nextInt(60), best.getId()});
                        if (RNG.nextInt(3) == 0) sl.sendParticles(ParticleTypes.NOTE, dx, dy + 0.8, dz, 1, 0.1, 0.1, 0.1, 1.0);
                    }
                }
            }
            case "lazy" -> {
                if (RNG.nextInt(18) == 0) {
                    sl.sendParticles(ParticleTypes.CLOUD, dx, dy + 0.4, dz, 8, 0.3, 0.2, 0.3, 0.02);
                    sl.playSound(null, dx, dy, dz, SoundEvents.PANDA_YAWN, SoundSource.NEUTRAL, 1.0F, 0.6F);
                }
                if (d.tickCount % 200 == 9 && d.getHealth() < d.getMaxHealth() && !d.isOnFire()) d.heal(1.0F);
            }
            case "brave" -> {
                if (RNG.nextInt(8) == 0) {
                    LivingEntity foe = sl.getEntitiesOfClass(LivingEntity.class, new AABB(d.blockPosition()).inflate(16.0),
                            x -> x instanceof Enemy && x.isAlive() && d.hasLineOfSight(x)).stream().findFirst().orElse(null);
                    if (foe != null) {
                        sl.playSound(null, dx, dy, dz, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.NEUTRAL, 0.7F, 1.5F);
                        sl.sendParticles(ParticleTypes.CRIT, dx, dy + 0.4, dz, 8, 0.4, 0.3, 0.4, 0.2);
                        d.getLookControl().setLookAt(foe, 40.0F, 40.0F);
                    }
                }
            }
            case "affectionate" -> {
                if (owner != null) {
                    double dist = d.distanceTo(owner);
                    if (dist > 3.0 && dist < 9.0 && !d.isOrderedToSit() && RNG.nextInt(6) == 0) d.getNavigation().moveTo(owner, 1.1);
                    if (dist <= 3.5 && RNG.nextInt(12) == 0) {
                        sl.sendParticles(ParticleTypes.HEART, dx, dy + 0.7, dz, 4, 0.4, 0.3, 0.4, 0.0);
                        d.getLookControl().setLookAt(owner, 40.0F, 40.0F);
                        if (d.tickCount % 600 < 20 && owner.getHealth() < owner.getMaxHealth()) owner.heal(2.0F);
                    }
                }
            }
            case "grumpy" -> {
                if (RNG.nextInt(14) == 0) {
                    sl.sendParticles(ParticleTypes.LARGE_SMOKE, dx, dy + 0.3, dz, 6, 0.3, 0.2, 0.3, 0.02);
                    sl.playSound(null, dx, dy, dz, SoundEvents.CAT_HISS, SoundSource.NEUTRAL, 0.6F, 0.5F);
                }
            }
            default -> { }
        }
    }
}
