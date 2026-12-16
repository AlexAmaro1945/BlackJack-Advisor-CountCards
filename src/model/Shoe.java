package model;

/*
 * Representa o shoe restante.
 *
 * counts[1]  = nº de ases
 * counts[2]  = nº de doses
 * ...
 * counts[10] = nº de 10/J/Q/K
 */
public class Shoe {

    private final int[] counts;
    private int totalCards;

    public Shoe(int numberOfDecks) {
        this.counts = new int[11];

        for (int rank = 1; rank <= 9; rank++) {
            counts[rank] = 4 * numberOfDecks;
        }

        counts[10] = 16 * numberOfDecks;
        totalCards = 52 * numberOfDecks;
    }

    private Shoe(int[] counts, int totalCards) {
        this.counts = counts;
        this.totalCards = totalCards;
    }

    public Shoe copy() {
        int[] newCounts = new int[counts.length];
        System.arraycopy(counts, 0, newCounts, 0, counts.length);
        return new Shoe(newCounts, totalCards);
    }

    public int getCount(int rank) {
        return counts[rank];
    }

    public void setCount(int rank, int value) {
        totalCards -= counts[rank];
        counts[rank] = Math.max(0, value);
        totalCards += counts[rank];
    }

    public int getTotalCards() {
        return totalCards;
    }

    public void removeCard(int rank) {
        if (rank < 1 || rank > 10) {
            throw new IllegalArgumentException("Rank inválido: " + rank);
        }
        if (counts[rank] <= 0) {
            throw new IllegalStateException("Já não há cartas do rank " + rank + " no shoe.");
        }
        counts[rank]--;
        totalCards--;
    }

    public void addCard(int rank) {
        if (rank < 1 || rank > 10) {
            throw new IllegalArgumentException("Rank inválido: " + rank);
        }
        counts[rank]++;
        totalCards++;
    }

    public double probabilityOf(int rank) {
        if (totalCards <= 0) {
            return 0.0;
        }
        return (double) counts[rank] / totalCards;
    }

    /*
     * Running count do shoe restante.
     * No Hi-Lo:
     * - 2..6 = +1
     * - 7..9 = 0
     * - 10/A = -1
     */
    public int getHiLoCountOfRemainingShoe() {
        int count = 0;

        for (int rank = 2; rank <= 6; rank++) {
            count += counts[rank];
        }

        count -= counts[1];
        count -= counts[10];

        return count;
    }

    public String compositionKey() {
        StringBuilder sb = new StringBuilder();

        for (int rank = 1; rank <= 10; rank++) {
            sb.append(rank).append(':').append(counts[rank]).append(';');
        }

        return sb.toString();
    }
}