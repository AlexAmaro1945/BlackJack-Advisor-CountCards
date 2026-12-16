package strategy;

import model.Action;
import model.ActionOutcome;
import model.Card;
import model.Hand;
import model.HandAnalysisResult;
import model.Rules;

import java.lang.reflect.Method;
import java.util.EnumMap;
import java.util.List;

public class ApproxHandAnalysisEngine {

    private final BasicStrategyEngine basicStrategyEngine;
    private final DeviationEngine deviationEngine;

    public ApproxHandAnalysisEngine() {
        this.basicStrategyEngine = new BasicStrategyEngine();
        this.deviationEngine = new DeviationEngine();
    }

    public HandAnalysisResult analyze(Hand playerHand,
                                      Card dealerUpCard,
                                      double trueCount,
                                      Rules rules,
                                      String engineDescription) {

        String section = detectSection(playerHand);
        String rowLabel = detectRowLabel(playerHand, section);
        int dealerValue = dealerToValue(normalizeRank(dealerUpCard));
        String dealerLabel = dealerToLabel(dealerValue);

        Action baseAction = basicStrategyEngine.recommend(section, rowLabel, dealerValue, rules);
        Action finalRecommended = deviationEngine.apply(
                section,
                rowLabel,
                dealerValue,
                baseAction,
                trueCount,
                rules
        );

        EnumMap<Action, ActionOutcome> outcomes = new EnumMap<>(Action.class);

        for (Action action : Action.values()) {
            if (!isLegal(action, playerHand, rules)) {
                outcomes.put(action, ActionOutcome.illegal(action));
                continue;
            }

            ActionOutcome outcome = buildApproxOutcome(
                    action,
                    section,
                    rowLabel,
                    dealerValue,
                    trueCount,
                    rules,
                    finalRecommended
            );

            outcomes.put(action, outcome);
        }

        Action bestAction = chooseBestAction(outcomes, finalRecommended);

        return new HandAnalysisResult(
                outcomes,
                bestAction,
                engineDescription
        );
    }

    private Action chooseBestAction(EnumMap<Action, ActionOutcome> outcomes,
                                    Action fallback) {
        Action best = null;
        double bestEv = Double.NEGATIVE_INFINITY;

        for (var entry : outcomes.entrySet()) {
            ActionOutcome outcome = entry.getValue();
            if (!outcome.isLegal()) {
                continue;
            }

            if (outcome.getEv() > bestEv) {
                bestEv = outcome.getEv();
                best = entry.getKey();
            }
        }

        return best != null ? best : fallback;
    }

    private ActionOutcome buildApproxOutcome(Action action,
                                             String section,
                                             String rowLabel,
                                             int dealerValue,
                                             double trueCount,
                                             Rules rules,
                                             Action finalRecommended) {

        double win = estimateWinProbability(section, rowLabel, dealerValue, action, trueCount, rules);
        double push = estimatePushProbability(section, rowLabel, dealerValue, action, rules);
        double lose = 1.0 - win - push;

        if (lose < 0.0) {
            lose = 0.0;
        }

        /*
         * EV em unidades de aposta.
         */
        double ev = switch (action) {
            case STAND, HIT -> win - lose;
            case DOUBLE -> 2.0 * (win - lose);
            case SPLIT -> (win - lose) + 0.12;
            case SURRENDER -> -0.5;
        };

        /*
         * Dá um ligeiro bónus à ação recomendada pelo motor de desvios
         * para manter coerência no modo approx.
         */
        if (action == finalRecommended && action != Action.SURRENDER) {
            ev += 0.02;
        }

        /*
         * Ajustes pequenos.
         */
        if (action == Action.DOUBLE && win < 0.40) {
            ev -= 0.08;
        }

        if (action == Action.SPLIT && section.equals("PAIRS")) {
            ev += 0.03;
        }

        if (action == Action.SURRENDER) {
            win = 0.0;
            push = 0.0;
            lose = 1.0;
        }

        return ActionOutcome.of(action, win, push, lose, ev);
    }

    private boolean isLegal(Action action, Hand playerHand, Rules rules) {
        List<Card> cards = playerHand.getCards();
        boolean twoCards = cards.size() == 2;
        boolean pair = isPair(cards);

        return switch (action) {
            case STAND, HIT -> true;
            case DOUBLE -> twoCards;
            case SPLIT -> twoCards && pair;
            case SURRENDER -> twoCards && rules.isSurrenderAllowed();
        };
    }

    private String detectSection(Hand hand) {
        List<Card> cards = hand.getCards();

        if (cards.size() == 2 && isPair(cards)) {
            return "PAIRS";
        }

        int total = hardTotal(cards);
        if (isSoft(cards)) {
            return "SOFT";
        }

        return "HARD";
    }

