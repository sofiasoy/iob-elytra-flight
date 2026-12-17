package com.iobflight;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Species perks (water breathing, fire resistance) and slow falling after dismounting. */
@Mod.EventBusSubscriber(modid = "iobelytraflight")
public class DragonPerks {

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingUpdateEvent e) {
        if (!(e.getEntityLiving() instanceof TamableAnimal d) || d.level.isClientSide) return;
        if (d.tickCount % 20 != 3 || !DragonLevels.isDragon(d)) return;
        ResourceLocation key = ForgeRegistries.ENTITIES.getKey(d.getType());
        if (key == null) return;
        String id = key.getPath();
        boolean water = FlightConfig.waterDragon(id), fire = FlightConfig.fireDragon(id);
        if (DragonGenes.hasTrait(d, "emberheart")) fire = true;
        if (!water && !fire) return;
        if (water) {
            d.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 260, 0, true, false, false));
            d.setAirSupply(d.getMaxAirSupply());
        }
        if (fire) d.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 260, 0, true, false, false));
        for (Entity p : d.getPassengers()) {
            if (!(p instanceof Player pl)) continue;
            if (water) {
                pl.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 260, 0, true, false, true));
                pl.setAirSupply(pl.getMaxAirSupply());
            }
            if (fire) pl.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 260, 0, true, false, true));
        }
    }

    @SubscribeEvent
    public static void onDismount(EntityMountEvent e) {
        if (e.getWorldObj().isClientSide || e.isMounting()) return;
        if (!(e.getEntityMounting() instanceof Player p) || !DragonLevels.isDragon(e.getEntityBeingMounted())) return;
        int sec = FlightConfig.slowFallSeconds();
        if (sec > 0) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, sec * 20, 0, true, false, true));
    }
}
