package com.iobflight;

/** Level of the dragon the local player is riding (synced from the server). No client classes: safe everywhere. */
public final class ClientState {
    public static volatile int level = 1;
    /** Speed gene of the ridden dragon (flight physics run on the client, which doesn't see the server's NBT). */
    public static volatile int speedGene = DragonGenes.NEUTRAL;
    private ClientState() {}
}
