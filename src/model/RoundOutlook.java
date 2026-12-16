package model;

/*
 * Valor esperado de uma ronda nova (antes de ver cartas) para um sapato.
 *
 * playerEdgePercent: vantagem do jogador em % da aposta inicial
 *   (ex.: -0.45 = a casa ganha 0,45% de cada aposta).
 * win/push/lose: probabilidades em fração (0..1) do resultado da mão principal.
 */
public class RoundOutlook {

    private final double playerEdgePercent;
    private final double winProbability;
    private final double pushProbability;
    private final double loseProbability;

    public RoundOutlook(double playerEdgePercent,
                        double winProbability,
                        double pushProbability,
                        double loseProbability) {
        this.playerEdgePercent = playerEdgePercent;
        this.winProbability = winProbability;
        this.pushProbability = pushProbability;
        this.loseProbability = loseProbability;
    }

    public double getPlayerEdgePercent() {
        return playerEdgePercent;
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
}
