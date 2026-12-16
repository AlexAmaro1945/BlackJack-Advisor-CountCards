package model;

/*
 * Modos de cálculo disponíveis na app.
 *
 * TC_APPROX_SHOE:
 * - constrói um shoe aproximado a partir do running count / true count
 *
 * EXACT_COMPOSITION:
 * - usa composição real conhecida das cartas
 */
public enum CalculationMode {

    TC_APPROX_SHOE("Approx shoe from count"),
    EXACT_COMPOSITION("Exact composition");

    private final String displayName;

    CalculationMode(String displayName) {
        this.displayName = displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}