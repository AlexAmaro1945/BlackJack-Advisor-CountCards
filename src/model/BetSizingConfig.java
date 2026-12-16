package model;

public class BetSizingConfig {

    private double initialBankroll;
    private double currentBankroll;
    private double minBet;
    private double maxBet;
    private double chipStep;
    private double minEdgeToPlay;
    private double maxBetPercentOfBankroll;

    // minBet e maxBet são os limites da mesa; estas são as apostas do utilizador
    private BettingMethod bettingMethod = BettingMethod.KELLY_HALF;
    private double ownMinBet;
    private double ownMaxBet;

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
        this.ownMinBet = minBet;
        this.ownMaxBet = maxBet;
    }

    public TableLimits getTableLimits() {
        return new TableLimits(minBet, maxBet, chipStep);
    }

    /*
     * As regras de aposta em uso, sempre dentro dos limites da mesa.
     */
    public BettingPlan getPlan() {
        return new BettingPlan(bettingMethod, ownMinBet, ownMaxBet, minEdgeToPlay, maxBetPercentOfBankroll)
                .within(getTableLimits());
    }

    public void setPlan(BettingPlan plan) {
        bettingMethod = plan.method();
        ownMinBet = plan.minBet();
        ownMaxBet = plan.maxBet();
        minEdgeToPlay = plan.minEdgePercent();
        maxBetPercentOfBankroll = plan.maxFractionOfBankroll();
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
