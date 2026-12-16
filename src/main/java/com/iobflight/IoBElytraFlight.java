package com.iobflight;

import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("iobelytraflight")
public class IoBElytraFlight {
    public IoBElytraFlight() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, FlightConfig.SPEC, "iobelytraflight.toml");
        ModItems.ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        Net.init();
    }
}
