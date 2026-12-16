package model;

/*
 * Resultado de uma ação específica.
 *
 * ev:
 * - valor esperado em unidades da aposta inicial
 * - ex.: +0.12 significa +0.12 unidades por mão, em média
 * - no split é o total das mãos todas (em unidades da aposta inicial)
 *
 * Probabilidades:
 * - SEMPRE em fração (0.0 a 1.0), em todos os motores.
 *   A UI é que as mostra em %.
 * - no split são a média por mão.
 */
public class ActionOutcome {

    private final Action action;
    private final boolean legal;
    private final double winProbability;
    private final double pushProbability;
    private final double loseProbability;
    private final double ev;

    public ActionOutcome(Action action,
                         boolean legal,
                         double winProbability,
                         double pushProbability,
                         double loseProbability,
                         double ev) {
        this.action = action;
        this.legal = legal;
        this.winProbability = winProbability;
        this.pushProbability = pushProbability;
        this.loseProbability = loseProbability;
        this.ev = ev;
    }

    public Action getAction() {
        return action;
    }

    public boolean isLegal() {
        return legal;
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

    public double getEv() {
        return ev;
    }

    public static ActionOutcome illegal(Action action) {
        return new ActionOutcome(action, false, 0.0, 0.0, 0.0, Double.NEGATIVE_INFINITY);
    }

    public static ActionOutcome of(Action action,
                                   double winProbability,
                                   double pushProbability,
                                   double loseProbability,
                                   double ev) {
        return new ActionOutcome(action, true, winProbability, pushProbability, loseProbability, ev);
    }

    @Override
    public String toString() {
        if (!legal) {
            return "ILEGAL";
        }

        return String.format(
                java.util.Locale.US,
                "EV %+.4f | W %.1f%% / P %.1f%% / L %.1f%%",
                ev,
                winProbability * 100.0,
                pushProbability * 100.0,
                loseProbability * 100.0
        );
    }
}
