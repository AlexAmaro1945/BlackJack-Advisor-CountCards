package strategy;

import model.Card;
import model.Hand;
import model.Rules;
import model.Shoe;

import java.util.List;

/*
 * Fábrica de shoes para os 2 modos:
 *
 * 1) EXACT_COMPOSITION
 *    - remove exatamente as cartas conhecidas
 *
 * 2) TC_APPROX_SHOE
 *    - estima a composição do shoe a partir de running count + decks remaining
 *
 * Também tem um método para construir o shoe base do modo exato
 * usando apenas cartas expostas, para a grelha exata.
 */
public class ShoeFactory {

    /*
     * Shoe exato completo:
     * remove:
     * - mão do jogador
     * - upcard do dealer
     * - cartas expostas
     */
    public Shoe buildExactShoe(Rules rules,
                               Hand playerHand,
                               Card dealerUpCard,
                               List<Card> exposedCards) {

        Shoe shoe = new Shoe(rules.getNumberOfDecks());

        if (dealerUpCard != null) {
            removeKnownCard(shoe, dealerUpCard);
        }

        if (playerHand != null) {
            for (Card card : playerHand.getCards()) {
                removeKnownCard(shoe, card);
            }
        }

        if (exposedCards != null) {
            for (Card card : exposedCards) {
                removeKnownCard(shoe, card);
            }
        }

        return shoe;
    }

    /*
     * Shoe exato base para a grelha:
     * remove apenas cartas expostas / vistas.
     *
     * Depois cada célula da grelha remove a mão hipotética do jogador
     * e a upcard hipotética do dealer.
     */
    public Shoe buildExactShoeFromExposedOnly(Rules rules,
                                              List<Card> exposedCards) {

        Shoe shoe = new Shoe(rules.getNumberOfDecks());

        if (exposedCards != null) {
            for (Card card : exposedCards) {
                removeKnownCard(shoe, card);
            }
        }

        return shoe;
    }

    /*
     * Sapato estimado a partir do running count Hi-Lo e dos baralhos restantes.
     *
     * Das cartas já saídas (total - restantes):
     * - assume-se que as neutras (7, 8, 9) saíram na proporção normal (12/52);
     * - baixas (2-6) e altas (10, Ás) repartem o resto de forma a que
     *   baixas - altas = running count;
     * - dentro de cada grupo, cada rank sai na sua proporção
     *   (as altas são 16 dezes para 4 ases por baralho).
     * O resultado arredonda-se para cartas inteiras sem passar os limites
     * de cada rank, e depois retiram-se a mão atual e a upcard.
     */
    public Shoe buildCountBalancedApproxShoe(Rules rules,
                                             double decksRemaining,
                                             int runningCount,
                                             Hand playerHand,
                                             Card dealerUpCard,
                                             List<Card> ignoredExposedCards) {

        int totalDecks = rules.getNumberOfDecks();
        int fullTotal = 52 * totalDecks;
        int remainingTarget = (int) Math.round(Math.min(decksRemaining, totalDecks) * 52.0);
        remainingTarget = Math.max(1, Math.min(fullTotal, remainingTarget));

        int[] full = new int[11];
        for (int rank = 1; rank <= 9; rank++) {
            full[rank] = 4 * totalDecks;
        }
        full[10] = 16 * totalDecks;

        double seen = fullTotal - remainingTarget;
        double seenNeutral = seen * 12.0 / 52.0;
        double seenLowHigh = seen - seenNeutral;

        double seenLow = (seenLowHigh + runningCount) / 2.0;
        double seenHigh = (seenLowHigh - runningCount) / 2.0;

        // Limites físicos: não podem sair mais cartas de um grupo do que existem
        double lowCards = 20.0 * totalDecks;
        double highCards = 20.0 * totalDecks;
        seenLow = clamp(seenLow, 0.0, lowCards);
        seenHigh = clamp(seenHigh, 0.0, highCards);

        double[] remaining = new double[11];
        for (int rank = 1; rank <= 10; rank++) {
            double seenOfRank;
            if (rank >= 2 && rank <= 6) {
                seenOfRank = seenLow * full[rank] / lowCards;
            } else if (rank == 1 || rank == 10) {
                seenOfRank = seenHigh * full[rank] / highCards;
            } else {
                seenOfRank = seenNeutral * full[rank] / (12.0 * totalDecks);
            }
            remaining[rank] = clamp(full[rank] - seenOfRank, 0.0, full[rank]);
        }

        int[] counts = roundToTotal(remaining, full, remainingTarget);
        matchRunningCount(counts, full, -runningCount);

        Shoe shoe = new Shoe(totalDecks);
        for (int rank = 1; rank <= 10; rank++) {
            shoe.setCount(rank, counts[rank]);
        }

        /*
         * Retiramos a mão atual e a carta do dealer, porque são cartas
         * conhecidas da jogada atual. Se o sapato estimado já não tiver
         * uma dessas cartas (contagem extrema), troca-se por outra.
         */
        if (dealerUpCard != null) {
            removeEstimatedCard(shoe, dealerUpCard.getRank());
        }

        if (playerHand != null) {
            for (Card card : playerHand.getCards()) {
                removeEstimatedCard(shoe, card.getRank());
            }
        }

        if (shoe.getTotalCards() <= 0) {
            throw new IllegalStateException("O shoe aproximado ficou sem cartas suficientes.");
        }

        return shoe;
    }

