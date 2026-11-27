package com.hunterbryant.wnbastats;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Every endpoint through the full MVC stack (filters, validation, error handling, JSON). */
class ApiIntegrationTest extends SampleDataTest {

    @Autowired
    MockMvcTester mvc;

    private MvcTestResult get(String uri) {
        return mvc.get().uri(uri).exchange();
    }

    @Nested
    class Leagues {

        @Test
        void listsLeaguesDefaultFirstWithCoverage() {
            assertThat(get("/api/v1/leagues")).hasStatusOk().bodyJson().satisfies(json -> {
                assertThat(json).extractingPath("$[*].code").asArray().containsExactly("wnba", "testbb");
                assertThat(json).extractingPath("$[0].defaultLeague").isEqualTo(true);
                assertThat(json).extractingPath("$[0].sportName").isEqualTo("Basketball");
                assertThat(json).extractingPath("$[0].coverage.fromSeason").isEqualTo("2023");
                assertThat(json).extractingPath("$[0].latestSeason").isEqualTo("2025");
            });
        }

        @Test
        void listsSeasonsNewestFirst() {
            assertThat(get("/api/v1/leagues/wnba/seasons")).hasStatusOk().bodyJson().satisfies(json -> {
                assertThat(json).extractingPath("$[*].label").asArray().containsExactly("2025", "2024", "2023");
                assertThat(json).extractingPath("$[*].latest").asArray().containsExactly(true, false, false);
                assertThat(json).extractingPath("$[0].gamesScheduledRegular").isEqualTo(44);
            });
        }
    }

    @Nested
    class Stats {

        @Test
        void defaultsToLatestSeasonQualifiedPpgLeaders() {
            assertThat(get("/api/v1/leagues/wnba/stats/players?size=5")).hasStatusOk().bodyJson().satisfies(json -> {
                assertThat(json).extractingPath("$.season").isEqualTo("2025");
                assertThat(json).extractingPath("$.sort").isEqualTo("ppg");
                assertThat(json).extractingPath("$.direction").isEqualTo("desc");
                assertThat(json).extractingPath("$.qualifier").isEqualTo("at least 50% of team games played");
                assertThat(json).extractingPath("$.content[*].rank").asArray().containsExactly(1, 2, 3, 4, 5);
                assertThat(json).extractingPath("$.content[0].stats.ppg").isNotNull();
            });
        }

        @Test
        void ranksContinueAcrossPages() {
            assertThat(get("/api/v1/leagues/wnba/stats/players?size=5&page=2")).hasStatusOk().bodyJson()
                    .extractingPath("$.content[0].rank").isEqualTo(11);
        }

        @Test
        void careerScopeHasNoSeason() {
            assertThat(get("/api/v1/leagues/wnba/stats/players?scope=CAREER&sort=points&size=3")).hasStatusOk()
                    .bodyJson().satisfies(json -> {
                        assertThat(json).extractingPath("$.season").isNull();
                        assertThat(json).extractingPath("$.content[0].season").isNull();
                        assertThat(json).extractingPath("$.content[0].seasonsPlayed").isNotNull();
                    });
        }

        @Test
        void leadersReturnOneBoardPerFeaturedStat() {
            assertThat(get("/api/v1/leagues/wnba/stats/leaders?limit=3")).hasStatusOk().bodyJson().satisfies(json -> {
                assertThat(json).extractingPath("$.boards[*].field.key").asArray()
                        .containsExactly("ppg", "rpg", "apg", "spg", "bpg", "fg_pct", "fg3_pct", "ft_pct");
                assertThat(json).extractingPath("$.boards[0].leaders").asArray().hasSize(3);
            });
            assertThat(get("/api/v1/leagues/wnba/stats/leaders?stats=points,nope")).hasStatus(HttpStatus.BAD_REQUEST);
        }

