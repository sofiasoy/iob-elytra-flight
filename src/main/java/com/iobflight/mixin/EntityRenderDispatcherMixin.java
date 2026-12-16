package com.iobflight.mixin;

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

/** Draws barrel rolls / loops: rotates the dragon and its rider about the dragon's centre (client only, rider's screen). */
@Mixin(value = EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    private static final ArrayDeque<Boolean> iobflight$pushed = new ArrayDeque<>();

    private static Entity iobflight$dragonOf(Entity e) {
        if (e instanceof ManeuverDuck) return e;
        Entity v = e.getVehicle();
        return v instanceof ManeuverDuck ? v : null;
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
