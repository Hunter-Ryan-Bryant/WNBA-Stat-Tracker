-- Core, sport-agnostic schema.
-- Sport-specific stat tables (e.g. bb_stint_stats) live in their own migrations and
-- hang off player_stint, so the tables below never change when a sport is added.

-- ---------------------------------------------------------------------------
-- Leagues
-- ---------------------------------------------------------------------------
CREATE TABLE league (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code        varchar(16)  NOT NULL,
    name        varchar(100) NOT NULL,
    sport       varchar(32)  NOT NULL,
    country     varchar(64),
    is_default  boolean      NOT NULL DEFAULT false,
    CONSTRAINT league_code_uk     UNIQUE (code),
    CONSTRAINT league_code_format CHECK (code ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT league_sport_format CHECK (sport ~ '^[a-z0-9_]+$')
);

-- At most one default league (the one "/" redirects to).
CREATE UNIQUE INDEX league_single_default_uk ON league (is_default) WHERE is_default;

-- Season types a league supports (v1: REGULAR only).
CREATE TABLE league_season_type (
    league_id    bigint      NOT NULL REFERENCES league (id) ON DELETE CASCADE,
    season_type  varchar(16) NOT NULL,
    PRIMARY KEY (league_id, season_type),
    CONSTRAINT league_season_type_ck CHECK (season_type IN ('REGULAR', 'PLAYOFFS'))
);

-- Optional per-league team groupings (WNBA: East/West). Leagues without them simply have none.
CREATE TABLE conference (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    league_id  bigint      NOT NULL REFERENCES league (id),
    code       varchar(16) NOT NULL,
    name       varchar(64) NOT NULL,
    CONSTRAINT conference_league_code_uk UNIQUE (league_id, code)
);

-- ---------------------------------------------------------------------------
-- Seasons
-- ---------------------------------------------------------------------------
-- label is the public key ("2025", or "2025-26" for sports that span calendar years);
-- start_year gives a numeric sort order.
CREATE TABLE season (
    id                       bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    league_id                bigint      NOT NULL REFERENCES league (id),
    label                    varchar(16) NOT NULL,
    start_year               integer     NOT NULL,
    games_scheduled_regular  integer,
    CONSTRAINT season_league_label_uk UNIQUE (league_id, label),
    CONSTRAINT season_start_year_ck   CHECK (start_year BETWEEN 1850 AND 2200),
    CONSTRAINT season_games_ck        CHECK (games_scheduled_regular IS NULL OR games_scheduled_regular > 0)
);

-- ---------------------------------------------------------------------------
-- Teams
-- ---------------------------------------------------------------------------
CREATE TABLE team (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    league_id     bigint      NOT NULL REFERENCES league (id),
    abbreviation  varchar(8)  NOT NULL,
    city          varchar(64) NOT NULL,
    name          varchar(64) NOT NULL,
    CONSTRAINT team_league_abbreviation_uk UNIQUE (league_id, abbreviation)
);

-- A team's participation in one season. Conference lives here because leagues realign.
CREATE TABLE team_season (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    team_id        bigint NOT NULL REFERENCES team (id),
    season_id      bigint NOT NULL REFERENCES season (id),
    conference_id  bigint REFERENCES conference (id),
    CONSTRAINT team_season_uk UNIQUE (team_id, season_id)
);

CREATE INDEX team_season_season_idx ON team_season (season_id);

-- Win/loss record per season type (regular season and playoffs records differ).
CREATE TABLE team_season_record (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    team_season_id  bigint      NOT NULL REFERENCES team_season (id) ON DELETE CASCADE,
    season_type     varchar(16) NOT NULL DEFAULT 'REGULAR',
    wins            integer     NOT NULL,
    losses          integer     NOT NULL,
    ties            integer,
    CONSTRAINT team_season_record_uk     UNIQUE (team_season_id, season_type),
    CONSTRAINT team_season_record_type_ck CHECK (season_type IN ('REGULAR', 'PLAYOFFS')),
    CONSTRAINT team_season_record_nonneg CHECK (wins >= 0 AND losses >= 0 AND (ties IS NULL OR ties >= 0))
);

-- ---------------------------------------------------------------------------
-- Players (global identity across leagues)
-- ---------------------------------------------------------------------------
CREATE TABLE player (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    slug          varchar(64)  NOT NULL,
    first_name    varchar(64),
    last_name     varchar(64),
    display_name  varchar(128) NOT NULL,
    height_in     integer,
    birth_date    date,
    college       varchar(128),
    country       varchar(64),
    CONSTRAINT player_slug_uk     UNIQUE (slug),
    CONSTRAINT player_slug_format CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT player_height_ck   CHECK (height_in IS NULL OR height_in BETWEEN 48 AND 100)
);

-- ---------------------------------------------------------------------------
-- Stints: one player on one team in one season (and season type).
-- A player traded mid-season has several stints; season totals are aggregated in views.
-- Sport modules attach their stat columns in a 1:1 table keyed by stint id.
-- ---------------------------------------------------------------------------
CREATE TABLE player_stint (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    player_id       bigint      NOT NULL REFERENCES player (id),
    team_season_id  bigint      NOT NULL REFERENCES team_season (id),
    season_type     varchar(16) NOT NULL DEFAULT 'REGULAR',
    stint_order     integer     NOT NULL DEFAULT 1,
    position        varchar(8),
    games           integer     NOT NULL,
    games_started   integer,
    CONSTRAINT player_stint_uk        UNIQUE (player_id, team_season_id, season_type, stint_order),
    CONSTRAINT player_stint_type_ck   CHECK (season_type IN ('REGULAR', 'PLAYOFFS')),
    CONSTRAINT player_stint_order_ck  CHECK (stint_order >= 1),
    CONSTRAINT player_stint_games_ck  CHECK (games >= 0),
    CONSTRAINT player_stint_starts_ck CHECK (games_started IS NULL OR games_started BETWEEN 0 AND games)
);

CREATE INDEX player_stint_team_season_idx ON player_stint (team_season_id, season_type);
CREATE INDEX player_stint_player_idx      ON player_stint (player_id);

-- ---------------------------------------------------------------------------
-- Import bookkeeping: lets the startup importer skip unchanged season files.
-- ---------------------------------------------------------------------------
CREATE TABLE import_run (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    league_id    bigint      NOT NULL REFERENCES league (id),
    season_id    bigint      NOT NULL REFERENCES season (id),
    season_type  varchar(16) NOT NULL DEFAULT 'REGULAR',
    sha256       char(64)    NOT NULL,
    row_counts   jsonb       NOT NULL DEFAULT '{}'::jsonb,
    imported_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT import_run_type_ck CHECK (season_type IN ('REGULAR', 'PLAYOFFS'))
);

CREATE INDEX import_run_lookup_idx ON import_run (league_id, season_id, season_type, imported_at DESC);