        @Test
        void fieldsDescribeTheSport() {
            assertThat(get("/api/v1/leagues/wnba/stats/fields")).hasStatusOk().bodyJson().satisfies(json -> {
                assertThat(json).extractingPath("$.sport").isEqualTo("basketball");
                assertThat(json).extractingPath("$.defaultSort").isEqualTo("ppg");
                assertThat(json).extractingPath("$.fields[*].key").asArray().contains("ppg", "fg3_pct", "ts_pct");
                assertThat(json).extractingPath("$.standingsColumns[*].key").asArray()
                        .containsExactly("wins", "losses", "win_pct", "games_behind");
                assertThat(json).extractingPath("$.positions").asArray().contains("G", "F", "C");
            });
        }
    }

    @Nested
    class TeamsAndStandings {

        @Test
        void standingsAreGroupedByConferenceWithGamesBehind() {
            assertThat(get("/api/v1/leagues/wnba/standings?season=2024")).hasStatusOk().bodyJson().satisfies(json -> {
                assertThat(json).extractingPath("$.groups[*].code").asArray().containsExactly("EAST", "WEST");
                assertThat(json).extractingPath("$.groups[0].rows[0].team.abbreviation").isEqualTo("HBR");
                assertThat(json).extractingPath("$.groups[0].rows[0].values.games_behind").isEqualTo(0.0);
                assertThat(json).extractingPath("$.groups[0].rows[*].rank").asArray().containsExactly(1, 2, 3);
            });
        }

        @Test
        void leaguesWithoutConferencesHaveOneGroup() {
            assertThat(get("/api/v1/leagues/testbb/standings")).hasStatusOk().bodyJson().satisfies(json -> {
                assertThat(json).extractingPath("$.groups").asArray().hasSize(1);
                assertThat(json).extractingPath("$.groups[0].code").isNull();
                assertThat(json).extractingPath("$.groups[0].name").isEqualTo("League");
            });
        }

        @Test
        void teamDetailIncludesStandingsPlacement() {
            assertThat(get("/api/v1/leagues/wnba/teams/HBR?season=2024")).hasStatusOk().bodyJson().satisfies(json -> {
                assertThat(json).extractingPath("$.fullName").isEqualTo("Harbor City Hurricanes");
                assertThat(json).extractingPath("$.wins").isEqualTo(24);
                assertThat(json).extractingPath("$.standing.groupCode").isEqualTo("EAST");
                assertThat(json).extractingPath("$.standing.rank").isEqualTo(1);
            });
        }

        @Test
        void rosterShowsTeamStintsOnly() {
            assertThat(get("/api/v1/leagues/wnba/teams/MVS/roster?season=2024")).hasStatusOk().bodyJson()
                    .satisfies(json -> {
                        assertThat(json).extractingPath("$[?(@.player.slug == '" + TRADED + "')].stats.games")
                                .asArray().containsExactly(18);
                        assertThat(json).extractingPath("$[*].teams[0]").asArray().containsOnly("MVS");
                    });
        }

        @Test
        void historyStartsWhenTheTeamJoined() {
            assertThat(get("/api/v1/leagues/wnba/teams/BSW/history")).hasStatusOk().bodyJson()
                    .extractingPath("$[*].season").asArray().containsExactly("2025");
            assertThat(get("/api/v1/leagues/wnba/teams/HBR/history")).hasStatusOk().bodyJson()
                    .extractingPath("$[*].season").asArray().containsExactly("2025", "2024", "2023");
        }

        @Test
        void teamsThatDidNotPlayThatSeasonAre404() {
            assertThat(get("/api/v1/leagues/wnba/teams/BSW?season=2023")).hasStatus(HttpStatus.NOT_FOUND);
            assertThat(get("/api/v1/leagues/wnba/teams/ZZZ")).hasStatus(HttpStatus.NOT_FOUND);
        }
    }

    @Nested
    class Players {

        @Test
        void searchesByNameAndLeague() {
            assertThat(get("/api/v1/players?q=ABERN")).hasStatusOk().bodyJson().satisfies(json -> {
                assertThat(json).extractingPath("$.content[*].slug").asArray().containsExactly(TRADED);
                assertThat(json).extractingPath("$.content[0].leagues").asArray().containsExactly("wnba");
            });
            assertThat(get("/api/v1/players?league=testbb")).hasStatusOk().bodyJson()
                    .extractingPath("$.totalElements").isEqualTo(4);
            assertThat(get("/api/v1/players?q=" + "%25")).hasStatusOk().bodyJson()
                    .extractingPath("$.totalElements").as("'%' is matched literally").isEqualTo(0);
        }

