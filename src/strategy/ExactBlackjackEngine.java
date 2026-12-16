package strategy;

import model.Action;
import model.ActionOutcome;
import model.Card;
import model.Hand;
import model.HandAnalysisResult;
import model.Rules;
import model.Shoe;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/*
 * Motor exato de análise da mão atual.
 *
 * Aqui são feitos os cálculos exatos principais:
 *
 * - STAND:
 *   compara a mão do jogador com a distribuição exata final do dealer
 *
 * - HIT:
 *   percorre todas as cartas possíveis restantes no shoe,
 *   ponderadas pela sua probabilidade exata
 *
 * - DOUBLE:
 *   percorre todas as cartas possíveis, compra exatamente 1
 *   e depois resolve como stand com aposta dupla
 *
 * - SPLIT:
 *   gera as 2 mãos resultantes, atribui 1 carta a cada uma
 *   e soma o EV das duas mãos
 *
 * - SURRENDER:
 *   EV = -0.5
 *
 * Otimizações:
 * - caches permanentes por estado
 * - não limpamos os caches entre análises
 * - chaves incluem shoe, dealer, regras e estado da mão
 */
public class ExactBlackjackEngine {

    private final ExactDealerEngine dealerEngine = new ExactDealerEngine();

    private final Map<String, ActionOutcome> standCache = new HashMap<>();
    private final Map<String, ActionOutcome> hitCache = new HashMap<>();
    private final Map<String, ActionOutcome> doubleCache = new HashMap<>();
    private final Map<String, ActionOutcome> splitCache = new HashMap<>();
    private final Map<String, ActionOutcome> continuationCache = new HashMap<>();

    public HandAnalysisResult analyze(Hand playerHand,
                                      Card dealerUpCard,
                                      Shoe shoe,
                                      Rules rules,
                                      String engineDescription) {

        EnumMap<Action, ActionOutcome> outcomes = new EnumMap<>(Action.class);

        outcomes.put(Action.STAND, evaluateStand(playerHand, dealerUpCard, shoe, rules));

        if (playerHand.getBestValue() < 21) {
            outcomes.put(Action.HIT, evaluateHit(playerHand, dealerUpCard, shoe, rules));
        } else {
            outcomes.put(Action.HIT, ActionOutcome.illegal(Action.HIT));
        }

        if (playerHand.canDouble()) {
            outcomes.put(Action.DOUBLE, evaluateDouble(playerHand, dealerUpCard, shoe, rules));
        } else {
            outcomes.put(Action.DOUBLE, ActionOutcome.illegal(Action.DOUBLE));
        }

        if (playerHand.canSplit()) {
            outcomes.put(Action.SPLIT, evaluateSplit(playerHand, dealerUpCard, shoe, rules));
        } else {
            outcomes.put(Action.SPLIT, ActionOutcome.illegal(Action.SPLIT));
        }

        if (rules.isSurrenderAllowed() && playerHand.isInitialTwoCards()) {
            outcomes.put(Action.SURRENDER, ActionOutcome.of(Action.SURRENDER, 0.0, 0.0, 100.0, -0.5));
        } else {
            outcomes.put(Action.SURRENDER, ActionOutcome.illegal(Action.SURRENDER));
        }

        Action bestAction = chooseBestAction(outcomes);

        return new HandAnalysisResult(outcomes, bestAction, engineDescription);
    }

    private Action chooseBestAction(EnumMap<Action, ActionOutcome> outcomes) {
        Action best = Action.STAND;
        double bestEv = Double.NEGATIVE_INFINITY;

        for (Map.Entry<Action, ActionOutcome> entry : outcomes.entrySet()) {
            ActionOutcome outcome = entry.getValue();

            if (!outcome.isLegal()) {
                continue;
            }

            if (outcome.getEv() > bestEv) {
                bestEv = outcome.getEv();
                best = entry.getKey();
            }
        }

        return best;
    }

    /*
     * STAND:
     * - calcula a distribuição exata do dealer
     * - compara totais finais
     */
    private ActionOutcome evaluateStand(Hand playerHand,
                                        Card dealerUpCard,
                                        Shoe shoe,
                                        Rules rules) {

        String key = buildActionKey("STAND", playerHand, dealerUpCard, shoe, rules);

        ActionOutcome cached = standCache.get(key);
        if (cached != null) {
            return cached;
        }

        ActionOutcome result;

        if (playerHand.isBust()) {
            result = ActionOutcome.of(Action.STAND, 0.0, 0.0, 100.0, -1.0);
            standCache.put(key, result);
            return result;
        }

        ExactDealerEngine.DealerDistribution distribution =
                dealerEngine.getDealerDistribution(dealerUpCard, shoe, rules);

        int playerTotal = playerHand.getBestValue();

        double win = distribution.getBustProbability();
        double push = 0.0;
        double lose = 0.0;

        for (int dealerTotal = 17; dealerTotal <= 21; dealerTotal++) {
            double p = distribution.getProbabilityOfTotal(dealerTotal);

            if (playerTotal > dealerTotal) {
                win += p;
            } else if (playerTotal == dealerTotal) {
                push += p;
            } else {
                lose += p;
            }
        }

        double ev;
        if (playerHand.isBlackjack()) {
            ev = (win * 1.5) - lose;
        } else {
            ev = win - lose;
        }

        result = ActionOutcome.of(Action.STAND, win * 100.0, push * 100.0, lose * 100.0, ev);
        standCache.put(key, result);
        return result;
    }

