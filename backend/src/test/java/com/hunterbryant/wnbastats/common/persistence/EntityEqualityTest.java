package com.hunterbryant.wnbastats.common.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hunterbryant.wnbastats.league.League;
import com.hunterbryant.wnbastats.player.Player;
import com.hunterbryant.wnbastats.season.Season;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.stint.PlayerStint;
import com.hunterbryant.wnbastats.team.Team;
import com.hunterbryant.wnbastats.team.TeamSeason;
import com.hunterbryant.wnbastats.team.TeamSeasonRecord;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EntityEqualityTest {

    private final League wnba = new League("wnba", "WNBA", "basketball");

    @Test
    void naturalKeyEntitiesAreEqualBySlugOrCode() {
        assertThat(new Player("aja-wilson", "A'ja Wilson"))
                .isEqualTo(new Player("aja-wilson", "Different Display Name"))
                .hasSameHashCodeAs(new Player("aja-wilson", "x"))
                .isNotEqualTo(new Player("napheesa-collier", "Napheesa Collier"));
        assertThat(new League("wnba", "WNBA", "basketball"))
                .isEqualTo(new League("wnba", "Renamed", "basketball"));
    }

    @Test
    void surrogateKeyEntitiesAreNeverEqualBeforePersisting() {
        Team a = new Team(wnba, "LVA", "Las Vegas", "Aces");
        Team b = new Team(wnba, "LVA", "Las Vegas", "Aces");

        assertThat(a).isEqualTo(a).isNotEqualTo(b);
        // Constant per-class hash keeps unsaved entities stable inside hash-based collections.
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
        Set<Team> set = new HashSet<>(Set.of(a));
        assertThat(set).contains(a).doesNotContain(b);
    }

    @Test
    void stintRejectsImpossibleNumbers() {
        TeamSeason teamSeason = new TeamSeason(new Team(wnba, "LVA", "Las Vegas", "Aces"),
                new Season(wnba, "2025", 2025), null);
        Player player = new Player("aja-wilson", "A'ja Wilson");

        assertThatThrownBy(() -> new PlayerStint(player, teamSeason, SeasonType.REGULAR, 1, "F", 10, 11))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PlayerStint(player, teamSeason, SeasonType.REGULAR, 0, "F", 10, 5))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TeamSeasonRecord(teamSeason, SeasonType.REGULAR, -1, 3, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void recordCountsTiesInGamesPlayedOnlyWhenPresent() {
        TeamSeason teamSeason = new TeamSeason(new Team(wnba, "LVA", "Las Vegas", "Aces"),
                new Season(wnba, "2025", 2025), null);

        assertThat(new TeamSeasonRecord(teamSeason, SeasonType.REGULAR, 30, 14, null).getGamesPlayed()).isEqualTo(44);
        assertThat(new TeamSeasonRecord(teamSeason, SeasonType.REGULAR, 20, 10, 4).getGamesPlayed()).isEqualTo(34);
    }
}
