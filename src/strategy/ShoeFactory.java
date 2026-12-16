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
 *    - cria um shoe aproximado a partir de running count + decks remaining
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
     * Shoe aproximado por running count e decks remaining.
     *
     * Este método é usado no modo manual / estimativa.
     */
    public Shoe buildCountBalancedApproxShoe(Rules rules,
                                             double decksRemaining,
                                             int runningCount,
                                             Hand playerHand,
                                             Card dealerUpCard,
                                             List<Card> ignoredExposedCards) {

        int totalDecks = rules.getNumberOfDecks();
        int targetRemainingCards = (int) Math.round(decksRemaining * 52.0);

        if (targetRemainingCards < 1) {
            targetRemainingCards = 1;
        }

        int[] fullCounts = new int[11];
        for (int rank = 1; rank <= 9; rank++) {
            fullCounts[rank] = 4 * totalDecks;
        }
        fullCounts[10] = 16 * totalDecks;

        int[] approxCounts = new int[11];
        double ratio = decksRemaining / totalDecks;

        int total = 0;
        for (int rank = 1; rank <= 10; rank++) {
            approxCounts[rank] = (int) Math.round(fullCounts[rank] * ratio);
            total += approxCounts[rank];
        }

        /*
         * Ajustar o total de cartas para bater certo.
         */
        while (total > targetRemainingCards) {
            int changed = tryRemoveFromNeutralFirst(approxCounts);
            if (changed == 0) {
                break;
            }
            total--;
        }

        while (total < targetRemainingCards) {
            int changed = tryAddToNeutralFirst(approxCounts, fullCounts);
            if (changed == 0) {
                break;
            }
            total++;
        }

        /*
         * Ajustar a composição para ficar coerente com o running count.
         * Queremos que o shoe restante tenha um Hi-Lo aproximadamente igual a -runningCount.
         */
        int targetRemainingCount = -runningCount;
        int currentRemainingCount = getHiLoCount(approxCounts);

        int guard = 0;
        while (currentRemainingCount != targetRemainingCount && guard < 2500) {

            if (currentRemainingCount > targetRemainingCount) {
                /*
                 * Shoe restante demasiado "rich" em low cards.
                 * Trocamos low -> high.
                 */
                boolean changed = convertLowToHigh(approxCounts, fullCounts);
                if (!changed) {
                    break;
                }
            } else {
                /*
                 * Shoe restante demasiado "rich" em high cards.
                 * Trocamos high -> low.
                 */
                boolean changed = convertHighToLow(approxCounts, fullCounts);
                if (!changed) {
                    break;
                }
            }

            currentRemainingCount = getHiLoCount(approxCounts);
            guard++;
        }

        Shoe shoe = new Shoe(totalDecks);

        for (int rank = 1; rank <= 10; rank++) {
            shoe.setCount(rank, approxCounts[rank]);
        }

        /*
         * Mesmo no modo manual, removemos a mão atual e a carta do dealer,
         * porque são cartas já conhecidas na jogada atual.
         */
        if (dealerUpCard != null) {
            removeKnownCard(shoe, dealerUpCard);
        }

        if (playerHand != null) {
            for (Card card : playerHand.getCards()) {
                removeKnownCard(shoe, card);
            }
        }

        if (shoe.getTotalCards() <= 0) {
            throw new IllegalStateException("O shoe aproximado ficou sem cartas suficientes.");
        }

        return shoe;
    }

    private void removeKnownCard(Shoe shoe, Card card) {
        if (shoe.getCount(card.getRank()) <= 0) {
            throw new IllegalStateException("Não há cartas suficientes do rank " + card.getRank() + " no shoe.");
        }
        shoe.removeCard(card.getRank());
    }

    private int getHiLoCount(int[] counts) {
        int value = 0;

        for (int rank = 2; rank <= 6; rank++) {
            value += counts[rank];
        }

        value -= counts[1];
        value -= counts[10];

        return value;
    }

    private int tryRemoveFromNeutralFirst(int[] counts) {
        int[] order = {7, 8, 9, 2, 3, 4, 5, 6, 10, 1};

        for (int rank : order) {
            if (counts[rank] > 0) {
                counts[rank]--;
                return 1;
            }
        }
        return 0;
    }

    private int tryAddToNeutralFirst(int[] counts, int[] fullCounts) {
        int[] order = {7, 8, 9, 2, 3, 4, 5, 6, 10, 1};

        for (int rank : order) {
            if (counts[rank] < fullCounts[rank]) {
                counts[rank]++;
                return 1;
            }
        }
        return 0;
    }

    private boolean convertLowToHigh(int[] counts, int[] fullCounts) {
        int[] lowRanks = {2, 3, 4, 5, 6};
        int[] highRanks = {10, 1};

        for (int low : lowRanks) {
            if (counts[low] <= 0) {
                continue;
            }

            for (int high : highRanks) {
                if (counts[high] < fullCounts[high]) {
                    counts[low]--;
                    counts[high]++;
                    return true;
                }
            }
        }

        return false;
    }

    private boolean convertHighToLow(int[] counts, int[] fullCounts) {
        int[] highRanks = {10, 1};
        int[] lowRanks = {2, 3, 4, 5, 6};

        for (int high : highRanks) {
            if (counts[high] <= 0) {
                continue;
            }

            for (int low : lowRanks) {
                if (counts[low] < fullCounts[low]) {
                    counts[high]--;
                    counts[low]++;
                    return true;
                }
            }
        }

        return false;
    }
}