    /*
     * HIT:
     * - compra 1 carta
     * - se não rebentar, escolhe a melhor continuação entre hit e stand
     */
    private ActionOutcome evaluateHit(Hand playerHand,
                                      Card dealerUpCard,
                                      Shoe shoe,
                                      Rules rules) {

        String key = buildActionKey("HIT", playerHand, dealerUpCard, shoe, rules);

        ActionOutcome cached = hitCache.get(key);
        if (cached != null) {
            return cached;
        }

        double win = 0.0;
        double push = 0.0;
        double lose = 0.0;
        double ev = 0.0;

        for (int rank = 1; rank <= 10; rank++) {
            int count = shoe.getCount(rank);

            if (count <= 0) {
                continue;
            }

            double probability = shoe.probabilityOf(rank);

            Shoe nextShoe = shoe.copy();
            nextShoe.removeCard(rank);

            Hand nextHand = playerHand.copy();
            nextHand.addCard(new Card(rank));

            if (nextHand.isBust()) {
                lose += probability;
                ev += probability * (-1.0);
            } else {
                ActionOutcome bestContinuation = chooseBestContinuationAfterHit(nextHand, dealerUpCard, nextShoe, rules);

                win += probability * (bestContinuation.getWinProbability() / 100.0);
                push += probability * (bestContinuation.getPushProbability() / 100.0);
                lose += probability * (bestContinuation.getLoseProbability() / 100.0);
                ev += probability * bestContinuation.getEv();
            }
        }

        ActionOutcome result = ActionOutcome.of(Action.HIT, win * 100.0, push * 100.0, lose * 100.0, ev);
        hitCache.put(key, result);
        return result;
    }

    private ActionOutcome chooseBestContinuationAfterHit(Hand hand,
                                                         Card dealerUpCard,
                                                         Shoe shoe,
                                                         Rules rules) {

        String key = buildActionKey("CONTINUATION", hand, dealerUpCard, shoe, rules);

        ActionOutcome cached = continuationCache.get(key);
        if (cached != null) {
            return cached;
        }

        ActionOutcome stand = evaluateStand(hand, dealerUpCard, shoe, rules);

        if (hand.getBestValue() >= 21) {
            continuationCache.put(key, stand);
            return stand;
        }

        ActionOutcome hit = evaluateHit(hand, dealerUpCard, shoe, rules);
        ActionOutcome best = hit.getEv() > stand.getEv() ? hit : stand;

        continuationCache.put(key, best);
        return best;
    }

    /*
     * DOUBLE:
     * - compra exatamente 1 carta
     * - depois faz stand
     * - o EV monetário é duplicado
     */
    private ActionOutcome evaluateDouble(Hand playerHand,
                                         Card dealerUpCard,
                                         Shoe shoe,
                                         Rules rules) {

        String key = buildActionKey("DOUBLE", playerHand, dealerUpCard, shoe, rules);

        ActionOutcome cached = doubleCache.get(key);
        if (cached != null) {
            return cached;
        }

        if (!playerHand.canDouble()) {
            ActionOutcome illegal = ActionOutcome.illegal(Action.DOUBLE);
            doubleCache.put(key, illegal);
            return illegal;
        }

        double win = 0.0;
        double push = 0.0;
        double lose = 0.0;
        double ev = 0.0;

        for (int rank = 1; rank <= 10; rank++) {
            int count = shoe.getCount(rank);

            if (count <= 0) {
                continue;
            }

            double probability = shoe.probabilityOf(rank);

            Shoe nextShoe = shoe.copy();
            nextShoe.removeCard(rank);

            Hand nextHand = playerHand.copy();
            nextHand.addCard(new Card(rank));

            if (nextHand.isBust()) {
                lose += probability;
                ev += probability * (-2.0);
            } else {
                ActionOutcome standOutcome = evaluateStand(nextHand, dealerUpCard, nextShoe, rules);

                win += probability * (standOutcome.getWinProbability() / 100.0);
                push += probability * (standOutcome.getPushProbability() / 100.0);
                lose += probability * (standOutcome.getLoseProbability() / 100.0);

                ev += probability * (standOutcome.getEv() * 2.0);
            }
        }

        ActionOutcome result = ActionOutcome.of(Action.DOUBLE, win * 100.0, push * 100.0, lose * 100.0, ev);
        doubleCache.put(key, result);
        return result;
    }

