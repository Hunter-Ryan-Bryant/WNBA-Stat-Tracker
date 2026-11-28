package com.hunterbryant.wnbastats.league;

import com.hunterbryant.wnbastats.common.persistence.BaseEntity;
import com.hunterbryant.wnbastats.season.SeasonType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * A competition such as the WNBA. Each league belongs to exactly one sport, which selects the
 * {@code SportModule} that owns its stats.
 */
@Entity
@Table(name = "league")
public class League extends BaseEntity {

    @Column(nullable = false, unique = true, updatable = false)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String sport;

    private String country;

    private String attribution;

    @Column(name = "attribution_url")
    private String attributionUrl;

    @Column(name = "is_default", nullable = false)
    private boolean defaultLeague;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "league_season_type", joinColumns = @JoinColumn(name = "league_id"))
    @Column(name = "season_type", nullable = false)
    @Enumerated(EnumType.STRING)
    private Set<SeasonType> seasonTypes = EnumSet.noneOf(SeasonType.class);

    protected League() {
    }

    public League(String code, String name, String sport) {
        this.code = Objects.requireNonNull(code, "code");
        this.name = Objects.requireNonNull(name, "name");
        this.sport = Objects.requireNonNull(sport, "sport");
        this.seasonTypes = EnumSet.of(SeasonType.REGULAR);
    }

    public void updateDetails(String name, String sport, String country, boolean defaultLeague,
                              Collection<SeasonType> seasonTypes) {
        this.name = Objects.requireNonNull(name, "name");
        this.sport = Objects.requireNonNull(sport, "sport");
        this.country = country;
        this.defaultLeague = defaultLeague;
        this.seasonTypes.clear();
        this.seasonTypes.addAll(seasonTypes);
    }

    /** Credit for the league's data source; both null when none is required. */
    public void updateAttribution(String attribution, String attributionUrl) {
        this.attribution = attribution;
        this.attributionUrl = attributionUrl;
    }

    public void markDefault(boolean defaultLeague) {
        this.defaultLeague = defaultLeague;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getSport() {
        return sport;
    }

    public String getCountry() {
        return country;
    }

    public String getAttribution() {
        return attribution;
    }

    public String getAttributionUrl() {
        return attributionUrl;
    }

    public boolean isDefaultLeague() {
        return defaultLeague;
    }

    public Set<SeasonType> getSeasonTypes() {
        return Collections.unmodifiableSet(seasonTypes);
    }

    public boolean supports(SeasonType seasonType) {
        return seasonTypes.contains(seasonType);
    }

    // Natural-key equality: league codes are immutable and unique.
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof League other && Objects.equals(getCode(), other.getCode());
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(getCode());
    }

    @Override
    public String toString() {
        return "League[" + code + "]";
    }
}
