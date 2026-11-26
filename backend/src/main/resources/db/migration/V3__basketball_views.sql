-- Basketball read model. Only totals are stored (bb_stint_stats); every average and percentage
-- is derived here so values can never disagree with the totals, and so leaderboards can sort
-- and paginate on derived stats in SQL.
--
--   v_bb_stint_base     one row per stint: identifiers + totals (internal building block)
--   v_bb_player_stint   per stint, with derived stats   (team-scoped tables, rosters)
--   v_bb_player_season  per player-season, stints summed (leaderboards, player pages)
--   v_bb_player_career  per player per league, seasons summed (career lines, career leaders)
--
-- All three public views expose the same stat column names, so one JPA mapping covers them.
-- Every view keeps season_type, so playoff rows (when added) never mix with regular season.

-- ---------------------------------------------------------------------------------------------
-- Formula helpers (inlinable SQL functions). NULL when the denominator is zero, so "no attempts"
-- reads as "no percentage" rather than 0%.
-- ---------------------------------------------------------------------------------------------
CREATE FUNCTION bb_per_game(total numeric, games integer) RETURNS numeric
    LANGUAGE sql IMMUTABLE PARALLEL SAFE
    RETURN total / NULLIF(games, 0);

CREATE FUNCTION bb_pct(made integer, attempted integer) RETURNS numeric
    LANGUAGE sql IMMUTABLE PARALLEL SAFE
    RETURN made::numeric / NULLIF(attempted, 0);

-- Effective FG%: credits threes at 1.5x a two.
CREATE FUNCTION bb_efg_pct(fgm integer, fg3m integer, fga integer) RETURNS numeric
    LANGUAGE sql IMMUTABLE PARALLEL SAFE
    RETURN (fgm + 0.5 * fg3m) / NULLIF(fga, 0);

-- True shooting %: points per shooting possession (0.44 approximates and-ones and
-- multi-shot fouls).
CREATE FUNCTION bb_ts_pct(points integer, fga integer, fta integer) RETURNS numeric
    LANGUAGE sql IMMUTABLE PARALLEL SAFE
    RETURN points / NULLIF(2 * (fga + 0.44 * fta), 0);

-- ---------------------------------------------------------------------------------------------
-- Base: one row per stint with identifiers and totals.
-- max_games = most games any team played that season (and season type); qualifiers scale to it,
-- since schedule length differs between seasons.
-- ---------------------------------------------------------------------------------------------
CREATE VIEW v_bb_stint_base AS
SELECT s.id                        AS stint_id,
       p.id                        AS player_id,
       p.slug                      AS player_slug,
       p.display_name              AS player_name,
       se.league_id                AS league_id,
       se.id                       AS season_id,
       se.label                    AS season_label,
       se.start_year               AS start_year,
       s.season_type               AS season_type,
       t.abbreviation              AS team_abbr,
       s.stint_order               AS stint_order,
       s.position                  AS position,
       s.games                     AS games,
       s.games_started             AS games_started,
       st.minutes                  AS minutes,
       st.points                   AS points,
       st.oreb                     AS oreb,
       st.dreb                     AS dreb,
       st.oreb + st.dreb           AS rebounds,
       st.ast                      AS assists,
       st.stl                      AS steals,
       st.blk                      AS blocks,
       st.tov                      AS turnovers,
       st.pf                       AS fouls,
       st.fgm                      AS fgm,
       st.fga                      AS fga,
       st.fg3m                     AS fg3m,
       st.fg3a                     AS fg3a,
       st.ftm                      AS ftm,
       st.fta                      AS fta,
       COALESCE(mg.max_games, 0)   AS max_games
FROM player_stint s
JOIN bb_stint_stats st ON st.stint_id = s.id
JOIN player p          ON p.id = s.player_id
JOIN team_season ts    ON ts.id = s.team_season_id
JOIN team t            ON t.id = ts.team_id
JOIN season se         ON se.id = ts.season_id
LEFT JOIN (
    SELECT ts2.season_id,
           r.season_type,
           max(r.wins + r.losses + COALESCE(r.ties, 0))::integer AS max_games
    FROM team_season_record r
    JOIN team_season ts2 ON ts2.id = r.team_season_id
    GROUP BY ts2.season_id, r.season_type
) mg ON mg.season_id = se.id AND mg.season_type = s.season_type;

