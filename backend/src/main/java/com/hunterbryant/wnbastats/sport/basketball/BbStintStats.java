package com.hunterbryant.wnbastats.sport.basketball;

import com.hunterbryant.wnbastats.stint.PlayerStint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Objects;
import org.hibernate.Hibernate;

/**
 * Basketball totals for one stint, sharing the stint's primary key. Write-side only: reads go
 * through the stat views, where averages and percentages are derived.
 */
@Entity
@Table(name = "bb_stint_stats")
class BbStintStats {

    @Id
    @Column(name = "stint_id")
    private Long stintId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stint_id")
    private PlayerStint stint;

    @Column(nullable = false)
    private BigDecimal minutes;

    @Column(nullable = false)
    private int points;

    @Column(nullable = false)
    private int oreb;

    @Column(nullable = false)
    private int dreb;

    @Column(nullable = false)
    private int ast;

    @Column(nullable = false)
    private int stl;

    @Column(nullable = false)
    private int blk;

    @Column(nullable = false)
    private int tov;

    @Column(nullable = false)
    private int pf;

    @Column(nullable = false)
    private int fgm;

    @Column(nullable = false)
    private int fga;

    @Column(nullable = false)
    private int fg3m;

    @Column(nullable = false)
    private int fg3a;

    @Column(nullable = false)
    private int ftm;

    @Column(nullable = false)
    private int fta;

    protected BbStintStats() {
    }

    BbStintStats(PlayerStint stint, BbStatLine line) {
        this.stint = Objects.requireNonNull(stint, "stint");
        this.minutes = line.minutes();
        this.points = line.points();
        this.oreb = line.oreb();
        this.dreb = line.dreb();
        this.ast = line.ast();
        this.stl = line.stl();
        this.blk = line.blk();
        this.tov = line.tov();
        this.pf = line.pf();
        this.fgm = line.fgm();
        this.fga = line.fga();
        this.fg3m = line.fg3m();
        this.fg3a = line.fg3a();
        this.ftm = line.ftm();
        this.fta = line.fta();
    }

    Long getStintId() {
        return stintId;
    }

    BbStatLine toLine() {
        return new BbStatLine(minutes, points, oreb, dreb, ast, stl, blk, tov, pf, fgm, fga, fg3m, fg3a, ftm, fta);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) {
            return false;
        }
        Long id = getStintId();
        return id != null && id.equals(((BbStintStats) o).getStintId());
    }

    @Override
    public int hashCode() {
        return BbStintStats.class.hashCode();
    }
}
