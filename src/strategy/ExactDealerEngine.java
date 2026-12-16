package strategy;

import model.Card;
import model.Rules;
import model.Shoe;

import java.util.HashMap;
import java.util.Map;

/*
 * Motor exato do dealer.
 *
 * Dada:
 * - a carta visível do dealer
 * - o shoe restante
 * - as regras H17/S17
 *
 * calcula a distribuição exata do dealer:
 * - bust
 * - 17
 * - 18
 * - 19
 * - 20
 * - 21
 *
 * Otimizações:
 * - cache do estado completo do dealer
 * - cache da distribuição final por upcard + shoe + regra
 */
public class ExactDealerEngine {

    /*
     * Distribuição final do dealer.
     */
    public static class DealerDistribution {
        private double bustProbability;
        private final double[] totalProbabilities = new double[22];

        public double getBustProbability() {
            return bustProbability;
        }

        public void addBust(double value) {
            bustProbability += value;
        }

        public double getProbabilityOfTotal(int total) {
            return totalProbabilities[total];
        }

        public void addTotalProbability(int total, double value) {
            totalProbabilities[total] += value;
        }

        public DealerDistribution copy() {
            DealerDistribution copy = new DealerDistribution();
            copy.bustProbability = this.bustProbability;

            for (int i = 0; i < totalProbabilities.length; i++) {
                copy.totalProbabilities[i] = this.totalProbabilities[i];
            }

            return copy;
        }
    }

    /*
     * Cache para a distribuição final completa
     * dado upcard + shoe + regra H17/S17.
     */
    private final Map<String, DealerDistribution> fullDistributionCache = new HashMap<>();

    /*
     * Cache interno da recursão do dealer.
     */
    private final Map<String, DealerDistribution> stateCache = new HashMap<>();

    public DealerDistribution getDealerDistribution(Card dealerUpCard,
                                                    Shoe shoe,
                                                    Rules rules) {

        String key = buildTopLevelKey(dealerUpCard, shoe, rules);

        DealerDistribution cached = fullDistributionCache.get(key);
        if (cached != null) {
            return cached.copy();
        }

        /*
         * Dealer ainda precisa da hole card.
         * Fazemos média ponderada por todas as hole cards possíveis.
         */
        DealerDistribution result = new DealerDistribution();

        for (int rank = 1; rank <= 10; rank++) {
            int count = shoe.getCount(rank);

            if (count <= 0) {
                continue;
            }

            double probability = shoe.probabilityOf(rank);

            Shoe nextShoe = shoe.copy();
            nextShoe.removeCard(rank);

            int total = dealerUpCard.getBlackjackValue() + blackjackValue(rank);
            int usableAces = (dealerUpCard.isAce() ? 1 : 0) + (rank == 1 ? 1 : 0);

            while (total > 21 && usableAces > 0) {
                total -= 10;
                usableAces--;
            }

            DealerDistribution branch = recurseDealer(total, usableAces, nextShoe, rules);
            mergeWeighted(result, branch, probability);
        }

        fullDistributionCache.put(key, result.copy());
        return result;
    }

    private DealerDistribution recurseDealer(int total,
                                             int usableAces,
                                             Shoe shoe,
                                             Rules rules) {

        String key = buildStateKey(total, usableAces, shoe, rules);

        DealerDistribution cached = stateCache.get(key);
        if (cached != null) {
            return cached;
        }

        DealerDistribution result = new DealerDistribution();

        boolean isSoft = usableAces > 0;

        /*
         * Regras do dealer:
         * - total > 21 => bust
         * - total > 17 => stand
         * - total < 17 => hit
         * - total == 17:
         *      S17 -> stand
         *      H17 -> hit se soft 17
         */
        if (total > 21) {
            result.addBust(1.0);
            stateCache.put(key, result);
            return result;
        }

        if (total > 17) {
            result.addTotalProbability(total, 1.0);
            stateCache.put(key, result);
            return result;
        }

        if (total == 17) {
            if (!rules.isDealerHitsSoft17() || !isSoft) {
                result.addTotalProbability(17, 1.0);
                stateCache.put(key, result);
                return result;
            }
        }

        /*
         * Dealer hit.
         */
        for (int rank = 1; rank <= 10; rank++) {
            int count = shoe.getCount(rank);

            if (count <= 0) {
                continue;
            }

            double probability = shoe.probabilityOf(rank);

            Shoe nextShoe = shoe.copy();
            nextShoe.removeCard(rank);

            int nextTotal = total + blackjackValue(rank);
            int nextUsableAces = usableAces + (rank == 1 ? 1 : 0);

            while (nextTotal > 21 && nextUsableAces > 0) {
                nextTotal -= 10;
                nextUsableAces--;
            }

            DealerDistribution branch = recurseDealer(nextTotal, nextUsableAces, nextShoe, rules);
            mergeWeighted(result, branch, probability);
        }

        stateCache.put(key, result);
        return result;
    }

    private void mergeWeighted(DealerDistribution target,
                               DealerDistribution source,
                               double weight) {

        target.addBust(source.getBustProbability() * weight);

        for (int total = 17; total <= 21; total++) {
            target.addTotalProbability(total, source.getProbabilityOfTotal(total) * weight);
        }
    }

    private int blackjackValue(int rank) {
        return rank == 1 ? 11 : rank;
    }

    private String buildTopLevelKey(Card dealerUpCard, Shoe shoe, Rules rules) {
        return "UP=" + dealerUpCard.getRank()
                + "|H17=" + rules.isDealerHitsSoft17()
                + "|SHOE=" + shoe.compositionKey();
    }

    private String buildStateKey(int total,
                                 int usableAces,
                                 Shoe shoe,
                                 Rules rules) {
        return "T=" + total
                + "|A=" + usableAces
                + "|H17=" + rules.isDealerHitsSoft17()
                + "|SHOE=" + shoe.compositionKey();
    }
}