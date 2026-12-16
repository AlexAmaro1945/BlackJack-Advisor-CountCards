package strategy;

import model.Action;
import model.Rules;
import model.StrategyCell;

/*
 * Motor da grelha visual.
 *
 * Mantém a grelha rápida.
 * A análise exata da mão atual é feita noutra classe.
 */
public class GridAdvisorEngine {

    private final BasicStrategyEngine basicStrategyEngine;
    private final DeviationEngine deviationEngine;

    public GridAdvisorEngine() {
        this.basicStrategyEngine = new BasicStrategyEngine();
        this.deviationEngine = new DeviationEngine();
    }

    public StrategyCell buildCell(String section,
                                  String rowLabel,
                                  String dealerLabel,
                                  double trueCount,
                                  Rules rules) {

        int dealerValue = dealerToValue(dealerLabel);

        Action baseAction = basicStrategyEngine.recommend(section, rowLabel, dealerValue, rules);

        Action finalAction = deviationEngine.apply(
                section,
                rowLabel,
                dealerValue,
                baseAction,
                trueCount,
                rules
        );

        double win = estimateWinProbability(section, rowLabel, dealerValue, finalAction, trueCount, rules);
        double push = estimatePushProbability(section, rowLabel, dealerValue, finalAction, rules);
        double lose = 100.0 - win - push;
        double playerEdge = estimatePlayerEdge(section, rowLabel, dealerValue, finalAction, trueCount, rules);

        if (lose < 0) {
            lose = 0;
        }

        return new StrategyCell(finalAction, win, push, lose, playerEdge);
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
            base = 25.0;
        }

        if (base < 5.0) {
            base = 5.0;
        }
        if (base > 75.0) {
            base = 75.0;
        }

        return base;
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

        return push;
    }

    private double estimatePlayerEdge(String section,
                                      String rowLabel,
                                      int dealerValue,
                                      Action action,
                                      double trueCount,
                                      Rules rules) {

        double edge = -0.5;

        edge += trueCount * 0.5;

        double win = estimateWinProbability(section, rowLabel, dealerValue, action, trueCount, rules);

        if (win < 20) {
            edge -= 1.5;
        } else if (win < 30) {
            edge -= 0.8;
        } else if (win > 45) {
            edge += 0.5;
        }

        if (action == Action.DOUBLE) {
            edge += 0.2;
        }
        if (action == Action.SPLIT) {
            edge += 0.3;
        }

        if (rules.isDealerHitsSoft17()) {
            edge -= 0.2;
        }

        if (rules.getNumberOfDecks() <= 2) {
            edge += 0.15;
        }

        if (action == Action.SURRENDER) {
            edge = -0.5;
        }

        return edge;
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
            case "10" -> 10;
            case "A" -> 11;
            default -> 0;
        };
    }
}