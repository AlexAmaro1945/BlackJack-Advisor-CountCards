package model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/*
 * Mão de blackjack.
 *
 * Aqui tratamos corretamente o Ás:
 * - começa como 11
 * - se o total passar 21, convertemos ases de 11 para 1
 *   retirando 10 ao total até deixar de rebentar ou não haver mais ases "soft"
 */
public class Hand {

    private final List<Card> cards = new ArrayList<>();
    private final boolean splitHand;

    public Hand() {
        this(false);
    }

    public Hand(boolean splitHand) {
        this.splitHand = splitHand;
    }

    public Hand copy() {
        Hand copy = new Hand(this.splitHand);
        copy.cards.addAll(this.cards);
        return copy;
    }

    public void addCard(Card card) {
        cards.add(card);
    }

    public List<Card> getCards() {
        return Collections.unmodifiableList(cards);
    }

    public int size() {
        return cards.size();
    }

    public boolean isSplitHand() {
        return splitHand;
    }

    /*
     * Total "ótimo" da mão.
     * Ex.: A,6 = 17
     * Ex.: A,6,10 = 17
     * Ex.: A,A,9 = 21
     */
    public int getBestValue() {
        int total = 0;
        int usableAces = 0;

        for (Card card : cards) {
            total += card.getBlackjackValue();
            if (card.isAce()) {
                usableAces++;
            }
        }

        while (total > 21 && usableAces > 0) {
            total -= 10;
            usableAces--;
        }

        return total;
    }

    /*
     * True se ainda existir pelo menos um Ás a valer 11
     * depois da normalização.
     */
    public boolean isSoft() {
        return getUsableAcesCount() > 0;
    }

    /*
     * Número de ases ainda a valer 11 depois de normalizar.
     * Útil para o motor exato.
     */
    public int getUsableAcesCount() {
        int total = 0;
        int usableAces = 0;

        for (Card card : cards) {
            total += card.getBlackjackValue();
            if (card.isAce()) {
                usableAces++;
            }
        }

        while (total > 21 && usableAces > 0) {
            total -= 10;
            usableAces--;
        }

        return usableAces;
    }

    public boolean isBust() {
        return getBestValue() > 21;
    }

    /*
     * Blackjack "natural": só as 2 cartas iniciais de uma mão que NÃO veio de split.
     * Um Ás + 10 depois de split é apenas 21 e paga 1:1.
     */
    public boolean isBlackjack() {
        return !splitHand && cards.size() == 2 && getBestValue() == 21;
    }

    /*
     * Total com os ases todos a valer 1.
     */
    public int getHardTotal() {
        int total = 0;
        for (Card card : cards) {
            total += card.getRank();
        }
        return total;
    }

    public boolean containsAce() {
        for (Card card : cards) {
            if (card.isAce()) {
                return true;
            }
        }
        return false;
    }

    /*
     * Consideramos par por valor de blackjack.
     * Ex.: 10 e K entram como par de valor 10 se forem representados como 10.
     */
    public boolean isPair() {
        if (cards.size() != 2) {
            return false;
        }

        return cards.get(0).getBlackjackValue() == cards.get(1).getBlackjackValue();
    }

    public boolean canSplit() {
        return isPair();
    }

    public boolean canDouble() {
        return cards.size() == 2;
    }

    public boolean isInitialTwoCards() {
        return cards.size() == 2;
    }

    public String normalizedKey() {
        return cards.stream()
                .map(Card::getRank)
                .sorted()
                .map(String::valueOf)
                .collect(Collectors.joining(",")) + "|split=" + splitHand;
    }

    @Override
    public String toString() {
        return cards.stream()
                .map(Card::toString)
                .collect(Collectors.joining(","));
    }
}