package com.rehab2;

/** A charging preference applies after system sleep too, not only app-initiated sleep. */
public final class PowerWakePolicy {
    private PowerWakePolicy() {}
    public static boolean shouldWake(boolean interactive, boolean companion, boolean chargingEnabled,
                                     boolean appSlept, boolean home, boolean kiosk) {
        return !interactive && !companion && (chargingEnabled || appSlept || home || kiosk);
    }
}
