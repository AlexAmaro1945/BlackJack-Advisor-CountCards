package model;

/*
 * Carta de blackjack.
 *
 * rank:
 * 1  = Ás
 * 2..9 = normal
 * 10 = 10/J/Q/K
 */
public class Card {

    private final int rank;

    public Card(int rank) {
        if (rank < 1 || rank > 10) {
            throw new IllegalArgumentException("Rank inválido: " + rank);
        }
        this.rank = rank;
    }

    public int getRank() {
        return rank;
    }

    /*
     * Valor inicial no blackjack.
     * O Ás começa como 11.
     * A conversão 11 -> 1 é tratada na Hand.
     */
    public int getBlackjackValue() {
        return rank == 1 ? 11 : rank;
    }

    public boolean isAce() {
        return rank == 1;
    }

    public boolean isTenValue() {
        return rank == 10;
    }

    @Override
    public String toString() {
        return switch (rank) {
            case 1 -> "A";
            case 10 -> "10";
            default -> String.valueOf(rank);
        };
    }
}