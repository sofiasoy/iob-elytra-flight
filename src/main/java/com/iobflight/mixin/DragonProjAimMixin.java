package com.iobflight.mixin;

import com.iobflight.AimHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Fire-bolt dragons (Night Fury, Light Fury, Night Light, Triple Stryke ...): aim the player's shot at the crosshair. */
@Mixin(targets = "com.GACMD.isleofberk.entity.base.dragon.ADragonBaseFlyingRideableProjUser")
public abstract class DragonProjAimMixin extends TamableAnimal {
    protected DragonProjAimMixin(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
    }

    @Redirect(method = "m_8119_", remap = false,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lcom/GACMD/isleofberk/entity/base/dragon/ADragonBaseFlyingRideableProjUser;playerFireProjectile(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)V"))
    private void iobflight$aim(@Coerce Object self, Vec3 dir, Vec3 muzzle) {
        AimHelper.invoke(self, "playerFireProjectile", AimHelper.aim(this, dir, muzzle), muzzle);
    }
}
