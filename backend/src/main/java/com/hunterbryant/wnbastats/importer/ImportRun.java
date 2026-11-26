package com.hunterbryant.wnbastats.importer;

import com.hunterbryant.wnbastats.common.persistence.BaseEntity;
import com.hunterbryant.wnbastats.league.League;
import com.hunterbryant.wnbastats.season.Season;
import com.hunterbryant.wnbastats.season.SeasonType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Records a successful season import and the checksum of its files, so a later run can skip
 * seasons whose files haven't changed.
 */
@Entity
@Table(name = "import_run")
class ImportRun extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "league_id", nullable = false, updatable = false)
    private League league;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "season_id", nullable = false, updatable = false)
    private Season season;

    @Enumerated(EnumType.STRING)
    @Column(name = "season_type", nullable = false, updatable = false)
    private SeasonType seasonType;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, updatable = false, length = 64)
    private String sha256;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "row_counts", nullable = false, updatable = false)
    private Map<String, Integer> rowCounts = new LinkedHashMap<>();

    @Column(name = "imported_at", nullable = false, updatable = false)
    private Instant importedAt;

    protected ImportRun() {
    }

    ImportRun(League league, Season season, SeasonType seasonType, String sha256, Map<String, Integer> rowCounts) {
        this.league = league;
        this.season = season;
        this.seasonType = seasonType;
        this.sha256 = sha256;
        this.rowCounts = new LinkedHashMap<>(rowCounts);
        this.importedAt = Instant.now();
    }

    String getSha256() {
        return sha256;
    }

    Map<String, Integer> getRowCounts() {
        return rowCounts;
    }

    Instant getImportedAt() {
        return importedAt;
    }
}
