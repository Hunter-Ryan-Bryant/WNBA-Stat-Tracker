package com.hunterbryant.wnbastats.sport.basketball;

import com.hunterbryant.wnbastats.sport.StatKind;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.stereotype.Component;

/**
 * Who is eligible for a leaderboard. Rate stats need a minimum share of games played, and
 * percentages also need a minimum number of attempts per game, so a 2-for-2 shooter doesn't
 * lead FG%. Thresholds scale to each row's {@code max_games} because schedule length varies.
 *
 * <p>This is a simplified, documented policy, not the league's official one. Defaults are
 * configurable under {@code app.basketball.qualifiers.*}.
 */
@Component
class BbQualifierPolicy {

    @ConfigurationProperties("app.basketball.qualifiers")
    record Thresholds(
            @DefaultValue("0.5") double minGamesFraction,
            @DefaultValue("3.0") double minFgaPerGame,
            @DefaultValue("1.0") double minFg3aPerGame,
            @DefaultValue("1.5") double minFtaPerGame) {
    }

    /** The predicate builder plus a human-readable description (null when nothing applies). */
    record Qualifier(PredicateFactory predicates, String description) {
    }

    @FunctionalInterface
    interface PredicateFactory {
        List<Predicate> build(Root<? extends BbStatLineColumns> root, CriteriaBuilder cb);
    }

    private final Thresholds thresholds;

    BbQualifierPolicy(Thresholds thresholds) {
        this.thresholds = thresholds;
    }

    Thresholds thresholds() {
        return thresholds;
    }

    /**
     * @param qualified apply the eligibility rules for {@code field}
     * @param minGames  explicit games minimum, overriding the games-share rule (applies even
     *                  when {@code qualified} is false)
     */
    Qualifier forField(BbStatField field, boolean qualified, Integer minGames) {
        List<String> descriptions = new ArrayList<>();
        Double gamesFraction = null;
        if (minGames != null) {
            descriptions.add("at least " + minGames + " games played");
        } else if (qualified && field.kind() != StatKind.COUNT) {
            gamesFraction = thresholds.minGamesFraction();
            descriptions.add("at least " + percent(gamesFraction) + " of team games played");
        }

        String attemptsProperty = null;
        double attemptsPerGame = 0;
        if (qualified) {
            switch (field) {
                case FG_PCT, EFG_PCT, TS_PCT -> {
                    attemptsProperty = "fga";
                    attemptsPerGame = thresholds.minFgaPerGame();
                }
                case FG3_PCT -> {
                    attemptsProperty = "fg3a";
                    attemptsPerGame = thresholds.minFg3aPerGame();
                }
                case FT_PCT -> {
                    attemptsProperty = "fta";
                    attemptsPerGame = thresholds.minFtaPerGame();
                }
                default -> {
                }
            }
            if (attemptsProperty != null) {
                descriptions.add("at least " + number(attemptsPerGame) + " " + attemptsProperty.toUpperCase(Locale.ROOT)
                        + " per game");
            }
        }

        Double fraction = gamesFraction;
        String attempts = attemptsProperty;
        double perGame = attemptsPerGame;
        PredicateFactory factory = (root, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (minGames != null) {
                predicates.add(cb.ge(root.get("games"), minGames));
            } else if (fraction != null) {
                predicates.add(cb.ge(root.<Number>get("games"), cb.prod(root.<Number>get("maxGames"), fraction)));
                predicates.add(cb.gt(root.<Number>get("games"), 0));
            }
            if (attempts != null) {
                predicates.add(cb.ge(root.<Number>get(attempts), cb.prod(root.<Number>get("games"), perGame)));
                predicates.add(cb.gt(root.<Number>get(attempts), 0));
            }
            return predicates;
        };
        return new Qualifier(factory, descriptions.isEmpty() ? null : String.join("; ", descriptions));
    }

    private static String percent(double fraction) {
        return Math.round(fraction * 100) + "%";
    }

    private static String number(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }
}
