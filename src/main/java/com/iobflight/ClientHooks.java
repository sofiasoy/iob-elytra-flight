package com.iobflight;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

/** Only ever called on the client (from S2C packet handlers). */
public final class ClientHooks {
    private ClientHooks() {}

    public static void openLedger(CompoundTag data) {
        Minecraft.getInstance().setScreen(new LedgerScreen(data));
    }
}
