package com.iobflight;

/** Level of the dragon the local player is riding (synced from the server). No client classes: safe everywhere. */
public final class ClientState {
    public static volatile int level = 1;
    private ClientState() {}
}