-- ---------------------------------------------------------------------------------------------
-- Per stint
-- ---------------------------------------------------------------------------------------------
CREATE VIEW v_bb_player_stint AS
SELECT b.stint_id AS id,
       b.player_id, b.player_slug, b.player_name, b.league_id,
       b.season_id, b.season_label, b.start_year, b.season_type,
       b.team_abbr, b.team_abbr AS teams, 1 AS team_count, b.stint_order, b.position,
       b.games, b.games_started, b.minutes, b.points, b.oreb, b.dreb, b.rebounds,
       b.assists, b.steals, b.blocks, b.turnovers, b.fouls,
       b.fgm, b.fga, b.fg3m, b.fg3a, b.ftm, b.fta, b.max_games,
       bb_per_game(b.minutes, b.games)   AS mpg,
       bb_per_game(b.points, b.games)    AS ppg,
       bb_per_game(b.rebounds, b.games)  AS rpg,
       bb_per_game(b.oreb, b.games)      AS orpg,
       bb_per_game(b.dreb, b.games)      AS drpg,
       bb_per_game(b.assists, b.games)   AS apg,
       bb_per_game(b.steals, b.games)    AS spg,
       bb_per_game(b.blocks, b.games)    AS bpg,
       bb_per_game(b.turnovers, b.games) AS topg,
       bb_pct(b.fgm, b.fga)              AS fg_pct,
       bb_pct(b.fg3m, b.fg3a)            AS fg3_pct,
       bb_pct(b.ftm, b.fta)              AS ft_pct,
       bb_efg_pct(b.fgm, b.fg3m, b.fga)  AS efg_pct,
       bb_ts_pct(b.points, b.fga, b.fta) AS ts_pct
FROM v_bb_stint_base b;

-- ---------------------------------------------------------------------------------------------
-- Per player-season: stints summed. teams lists every team in stint order ("HBR/MVS");
-- position is the one from the player's last stint.
-- ---------------------------------------------------------------------------------------------
CREATE VIEW v_bb_player_season AS
WITH agg AS (
    SELECT b.player_id, b.player_slug, b.player_name, b.league_id,
           b.season_id, b.season_label, b.start_year, b.season_type, b.max_games,
           string_agg(b.team_abbr, '/' ORDER BY b.stint_order)     AS teams,
           count(*)::integer                                       AS team_count,
           (array_agg(b.position ORDER BY b.stint_order DESC))[1]  AS position,
           sum(b.games)::integer         AS games,
           sum(b.games_started)::integer AS games_started,
           sum(b.minutes)                AS minutes,
           sum(b.points)::integer        AS points,
           sum(b.oreb)::integer          AS oreb,
           sum(b.dreb)::integer          AS dreb,
           sum(b.rebounds)::integer      AS rebounds,
           sum(b.assists)::integer       AS assists,
           sum(b.steals)::integer        AS steals,
           sum(b.blocks)::integer        AS blocks,
           sum(b.turnovers)::integer     AS turnovers,
           sum(b.fouls)::integer         AS fouls,
           sum(b.fgm)::integer           AS fgm,
           sum(b.fga)::integer           AS fga,
           sum(b.fg3m)::integer          AS fg3m,
           sum(b.fg3a)::integer          AS fg3a,
           sum(b.ftm)::integer           AS ftm,
           sum(b.fta)::integer           AS fta
    FROM v_bb_stint_base b
    GROUP BY b.player_id, b.player_slug, b.player_name, b.league_id,
             b.season_id, b.season_label, b.start_year, b.season_type, b.max_games
)
SELECT a.player_id || '-' || a.season_id || '-' || a.season_type AS id,
       a.player_id, a.player_slug, a.player_name, a.league_id,
       a.season_id, a.season_label, a.start_year, a.season_type,
       a.teams, a.team_count, a.position,
       a.games, a.games_started, a.minutes, a.points, a.oreb, a.dreb, a.rebounds,
       a.assists, a.steals, a.blocks, a.turnovers, a.fouls,
       a.fgm, a.fga, a.fg3m, a.fg3a, a.ftm, a.fta, a.max_games,
       bb_per_game(a.minutes, a.games)   AS mpg,
       bb_per_game(a.points, a.games)    AS ppg,
       bb_per_game(a.rebounds, a.games)  AS rpg,
       bb_per_game(a.oreb, a.games)      AS orpg,
       bb_per_game(a.dreb, a.games)      AS drpg,
       bb_per_game(a.assists, a.games)   AS apg,
       bb_per_game(a.steals, a.games)    AS spg,
       bb_per_game(a.blocks, a.games)    AS bpg,
       bb_per_game(a.turnovers, a.games) AS topg,
       bb_pct(a.fgm, a.fga)              AS fg_pct,
       bb_pct(a.fg3m, a.fg3a)            AS fg3_pct,
       bb_pct(a.ftm, a.fta)              AS ft_pct,
       bb_efg_pct(a.fgm, a.fg3m, a.fga)  AS efg_pct,
       bb_ts_pct(a.points, a.fga, a.fta) AS ts_pct
