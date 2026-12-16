package model;

public class SessionSettlement {

    private final String description;
    private final double netProfit;
    private final int resolvedHands;
    private final int wins;
    private final int losses;
    private final int pushes;
    private final int blackjacks;
    private final int doubleWins;
    private final int doubleLosses;
    private final int doublePushes;
    private final int splitRounds;

    public SessionSettlement(String description,
                             double netProfit,
                             int resolvedHands,
                             int wins,
                             int losses,
                             int pushes,
                             int blackjacks,
                             int doubleWins,
                             int doubleLosses,
                             int doublePushes,
                             int splitRounds) {
        this.description = description;
        this.netProfit = netProfit;
        this.resolvedHands = resolvedHands;
        this.wins = wins;
        this.losses = losses;
        this.pushes = pushes;
        this.blackjacks = blackjacks;
        this.doubleWins = doubleWins;
        this.doubleLosses = doubleLosses;
        this.doublePushes = doublePushes;
        this.splitRounds = splitRounds;
    }

    public String getDescription() {
        return description;
    }

    public double getNetProfit() {
        return netProfit;
    }

    public int getResolvedHands() {
        return resolvedHands;
    }

    public int getWins() {
        return wins;
    }

    public int getLosses() {
        return losses;
    }

    public int getPushes() {
        return pushes;
    }

    public int getBlackjacks() {
        return blackjacks;
    }

    public int getDoubleWins() {
        return doubleWins;
    }

    public int getDoubleLosses() {
        return doubleLosses;
    }

    public int getDoublePushes() {
        return doublePushes;
    }

    public int getSplitRounds() {
        return splitRounds;
    }
}
