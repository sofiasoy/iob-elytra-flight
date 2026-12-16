package com.iobflight;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Predicate;

/**
 * Crosshair aiming for ridden dragons. Isle of Berk fires from the dragon's throat along the camera direction,
 * which misses the crosshair because the camera sits behind and above the dragon. We find what the rider's
 * crosshair is actually pointing at and aim the shot from the throat to that point instead, with an optional
 * small snap toward hostile mobs near the crosshair.
 */
public class AimHelper {

    /** @param dir original shot direction (unit view vector)  @param muzzle throat position the shot spawns at */
    public static Vec3 aim(TamableAnimal dragon, Vec3 dir, Vec3 muzzle) {
        if (!FlightConfig.aimEnabled() || dir == null || muzzle == null) return dir;
        Entity controller = dragon.getControllingPassenger();
        if (!(controller instanceof Player rider)) return dir;

        Level level = dragon.level;
        double range = FlightConfig.aimRange();
        Vec3 eye = rider.getEyePosition();
        Vec3 look = rider.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(range));

        // what the crosshair is on: solid blocks first, then anything pickable in front of that
        BlockHitResult block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, rider));
        Vec3 point = block.getType() == HitResult.Type.MISS ? end : block.getLocation();

        Predicate<Entity> targetable = x -> x instanceof LivingEntity le && le.isAlive() && x != dragon && x != rider
                && !x.isSpectator() && x.isPickable() && !(x instanceof TamableAnimal t && t.isTame());
        AABB box = rider.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0D);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(rider, eye, point, box, targetable, eye.distanceToSqr(point));
        boolean onTarget = entityHit != null;
        if (onTarget) point = entityHit.getLocation();

        // light assist: nothing under the crosshair, so snap to the hostile closest to the crosshair line
        double assistDeg = FlightConfig.aimAssist();
        if (!onTarget && assistDeg > 0.0D) {
            double minCos = Math.cos(Math.toRadians(assistDeg));
            double bestCos = minCos;
            Vec3 best = null;
            List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class,
                    rider.getBoundingBox().inflate(64.0D), x -> x instanceof Enemy && targetable.test(x));
            for (LivingEntity t : near) {
                Vec3 center = t.getBoundingBox().getCenter();
                Vec3 to = center.subtract(eye);
                double len = to.length();
                if (len < 2.0D || len > range) continue;
                double cos = look.dot(to.scale(1.0D / len));
                if (cos > bestCos && rider.hasLineOfSight(t)) {
                    bestCos = cos;
                    best = center;
                }
            }
            if (best != null) point = best;
        }

        Vec3 d = point.subtract(muzzle);
        if (d.lengthSqr() < 4.0D) return dir;            // too close: keep the original shot
        d = d.normalize();
        return d.dot(dir) < 0.2D ? dir : d;              // never fire backwards or sharply sideways
    }

    private static final java.util.Map<String, java.lang.reflect.Method> METHODS = new java.util.HashMap<>();

    /** Calls dragon.name(Vec3, Vec3) reflectively (the target types are not on our compile classpath). */
    public static void invoke(Object dragon, String name, Vec3 a, Vec3 b) {
        try {
            String key = dragon.getClass().getName() + "#" + name;
            java.lang.reflect.Method m = METHODS.get(key);
            if (m == null) {
                for (Class<?> c = dragon.getClass(); c != null && m == null; c = c.getSuperclass()) {
                    try { m = c.getDeclaredMethod(name, Vec3.class, Vec3.class); } catch (NoSuchMethodException ignored) { }
                }
                if (m == null) return;
                m.setAccessible(true);
                METHODS.put(key, m);
            }
            m.invoke(dragon, a, b);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
