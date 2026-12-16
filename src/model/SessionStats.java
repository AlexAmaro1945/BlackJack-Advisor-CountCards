package model;

import java.util.ArrayList;
import java.util.List;

public class SessionStats {

    private final List<SessionHandRecord> history = new ArrayList<>();

    private double initialBankroll;
    private double currentBankroll;

    private int roundsResolved;
    private int handsResolved;

    private int wins;
    private int losses;
    private int pushes;
    private int blackjacks;

    private int doubleWins;
    private int doubleLosses;
    private int doublePushes;

    private int splitRounds;

    public SessionStats(double initialBankroll) {
        this.initialBankroll = initialBankroll;
        this.currentBankroll = initialBankroll;
    }

    public void reset(double initialBankroll) {
        history.clear();
        this.initialBankroll = initialBankroll;
        this.currentBankroll = initialBankroll;

        this.roundsResolved = 0;
        this.handsResolved = 0;

        this.wins = 0;
        this.losses = 0;
        this.pushes = 0;
        this.blackjacks = 0;

        this.doubleWins = 0;
        this.doubleLosses = 0;
        this.doublePushes = 0;

        this.splitRounds = 0;
    }

    public void applyNewInitialBankrollKeepingProfit(double newInitialBankroll) {
        double profit = getProfit();
        this.initialBankroll = newInitialBankroll;
        this.currentBankroll = newInitialBankroll + profit;
    }

    public void restoreState(double initialBankroll,
                             double currentBankroll,
                             int roundsResolved,
                             int handsResolved,
                             int wins,
                             int losses,
                             int pushes,
                             int blackjacks,
                             int doubleWins,
                             int doubleLosses,
                             int doublePushes,
                             int splitRounds) {
        history.clear();

        this.initialBankroll = initialBankroll;
        this.currentBankroll = currentBankroll;

        this.roundsResolved = roundsResolved;
        this.handsResolved = handsResolved;

        this.wins = wins;
        this.losses = losses;
        this.pushes = pushes;
        this.blackjacks = blackjacks;

        this.doubleWins = doubleWins;
        this.doubleLosses = doubleLosses;
        this.doublePushes = doublePushes;

        this.splitRounds = splitRounds;
    }

    public void registerSettlement(double playerEdgePercent,
                                   double baseBet,
                                   SessionSettlement settlement) {
        double before = currentBankroll;
        double after = before + settlement.getNetProfit();

        currentBankroll = after;

        roundsResolved++;
        handsResolved += settlement.getResolvedHands();

        wins += settlement.getWins();
        losses += settlement.getLosses();
        pushes += settlement.getPushes();
        blackjacks += settlement.getBlackjacks();

        doubleWins += settlement.getDoubleWins();
        doubleLosses += settlement.getDoubleLosses();
        doublePushes += settlement.getDoublePushes();

        splitRounds += settlement.getSplitRounds();

        history.add(new SessionHandRecord(
                history.size() + 1,
                playerEdgePercent,
                baseBet,
                settlement.getDescription(),
                settlement.getNetProfit(),
                settlement.getResolvedHands(),
                before,
                after
        ));
    }

    public List<SessionHandRecord> getHistory() {
        return history;
    }

    public double getInitialBankroll() {
        return initialBankroll;
    }

    public double getCurrentBankroll() {
        return currentBankroll;
    }

    public double getProfit() {
        return currentBankroll - initialBankroll;
    }

    public int getRoundsResolved() {
        return roundsResolved;
    }

    public int getHandsResolved() {
        return handsResolved;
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