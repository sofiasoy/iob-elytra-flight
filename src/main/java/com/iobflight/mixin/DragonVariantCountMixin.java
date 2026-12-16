package com.iobflight.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds 4 generated recolour variants on top of each species' own variant count (so they get rolled on spawn/hatch). */
@Mixin(targets = {
        "com.GACMD.isleofberk.entity.dragons.deadlynadder.DeadlyNadder",
        "com.GACMD.isleofberk.entity.dragons.lightfury.LightFury",
        "com.GACMD.isleofberk.entity.dragons.montrous_nightmare.MonstrousNightmare",
        "com.GACMD.isleofberk.entity.dragons.nightfury.NightFury",
        "com.GACMD.isleofberk.entity.dragons.nightlight.NightLight",
        "com.GACMD.isleofberk.entity.dragons.skrill.Skrill",
        "com.GACMD.isleofberk.entity.dragons.speedstinger.SpeedStinger",
        "com.GACMD.isleofberk.entity.dragons.stinger.Stinger",
        "com.GACMD.isleofberk.entity.dragons.terrible_terror.TerribleTerror",
        "com.GACMD.isleofberk.entity.dragons.triple_stryke.TripleStryke",
        "com.GACMD.isleofberk.entity.dragons.zippleback.ZippleBack",
        "com.GACMD.isleofberk.entity.dragons.gronckle.Gronckle"
})
public abstract class DragonVariantCountMixin {
    public static final int EXTRA = 4;

    @Inject(method = "getMaxAmountOfVariants", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void iobflight$moreVariants(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(cir.getReturnValueI() + EXTRA);
    }
}
