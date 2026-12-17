package com.iobflight;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Comparator;
import java.util.List;

/** One species ability per dragon (unlocked by level, shared cooldown). */
public final class DragonAbilities {
    private DragonAbilities() {}

    private static List<LivingEntity> hostiles(ServerLevel sl, Vec3 c, double r, TamableAnimal self) {
        return sl.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r),
                x -> x instanceof Enemy && x != self && x.isAlive());
    }

    private static void hit(TamableAnimal d, LivingEntity t, float base) {
        t.hurt(DamageSource.mobAttack(d), base);
    }

    /** @return true if the ability fired (so the cooldown starts) */
    public static boolean use(ServerPlayer p, TamableAnimal d) {
        if (!(d.level instanceof ServerLevel sl)) return false;
        ResourceLocation key = ForgeRegistries.ENTITIES.getKey(d.getType());
        String id = key == null ? "" : key.getPath();
        Vec3 look = p.getLookAngle();
        Vec3 pos = d.position().add(0.0, d.getBbHeight() * 0.6, 0.0);
        String name;
        boolean ok;
        String line = DragonVariants.group(d);

        if (!line.isEmpty()) {
            name = DragonVariants.abilityName(line);
            ok = hybrid(sl, p, d, line, pos, look);
        } else if (id.contains("skrill")) {
            name = "Lightning Strike";
            List<LivingEntity> foes = hostiles(sl, pos, 22.0, d);
            foes.sort(Comparator.comparingDouble(d::distanceToSqr));
            ok = !foes.isEmpty();
            for (int i = 0; i < Math.min(3, foes.size()); i++) {
                LivingEntity t = foes.get(i);
                LightningBolt b = EntityType.LIGHTNING_BOLT.create(sl);
                if (b != null) {
                    b.moveTo(t.getX(), t.getY(), t.getZ());
                    b.setVisualOnly(true);
                    sl.addFreshEntity(b);
                }
                hit(d, t, 10.0F);
            }
        } else if (id.contains("night_light") || id.contains("fury")) {
            name = "Plasma Blast";
            Vec3 end = pos.add(look.scale(30.0));
            HitResult hr = sl.clip(new ClipContext(pos, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, d));
            Vec3 at = hr.getLocation();
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 60, 1.5, 1.0, 1.5, 0.1);
            sl.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 4, 1.0, 0.5, 1.0, 0.0);
            sl.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 1.5F, 1.3F);
            for (int i = 1; i < 10; i++) {
                Vec3 q = pos.add(look.scale(i * 3.0));
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, q.x, q.y, q.z, 2, 0.1, 0.1, 0.1, 0.0);
            }
            List<LivingEntity> foes = hostiles(sl, at, 4.5, d);
            ok = true;
            for (LivingEntity t : foes) hit(d, t, 12.0F);
        } else if (id.contains("nadder")) {
            name = "Spine Volley";
            ok = true;
            for (int i = -3; i <= 3; i++) {
                Arrow a = new Arrow(sl, p);
                a.setPos(pos.x, pos.y, pos.z);
                a.shoot(look.x + i * 0.08, look.y + 0.02, look.z - i * 0.08 * look.x, 2.6F, 1.0F);
                a.setBaseDamage(3.0D);
                a.pickup = AbstractArrow.Pickup.DISALLOWED;
                sl.addFreshEntity(a);
            }
            sl.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.NEUTRAL, 1.5F, 0.7F);
        } else if (id.contains("zippleback")) {
            name = "Gas Cloud";
            Vec3 at = pos.add(look.scale(6.0));
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 80, 2.0, 1.0, 2.0, 0.02);
            List<LivingEntity> foes = hostiles(sl, at, 5.0, d);
            ok = true;
            for (LivingEntity t : foes) {
                t.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1));
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 1));
                hit(d, t, 3.0F);
            }
        } else if (id.contains("nightmare")) {
            name = "Inferno";
            sl.sendParticles(ParticleTypes.FLAME, d.getX(), d.getY() + 1.0, d.getZ(), 120, 3.0, 1.0, 3.0, 0.05);
            List<LivingEntity> foes = hostiles(sl, d.position(), 7.0, d);
            ok = true;
            for (LivingEntity t : foes) { t.setSecondsOnFire(8); hit(d, t, 6.0F); }
            sl.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.NEUTRAL, 2.0F, 0.6F);
        } else {
            name = "Thunderous Roar";
            sl.sendParticles(ParticleTypes.CLOUD, d.getX(), d.getY() + 1.0, d.getZ(), 80, 4.0, 0.6, 4.0, 0.05);
            List<LivingEntity> foes = hostiles(sl, d.position(), 10.0, d);
            ok = true;
            for (LivingEntity t : foes) {
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2));
                t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
                Vec3 away = t.position().subtract(d.position()).normalize().scale(0.9);
                t.push(away.x, 0.4, away.z);
            }
            sl.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.NEUTRAL, 1.8F, 1.0F);
        }
        if (ok) p.displayClientMessage(new net.minecraft.network.chat.TextComponent(d.getName().getString() + " used " + name + "!")
                .withStyle(net.minecraft.ChatFormatting.GOLD), true);
        else p.displayClientMessage(new net.minecraft.network.chat.TextComponent("No targets in range."), true);
        return ok;
    }

    private static boolean hybrid(ServerLevel sl, ServerPlayer p, TamableAnimal d, String line, Vec3 pos, Vec3 look) {
        double cx = d.getX(), cy = d.getY() + d.getBbHeight() * 0.6, cz = d.getZ();
        switch (line) {
            case "waverender" -> {            // Tidal Surge: splash wave that shoves and slows
                sl.sendParticles(ParticleTypes.SPLASH, cx, cy, cz, 150, 4.0, 1.0, 4.0, 0.3);
                sl.sendParticles(ParticleTypes.BUBBLE_POP, cx, cy, cz, 60, 4.0, 1.0, 4.0, 0.1);
                for (LivingEntity t : hostiles(sl, d.position(), 9.0, d)) {
                    Vec3 away = t.position().subtract(d.position()).normalize().scale(1.4);
                    t.push(away.x, 0.5, away.z);
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
                    hit(d, t, 6.0F);
                }
                sl.playSound(null, cx, cy, cz, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.NEUTRAL, 2.0F, 0.8F);
            }
            case "galechaser" -> {            // Cyclone: lifts and spins enemies
                for (int r = 1; r <= 4; r++)
                    for (int i = 0; i < 14; i++) {
                        double a = i * Math.PI / 7.0 + r;
                        sl.sendParticles(ParticleTypes.CLOUD, cx + Math.cos(a) * r, cy + r * 0.5, cz + Math.sin(a) * r, 0, -Math.sin(a) * 0.3, 0.15, Math.cos(a) * 0.3, 1.0);
                    }
                for (LivingEntity t : hostiles(sl, d.position(), 8.0, d)) {
                    t.push(0.0, 1.1, 0.0);
                    t.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 40, 0));
                    hit(d, t, 4.0F);
                }
                sl.playSound(null, cx, cy, cz, SoundEvents.ELYTRA_FLYING, SoundSource.NEUTRAL, 2.0F, 0.6F);
            }
            case "shatteredspark" -> {        // Spark Barrage: chain of lightning
                List<LivingEntity> foes = hostiles(sl, d.position(), 22.0, d);
                foes.sort(Comparator.comparingDouble(d::distanceToSqr));
                if (foes.isEmpty()) return false;
                for (int i = 0; i < Math.min(4, foes.size()); i++) {
                    LivingEntity t = foes.get(i);
                    LightningBolt b = EntityType.LIGHTNING_BOLT.create(sl);
                    if (b != null) { b.moveTo(t.getX(), t.getY(), t.getZ()); b.setVisualOnly(true); sl.addFreshEntity(b); }
                    hit(d, t, 9.0F);
                }
            }
            case "seethinghowl" -> {          // Seething Howl: soul-fire shockwave
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, cx, cy, cz, 140, 4.0, 1.0, 4.0, 0.08);
                for (LivingEntity t : hostiles(sl, d.position(), 9.0, d)) {
                    t.setSecondsOnFire(6);
                    t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1));
                    hit(d, t, 5.0F);
                }
                sl.playSound(null, cx, cy, cz, SoundEvents.WOLF_HOWL, SoundSource.NEUTRAL, 2.5F, 0.5F);
                sl.playSound(null, cx, cy, cz, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.NEUTRAL, 1.2F, 1.4F);
            }
            case "shadowsnatcher" -> {        // Shadow Snatch: blind, wither and drag enemies in
                sl.sendParticles(ParticleTypes.SQUID_INK, cx, cy, cz, 80, 4.0, 1.0, 4.0, 0.05);
                for (LivingEntity t : hostiles(sl, d.position(), 13.0, d)) {
                    Vec3 in = d.position().subtract(t.position()).normalize().scale(0.9);
                    t.push(in.x, 0.2, in.z);
                    t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
                    t.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1));
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                }
                sl.playSound(null, cx, cy, cz, SoundEvents.WITHER_SPAWN, SoundSource.NEUTRAL, 0.6F, 1.6F);
            }
            case "divinestepper" -> {         // Divine Healing: heals the dragon, the rider and nearby tamed allies
                sl.sendParticles(ParticleTypes.HEART, cx, cy + 0.5, cz, 25, 3.0, 1.0, 3.0, 0.02);
                sl.sendParticles(ParticleTypes.END_ROD, cx, cy + 0.5, cz, 60, 3.0, 1.0, 3.0, 0.05);
                d.heal(10.0F);
                p.heal(8.0F);
                for (LivingEntity t : sl.getEntitiesOfClass(LivingEntity.class, new AABB(d.blockPosition()).inflate(8.0),
                        x -> x != d && x != p && x.isAlive() && ((x instanceof TamableAnimal ta && ta.isTame()) || x instanceof net.minecraft.world.entity.player.Player)))
                    t.heal(8.0F);
                sl.playSound(null, cx, cy, cz, SoundEvents.BEACON_POWER_SELECT, SoundSource.NEUTRAL, 1.5F, 1.4F);
            }
            case "voidwalker" -> {            // Void Pulse: pulls enemies in and lifts them into the void
                sl.sendParticles(ParticleTypes.PORTAL, cx, cy, cz, 200, 4.0, 1.5, 4.0, 1.0);
                sl.sendParticles(ParticleTypes.REVERSE_PORTAL, cx, cy, cz, 60, 3.0, 1.0, 3.0, 0.1);
                for (LivingEntity t : hostiles(sl, d.position(), 14.0, d)) {
                    Vec3 in = d.position().subtract(t.position()).normalize().scale(1.1);
                    t.push(in.x, 0.3, in.z);
                    t.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 50, 0));
                    t.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
                    hit(d, t, 4.0F);
                }
                sl.playSound(null, cx, cy, cz, SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1.8F, 0.5F);
            }
            case "stalkingbloom" -> {         // Bloom Burst: grows crops, entangles enemies, heals the dragon
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, cx, cy, cz, 60, 4.0, 1.0, 4.0, 0.0);
                java.util.Random rnd = new java.util.Random();
                for (int i = 0; i < 14; i++) {
                    net.minecraft.core.BlockPos bp = d.blockPosition().offset(rnd.nextInt(9) - 4, rnd.nextInt(3) - 2, rnd.nextInt(9) - 4);
                    net.minecraft.world.item.BoneMealItem.applyBonemeal(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE_MEAL), sl, bp);
                }
                d.heal(6.0F);
                for (LivingEntity t : hostiles(sl, d.position(), 9.0, d)) {
                    t.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 3));
                    hit(d, t, 3.0F);
                }
                sl.playSound(null, cx, cy, cz, SoundEvents.BONE_MEAL_USE, SoundSource.NEUTRAL, 2.0F, 0.8F);
            }
            default -> { return false; }
        }
        return true;
    }
}