    private String detectRowLabel(Hand hand, String section) {
        List<Card> cards = hand.getCards();

        if (section.equals("PAIRS")) {
            String r = normalizeRank(cards.get(0));
            return pairRowLabel(r);
        }

        if (section.equals("SOFT")) {
            return softRowLabel(cards);
        }

        int total = hardTotal(cards);

        if (total >= 17) return "17+";
        if (total == 16) return "16";
        if (total == 15) return "15";
        if (total == 14) return "14";
        if (total == 13) return "13";
        if (total == 12) return "12";
        if (total == 11) return "11";
        if (total == 10) return "10";
        if (total == 9) return "9";
        return "5 thru 8";
    }

    private String pairRowLabel(String rank) {
        return switch (rank) {
            case "A" -> "A,A";
            case "10", "J", "Q", "K" -> "10,10";
            case "9" -> "9,9";
            case "8" -> "8,8";
            case "7" -> "7,7";
            case "6" -> "6,6";
            case "5" -> "5,5";
            case "4" -> "4,4";
            case "3" -> "3,3";
            case "2" -> "2,2";
            default -> rank + "," + rank;
        };
    }

    private String softRowLabel(List<Card> cards) {
        int nonAceValue = 0;
        for (Card c : cards) {
            String rank = normalizeRank(c);
            if (!rank.equals("A")) {
                nonAceValue += rankToValue(rank);
            }
        }

        return switch (nonAceValue) {
            case 9 -> "A,9";
            case 8 -> "A,8";
            case 7 -> "A,7";
            case 6 -> "A,6";
            case 5 -> "A,5";
            case 4 -> "A,4";
            case 3 -> "A,3";
            case 2 -> "A,2";
            default -> "A,2";
        };
    }

    private boolean isPair(List<Card> cards) {
        if (cards.size() != 2) {
            return false;
        }

        String r1 = normalizeRank(cards.get(0));
        String r2 = normalizeRank(cards.get(1));

        if (isTenValue(r1) && isTenValue(r2)) {
            return true;
        }

        return r1.equals(r2);
    }

    private boolean isSoft(List<Card> cards) {
        int aces = 0;
        int total = 0;

        for (Card c : cards) {
            String rank = normalizeRank(c);
            if (rank.equals("A")) {
                aces++;
                total += 1;
            } else {
                total += rankToValue(rank);
            }
        }

        return aces > 0 && total + 10 <= 21;
    }

    private int hardTotal(List<Card> cards) {
        int total = 0;
        for (Card c : cards) {
            total += rankToValue(normalizeRank(c));
        }
        return total;
    }

    private double estimateWinProbability(String section,
                                          String rowLabel,
                                          int dealerValue,
                                          Action action,
                                          double trueCount,
                                          Rules rules) {

        double base;

        if (section.equals("HARD")) {
            base = getHardBaseWin(rowLabel);
        } else if (section.equals("SOFT")) {
            base = getSoftBaseWin(rowLabel);
        } else {
            base = getPairBaseWin(rowLabel);
        }

        base += getDealerAdjustment(dealerValue);
        base += getActionAdjustment(action);
        base += trueCount * 0.7;

        if (rules.isDealerHitsSoft17()) {
            base -= 0.6;
        }

        if (rules.isDoubleAfterSplitAllowed() && section.equals("PAIRS")) {
            base += 0.4;
        }

        if (rules.getNumberOfDecks() <= 2) {
            base += 0.5;
        } else if (rules.getNumberOfDecks() >= 6) {
            base -= 0.2;
        }

        if (action == Action.SURRENDER) {
            base = 0.0;
        }

        if (base < 5.0) base = 5.0;
        if (base > 75.0) base = 75.0;

        return base / 100.0;
    }

    private double estimatePushProbability(String section,
                                           String rowLabel,
                                           int dealerValue,
                                           Action action,
                                           Rules rules) {

        if (action == Action.SURRENDER) {
            return 0.0;
        }

        double push = 8.0;

        if (section.equals("HARD") && rowLabel.equals("17+")) {
            push = 10.0;
        }

        if (section.equals("SOFT") && (rowLabel.equals("A,9") || rowLabel.equals("A,8"))) {
            push = 9.0;
        }

        if (action == Action.SPLIT) {
            push -= 1.0;
        }

        if (rules.isDealerHitsSoft17()) {
            push -= 0.3;
        }

        if (push < 3.0) {
            push = 3.0;
        }

        return push / 100.0;
    }

    private double getHardBaseWin(String rowLabel) {
        return switch (rowLabel) {
            case "17+" -> 54.0;
            case "16" -> 33.0;
            case "15" -> 31.0;
            case "14" -> 29.0;
            case "13" -> 28.0;
            case "12" -> 26.0;
            case "11" -> 44.0;
            case "10" -> 40.0;
            case "9" -> 34.0;
            default -> 18.0;
        };
    }

