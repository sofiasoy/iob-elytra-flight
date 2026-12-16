package com.iobflight.mixin;

import com.iobflight.AimHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Fire-bolt dragons (Night Fury, Light Fury, Night Light, Triple Stryke ...): aim the player's shot at the crosshair. */
@Mixin(targets = "com.GACMD.isleofberk.entity.base.dragon.ADragonBaseFlyingRideableProjUser")
public abstract class DragonProjAimMixin extends TamableAnimal {
    protected DragonProjAimMixin(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
    }

    @ModifyArgs(method = "m_8119_", remap = false,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lcom/GACMD/isleofberk/entity/base/dragon/ADragonBaseFlyingRideableProjUser;playerFireProjectile(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)V"))
    private void iobflight$aim(Args args) {
        Vec3 dir = args.get(0);
        Vec3 muzzle = args.get(1);
        args.set(0, AimHelper.aim(this, dir, muzzle));
    }
}
