package com.iobflight;

/** Level of the dragon the local player is riding (synced from the server). No client classes: safe everywhere. */
public final class ClientState {
    public static volatile int level = 1;
    /** Total flight-speed factor x1000 of the ridden dragon (gene, traits, gear) (flight physics run on the client, which doesn't see the server's NBT). */
    public static volatile int speedMilli = 1000;
    public static volatile int bond = 0;
    public static volatile int abilityLeft = 0, abilityMax = 0;
    public static volatile String personality = "";
    private ClientState() {}
}