    private double getSoftBaseWin(String rowLabel) {
        return switch (rowLabel) {
            case "A,9" -> 54.0;
            case "A,8" -> 50.0;
            case "A,7" -> 43.0;
            case "A,6" -> 36.0;
            case "A,5" -> 34.0;
            case "A,4" -> 33.0;
            case "A,3" -> 32.0;
            case "A,2" -> 31.0;
            default -> 30.0;
        };
    }

    private double getPairBaseWin(String rowLabel) {
        return switch (rowLabel) {
            case "A,A" -> 48.0;
            case "10,10" -> 56.0;
            case "9,9" -> 44.0;
            case "8,8" -> 32.0;
            case "7,7" -> 30.0;
            case "6,6" -> 28.0;
            case "5,5" -> 39.0;
            case "4,4" -> 24.0;
            case "3,3" -> 23.0;
            case "2,2" -> 22.0;
            default -> 25.0;
        };
    }

    private double getDealerAdjustment(int dealerValue) {
        return switch (dealerValue) {
            case 2 -> 2.0;
            case 3 -> 4.0;
            case 4 -> 6.0;
            case 5 -> 8.0;
            case 6 -> 9.0;
            case 7 -> 4.0;
            case 8 -> 1.0;
            case 9 -> -4.0;
            case 10 -> -10.0;
            case 11 -> -12.0;
            default -> 0.0;
        };
    }

    private double getActionAdjustment(Action action) {
        return switch (action) {
            case HIT -> 0.0;
            case STAND -> 0.5;
            case DOUBLE -> 1.0;
            case SPLIT -> 1.5;
            case SURRENDER -> -8.0;
        };
    }

    private int dealerToValue(String dealerLabel) {
        return switch (dealerLabel) {
            case "2" -> 2;
            case "3" -> 3;
            case "4" -> 4;
            case "5" -> 5;
            case "6" -> 6;
            case "7" -> 7;
            case "8" -> 8;
            case "9" -> 9;
            case "10", "J", "Q", "K", "T" -> 10;
            case "A" -> 11;
            default -> 0;
        };
    }

    private String dealerToLabel(int dealerValue) {
        return dealerValue == 11 ? "A" : String.valueOf(dealerValue);
    }

    private boolean isTenValue(String rank) {
        return rank.equals("10") || rank.equals("T") || rank.equals("J") || rank.equals("Q") || rank.equals("K");
    }

    private int rankToValue(String rank) {
        return switch (rank) {
            case "A" -> 1;
            case "K", "Q", "J", "10", "T" -> 10;
            case "9" -> 9;
            case "8" -> 8;
            case "7" -> 7;
            case "6" -> 6;
            case "5" -> 5;
            case "4" -> 4;
            case "3" -> 3;
            case "2" -> 2;
            default -> 0;
        };
    }

    private String normalizeRank(Card card) {
        try {
            Method method = card.getClass().getMethod("getRank");
            Object rank = method.invoke(card);
            if (rank != null) {
                return normalizeRawRank(rank.toString());
            }
        } catch (Exception ignored) {
        }

        return normalizeRawRank(String.valueOf(card));
    }

    private String normalizeRawRank(String raw) {
        String value = raw.trim().toUpperCase();

        value = value.replace("♠", "")
                .replace("♥", "")
                .replace("♦", "")
                .replace("♣", "")
                .replace("_OF_SPADES", "")
                .replace("_OF_HEARTS", "")
                .replace("_OF_DIAMONDS", "")
                .replace("_OF_CLUBS", "")
                .replace(" OF SPADES", "")
                .replace(" OF HEARTS", "")
                .replace(" OF DIAMONDS", "")
                .replace(" OF CLUBS", "")
                .trim();

        if (value.equals("ACE") || value.equals("A")) return "A";
        if (value.equals("KING") || value.equals("K")) return "K";
        if (value.equals("QUEEN") || value.equals("Q")) return "Q";
        if (value.equals("JACK") || value.equals("J") ) return "J";
        if (value.equals("TEN") || value.equals("10") || value.equals("T")) return "10";
        if (value.equals("NINE") || value.equals("9")) return "9";
        if (value.equals("EIGHT") || value.equals("8")) return "8";
        if (value.equals("SEVEN") || value.equals("7")) return "7";
        if (value.equals("SIX") || value.equals("6")) return "6";
        if (value.equals("FIVE") || value.equals("5")) return "5";
        if (value.equals("FOUR") || value.equals("4")) return "4";
        if (value.equals("THREE") || value.equals("3")) return "3";
        if (value.equals("TWO") || value.equals("2")) return "2";

        return value;
    }
}