    /*
     * Sapato estimado para a próxima ronda (sem mão atual).
     */
    public Shoe buildCountBalancedApproxShoe(Rules rules, double decksRemaining, int runningCount) {
        return buildCountBalancedApproxShoe(rules, decksRemaining, runningCount, null, null, null);
    }

    private void removeEstimatedCard(Shoe shoe, int rank) {
        if (shoe.getCount(rank) > 0) {
            shoe.removeCard(rank);
            return;
        }
        // Tira a carta mais abundante, para manter o total de cartas
        int richest = 1;
        for (int r = 2; r <= 10; r++) {
            if (shoe.getCount(r) > shoe.getCount(richest)) {
                richest = r;
            }
        }
        if (shoe.getCount(richest) > 0) {
            shoe.removeCard(richest);
        }
    }

    /*
     * O arredondamento pode desviar a contagem Hi-Lo do sapato em 1-2 pontos.
     * Troca cartas entre grupos (baixas, neutras, altas), mantendo o total,
     * até o Hi-Lo das cartas restantes ser -running count (quando é possível).
     */
    private void matchRunningCount(int[] counts, int[] full, int targetHiLo) {
        int[] low = {2, 3, 4, 5, 6};
        int[] neutral = {7, 8, 9};
        int[] high = {10, 1};

        for (int guard = 0; guard < 400; guard++) {
            int diff = hiLo(counts) - targetHiLo;
            if (diff == 0) {
                return;
            }

            boolean moved;
            if (diff > 0) {
                // demasiadas baixas: baixa -> alta (-2) ou baixa -> neutra (-1)
                moved = diff >= 2 ? move(counts, full, low, high) : move(counts, full, low, neutral);
                if (!moved) {
                    moved = move(counts, full, neutral, high) || move(counts, full, low, neutral);
                }
            } else {
                moved = diff <= -2 ? move(counts, full, high, low) : move(counts, full, high, neutral);
                if (!moved) {
                    moved = move(counts, full, neutral, low) || move(counts, full, high, neutral);
                }
            }

            if (!moved) {
                return;
            }
        }
    }

    /*
     * Tira uma carta do rank mais "cheio" de from e põe no rank mais "vazio" de to
     * (relativamente ao máximo de cada rank).
     */
    private boolean move(int[] counts, int[] full, int[] from, int[] to) {
        int source = -1;
        for (int rank : from) {
            if (counts[rank] > 0 && (source < 0
                    || counts[rank] / (double) full[rank] > counts[source] / (double) full[source])) {
                source = rank;
            }
        }
        int target = -1;
        for (int rank : to) {
            if (counts[rank] < full[rank] && (target < 0
                    || counts[rank] / (double) full[rank] < counts[target] / (double) full[target])) {
                target = rank;
            }
        }
        if (source < 0 || target < 0) {
            return false;
        }
        counts[source]--;
        counts[target]++;
        return true;
    }

    private static int hiLo(int[] counts) {
        return counts[2] + counts[3] + counts[4] + counts[5] + counts[6] - counts[10] - counts[1];
    }

    /*
     * Arredonda para inteiros mantendo o total (maiores restos primeiro).
     */
    private int[] roundToTotal(double[] values, int[] max, int target) {
        int[] result = new int[11];
        double[] remainders = new double[11];
        int sum = 0;

        double rawSum = 0.0;
        for (int rank = 1; rank <= 10; rank++) {
            rawSum += values[rank];
        }
        double scale = rawSum > 0 ? target / rawSum : 0.0;

        for (int rank = 1; rank <= 10; rank++) {
            double v = Math.min(max[rank], values[rank] * scale);
            result[rank] = (int) Math.floor(v);
            remainders[rank] = v - result[rank];
            sum += result[rank];
        }

        while (sum < target) {
            int bestRank = -1;
            for (int rank = 1; rank <= 10; rank++) {
                if (result[rank] < max[rank] && (bestRank < 0 || remainders[rank] > remainders[bestRank])) {
                    bestRank = rank;
                }
            }
            if (bestRank < 0) {
                break;
            }
            result[bestRank]++;
            remainders[bestRank] = -1.0;
            sum++;
        }

        while (sum > target) {
            int bestRank = -1;
            for (int rank = 1; rank <= 10; rank++) {
                if (result[rank] > 0 && (bestRank < 0 || remainders[rank] < remainders[bestRank])) {
                    bestRank = rank;
                }
            }
            if (bestRank < 0) {
                break;
            }
            result[bestRank]--;
            remainders[bestRank] = 2.0;
            sum--;
        }

        return result;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private void removeKnownCard(Shoe shoe, Card card) {
        if (shoe.getCount(card.getRank()) <= 0) {
            throw new IllegalStateException("Não há cartas suficientes do rank " + card.getRank() + " no shoe.");
        }
        shoe.removeCard(card.getRank());
    }
}
