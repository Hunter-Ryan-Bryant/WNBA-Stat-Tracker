package com.hunterbryant.wnbastats.sport;

import java.util.Map;

/**
 * A ranked team within one standings group.
 *
 * @param values standings columns keyed as in {@link SportModule#standingsColumns()}
 */
public record StandingRow(String team, int rank, Map<String, Number> values) {
}
