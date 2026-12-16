package model;

public class SessionHandRecord {

    private final int roundNumber;
    private final double playerEdgePercent;
    private final double baseBet;
    private final String settlementDescription;
    private final double netProfit;
    private final int resolvedHands;
    private final double bankrollBefore;
    private final double bankrollAfter;

    public SessionHandRecord(int roundNumber,
                             double playerEdgePercent,
                             double baseBet,
                             String settlementDescription,
                             double netProfit,
                             int resolvedHands,
                             double bankrollBefore,
                             double bankrollAfter) {
        this.roundNumber = roundNumber;
        this.playerEdgePercent = playerEdgePercent;
        this.baseBet = baseBet;
        this.settlementDescription = settlementDescription;
        this.netProfit = netProfit;
        this.resolvedHands = resolvedHands;
        this.bankrollBefore = bankrollBefore;
        this.bankrollAfter = bankrollAfter;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public double getPlayerEdgePercent() {
        return playerEdgePercent;
    }

    public double getBaseBet() {
        return baseBet;
    }

    public String getSettlementDescription() {
        return settlementDescription;
    }

    public double getNetProfit() {
        return netProfit;
    }

    public int getResolvedHands() {
        return resolvedHands;
    }

    public double getBankrollBefore() {
        return bankrollBefore;
    }

    public double getBankrollAfter() {
        return bankrollAfter;
    }
}