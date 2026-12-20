package com.iobflight.mixin;

import com.iobflight.DragonDuck;
import com.iobflight.DragonGenes;
import com.iobflight.FlightConfig;
import com.iobflight.ManeuverDuck;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Patches Isle of Berk's ADragonBaseFlyingRideable (1.18.2, v1.2.0).
 *
 * 1) travel(Vec3) [SRG m_7023_]: while a dragon is flying with its owner on board, replace IoB's flight
 *    velocity code with elytra-style momentum physics. No stamina: jump = ascend, IoB's down key = descend.
 * 2) setIsFlying(boolean): IoB drops flight ~6 ticks after you release jump. Veto that while airborne so the
 *    dragon keeps gliding until it has actually been on the ground for a few ticks.
 *
 * All targets use remap=false because the IoB jar is already in SRG names at runtime.
 */
@Mixin(targets = "com.GACMD.isleofberk.entity.base.dragon.ADragonBaseFlyingRideable")
public abstract class DragonFlightMixin extends TamableAnimal implements DragonDuck, ManeuverDuck {

    @Shadow(remap = false) public abstract boolean isFlying();
    @Shadow(remap = false) public abstract boolean isGoingUp();
    @Shadow(remap = false) public abstract boolean isGoingDown();
    @Shadow(remap = false) public abstract void setRotationState(int state);

    private int iobflight$groundTicks;
    // aerobatics (rider's client only): 0 none, 1 barrel roll, 2 loop, 3 tumble turn
    private int iobflight$man, iobflight$manTick, iobflight$manDir, iobflight$manCool;
    private double iobflight$manSpeed;
    private Vec3 iobflight$manV0 = Vec3.ZERO, iobflight$manH = Vec3.ZERO;
    private boolean iobflight$manFlipped;
    private int iobflight$boost, iobflight$boostCool;
    private double iobflight$boostPush = 1.6D;
    private boolean iobflight$boostAlpha;

    protected DragonFlightMixin(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
    }

    /** Species left on IoB's original flight (config: excludedDragons, default gronckle). */
    private boolean iobflight$excluded() {
        ResourceLocation key = ForgeRegistries.ENTITIES.getKey(this.getType());
        return key != null && FlightConfig.isExcluded(key.getPath());
    }

