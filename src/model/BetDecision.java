package model;

public class BetDecision {

    private final boolean shouldPlay;
    private final double recommendedBet;
    private final String reason;
    private final double playerEdgePercent;

    public BetDecision(boolean shouldPlay,
                       double recommendedBet,
                       String reason,
                       double playerEdgePercent) {
        this.shouldPlay = shouldPlay;
        this.recommendedBet = recommendedBet;
        this.reason = reason;
        this.playerEdgePercent = playerEdgePercent;
    }

    public boolean shouldPlay() {
        return shouldPlay;
    }

    public double getRecommendedBet() {
        return recommendedBet;
    }

    public String getReason() {
        return reason;
    }

    public double getPlayerEdgePercent() {
        return playerEdgePercent;
    }
}