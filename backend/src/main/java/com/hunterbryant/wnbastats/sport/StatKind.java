package com.hunterbryant.wnbastats.sport;

/** How a stat value should be interpreted and formatted by clients. */
public enum StatKind {
    /** A whole-number total, e.g. games or points. */
    COUNT,
    /** A total that may be fractional, e.g. minutes played. */
    DECIMAL,
    /** A per-game average, e.g. points per game. */
    PER_GAME,
    /** A ratio from 0 to 1, e.g. field-goal percentage; clients render as ".482" or "48.2%". */
    PERCENTAGE
}