    // ------------------------------------------------------------------ flight physics
    @Inject(method = "m_7023_", at = @At("HEAD"), cancellable = true, remap = false)
    private void iobflight$travel(Vec3 input, CallbackInfo ci) {
        if (!this.isAlive() || !this.isVehicle() || !this.isFlying() || this.isInWater() || this.iobflight$excluded()) return;
        Entity controller = this.getControllingPassenger();
        if (!(controller instanceof Player rider) || !this.isOwnedBy(rider)) return;
        // Only the rider's own client simulates movement; the server just receives the position.
        // Let IoB's original code handle every other copy of the dragon.
        if (!this.isControlledByLocalInstance()) return;

        final float yaw = rider.getYRot();
        final float pitch = rider.getXRot();

        // --- rotation: follow the rider's look direction ---
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;

        if (this.iobflight$manCool > 0) this.iobflight$manCool--;
        if (this.iobflight$boostCool > 0) this.iobflight$boostCool--;
        if (this.iobflight$man != 0) {
            if (this.level.isClientSide) {   // wingtip trails while rolling / looping
                double yr = Math.toRadians(this.getYRot());
                double span = Math.max(1.0D, this.getBbWidth() * 1.3D);
                for (int sd = -1; sd <= 1; sd += 2)
                    this.level.addParticle(net.minecraft.core.particles.ParticleTypes.CLOUD,
                            this.getX() - Math.cos(yr) * span * sd, this.getY() + this.getBbHeight() * 0.55D, this.getZ() - Math.sin(yr) * span * sd, 0.0D, 0.0D, 0.0D);
            }
            this.iobflight$stepManeuver(rider);
            ci.cancel();
            return;
        }

        // banking animation, same thresholds as IoB
        float dYaw = this.yRotO - this.getYRot();
        int bank = 0;
        if (Math.abs(dYaw) > 6.0F) {
            bank = dYaw > 4.0F ? 2 : dYaw > 0.0F ? 1 : dYaw < -4.0F ? -2 : -1;
        }
        this.setRotationState(bank);

        // --- inputs ---
        final float fwd = rider.zza;     // W = +, S = -
        final float strafe = rider.xxa;  // A = +, D = -
        final boolean up = this.isGoingUp();
        final boolean down = this.isGoingDown();
        // W thrusts (or always, if autoCruise); S brakes
        final float thrust = (FlightConfig.autoCruise() && fwd >= 0.0F) ? 1.0F : fwd;

        // --- pose: IoB picks the wing animation from the dragon's own pitch (nose-down degrees):
        //     < 8 = flap, 8..33 = wings-spread glide, >= 33 = dive. Steer that value so the dragon flaps while
        //     you thrust or climb, and holds the spread-wing glide pose when you coast, like an elytra glide.
        float target;
        if (!FlightConfig.glidePose()) {
            target = Mth.clamp(pitch, -90.0F, 90.0F) * 0.5F;
        } else if (thrust > 0.0F || up || pitch < -6.0F) {
            target = Mth.clamp(pitch * 0.5F, -45.0F, 7.0F);                       // flap band
        } else if (pitch >= 60.0F) {
            target = 33.5F + (pitch - 60.0F) * 0.3F;                              // dive band
        } else {
            target = 8.0F + Mth.clamp(pitch, 0.0F, 60.0F) * 0.4F;                 // glide band (8..32)
        }
        this.setXRot(Mth.lerp(0.3F, this.getXRot(), target));
        this.setRot(this.getYRot(), this.getXRot());

        // --- look vector (same formula as vanilla view vector) ---
        final float rad = (float) (Math.PI / 180.0);
        float yawR = -yaw * rad;
        float pitchR = pitch * rad;
        float cy = Mth.cos(yawR), sy = Mth.sin(yawR), cp = Mth.cos(pitchR), sp = Mth.sin(pitchR);
        Vec3 look = new Vec3(sy * cp, -sp, cy * cp);

        Vec3 v = this.getDeltaMovement();
        double lookHor = Math.sqrt(look.x * look.x + look.z * look.z);
        double velHor = Math.sqrt(v.x * v.x + v.z * v.z);

        // --- hover when idle and slow, otherwise normal gravity ---
        boolean idle = FlightConfig.hover() && thrust == 0.0F && !up && !down;
        double speed = v.length();
        double gravity = 0.08D * (idle ? Mth.clamp(speed / 0.3D, 0.0D, 1.0D) : 1.0D);

        // --- vanilla elytra physics ---
        float lift = cp * cp;
        v = v.add(0.0D, gravity * (-1.0D + lift * 0.75D), 0.0D);
        if (v.y < 0.0D && lookHor > 0.0D) {
            double d = v.y * -0.1D * lift;
            v = v.add(look.x * d / lookHor, d, look.z * d / lookHor);
        }
        if (pitch < 0.0F && lookHor > 0.0D) {
            double d = velHor * (-sp) * 0.04D;
            v = v.add(-look.x * d / lookHor, d * 3.2D, -look.z * d / lookHor);
        }
        if (lookHor > 0.0D) {
            v = v.add((look.x / lookHor * velHor - v.x) * 0.1D, 0.0D, (look.z / lookHor * velHor - v.z) * 0.1D);
        }
        v = v.multiply(0.99D, 0.98D, 0.99D);

        // --- dragon controls on top of elytra physics ---
        // Speeds scale with this dragon's own FLYING_SPEED attribute, like Isle of Berk's original
        // (its original cruise speed works out to roughly 10 x flying speed).
        AttributeInstance fa = this.getAttribute(Attributes.FLYING_SPEED);
        double flySpeed = (fa != null ? fa.getValue() : 0.2D) * (this.level.isClientSide ? com.iobflight.ClientState.speedMilli / 1000.0D : com.iobflight.DragonLevels.speedMilli(this) / 1000.0D);
        double cruise = flySpeed * 10.0D * FlightConfig.cruiseMult();
        double max = cruise * FlightConfig.diveCap();
        if (this.iobflight$boost > 0) {
            this.iobflight$boost--;
            cruise *= 1.8D;
            max *= 1.8D;
            v = v.add(look.scale(flySpeed * this.iobflight$boostPush));
            if (this.level.isClientSide) {
                for (int i = 0; i < 2; i++)
                    this.level.addParticle(this.iobflight$boostAlpha ? net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME : net.minecraft.core.particles.ParticleTypes.FIREWORK,
                            this.getX() - look.x * 1.5D + (this.random.nextDouble() - 0.5D), this.getY() + this.getBbHeight() * 0.5D - look.y * 1.5D,
                            this.getZ() - look.z * 1.5D + (this.random.nextDouble() - 0.5D), -look.x * 0.1D, -look.y * 0.1D, -look.z * 0.1D);
            }
        }
        if (thrust > 0.0F && v.dot(look) < cruise) {
            v = v.add(look.scale(flySpeed * 0.6D * FlightConfig.thrustMult() * thrust));   // flap thrust
        } else if (thrust < 0.0F) {
            v = v.scale(1.0D - FlightConfig.brake());                                     // air brake
        }
        if (strafe != 0.0F) {
            v = v.add(Mth.cos(yaw * rad) * strafe * FlightConfig.strafe(), 0.0D,
                      Mth.sin(yaw * rad) * strafe * FlightConfig.strafe());
        }
        if (up && !down && v.y < 0.5D) v = v.add(0.0D, FlightConfig.ascend(), 0.0D);      // ascend any time
        if (down && !up && v.y > -0.8D) v = v.add(0.0D, -FlightConfig.descend(), 0.0D);  // descend any time
        if (idle && speed < 0.3D) v = v.scale(0.92D);                                      // settle into a hover

        if (FlightConfig.flightFeel()) {
            if (thrust > 0.0F && this.iobflight$boost <= 0) {
                // wing-beat: a small rhythmic lift, with a flap sound once per beat
                int beat = this.tickCount % 14;
                if (beat < 5) v = v.add(0.0D, 0.012D * Math.sin(beat * Math.PI / 5.0D), 0.0D);
                if (beat == 0 && this.level.isClientSide) this.playSound(net.minecraft.sounds.SoundEvents.ENDER_DRAGON_FLAP, 0.35F, 1.2F);
            }
            float turn = Math.abs(dYaw);
            if (turn > 6.0F && this.iobflight$boost <= 0 && !up) v = v.scale(1.0D - Math.min(0.012D, turn * 0.0006D));   // hard turns bleed speed
            if (!down && v.y < -0.15D) {   // landing flare: ease the descent just above the ground
                net.minecraft.core.BlockPos bp = this.blockPosition();
                for (int i = 1; i <= 3; i++) {
                    if (!this.level.getBlockState(bp.below(i)).isAir()) { v = new Vec3(v.x * 0.99D, v.y * 0.88D, v.z * 0.99D); break; }
                }
            }
        }
        double s = v.length();
        if (s > max) v = v.scale(max / s);

        this.setDeltaMovement(v);
        this.move(MoverType.SELF, v);
        this.calculateEntityAnimation(this, true);
        ci.cancel();
    }

