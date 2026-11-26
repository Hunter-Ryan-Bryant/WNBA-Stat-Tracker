package com.hunterbryant.wnbastats.team;

import com.hunterbryant.wnbastats.common.persistence.BaseEntity;
import com.hunterbryant.wnbastats.league.League;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;

/** A franchise within one league, identified publicly by its abbreviation (e.g. {@code LVA}). */
@Entity
@Table(name = "team")
public class Team extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "league_id", nullable = false, updatable = false)
    private League league;

    @Column(nullable = false, updatable = false)
    private String abbreviation;

    @Column(nullable = false)
    private String city;

    @Column(nullable = false)
    private String name;

    protected Team() {
    }

    public Team(League league, String abbreviation, String city, String name) {
        this.league = Objects.requireNonNull(league, "league");
        this.abbreviation = Objects.requireNonNull(abbreviation, "abbreviation");
        this.city = Objects.requireNonNull(city, "city");
        this.name = Objects.requireNonNull(name, "name");
    }

    public void updateDetails(String city, String name) {
        this.city = Objects.requireNonNull(city, "city");
        this.name = Objects.requireNonNull(name, "name");
    }

    public League getLeague() {
        return league;
    }

    public String getAbbreviation() {
        return abbreviation;
    }

    public String getCity() {
        return city;
    }

    public String getName() {
        return name;
    }

    public String getFullName() {
        return city + " " + name;
    }
}
