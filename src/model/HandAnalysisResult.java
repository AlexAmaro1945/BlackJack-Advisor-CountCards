package model;

import java.util.EnumMap;
import java.util.Map;

/*
 * Resultado completo da análise de uma mão.
 */
public class HandAnalysisResult {

    private final EnumMap<Action, ActionOutcome> outcomes;
    private final Action bestAction;
    private final String engineDescription;

    public HandAnalysisResult(EnumMap<Action, ActionOutcome> outcomes,
                              Action bestAction,
                              String engineDescription) {
        this.outcomes = outcomes;
        this.bestAction = bestAction;
        this.engineDescription = engineDescription;
    }

    public Map<Action, ActionOutcome> getOutcomes() {
        return outcomes;
    }

    public Action getBestAction() {
        return bestAction;
    }

    public ActionOutcome getBestOutcome() {
        return outcomes.get(bestAction);
    }

    public String getEngineDescription() {
        return engineDescription;
    }
}