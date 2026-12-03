package com.onemanager.data;

/**
 * Mode of the RebirthScreen / character creation flow.
 */
public enum RebirthMode {
    DEATH_REBIRTH,
    LIFE_STRUCTURE,
    NEW_DESTINY;

    public static RebirthMode byOrdinal(int ordinal) {
        RebirthMode[] values = values();
        if (ordinal >= 0 && ordinal < values.length) {
            return values[ordinal];
        }
        return DEATH_REBIRTH;
    }
}
