-- Basketball sport module: box-score totals for one stint (1:1 with player_stint).
-- Only raw totals are stored; per-game averages and percentages are derived in views.
-- Rebounds are stored as offensive/defensive (total = oreb + dreb); points are stored
-- because they are the source of truth in the data, and validated on import.

CREATE TABLE bb_stint_stats (
    stint_id  bigint PRIMARY KEY REFERENCES player_stint (id) ON DELETE CASCADE,
    minutes   numeric(7, 1) NOT NULL,
    points    integer NOT NULL,
    oreb      integer NOT NULL,
    dreb      integer NOT NULL,
    ast       integer NOT NULL,
    stl       integer NOT NULL,
    blk       integer NOT NULL,
    tov       integer NOT NULL,
    pf        integer NOT NULL,
    fgm       integer NOT NULL,
    fga       integer NOT NULL,
    fg3m      integer NOT NULL,
    fg3a      integer NOT NULL,
    ftm       integer NOT NULL,
    fta       integer NOT NULL,
    CONSTRAINT bb_stint_stats_nonneg CHECK (
        minutes >= 0 AND points >= 0 AND oreb >= 0 AND dreb >= 0 AND ast >= 0 AND stl >= 0
        AND blk >= 0 AND tov >= 0 AND pf >= 0 AND fgm >= 0 AND fga >= 0 AND fg3m >= 0
        AND fg3a >= 0 AND ftm >= 0 AND fta >= 0),
    CONSTRAINT bb_stint_stats_fg_ck  CHECK (fgm <= fga),
    CONSTRAINT bb_stint_stats_fg3_ck CHECK (fg3m <= fg3a AND fg3m <= fgm AND fg3a <= fga),
    CONSTRAINT bb_stint_stats_ft_ck  CHECK (ftm <= fta),
    CONSTRAINT bb_stint_stats_pts_ck CHECK (points = 2 * fgm + fg3m + ftm)
);
