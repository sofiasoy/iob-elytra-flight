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
        String line = DragonVariants.group(d);
        if (!line.isEmpty()) linePerks(d, line);
        String id = key.getPath();
        boolean water = FlightConfig.waterDragon(id) || line.equals("waverender"), fire = FlightConfig.fireDragon(id) || line.equals("seethinghowl");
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

    private static void eff(net.minecraft.world.entity.LivingEntity e, net.minecraft.world.effect.MobEffect m, int amp) {
        e.addEffect(new MobEffectInstance(m, 260, amp, true, false, false));
    }

    /** passives of the HybridsPlus lines (the dragon, plus the rider where it makes sense) */
    private static void linePerks(TamableAnimal d, String line) {
        Player rider = null;
        for (Entity p : d.getPassengers()) if (p instanceof Player pl) rider = pl;
        switch (line) {
            case "divinestepper" -> { eff(d, MobEffects.REGENERATION, 0); if (rider != null) eff(rider, MobEffects.REGENERATION, 0); }
            case "voidwalker" -> { d.removeEffect(MobEffects.WITHER); if (rider != null) eff(rider, MobEffects.SLOW_FALLING, 0); }
            case "stalkingbloom" -> { eff(d, MobEffects.REGENERATION, 0); if (rider != null) eff(rider, MobEffects.SATURATION, 0); }
            case "waverender" -> { if (d.isInWater()) eff(d, MobEffects.DOLPHINS_GRACE, 1); if (rider != null && rider.isInWater()) eff(rider, MobEffects.DOLPHINS_GRACE, 0); }
            case "shadowsnatcher" -> { if (rider != null) rider.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, true, false, false)); }
            case "shatteredspark" -> { if (rider != null) eff(rider, MobEffects.MOVEMENT_SPEED, 0); }
            case "galechaser" -> { if (rider != null) eff(rider, MobEffects.SLOW_FALLING, 0); }
            default -> { }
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