    // ------------------------------------------------------------------ keep gliding until touchdown
    @Inject(method = "setIsFlying", at = @At("HEAD"), cancellable = true, remap = false)
    private void iobflight$keepAirborne(boolean flying, CallbackInfo ci) {
        if (flying) {
            this.iobflight$groundTicks = 0;
            return;
        }
        if (!this.isFlying() || this.iobflight$excluded()) return;
        Entity controller = this.getControllingPassenger();
        if (!(controller instanceof Player rider) || !this.isOwnedBy(rider)) return;
        if (this.isInWaterOrBubble() || this.isDragonIncapacitated()) return;

        if (this.isOnGround()) {
            // allow landing only after several consecutive grounded ticks, so a short tap of jump still takes off
            if (++this.iobflight$groundTicks >= FlightConfig.landDelay()) return;
        } else {
            this.iobflight$groundTicks = 0;
        }
        ci.cancel();
    }

    // ------------------------------------------------------------------ aerobatics
    @Override
    public boolean iobflight$startManeuver(int kind, int dir) {
        if (!FlightConfig.aeroEnabled() || this.iobflight$man != 0 || this.iobflight$manCool > 0) return false;
        if (!this.isFlying() || this.isInWater() || this.iobflight$excluded() || this.isOnGround()) return false;
        Vec3 v = this.getDeltaMovement();
        double sp = Math.max(v.length(), 0.6D);
        Vec3 dirV = v.length() > 0.1D ? v.normalize() : this.getLookAngle();
        Vec3 h = new Vec3(dirV.x, 0.0D, dirV.z);
        if (h.lengthSqr() < 1.0E-4D) {
            double yr = Math.toRadians(this.getYRot());
            h = new Vec3(-Math.sin(yr), 0.0D, Math.cos(yr));
        }
        this.iobflight$manH = h.normalize();
        this.iobflight$manV0 = dirV.scale(sp);
        this.iobflight$manSpeed = sp;
        this.playSound(net.minecraft.sounds.SoundEvents.PHANTOM_SWOOP, 1.2F, kind == 2 ? 0.7F : 1.1F);
        this.iobflight$man = kind;
        this.iobflight$manDir = dir >= 0 ? 1 : -1;
        this.iobflight$manTick = 0;
        this.iobflight$manFlipped = false;
        return true;
    }

