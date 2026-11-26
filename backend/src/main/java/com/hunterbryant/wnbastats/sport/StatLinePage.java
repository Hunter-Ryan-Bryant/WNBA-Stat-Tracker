package com.hunterbryant.wnbastats.sport;

import java.util.List;

/**
 * One page of stat lines in rank order.
 *
 * @param qualifier human-readable description of the qualifier applied, or null if none
 */
public record StatLinePage(List<StatLineView> lines, long totalElements, String qualifier) {

    public StatLinePage {
        lines = List.copyOf(lines);
    }
}
