package com.iobflight;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.TextComponent;

/** Client-side registry of tricks / emotes, each unlocked at a dragon level. */
public final class Tricks {
    /** label, unlock config key, kind (1 roll, 2 loop, 3 tumble, 4 backflip, 10 boost, 20+ emote id), roll dir */
    public static final Object[][] ALL = {
            {"Loop", "loop", 2, 1},
            {"Barrel Roll R", "roll", 1, 1},
            {"Boost", "boost", 10, 1},
            {"Tumble Turn", "tumble", 3, 1},
            {"Cheer", "cheer", 20, 1},
            {"Roar", "roar", 21, 1},
            {"Wing Flare", "flare", 22, 1},
            {"Backflip", "backflip", 4, 1},
            {"Barrel Roll L", "roll", 1, -1},
    };

    public static boolean unlocked(String key) { return ClientState.level >= FlightConfig.unlock(key); }

    public static void perform(String key, int kind, int dir) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !(p.getVehicle() instanceof ManeuverDuck d)) return;
        if (!FlightConfig.aeroEnabled()) return;
        if (!unlocked(key)) {
            p.displayClientMessage(new TextComponent("Unlocks at dragon level " + FlightConfig.unlock(key)).withStyle(ChatFormatting.RED), true);
            return;
        }
        if (kind >= 20) Net.CH.sendToServer(new Net.Emote(kind - 20));
        else if (kind == 10) d.iobflight$startBoost();
        else d.iobflight$startManeuver(kind, dir);
    }
}
