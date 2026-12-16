package model;

/*
 * Representa uma célula da grelha visual.
 *
 * Nota:
 * esta classe continua a servir a grelha.
 * A análise "exata" da mão atual usa ActionOutcome / HandAnalysisResult.
 */
public class StrategyCell {

    private final Action action;
    private final double winProbability;
    private final double pushProbability;
    private final double loseProbability;
    private final double playerEdge;

    public StrategyCell(Action action,
                        double winProbability,
                        double pushProbability,
                        double loseProbability,
                        double playerEdge) {
        this.action = action;
        this.winProbability = winProbability;
        this.pushProbability = pushProbability;
        this.loseProbability = loseProbability;
        this.playerEdge = playerEdge;
    }

    public Action getAction() {
        return action;
    }

    public double getWinProbability() {
        return winProbability;
    }

    public double getPushProbability() {
        return pushProbability;
    }

    public double getLoseProbability() {
        return loseProbability;
    }

    public double getPlayerEdge() {
        return playerEdge;
    }
}