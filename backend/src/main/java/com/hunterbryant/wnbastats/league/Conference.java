package com.hunterbryant.wnbastats.league;

import com.hunterbryant.wnbastats.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;

/** A per-league grouping of teams (e.g. WNBA East/West). Leagues without groupings have none. */
@Entity
@Table(name = "conference")
public class Conference extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "league_id", nullable = false, updatable = false)
    private League league;

    @Column(nullable = false, updatable = false)
    private String code;

    @Column(nullable = false)
    private String name;

    protected Conference() {
    }

    public Conference(League league, String code, String name) {
        this.league = Objects.requireNonNull(league, "league");
        this.code = Objects.requireNonNull(code, "code");
        this.name = Objects.requireNonNull(name, "name");
    }

    public void rename(String name) {
        this.name = Objects.requireNonNull(name, "name");
    }

    public League getLeague() {
        return league;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }
}
