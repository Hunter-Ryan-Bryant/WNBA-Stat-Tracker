package com.hunterbryant.wnbastats.season;

/**
 * Portion of a season a stat line or record belongs to.
 *
 * <p>v1 only imports and serves {@link #REGULAR}; the schema already carries the column so
 * playoffs can be added later as new rows rather than a schema rewrite.
 */
public enum SeasonType {
    REGULAR,
    PLAYOFFS
}