    @Override
    public boolean iobflight$startBoost() {
        if (this.iobflight$boostCool > 0 || !this.isFlying() || this.iobflight$excluded()) return false;
        int lvl = com.iobflight.ClientState.level;
        this.iobflight$boost = 28 + Math.min(20, lvl);                        // longer with level
        this.iobflight$boostPush = 1.6D + Math.min(1.0D, lvl * 0.03D);        // stronger with level
        this.iobflight$boostAlpha = lvl >= FlightConfig.alphaLevel();
        this.iobflight$boostCool = Math.max(60, FlightConfig.boostCooldown() - lvl * 4);   // recharges faster
        this.playSound(net.minecraft.sounds.SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.5F, 0.8F);
        this.playSound(net.minecraft.sounds.SoundEvents.ENDER_DRAGON_GROWL, 0.6F, 1.6F);
        return true;
    }

    @Override public int iobflight$boostCoolLeft() { return this.iobflight$boostCool; }
    @Override public int iobflight$boostCoolMax() { return Math.max(60, FlightConfig.boostCooldown() - com.iobflight.ClientState.level * 4); }

    @Override public boolean iobflight$isManeuvering() { return this.iobflight$man != 0; }

    @Override
    public float iobflight$rollDeg(float pt) {
        float t = this.iobflight$manTick + pt;
        if (this.iobflight$man == 1) return this.iobflight$manDir * 360.0F * Math.min(1.0F, t / 16.0F);
        if (this.iobflight$man == 3 && this.iobflight$manTick >= 18)
            return 180.0F + 180.0F * Math.min(1.0F, (t - 18.0F) / 12.0F);
        return 0.0F;
    }

    @Override
    public float iobflight$loopDeg(float pt) {
        float t = this.iobflight$manTick + pt;
        if (this.iobflight$man == 2) return 360.0F * Math.min(1.0F, t / 30.0F);
        if (this.iobflight$man == 4) return -360.0F * Math.min(1.0F, t / 30.0F);
        if (this.iobflight$man == 3 && this.iobflight$manTick < 18) return 180.0F * Math.min(1.0F, t / 18.0F);
        return 0.0F;
    }

    private void iobflight$stepManeuver(Player rider) {
        final int kind = this.iobflight$man;
        final int t = this.iobflight$manTick;
        final double s = this.iobflight$manSpeed;
        final Vec3 h = this.iobflight$manH;
        Vec3 v;
        int total = kind == 1 ? 16 : 30;
        final boolean back = kind == 4;
        if (kind == 1) {
            v = this.iobflight$manV0;
        } else if (kind == 2 || kind == 4 || t < 18) {
            double phi = (kind == 2 || kind == 4 ? 2.0D * Math.PI * (t + 1) / 30.0D : Math.PI * (t + 1) / 18.0D);
            v = h.scale(Math.cos(phi) * s).add(0.0D, (back ? -1.0D : 1.0D) * Math.sin(phi) * s, 0.0D);
        } else {
            if (!this.iobflight$manFlipped) {
                // top of the half loop: now flying the opposite way. Turn the rider's view around with it.
                this.iobflight$manFlipped = true;
                float ny = rider.getYRot() + 180.0F;
                rider.setYRot(ny);
                rider.yRotO = ny;
                this.setYRot(ny);
                this.yRotO = ny;
                this.yBodyRot = ny;
                this.yHeadRot = ny;
            }
            v = h.scale(-s);
        }
        this.setXRot(Mth.lerp(0.3F, this.getXRot(), 10.0F));
        this.setDeltaMovement(v);
        this.move(MoverType.SELF, v);
        this.calculateEntityAnimation(this, true);
        this.iobflight$manTick++;
        if (this.iobflight$manTick >= total || this.horizontalCollision || (t > 3 && this.isOnGround())) {
            this.iobflight$man = 0;
            this.iobflight$manCool = FlightConfig.maneuverCooldown();
            this.setDeltaMovement(kind == 3 && this.iobflight$manFlipped ? h.scale(-s) : (kind == 1 ? this.iobflight$manV0 : h.scale(s)));
        }
    }
}