    /*
     * SPLIT:
     * - sem re-split nesta versão
     * - split de ases: 1 carta por mão e fica
     * - para as outras mãos, após split:
     *   stand / hit / double (se DAS ativo)
     *
     * As probabilidades mostradas são a média das 2 mãos.
     * O EV é a soma das 2 apostas.
     */
    private ActionOutcome evaluateSplit(Hand playerHand,
                                        Card dealerUpCard,
                                        Shoe shoe,
                                        Rules rules) {

        String key = buildActionKey("SPLIT", playerHand, dealerUpCard, shoe, rules);

        ActionOutcome cached = splitCache.get(key);
        if (cached != null) {
            return cached;
        }

        if (!playerHand.canSplit()) {
            ActionOutcome illegal = ActionOutcome.illegal(Action.SPLIT);
            splitCache.put(key, illegal);
            return illegal;
        }

        int splitRank = playerHand.getCards().get(0).getRank();
        boolean splitAces = splitRank == 1;

        double avgWin = 0.0;
        double avgPush = 0.0;
        double avgLose = 0.0;
        double totalEv = 0.0;

        for (int rank1 = 1; rank1 <= 10; rank1++) {
            if (shoe.getCount(rank1) <= 0) {
                continue;
            }

            double p1 = shoe.probabilityOf(rank1);
            Shoe shoeAfterFirst = shoe.copy();
            shoeAfterFirst.removeCard(rank1);

            for (int rank2 = 1; rank2 <= 10; rank2++) {
                if (shoeAfterFirst.getCount(rank2) <= 0) {
                    continue;
                }

                double p2 = shoeAfterFirst.probabilityOf(rank2);
                double branchProbability = p1 * p2;

                Shoe shoeAfterSecond = shoeAfterFirst.copy();
                shoeAfterSecond.removeCard(rank2);

                Hand hand1 = new Hand(true);
                hand1.addCard(new Card(splitRank));
                hand1.addCard(new Card(rank1));

                Hand hand2 = new Hand(true);
                hand2.addCard(new Card(splitRank));
                hand2.addCard(new Card(rank2));

                ActionOutcome outcome1 = evaluateSplitChildHand(hand1, dealerUpCard, shoeAfterSecond, rules, splitAces);
                ActionOutcome outcome2 = evaluateSplitChildHand(hand2, dealerUpCard, shoeAfterSecond, rules, splitAces);

                avgWin += branchProbability * ((outcome1.getWinProbability() + outcome2.getWinProbability()) / 2.0 / 100.0);
                avgPush += branchProbability * ((outcome1.getPushProbability() + outcome2.getPushProbability()) / 2.0 / 100.0);
                avgLose += branchProbability * ((outcome1.getLoseProbability() + outcome2.getLoseProbability()) / 2.0 / 100.0);

                totalEv += branchProbability * (outcome1.getEv() + outcome2.getEv());
            }
        }

        ActionOutcome result = ActionOutcome.of(Action.SPLIT, avgWin * 100.0, avgPush * 100.0, avgLose * 100.0, totalEv);
        splitCache.put(key, result);
        return result;
    }

    private ActionOutcome evaluateSplitChildHand(Hand hand,
                                                 Card dealerUpCard,
                                                 Shoe shoe,
                                                 Rules rules,
                                                 boolean splitAces) {

        if (splitAces) {
            return evaluateStand(hand, dealerUpCard, shoe, rules);
        }

        ActionOutcome stand = evaluateStand(hand, dealerUpCard, shoe, rules);
        ActionOutcome hit = hand.getBestValue() < 21 ? evaluateHit(hand, dealerUpCard, shoe, rules) : ActionOutcome.illegal(Action.HIT);

        ActionOutcome best = stand;

        if (hit.isLegal() && hit.getEv() > best.getEv()) {
            best = hit;
        }

        if (rules.isDoubleAfterSplitAllowed() && hand.canDouble()) {
            ActionOutcome dbl = evaluateDouble(hand, dealerUpCard, shoe, rules);
            if (dbl.isLegal() && dbl.getEv() > best.getEv()) {
                best = dbl;
            }
        }

        return best;
    }

    private String buildActionKey(String actionName,
                                  Hand playerHand,
                                  Card dealerUpCard,
                                  Shoe shoe,
                                  Rules rules) {

        return actionName
                + "|HAND=" + playerHand.normalizedKey()
                + "|TOTAL=" + playerHand.getBestValue()
                + "|SOFT=" + playerHand.isSoft()
                + "|CARDS=" + playerHand.size()
                + "|PAIR=" + playerHand.canSplit()
                + "|DOUBLE=" + playerHand.canDouble()
                + "|UP=" + dealerUpCard.getRank()
                + "|H17=" + rules.isDealerHitsSoft17()
                + "|DAS=" + rules.isDoubleAfterSplitAllowed()
                + "|SUR=" + rules.isSurrenderAllowed()
                + "|SHOE=" + shoe.compositionKey();
    }
}