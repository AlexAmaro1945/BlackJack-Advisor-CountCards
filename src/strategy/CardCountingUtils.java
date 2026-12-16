package strategy;

import model.Card;
import model.Hand;

import java.util.ArrayList;
import java.util.List;

/*
 * Utilitários de contagem Hi-Lo.
 *
 * Usados para:
 * - count automático no modo exato
 * - cálculo do true count conhecido
 */
public class CardCountingUtils {

    /*
     * Hi-Lo:
     * 2..6  = +1
     * 7..9  = 0
     * 10/A  = -1
     */
    public static int getHiLoValue(Card card) {
        int rank = card.getRank();

        if (rank >= 2 && rank <= 6) {
            return 1;
        }

        if (rank == 1 || rank == 10) {
            return -1;
        }

        return 0;
    }

    public static int countCards(List<Card> cards) {
        int running = 0;

        for (Card card : cards) {
            running += getHiLoValue(card);
        }

        return running;
    }

    public static int countKnownCards(Hand playerHand,
                                      Card dealerUpCard,
                                      List<Card> exposedCards) {

        List<Card> allKnown = new ArrayList<>();

        if (playerHand != null) {
            allKnown.addAll(playerHand.getCards());
        }

        if (dealerUpCard != null) {
            allKnown.add(dealerUpCard);
        }

        if (exposedCards != null) {
            allKnown.addAll(exposedCards);
        }

        return countCards(allKnown);
    }

    public static int countKnownCardsCount(Hand playerHand,
                                           Card dealerUpCard,
                                           List<Card> exposedCards) {

        int total = 0;

        if (playerHand != null) {
            total += playerHand.getCards().size();
        }

        if (dealerUpCard != null) {
            total += 1;
        }

        if (exposedCards != null) {
            total += exposedCards.size();
        }

        return total;
    }

    public static double calculateKnownDecksRemaining(int totalDecks,
                                                      Hand playerHand,
                                                      Card dealerUpCard,
                                                      List<Card> exposedCards) {

        int totalCards = totalDecks * 52;
        int knownCards = countKnownCardsCount(playerHand, dealerUpCard, exposedCards);
        int remainingCards = Math.max(0, totalCards - knownCards);

        return remainingCards / 52.0;
    }

    public static double calculateTrueCount(int runningCount, double decksRemaining) {
        if (decksRemaining <= 0.0001) {
            return 0.0;
        }
        return runningCount / decksRemaining;
    }
}