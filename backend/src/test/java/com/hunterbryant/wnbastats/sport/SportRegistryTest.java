package com.hunterbryant.wnbastats.sport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hunterbryant.wnbastats.common.csv.CsvRow;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.stint.PlayerStint;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SportRegistryTest {

    record StubSport(String sportCode) implements SportModule {
        @Override
        public String displayName() {
            return sportCode;
        }

        @Override
        public Set<String> positions() {
            return Set.of();
        }

        @Override
        public List<StatFieldDescriptor> statFields() {
            return List.of();
        }

        @Override
        public List<String> statColumns() {
            return List.of();
        }

        @Override
        public SportStats parseStats(CsvRow row, int games) {
            return new SportStats() {
            };
        }

        @Override
        public void saveStats(PlayerStint stint, SportStats stats) {
        }

        @Override
        public String defaultSortKey() {
            return "points";
        }

        @Override
        public List<String> leaderStatKeys() {
            return List.of();
        }

        @Override
        public StatLinePage queryStatLines(StatQuery query) {
            return new StatLinePage(List.of(), 0, null);
        }

        @Override
        public List<PlayerSeasonLines> playerSeasons(long playerId, long leagueId, SeasonType seasonType) {
            return List.of();
        }

        @Override
        public Optional<StatLineView> playerCareer(long playerId, long leagueId, SeasonType seasonType) {
            return Optional.empty();
        }

        @Override
        public List<StatFieldDescriptor> standingsColumns() {
            return List.of();
        }

        @Override
        public List<StandingRow> rankStandings(List<TeamRecordRow> teams) {
            return List.of();
        }
    }

    @Test
    void looksUpModulesBySportCode() {
        StubSport basketball = new StubSport("basketball");
        SportRegistry registry = new SportRegistry(List.of(basketball, new StubSport("soccer")));

        assertThat(registry.require("basketball")).isSameAs(basketball);
        assertThat(registry.supports("soccer")).isTrue();
        assertThat(registry.find("curling")).isEmpty();
        assertThat(registry.sportCodes()).containsExactly("basketball", "soccer");
    }

    @Test
    void requireFailsForUnknownSport() {
        SportRegistry registry = new SportRegistry(List.of(new StubSport("basketball")));

        assertThatThrownBy(() -> registry.require("curling"))
                .isInstanceOf(UnknownSportException.class)
                .hasMessageContaining("curling");
    }

    @Test
    void rejectsDuplicateSportCodes() {
        assertThatThrownBy(() -> new SportRegistry(List.of(new StubSport("basketball"), new StubSport("basketball"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("basketball");
    }

    @Test
    void rejectsMalformedSportCodes() {
        assertThatThrownBy(() -> new SportRegistry(List.of(new StubSport("Basket Ball"))))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void statFieldKeysMustBeSnakeCase() {
        assertThatThrownBy(() -> new StatFieldDescriptor("PPG", "Points", "PPG", StatKind.PER_GAME, "scoring", true, true))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
