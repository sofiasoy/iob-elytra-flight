package com.iobflight.mixin;

import com.iobflight.HybridBreeding;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets configured hybrid pairs accept each other (vanilla only allows the exact same class). */
@Mixin(targets = "net.minecraft.world.entity.animal.Animal")
public abstract class AnimalCanMateMixin {
    @Inject(method = "m_7848_", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void iobflight$hybridMate(Animal other, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && HybridBreeding.canHybridise((Animal) (Object) this, other)) cir.setReturnValue(true);
    }
}
