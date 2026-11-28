package com.hunterbryant.wnbastats.importer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Makes the database hold exactly what the dataset holds, by deleting what an import alone never
 * removes: leagues no longer in {@code leagues.csv}, seasons no longer on disk, and teams and
 * players nothing refers to any more. Used when a deployment switches datasets, e.g. from the
 * sample data to real data. {@link DataImporter} only calls it after a complete, clean import.
 */
@Component
class DataPruner {

    private static final Logger log = LoggerFactory.getLogger(DataPruner.class);

    private final JdbcTemplate jdbc;

    DataPruner(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @param seasonsByLeague every league in the dataset, with the season labels it has on disk
     * @return rows deleted, by kind (only kinds with deletions)
     */
    @Transactional
    Map<String, Integer> prune(Map<String, Set<String>> seasonsByLeague) {
        List<Long> staleSeasons = new ArrayList<>();
        jdbc.query("select s.id, l.code, s.label from season s join league l on l.id = s.league_id", row -> {
            Set<String> kept = seasonsByLeague.get(row.getString("code"));
            if (kept == null || !kept.contains(row.getString("label"))) {
                staleSeasons.add(row.getLong("id"));
            }
        });
        List<Long> staleLeagues = jdbc.queryForList("select id, code from league").stream()
                .filter(row -> !seasonsByLeague.containsKey((String) row.get("code")))
                .map(row -> ((Number) row.get("id")).longValue())
                .toList();

        Map<String, Integer> deleted = new LinkedHashMap<>();
        if (!staleSeasons.isEmpty()) {
            Long[] seasons = staleSeasons.toArray(Long[]::new);
            // Stat rows and team records cascade from stints and team seasons.
            count(deleted, "stints", jdbc.update("""
                    delete from player_stint where team_season_id in
                        (select id from team_season where season_id = any (?))""", (Object) seasons));
            jdbc.update("delete from team_season where season_id = any (?)", (Object) seasons);
            jdbc.update("delete from import_run where season_id = any (?)", (Object) seasons);
            count(deleted, "seasons", jdbc.update("delete from season where id = any (?)", (Object) seasons));
        }
        if (!staleLeagues.isEmpty()) {
            Long[] leagues = staleLeagues.toArray(Long[]::new);
            jdbc.update("delete from team where league_id = any (?)", (Object) leagues);
            jdbc.update("delete from conference where league_id = any (?)", (Object) leagues);
            jdbc.update("delete from import_run where league_id = any (?)", (Object) leagues);
            count(deleted, "leagues", jdbc.update("delete from league where id = any (?)", (Object) leagues));
        }
        count(deleted, "teams", jdbc.update("""
                delete from team t where not exists (select 1 from team_season ts where ts.team_id = t.id)"""));
        count(deleted, "players", jdbc.update("""
                delete from player p where not exists (select 1 from player_stint s where s.player_id = p.id)"""));

        if (deleted.isEmpty()) {
            log.info("Prune: nothing to remove");
        } else {
            log.info("Prune: removed {}", deleted);
        }
        return deleted;
    }

    private static void count(Map<String, Integer> deleted, String kind, int rows) {
        if (rows > 0) {
            deleted.put(kind, rows);
        }
    }
}
