package strategy;

import model.Action;
import model.ActionOutcome;
import model.Card;
import model.Hand;
import model.HandAnalysisResult;
import model.InsuranceOffer;
import model.Rules;
import model.Shoe;

import java.util.EnumMap;
import java.util.Map;

/*
 * Motor de análise da mão atual.
 *
 * Usa o EvCalculator com remoção exata de cartas sobre o sapato dado:
 * - modo "Exact composition": o sapato real (cartas conhecidas retiradas);
 * - modo "Approx shoe from count": um sapato estimado a partir do running count.
 *
 * Cada análise cria um calculador novo, por isso as caches não crescem
 * ao longo da sessão.
 */
public class ExactBlackjackEngine {

    public HandAnalysisResult analyze(Hand playerHand,
                                      Card dealerUpCard,
                                      Shoe shoe,
                                      Rules rules,
                                      String engineDescription) {

        EvCalculator calculator = new EvCalculator(shoe, dealerUpCard.getRank(), rules, true);
        Map<Action, double[]> values = calculator.evaluate(playerHand, true);

        EnumMap<Action, ActionOutcome> outcomes = new EnumMap<>(Action.class);
        for (Action action : Action.values()) {
            double[] v = values.get(action);
            outcomes.put(action, v == null
                    ? ActionOutcome.illegal(action)
                    : ActionOutcome.of(action, v[EvCalculator.WIN], v[EvCalculator.PUSH], v[EvCalculator.LOSE], v[EvCalculator.EV]));
        }

        HandAnalysisResult result = new HandAnalysisResult(outcomes, chooseBestAction(outcomes), engineDescription);

        // O seguro só se pode tomar antes de jogar a mão
        if (rules.isInsuranceAllowed() && dealerUpCard.isAce() && playerHand.size() == 2 && !playerHand.isSplitHand()) {
            double pTen = calculator.tenProbability();
            // Seguro paga 2:1: EV por unidade apostada no seguro
            result.setInsurance(new InsuranceOffer(pTen, (InsuranceOffer.PAYOUT + 1.0) * pTen - 1.0,
                    playerHand.isBlackjack(), rules.getHoleCardRule()));
        }

        result.setNote(buildNote(dealerUpCard, rules, calculator.naturalProbability()));
        return result;
    }

    private String buildNote(Card dealerUpCard, Rules rules, double pNatural) {
        if (pNatural <= 0.0) {
            return "";
        }
        return switch (rules.getHoleCardRule()) {
            case PEEK -> "EV já sabendo que o dealer não tem blackjack (peek).";
            case ENHC -> String.format(java.util.Locale.US,
                    "Sem hole card: %.1f%% de BJ do dealer, que leva doubles e splits.", pNatural * 100.0);
            case ENHC_OBO -> String.format(java.util.Locale.US,
                    "Sem hole card (OBO): %.1f%% de BJ do dealer, só perde a aposta original.", pNatural * 100.0);
        };
    }

    private Action chooseBestAction(EnumMap<Action, ActionOutcome> outcomes) {
        Action best = Action.STAND;
        double bestEv = Double.NEGATIVE_INFINITY;

        for (Map.Entry<Action, ActionOutcome> entry : outcomes.entrySet()) {
            ActionOutcome outcome = entry.getValue();
            if (outcome.isLegal() && outcome.getEv() > bestEv) {
                bestEv = outcome.getEv();
                best = entry.getKey();
            }
        }

        return best;
    }

}