FROM agg a;

-- ---------------------------------------------------------------------------------------------
-- Per player per league (and season type): seasons summed. Careers never mix leagues.
-- Percentages come from summed makes and attempts, never from averaging season percentages.
-- max_games is the sum of each played season's max_games, so qualifiers scale with tenure.
-- ---------------------------------------------------------------------------------------------
CREATE VIEW v_bb_player_career AS
WITH agg AS (
    SELECT s.player_id, s.player_slug, s.player_name, s.league_id, s.season_type,
           count(*)::integer                                        AS seasons_played,
           (array_agg(s.season_label ORDER BY s.start_year))[1]      AS first_season,
           (array_agg(s.season_label ORDER BY s.start_year DESC))[1] AS last_season,
           (array_agg(s.position ORDER BY s.start_year DESC))[1]     AS position,
           sum(s.team_count)::integer    AS team_count,
           sum(s.max_games)::integer     AS max_games,
           sum(s.games)::integer         AS games,
           sum(s.games_started)::integer AS games_started,
           sum(s.minutes)                AS minutes,
           sum(s.points)::integer        AS points,
           sum(s.oreb)::integer          AS oreb,
           sum(s.dreb)::integer          AS dreb,
           sum(s.rebounds)::integer      AS rebounds,
           sum(s.assists)::integer       AS assists,
           sum(s.steals)::integer        AS steals,
           sum(s.blocks)::integer        AS blocks,
           sum(s.turnovers)::integer     AS turnovers,
           sum(s.fouls)::integer         AS fouls,
           sum(s.fgm)::integer           AS fgm,
           sum(s.fga)::integer           AS fga,
           sum(s.fg3m)::integer          AS fg3m,
           sum(s.fg3a)::integer          AS fg3a,
           sum(s.ftm)::integer           AS ftm,
           sum(s.fta)::integer           AS fta
    FROM v_bb_player_season s
    GROUP BY s.player_id, s.player_slug, s.player_name, s.league_id, s.season_type
),
teams AS (
    SELECT b.player_id, b.league_id, b.season_type,
           string_agg(DISTINCT b.team_abbr, '/' ORDER BY b.team_abbr) AS teams
    FROM v_bb_stint_base b
    GROUP BY b.player_id, b.league_id, b.season_type
)
SELECT a.player_id || '-' || a.league_id || '-' || a.season_type AS id,
       a.player_id, a.player_slug, a.player_name, a.league_id, a.season_type,
       a.seasons_played, a.first_season, a.last_season,
       t.teams, a.team_count, a.position,
       a.games, a.games_started, a.minutes, a.points, a.oreb, a.dreb, a.rebounds,
       a.assists, a.steals, a.blocks, a.turnovers, a.fouls,
       a.fgm, a.fga, a.fg3m, a.fg3a, a.ftm, a.fta, a.max_games,
       bb_per_game(a.minutes, a.games)   AS mpg,
       bb_per_game(a.points, a.games)    AS ppg,
       bb_per_game(a.rebounds, a.games)  AS rpg,
       bb_per_game(a.oreb, a.games)      AS orpg,
       bb_per_game(a.dreb, a.games)      AS drpg,
       bb_per_game(a.assists, a.games)   AS apg,
       bb_per_game(a.steals, a.games)    AS spg,
       bb_per_game(a.blocks, a.games)    AS bpg,
       bb_per_game(a.turnovers, a.games) AS topg,
       bb_pct(a.fgm, a.fga)              AS fg_pct,
       bb_pct(a.fg3m, a.fg3a)            AS fg3_pct,
       bb_pct(a.ftm, a.fta)              AS ft_pct,
       bb_efg_pct(a.fgm, a.fg3m, a.fga)  AS efg_pct,
       bb_ts_pct(a.points, a.fga, a.fta) AS ts_pct
FROM agg a
JOIN teams t ON t.player_id = a.player_id AND t.league_id = a.league_id AND t.season_type = a.season_type;
