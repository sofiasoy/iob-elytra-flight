package com.iobflight.mixin;

import com.iobflight.DragonLevels;
import com.iobflight.FlightConfig;
import com.iobflight.ManeuverDuck;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;

/** Draws barrel rolls / loops: rotates the dragon and its rider about the dragon's centre (client only, rider's screen). */
@Mixin(value = EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    private static final ArrayDeque<Boolean> iobflight$pushed = new ArrayDeque<>();

    private static final Map<Entity, float[]> iobflight$bank = new WeakHashMap<>();

    private static Entity iobflight$dragonOf(Entity e) {
        if (e instanceof ManeuverDuck) return e;
        Entity v = e.getVehicle();
        return v instanceof ManeuverDuck ? v : null;
    }

    /** Banking into turns, hover bob and idle breathing. Purely visual, every viewer sees it. */
    private static boolean iobflight$lively(Entity entity, double x, double y, double z, float pt, PoseStack ps) {
        Entity dragon = entity;
        if (!(dragon instanceof ManeuverDuck) && entity.getVehicle() instanceof ManeuverDuck) dragon = entity.getVehicle();
        else if (entity.isPassenger()) return false;
        if (!(dragon instanceof net.minecraft.world.entity.LivingEntity) || !DragonLevels.isIoB(dragon)) return false;
        if (dragon.isInWater()) return false;
        boolean self = dragon == entity;
        float time = dragon.tickCount + pt;
        boolean air = dragon instanceof ManeuverDuck && !dragon.isOnGround();
        Vec3 mv = dragon.getDeltaMovement();
        double hs = Math.sqrt(mv.x * mv.x + mv.z * mv.z);
        float[] st = iobflight$bank.computeIfAbsent(dragon, k -> new float[]{0F, -1F});
        if (self || st[1] != time) { // advance smoothing once per dragon per frame
            float target = 0F;
            if (air && hs > 0.12D) {
                float yawRate = Mth.wrapDegrees(dragon.getYRot() - dragon.yRotO);
                target = Mth.clamp(yawRate * 1.6F, -28F, 28F);
            }
            if (self) st[0] += (target - st[0]) * 0.12F;
        }
        double bob = 0D;
        float breathe = 1F;
        if (air) {
            double amp = hs < 0.08D ? 0.07D : 0.025D;
            double rate = hs < 0.08D ? 0.16D : 0.11D;
            bob = Math.sin(time * rate) * amp;
        } else if (self && !dragon.isVehicle()) {
            breathe = 1F + 0.012F * (float) Math.sin(time * 0.12D);
        }
        float bank = st[0];
        if (Math.abs(bank) < 0.3F && bob == 0D && breathe == 1F) return false;
        // pivot = dragon centre in this entity's camera-relative space
        Vec3 dp = dragon.getPosition(pt), ep = entity.getPosition(pt);
        double px = x + (dp.x - ep.x), py = y + (dp.y - ep.y), pz = z + (dp.z - ep.z);
        ps.pushPose();
        ps.translate(0D, bob, 0D);
        ps.translate(px, py + dragon.getBbHeight() * 0.5D, pz);
        if (Math.abs(bank) >= 0.3F) {
            double yr = Math.toRadians(Mth.rotLerp(pt, dragon.yRotO, dragon.getYRot()));
            ps.mulPose(new Quaternion(new Vector3f((float) -Math.sin(yr), 0F, (float) Math.cos(yr)), bank, true));
        }
        if (breathe != 1F) ps.scale(1F, breathe, 1F);
        ps.translate(-px, -(py + dragon.getBbHeight() * 0.5D), -pz);
        return true;
    }

    @Inject(method = "m_114384_", at = @At("HEAD"), remap = false, require = 0)
    private void iobflight$pre(Entity entity, double x, double y, double z, float yaw, float pt,
                               PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) {
        boolean did = false;
        try {
            Entity dragon = iobflight$dragonOf(entity);
            if (dragon != null) {
                ManeuverDuck d = (ManeuverDuck) dragon;
                float roll = d.iobflight$rollDeg(pt);
                float loop = d.iobflight$loopDeg(pt);
                if (d.iobflight$isManeuvering() && (roll != 0.0F || loop != 0.0F)) {
                    if (FlightConfig.loopFlip()) loop = -loop;
                    float yawD = Mth.rotLerp(pt, dragon.yRotO, dragon.getYRot());
                    float pitchD = Mth.lerp(pt, dragon.xRotO, dragon.getXRot());
                    double yr = Math.toRadians(yawD), pr = Math.toRadians(pitchD);
                    Vector3f fwd = new Vector3f((float) (-Math.sin(yr) * Math.cos(pr)), (float) -Math.sin(pr), (float) (Math.cos(yr) * Math.cos(pr)));
                    Vector3f right = new Vector3f((float) -Math.cos(yr), 0.0F, (float) -Math.sin(yr));
                    // pivot = dragon centre, in camera-relative space
                    Vec3 dp = dragon.getPosition(pt), ep = entity.getPosition(pt);
                    double px = x + (dp.x - ep.x), py = y + (dp.y - ep.y) + dragon.getBbHeight() * 0.5D, pz = z + (dp.z - ep.z);
                    ps.pushPose();
                    ps.translate(px, py, pz);
                    if (roll != 0.0F) ps.mulPose(new Quaternion(fwd, roll, true));
                    if (loop != 0.0F) ps.mulPose(new Quaternion(right, loop, true));
                    ps.translate(-px, -py, -pz);
                    did = true;
                }
            }
            if (!did && FlightConfig.bodyMotion()) did = iobflight$lively(entity, x, y, z, pt, ps);
        } catch (Throwable t) {
            did = false;
        }
        iobflight$pushed.push(did);
    }

    @Inject(method = "m_114384_", at = @At("RETURN"), remap = false, require = 0)
    private void iobflight$post(Entity entity, double x, double y, double z, float yaw, float pt,
                                PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) {
        if (!iobflight$pushed.isEmpty() && iobflight$pushed.pop()) ps.popPose();
    }
}
