package com.iobflight.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;

/** Isle of Berk's breed goal only looks for partners of its own class; widen it to any IoB dragon (canMate still filters). */
@Mixin(targets = "com.GACMD.isleofberk.entity.AI.breed.DragonBreedGoal")
public abstract class DragonBreedGoalMixin {
    @Inject(method = "<init>(Lcom/GACMD/isleofberk/entity/base/dragon/ADragonBase;DLjava/lang/Class;)V",
            at = @At("RETURN"), remap = false, require = 0)
    private void iobflight$widen(CallbackInfo ci) {
        try {
            Field f = this.getClass().getDeclaredField("partnerClass");
            f.setAccessible(true);
            Class<?> c = (Class<?>) f.get(this);
            while (c != null && !c.getName().equals("com.GACMD.isleofberk.entity.base.dragon.ADragonBase")) c = c.getSuperclass();
            if (c != null) f.set(this, c);
        } catch (Throwable ignored) {
        }
    }
}
