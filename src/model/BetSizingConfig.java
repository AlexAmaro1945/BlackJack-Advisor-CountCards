package model;

public class BetSizingConfig {

    private double initialBankroll;
    private double currentBankroll;
    private double minBet;
    private double maxBet;
    private double chipStep;
    private double minEdgeToPlay;
    private double maxBetPercentOfBankroll;

    public BetSizingConfig(double initialBankroll,
                           double currentBankroll,
                           double minBet,
                           double maxBet,
                           double chipStep,
                           double minEdgeToPlay,
                           double maxBetPercentOfBankroll) {
        this.initialBankroll = initialBankroll;
        this.currentBankroll = currentBankroll;
        this.minBet = minBet;
        this.maxBet = maxBet;
        this.chipStep = chipStep;
        this.minEdgeToPlay = minEdgeToPlay;
        this.maxBetPercentOfBankroll = maxBetPercentOfBankroll;
    }

    public double getInitialBankroll() {
        return initialBankroll;
    }

    public void setInitialBankroll(double initialBankroll) {
        this.initialBankroll = initialBankroll;
    }

    public double getCurrentBankroll() {
        return currentBankroll;
    }

    public void setCurrentBankroll(double currentBankroll) {
        this.currentBankroll = currentBankroll;
    }

    public double getMinBet() {
        return minBet;
    }

    public void setMinBet(double minBet) {
        this.minBet = minBet;
    }

    public double getMaxBet() {
        return maxBet;
    }

    public void setMaxBet(double maxBet) {
        this.maxBet = maxBet;
    }

    public double getChipStep() {
        return chipStep;
    }

    public void setChipStep(double chipStep) {
        this.chipStep = chipStep;
    }

    public double getMinEdgeToPlay() {
        return minEdgeToPlay;
    }

    public void setMinEdgeToPlay(double minEdgeToPlay) {
        this.minEdgeToPlay = minEdgeToPlay;
    }

    public double getMaxBetPercentOfBankroll() {
        return maxBetPercentOfBankroll;
    }

    public void setMaxBetPercentOfBankroll(double maxBetPercentOfBankroll) {
        this.maxBetPercentOfBankroll = maxBetPercentOfBankroll;
    }
}