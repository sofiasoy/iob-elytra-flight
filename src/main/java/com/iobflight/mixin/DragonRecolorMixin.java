package com.iobflight.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

/**
 * Generated recolour variants. Variant ids >= (original max) fall through to the species' default texture in
 * Isle of Berk's models; here we swap that for the matching hue-shifted copy shipped in this mod.
 * Targets the models' generic bridge method getTextureLocation(ADragonBase), which GeckoLib calls.
 */
@Mixin(targets = {
        "com.GACMD.isleofberk.entity.dragons.deadlynadder.DeadlyNadderModel",
        "com.GACMD.isleofberk.entity.dragons.lightfury.LightFuryModel",
        "com.GACMD.isleofberk.entity.dragons.montrous_nightmare.MonstrousNightmareModel",
        "com.GACMD.isleofberk.entity.dragons.nightfury.NightFuryModel",
        "com.GACMD.isleofberk.entity.dragons.nightlight.NightLightModel",
        "com.GACMD.isleofberk.entity.dragons.skrill.SkrillModel",
        "com.GACMD.isleofberk.entity.dragons.speedstinger.SpeedStingerModel",
        "com.GACMD.isleofberk.entity.dragons.stinger.StingerModel",
        "com.GACMD.isleofberk.entity.dragons.terrible_terror.TerribleTerrorModel",
        "com.GACMD.isleofberk.entity.dragons.triple_stryke.TripleStrykeModel",
        "com.GACMD.isleofberk.entity.dragons.zippleback.ZippleBackModel",
        "com.GACMD.isleofberk.entity.dragons.gronckle.GronckleModel",
        "com.GACMD.isleofberk.entity.dragons.speedstingerleader.SpeedStingerLeaderModel"
})
public abstract class DragonRecolorMixin {
    private static final Map<ResourceLocation, Boolean> iobflight$exists = new HashMap<>();

    @Inject(method = "getTextureLocation(Lcom/GACMD/isleofberk/entity/base/dragon/ADragonBase;)Lnet/minecraft/resources/ResourceLocation;",
            at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void iobflight$recolor(@Coerce Object dragon, CallbackInfoReturnable<ResourceLocation> cir) {
        try {
            int variant = (int) dragon.getClass().getMethod("getDragonVariant").invoke(dragon);
            int max = (int) dragon.getClass().getMethod("getMaxAmountOfVariants").invoke(dragon);
            int k = variant - (max - com.iobflight.VariantInfo.EXTRA);
            if (variant == 101 || k < 0 || k >= com.iobflight.VariantInfo.EXTRA) return;
            ResourceLocation base = cir.getReturnValue();
            String path = base.getPath();
            if (!path.startsWith("textures/dragons/") || !path.endsWith(".png")) return;
            ResourceLocation alt = new ResourceLocation("iobelytraflight", path.substring(0, path.length() - 4) + "_r" + k + ".png");
            Boolean ok = iobflight$exists.get(alt);
            if (ok == null) {
                ok = Minecraft.getInstance().getResourceManager().hasResource(alt);
                iobflight$exists.put(alt, ok);
            }
            if (ok) cir.setReturnValue(alt);
        } catch (Throwable ignored) {
        }
    }
}