        @Test
        void profileGroupsSeasonsByLeagueWithStints() {
            assertThat(get("/api/v1/players/" + TRADED)).hasStatusOk().bodyJson().satisfies(json -> {
                assertThat(json).extractingPath("$.leagues[*].league").asArray().containsExactly("wnba");
                assertThat(json).extractingPath("$.leagues[0].coverage.toSeason").isEqualTo("2025");
                assertThat(json).extractingPath("$.leagues[0].seasons[*].season").asArray()
                        .containsExactly("2023", "2024", "2025");
                assertThat(json).extractingPath("$.leagues[0].seasons[1].stints[*].team").asArray()
                        .containsExactly("HBR", "MVS");
                assertThat(json).extractingPath("$.leagues[0].career.seasonsPlayed").isEqualTo(3);
            });
        }

        @Test
        void sharedPlayerHasOneProfileWithTwoLeaguesDefaultFirst() {
            assertThat(get("/api/v1/players/" + SHARED)).hasStatusOk().bodyJson().satisfies(json -> {
                assertThat(json).extractingPath("$.leagues[*].league").asArray().containsExactly("wnba", "testbb");
                assertThat(json).extractingPath("$.heightInches").isNotNull();
            });
        }

        @Test
        void trendDefaultsToTheDefaultLeagueForMultiLeaguePlayers() {
            assertThat(get("/api/v1/players/" + SHARED + "/trend?stats=ppg,rpg")).hasStatusOk().bodyJson()
                    .satisfies(json -> {
                        assertThat(json).extractingPath("$.league").isEqualTo("wnba");
                        assertThat(json).extractingPath("$.points[*].season").asArray().containsExactly("2023", "2024", "2025");
                        assertThat(json).extractingPath("$.points[0].values.ppg").isNotNull();
                    });
            assertThat(get("/api/v1/players/" + SHARED + "/trend?league=testbb")).hasStatusOk().bodyJson()
                    .extractingPath("$.points").asArray().hasSize(1);
            assertThat(get("/api/v1/players/" + TRADED + "/trend?league=testbb")).hasStatus(HttpStatus.NOT_FOUND);
        }

        @Test
        void unknownPlayerIs404() {
            assertThat(get("/api/v1/players/nobody-here")).hasStatus(HttpStatus.NOT_FOUND)
                    .bodyJson().extractingPath("$.resource").isEqualTo("player");
        }
    }

    @Nested
    class Compare {

        @Test
        void comparesTheLatestSeasonByDefault() {
            assertThat(get("/api/v1/leagues/wnba/compare?players=" + TRADED + "," + MISSED_SEASON)).hasStatusOk()
                    .bodyJson().satisfies(json -> {
                        assertThat(json).extractingPath("$.season").isEqualTo("2025");
                        assertThat(json).extractingPath("$.players[*].player.slug").asArray()
                                .containsExactly(TRADED, MISSED_SEASON);
                        assertThat(json).extractingPath("$.players[1].trend[*].season").asArray()
                                .containsExactly("2023", "2025");
                        assertThat(json).extractingPath("$.fields").asArray().isNotEmpty();
                    });
        }

        @Test
        void aPlayerWithoutThatSeasonHasANullLine() {
            assertThat(get("/api/v1/leagues/wnba/compare?season=2024&players=" + TRADED + "," + MISSED_SEASON))
                    .hasStatusOk().bodyJson().extractingPath("$.players[1].line").isNull();
        }

        @Test
        void comparesCareers() {
            assertThat(get("/api/v1/leagues/wnba/compare?season=career&players=" + TRADED + "," + MISSED_SEASON))
                    .hasStatusOk().bodyJson().extractingPath("$.players[*].line.seasonsPlayed").asArray()
                    .containsExactly(3, 2);
        }

