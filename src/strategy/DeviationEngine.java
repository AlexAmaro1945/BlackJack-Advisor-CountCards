package strategy;

import model.Action;
import model.Rules;

/*
 * Desvios simples de índice para a grelha visual.
 *
 * A análise exata da mão atual é feita por EV e não por esta classe.
 */
public class DeviationEngine {

    public Action apply(String section,
                        String rowLabel,
                        int dealerValue,
                        Action baseAction,
                        double trueCount,
                        Rules rules) {

        if (!section.equals("HARD")) {
            return baseAction;
        }

        if (baseAction == Action.SURRENDER) {
            return baseAction;
        }

        if (rowLabel.equals("16") && dealerValue == 10) {
            if (rules.isSurrenderAllowed() && trueCount < 0) {
                return Action.SURRENDER;
            }
            if (trueCount >= 0) {
                return Action.STAND;
            }
            return Action.HIT;
        }

        if (rowLabel.equals("15") && dealerValue == 10) {
            if (trueCount >= 4) {
                return Action.STAND;
            }
            if (rules.isSurrenderAllowed()) {
                return Action.SURRENDER;
            }
            return Action.HIT;
        }

        if (rowLabel.equals("12") && dealerValue == 3) {
            return trueCount >= 2 ? Action.STAND : Action.HIT;
        }

        if (rowLabel.equals("12") && dealerValue == 2) {
            return trueCount >= 3 ? Action.STAND : Action.HIT;
        }

        if (rowLabel.equals("10") && dealerValue == 10) {
            return trueCount >= 4 ? Action.DOUBLE : baseAction;
        }

        if (rowLabel.equals("9") && dealerValue == 2) {
            return trueCount >= 1 ? Action.DOUBLE : baseAction;
        }

        return baseAction;
    }
}