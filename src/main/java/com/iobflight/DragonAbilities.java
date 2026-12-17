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

        if (id.contains("skrill")) {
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
}
