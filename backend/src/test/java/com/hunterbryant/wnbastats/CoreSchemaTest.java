package com.hunterbryant.wnbastats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hunterbryant.wnbastats.league.Conference;
import com.hunterbryant.wnbastats.league.League;
import com.hunterbryant.wnbastats.league.LeagueRepository;
import com.hunterbryant.wnbastats.player.Player;
import com.hunterbryant.wnbastats.player.PlayerRepository;
import com.hunterbryant.wnbastats.season.Season;
import com.hunterbryant.wnbastats.season.SeasonRepository;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.stint.PlayerStint;
import com.hunterbryant.wnbastats.stint.PlayerStintRepository;
import com.hunterbryant.wnbastats.team.Team;
import com.hunterbryant.wnbastats.team.TeamRepository;
import com.hunterbryant.wnbastats.team.TeamSeason;
import com.hunterbryant.wnbastats.team.TeamSeasonRecord;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.hibernate.exception.ConstraintViolationException;

/** Exercises the core schema and entity mappings against real Postgres. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class CoreSchemaTest {

    @Autowired
    TestEntityManager em;

    @Autowired
    LeagueRepository leagues;

    @Autowired
    SeasonRepository seasons;

    @Autowired
    TeamRepository teams;

    @Autowired
    PlayerRepository players;

    @Autowired
    PlayerStintRepository stints;

    League wnba;

    @BeforeEach
    void setUp() {
        wnba = new League("wnba", "WNBA", "basketball");
        wnba.updateDetails("WNBA", "basketball", "USA", true, Set.of(SeasonType.REGULAR));
        em.persist(wnba);
    }

    @Test
    void persistsAFullLeagueGraphAndFindsByNaturalKeys() {
        Conference west = em.persist(new Conference(wnba, "WEST", "Western Conference"));
        Season s2024 = em.persist(new Season(wnba, "2024", 2024));
        Season s2025 = em.persist(new Season(wnba, "2025", 2025));
        Team aces = em.persist(new Team(wnba, "LVA", "Las Vegas", "Aces"));
        TeamSeason acesSeason = em.persist(new TeamSeason(aces, s2025, west));
        em.persist(new TeamSeasonRecord(acesSeason, SeasonType.REGULAR, 30, 14, null));
        Player player = new Player("aja-wilson", "A'ja Wilson");
        player.updateBio("A'ja", "Wilson", "A'ja Wilson", 76, LocalDate.of(1996, 8, 8), "South Carolina", "USA");
        em.persist(player);
        em.persist(new PlayerStint(player, acesSeason, SeasonType.REGULAR, 1, "F", 40, 40));
        em.flush();
        em.clear();

        League found = leagues.findByCode("wnba").orElseThrow();
        assertThat(found.getSeasonTypes()).containsExactly(SeasonType.REGULAR);
        assertThat(leagues.findByDefaultLeagueTrue()).contains(found);
        assertThat(seasons.findFirstByLeagueOrderByStartYearDesc(found))
                .get().extracting(Season::getLabel).isEqualTo("2025");
        assertThat(seasons.findByLeagueOrderByStartYearDesc(found))
                .extracting(Season::getId).containsExactly(s2025.getId(), s2024.getId());
        assertThat(teams.findByLeagueAndAbbreviation(found, "LVA"))
                .get().extracting(Team::getFullName).isEqualTo("Las Vegas Aces");

        Player foundPlayer = players.findBySlug("aja-wilson").orElseThrow();
        assertThat(foundPlayer.getHeightInches()).isEqualTo(76);
        List<PlayerStint> playerStints = stints.findByPlayer(foundPlayer);
        assertThat(playerStints).singleElement().satisfies(stint -> {
            assertThat(stint.getGames()).isEqualTo(40);
            assertThat(stint.getTeamSeason().getConference().getCode()).isEqualTo("WEST");
        });
    }

    @Test
    void teamAbbreviationsAreUniquePerLeagueOnly() {
        League other = em.persist(new League("other", "Other League", "basketball"));
        em.persist(new Team(wnba, "NYL", "New York", "Liberty"));
        em.persist(new Team(other, "NYL", "New York", "Lightning")); // same abbreviation, other league
        em.flush();

        // IDENTITY ids make persist() insert immediately, so the violation surfaces there.
        assertThatThrownBy(() -> em.persistAndFlush(new Team(wnba, "NYL", "Brooklyn", "Duplicates")))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageContaining("team_league_abbreviation_uk");
    }

    @Test
    void playerSlugsAreGloballyUnique() {
        em.persistAndFlush(new Player("breanna-stewart", "Breanna Stewart"));

        assertThatThrownBy(() -> em.persistAndFlush(new Player("breanna-stewart", "Someone Else")))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageContaining("player_slug_uk");
    }

    @Test
    void rejectsMalformedSlugs() {
        assertThatThrownBy(() -> em.persistAndFlush(new Player("Not A Slug", "Bad Slug")))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageContaining("player_slug_format");
    }

    @Test
    void onlyOneLeagueCanBeTheDefault() {
        League second = new League("second", "Second", "basketball");
        second.updateDetails("Second", "basketball", null, true, Set.of(SeasonType.REGULAR));

        assertThatThrownBy(() -> em.persistAndFlush(second))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageContaining("league_single_default_uk");
    }
}
