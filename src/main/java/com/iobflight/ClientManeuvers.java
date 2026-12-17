package com.iobflight;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.ClientRegistry;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public class ClientManeuvers {
    static final KeyMapping ROLL = new KeyMapping("key.iobelytraflight.roll", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM.getOrCreate(InputConstants.KEY_Z), "key.categories.iobelytraflight");
    static final KeyMapping LOOP = new KeyMapping("key.iobelytraflight.loop", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM.getOrCreate(InputConstants.KEY_V), "key.categories.iobelytraflight");
    static final KeyMapping TUMBLE = new KeyMapping("key.iobelytraflight.tumble", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM.getOrCreate(InputConstants.KEY_B), "key.categories.iobelytraflight");

    static final KeyMapping BOOST = new KeyMapping("key.iobelytraflight.boost", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM.getOrCreate(InputConstants.KEY_C), "key.categories.iobelytraflight");
    static final KeyMapping LEDGER = new KeyMapping("key.iobelytraflight.ledger", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM.getOrCreate(InputConstants.KEY_J), "key.categories.iobelytraflight");
    static final KeyMapping ABILITY = new KeyMapping("key.iobelytraflight.ability", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM.getOrCreate(InputConstants.KEY_H), "key.categories.iobelytraflight");
    static final KeyMapping WHEEL = new KeyMapping("key.iobelytraflight.wheel", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM.getOrCreate(InputConstants.KEY_G), "key.categories.iobelytraflight");

    @Mod.EventBusSubscriber(modid = "iobelytraflight", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ModBus {
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent e) {
            ClientRegistry.registerKeyBinding(ROLL);
            ClientRegistry.registerKeyBinding(LOOP);
            ClientRegistry.registerKeyBinding(TUMBLE);
            ClientRegistry.registerKeyBinding(WHEEL);
            ClientRegistry.registerKeyBinding(BOOST);
            ClientRegistry.registerKeyBinding(LEDGER);
            ClientRegistry.registerKeyBinding(ABILITY);
        }
    }

    @Mod.EventBusSubscriber(modid = "iobelytraflight", value = Dist.CLIENT)
    public static class ForgeBus {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) return;
            if (WHEEL.consumeClick() && FlightConfig.aeroEnabled()) {
                LocalPlayer wp = Minecraft.getInstance().player;
                if (wp != null && wp.getVehicle() instanceof ManeuverDuck && Minecraft.getInstance().screen == null)
                    Minecraft.getInstance().setScreen(new TrickWheelScreen());
            }
            if (ABILITY.consumeClick()) Tricks.perform("ability", 23, 1);
            if (LEDGER.consumeClick()) Net.CH.sendToServer(new Net.OpenLedger());
            if (BOOST.consumeClick()) Tricks.perform("boost", 10, 1);
            boolean r = ROLL.consumeClick(), l = LOOP.consumeClick(), t = TUMBLE.consumeClick();
            if (!(r || l || t) || !FlightConfig.aeroEnabled()) return;
            LocalPlayer p = Minecraft.getInstance().player;
            if (p == null || !(p.getVehicle() instanceof ManeuverDuck d)) return;
            int dir = p.input.leftImpulse > 0 ? -1 : 1;   // A = roll left, otherwise right
            if (r) Tricks.perform("roll", 1, dir);
            else if (l) Tricks.perform("loop", 2, dir);
            else Tricks.perform("tumble", 3, dir);
        }
    }
}
