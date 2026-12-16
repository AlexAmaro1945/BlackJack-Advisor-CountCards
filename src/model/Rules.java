package model;

/*
 * Regras da mesa.
 *
 * Nesta versão:
 * - número de decks
 * - dealer hits soft 17
 * - double after split
 * - surrender permitido
 */
public class Rules {

    private int numberOfDecks;
    private boolean dealerHitsSoft17;
    private boolean doubleAfterSplitAllowed;
    private boolean surrenderAllowed;

    public Rules(int numberOfDecks,
                 boolean dealerHitsSoft17,
                 boolean doubleAfterSplitAllowed,
                 boolean surrenderAllowed) {
        this.numberOfDecks = numberOfDecks;
        this.dealerHitsSoft17 = dealerHitsSoft17;
        this.doubleAfterSplitAllowed = doubleAfterSplitAllowed;
        this.surrenderAllowed = surrenderAllowed;
    }

    public int getNumberOfDecks() {
        return numberOfDecks;
    }

    public void setNumberOfDecks(int numberOfDecks) {
        this.numberOfDecks = numberOfDecks;
    }

    public boolean isDealerHitsSoft17() {
        return dealerHitsSoft17;
    }

    public void setDealerHitsSoft17(boolean dealerHitsSoft17) {
        this.dealerHitsSoft17 = dealerHitsSoft17;
    }

    public boolean isDoubleAfterSplitAllowed() {
        return doubleAfterSplitAllowed;
    }

    public void setDoubleAfterSplitAllowed(boolean doubleAfterSplitAllowed) {
        this.doubleAfterSplitAllowed = doubleAfterSplitAllowed;
    }

    public boolean isSurrenderAllowed() {
        return surrenderAllowed;
    }

    public void setSurrenderAllowed(boolean surrenderAllowed) {
        this.surrenderAllowed = surrenderAllowed;
    }
}