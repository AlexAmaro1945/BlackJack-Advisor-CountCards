package model;

import java.util.EnumMap;
import java.util.Map;

/*
 * Resultado completo da análise de uma mão.
 *
 * Além do EV de cada ação, pode trazer:
 * - o seguro (só com Ás à vista): probabilidade de a hole card ser 10
 *   e EV por unidade apostada no seguro (paga 2:1)
 * - a jogada da tabela (estratégia básica + desvios Hi-Lo para o TC atual),
 *   que é o que um contador faz à mesa sem calculadora
 * - uma nota sobre como o EV está condicionado (peek / ENHC)
 */
public class HandAnalysisResult {

    private final EnumMap<Action, ActionOutcome> outcomes;
    private final Action bestAction;
    private final String engineDescription;

    private Double insuranceTenProbability;
    private Double insuranceEv;
    private Action chartAction;
    private String chartDescription;
    private String note;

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

    public boolean hasInsurance() {
        return insuranceEv != null;
    }

    public Double getInsuranceTenProbability() {
        return insuranceTenProbability;
    }

    public Double getInsuranceEv() {
        return insuranceEv;
    }

    public void setInsurance(double tenProbability, double evPerUnit) {
        this.insuranceTenProbability = tenProbability;
        this.insuranceEv = evPerUnit;
    }

    public Action getChartAction() {
        return chartAction;
    }

    public String getChartDescription() {
        return chartDescription;
    }

    public void setChart(Action chartAction, String chartDescription) {
        this.chartAction = chartAction;
        this.chartDescription = chartDescription;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
