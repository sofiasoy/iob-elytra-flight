package com.iobflight;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Random;

/**
 * Client-side visuals for fast Isle of Berk dragons:
 *  - water: ripple/wake lines (the fishing-bobber wake particle), spray and a pulse ring when skimming the surface
 *  - air: white streaks off the wingtips at high speed
 * Purely cosmetic and local to each player's game; nothing is sent over the network.
 */
@Mod.EventBusSubscriber(modid = "iobelytraflight", value = Dist.CLIENT)
public class ClientEffects {
    private static final Random RAND = new Random();
    private static final double RANGE_SQ = 64.0D * 64.0D;
    private static final double WATER_REACH = 5.0D;   // blocks above the surface where effects start

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer me = mc.player;
        if (level == null || me == null || mc.isPaused()) return;
        boolean water = FlightConfig.waterEffects();
        boolean wind = FlightConfig.windLines();
        if (!water && !wind) return;

        for (Entity en : level.entitiesForRendering()) {
            if (!(en instanceof TamableAnimal d) || en.distanceToSqr(me) > RANGE_SQ || !DragonLevels.isIoB(en)) continue;
            if (d.isOnGround() || d.isInWater()) continue;

            double dx = d.getX() - d.xo, dy = d.getY() - d.yo, dz = d.getZ() - d.zo;
            double speed = Math.sqrt(dx * dx + dy * dy + dz * dz);          // blocks per tick
            if (speed < 0.35D) continue;

            // right-hand vector of the dragon, and a rough wingspan
            double yaw = d.getYRot() * (Math.PI / 180.0);
            double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
            double half = Math.max(0.8D, d.getBbWidth() * 1.2D);
            int steps = Mth.clamp((int) Math.ceil(speed / 0.7D), 1, 4);      // fill the gap so the lines are continuous

            if (water) waterEffects(level, d, dx, dy, dz, speed, rx, rz, half, steps);
            if (wind && speed > 1.1D) {
                for (int i = 0; i < steps; i++) {
                    double t = (i + 1.0D) / steps;
                    double cx = d.xo + dx * t, cy = d.yo + dy * t + d.getBbHeight() * 0.45D, cz = d.zo + dz * t;
                    for (int side = -1; side <= 1; side += 2) {
                        level.addParticle(ParticleTypes.CLOUD, cx + rx * half * side, cy, cz + rz * half * side,
                                -dx * 0.02D, 0.0D, -dz * 0.02D);
                    }
                }
            }
        }
    }

    private static void waterEffects(ClientLevel level, TamableAnimal d, double dx, double dy, double dz,
                                     double speed, double rx, double rz, double half, int steps) {
        double surface = Double.NaN;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int top = Mth.floor(d.getY());
        for (int y = top; y >= top - (int) WATER_REACH - 1; y--) {
            p.set(Mth.floor(d.getX()), y, Mth.floor(d.getZ()));
            FluidState fs = level.getFluidState(p);
            if (fs.is(FluidTags.WATER)) {
                surface = y + fs.getHeight(level, p);
                break;
            }
            if (!level.getBlockState(p).isAir()) return;   // something solid is in the way, not open water
        }
        if (Double.isNaN(surface)) return;
        double height = d.getY() - surface;
        if (height > WATER_REACH || height < -0.5D) return;
        double closeness = 1.0D - Mth.clamp(height / WATER_REACH, 0.0D, 1.0D);   // 1 = skimming, 0 = far

        for (int i = 0; i < steps; i++) {
            double t = (i + 1.0D) / steps;
            double cx = d.xo + dx * t, cz = d.zo + dz * t;
            double y = surface + 0.02D;
            // wake lines under both wingtips and the centre line
            for (int side = -1; side <= 1; side++) {
                if (RAND.nextDouble() > 0.35D + closeness * 0.65D) continue;
                level.addParticle(ParticleTypes.FISHING, cx + rx * half * side, y, cz + rz * half * side, 0.0D, 0.0D, 0.0D);
            }
            // spray off the wingtips when low
            if (height < 2.5D) {
                for (int side = -1; side <= 1; side += 2) {
                    level.addParticle(ParticleTypes.SPLASH, cx + rx * half * side, y + 0.05D, cz + rz * half * side,
                            -dx * 0.08D + (RAND.nextDouble() - 0.5D) * 0.1D, 0.12D + RAND.nextDouble() * 0.12D,
                            -dz * 0.08D + (RAND.nextDouble() - 0.5D) * 0.1D);
                }
            }
        }
        // expanding ring of ripples directly below, when skimming
        if (height < 2.5D && d.tickCount % 3 == 0) {
            double r = 1.2D + closeness;
            for (int k = 0; k < 8; k++) {
                double a = k * (Math.PI / 4.0D);
                level.addParticle(ParticleTypes.FISHING, d.getX() + Math.cos(a) * r, surface + 0.02D, d.getZ() + Math.sin(a) * r,
                        0.0D, 0.0D, 0.0D);
            }
        }
    }
}
