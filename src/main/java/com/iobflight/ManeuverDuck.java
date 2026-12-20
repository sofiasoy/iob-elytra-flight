package com.iobflight;

/** Aerobatic state of a flying dragon (implemented by DragonFlightMixin; only meaningful on the rider's client). */
public interface ManeuverDuck {
    /** kind: 1 barrel roll, 2 loop, 3 tumble turn. dir: +1 right, -1 left. */
    boolean iobflight$startManeuver(int kind, int dir);
    boolean iobflight$isManeuvering();
    /** Roll about the dragon's forward axis, degrees (+ = right wing down). */
    float iobflight$rollDeg(float partial);
    /** Loop about the dragon's right axis, degrees (+ = nose up). */
    float iobflight$loopDeg(float partial);
    /** Speed burst. Returns false while on cooldown / not flying. */
    boolean iobflight$startBoost();
    int iobflight$boostCoolLeft();
    int iobflight$boostCoolMax();
}
