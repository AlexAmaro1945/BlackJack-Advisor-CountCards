package strategy;

import model.Action;
import model.Rules;

/*
 * Basic strategy de referência para a grelha.
 *
 * A análise exata da mão atual não depende desta classe.
 * Esta classe continua útil para a grelha visual.
 */
public class BasicStrategyEngine {

    public Action recommend(String section, String rowLabel, int dealerValue, Rules rules) {

        return switch (section) {
            case "HARD" -> getHardAction(rowLabel, dealerValue, rules);
            case "SOFT" -> getSoftAction(rowLabel, dealerValue, rules);
            case "PAIRS" -> getPairAction(rowLabel, dealerValue, rules);
            default -> Action.HIT;
        };
    }

    private Action getHardAction(String rowLabel, int dealerValue, Rules rules) {

        if (rowLabel.equals("17+")) {
            return Action.STAND;
        }

        if (rowLabel.equals("16")) {
            if (rules.isSurrenderAllowed() && (dealerValue == 9 || dealerValue == 10 || dealerValue == 11)) {
                return Action.SURRENDER;
            }
            if (dealerValue >= 2 && dealerValue <= 6) {
                return Action.STAND;
            }
            return Action.HIT;
        }

        if (rowLabel.equals("15")) {
            if (rules.isSurrenderAllowed() && dealerValue == 10) {
                return Action.SURRENDER;
            }
            if (dealerValue >= 2 && dealerValue <= 6) {
                return Action.STAND;
            }
            return Action.HIT;
        }

        if (rowLabel.equals("14") || rowLabel.equals("13")) {
            if (dealerValue >= 2 && dealerValue <= 6) {
                return Action.STAND;
            }
            return Action.HIT;
        }

        if (rowLabel.equals("12")) {
            if (dealerValue >= 4 && dealerValue <= 6) {
                return Action.STAND;
            }
            return Action.HIT;
        }

        if (rowLabel.equals("11")) {
            return Action.DOUBLE;
        }

        if (rowLabel.equals("10")) {
            if (dealerValue >= 2 && dealerValue <= 9) {
                return Action.DOUBLE;
            }
            return Action.HIT;
        }

        if (rowLabel.equals("9")) {
            if (dealerValue >= 3 && dealerValue <= 6) {
                return Action.DOUBLE;
            }

            if (rules.isDealerHitsSoft17() && dealerValue == 2) {
                return Action.DOUBLE;
            }

            return Action.HIT;
        }

        return Action.HIT;
    }

    private Action getSoftAction(String rowLabel, int dealerValue, Rules rules) {

        if (rowLabel.equals("A,9")) {
            return Action.STAND;
        }

        if (rowLabel.equals("A,8")) {
            if (rules.isDealerHitsSoft17() && dealerValue == 6) {
                return Action.DOUBLE;
            }
            return Action.STAND;
        }

        if (rowLabel.equals("A,7")) {
            if (dealerValue >= 3 && dealerValue <= 6) {
                return Action.DOUBLE;
            }

            if (dealerValue == 2 || dealerValue == 7 || dealerValue == 8) {
                return Action.STAND;
            }

            if (!rules.isDealerHitsSoft17() && dealerValue == 11) {
                return Action.STAND;
            }

            return Action.HIT;
        }

        if (rowLabel.equals("A,6") || rowLabel.equals("A,5")) {
            if (dealerValue >= 4 && dealerValue <= 6) {
                return Action.DOUBLE;
            }
            return Action.HIT;
        }

        if (rowLabel.equals("A,4") || rowLabel.equals("A,3")) {
            if (dealerValue >= 5 && dealerValue <= 6) {
                return Action.DOUBLE;
            }
            return Action.HIT;
        }

        if (rowLabel.equals("A,2")) {
            if (dealerValue >= 5 && dealerValue <= 6) {
                return Action.DOUBLE;
            }
            return Action.HIT;
        }

        return Action.HIT;
    }

    private Action getPairAction(String rowLabel, int dealerValue, Rules rules) {

        if (rowLabel.equals("A,A")) {
            return Action.SPLIT;
        }

        if (rowLabel.equals("10,10")) {
            return Action.STAND;
        }

        if (rowLabel.equals("9,9")) {
            if ((dealerValue >= 2 && dealerValue <= 6) || dealerValue == 8 || dealerValue == 9) {
                return Action.SPLIT;
            }
            return Action.STAND;
        }

        if (rowLabel.equals("8,8")) {
            if (rules.isSurrenderAllowed() && dealerValue == 11) {
                return Action.SURRENDER;
            }
            return Action.SPLIT;
        }

        if (rowLabel.equals("7,7")) {
            if (dealerValue >= 2 && dealerValue <= 7) {
                return Action.SPLIT;
            }
            return Action.HIT;
        }

        if (rowLabel.equals("6,6")) {
            if (dealerValue >= 2 && dealerValue <= 6) {
                return Action.SPLIT;
            }
            return Action.HIT;
        }

        if (rowLabel.equals("5,5")) {
            if (dealerValue >= 2 && dealerValue <= 9) {
                return Action.DOUBLE;
            }
            return Action.HIT;
        }

        if (rowLabel.equals("4,4")) {
            if (rules.isDoubleAfterSplitAllowed() && (dealerValue == 5 || dealerValue == 6)) {
                return Action.SPLIT;
            }
            return Action.HIT;
        }

        if (rowLabel.equals("3,3") || rowLabel.equals("2,2")) {
            if (rules.isDoubleAfterSplitAllowed()) {
                if (dealerValue >= 2 && dealerValue <= 7) {
                    return Action.SPLIT;
                }
            } else {
                if (dealerValue >= 4 && dealerValue <= 7) {
                    return Action.SPLIT;
                }
            }
            return Action.HIT;
        }

        return Action.HIT;
    }
}