        @Test
        void needsTwoToFourKnownPlayers() {
            assertThat(get("/api/v1/leagues/wnba/compare?players=" + TRADED)).hasStatus(HttpStatus.BAD_REQUEST);
            assertThat(get("/api/v1/leagues/wnba/compare?players=" + TRADED + "," + TRADED)).hasStatus(HttpStatus.BAD_REQUEST);
            assertThat(get("/api/v1/leagues/wnba/compare?players=a,b,c,d,e")).hasStatus(HttpStatus.BAD_REQUEST);
            assertThat(get("/api/v1/leagues/wnba/compare?players=" + TRADED + ",ghost-one,ghost-two"))
                    .hasStatus(HttpStatus.NOT_FOUND).bodyJson().extractingPath("$.key").isEqualTo("ghost-one, ghost-two");
        }
    }

    @Nested
    class Errors {

        @Test
        void unknownLeagueIs404ProblemDetail() {
            assertThat(get("/api/v1/leagues/nope/standings")).hasStatus(HttpStatus.NOT_FOUND)
                    .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                    .bodyJson().extractingPath("$.detail").isEqualTo("League 'nope' was not found");
        }

        @Test
        void invalidParametersAreListed() {
            assertThat(get("/api/v1/leagues/wnba/stats/players?size=500&page=-1&dir=sideways"))
                    .hasStatus(HttpStatus.BAD_REQUEST).bodyJson()
                    .extractingPath("$.errors[*].parameter").asArray().containsExactlyInAnyOrder("size", "page", "dir");
        }

        @Test
        void unknownSortAndEnumValuesAreExplained() {
            assertThat(get("/api/v1/leagues/wnba/stats/players?sort=bogus")).hasStatus(HttpStatus.BAD_REQUEST)
                    .bodyJson().extractingPath("$.errors[0].parameter").isEqualTo("sort");
            assertThat(get("/api/v1/leagues/wnba/standings?seasonType=BANANA")).hasStatus(HttpStatus.BAD_REQUEST)
                    .bodyJson().extractingPath("$.detail")
                    .isEqualTo("seasonType must be one of [REGULAR, PLAYOFFS], got 'BANANA'");
        }

        @Test
        void playoffsAreNotAvailableYet() {
            assertThat(get("/api/v1/leagues/wnba/standings?seasonType=PLAYOFFS")).hasStatus(HttpStatus.BAD_REQUEST)
                    .bodyJson().extractingPath("$.errors[0].parameter").isEqualTo("seasonType");
        }

        @Test
        void unknownSeasonIs404() {
            assertThat(get("/api/v1/leagues/wnba/standings?season=1999")).hasStatus(HttpStatus.NOT_FOUND);
        }
    }

    @Nested
    class Http {

        @Test
        void responsesAreCacheableAndConditional() {
            MvcTestResult first = get("/api/v1/leagues/wnba/standings");
            String etag = first.getResponse().getHeader(HttpHeaders.ETAG);

            assertThat(first).hasStatusOk();
            assertThat(first.getResponse().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("max-age=300, public");
            assertThat(etag).isNotBlank();
            assertThat(mvc.get().uri("/api/v1/leagues/wnba/standings").header(HttpHeaders.IF_NONE_MATCH, etag))
                    .hasStatus(HttpStatus.NOT_MODIFIED);
        }

        @Test
        void corsAllowsOnlyTheConfiguredOrigin() {
            MvcTestResult allowed = mvc.options().uri("/api/v1/leagues")
                    .header(HttpHeaders.ORIGIN, "https://frontend.example")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                    .exchange();
            assertThat(allowed).hasStatusOk();
            assertThat(allowed.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
                    .isEqualTo("https://frontend.example");
            assertThat(mvc.options().uri("/api/v1/leagues")
                    .header(HttpHeaders.ORIGIN, "https://evil.example")
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                    .hasStatus(HttpStatus.FORBIDDEN);
        }

        @Test
        void theBareUrlRedirectsToTheApiDocs() {
            assertThat(get("/")).hasStatus3xxRedirection().hasRedirectedUrl("/swagger-ui.html");
        }
    }
}
