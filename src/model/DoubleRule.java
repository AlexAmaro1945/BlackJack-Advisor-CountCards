package model;

/*
 * Em que mãos de 2 cartas se pode dobrar.
 */
public enum DoubleRule {

    ANY_TWO("Double: qualquer"),
    NINE_TO_ELEVEN("Double: 9-11"),
    TEN_ELEVEN("Double: 10-11");

    private final String displayName;

    DoubleRule(String displayName) {
        this.displayName = displayName;
    }

    /*
     * hardTotal conta os ases como 1.
     * Nas restrições 9-11 / 10-11 só se aceitam mãos hard
     * (é a leitura habitual nos casinos europeus).
     */
    public boolean allows(int hardTotal, boolean soft) {
        return switch (this) {
            case ANY_TWO -> true;
            case NINE_TO_ELEVEN -> !soft && hardTotal >= 9 && hardTotal <= 11;
            case TEN_ELEVEN -> !soft && hardTotal >= 10 && hardTotal <= 11;
        };
    }

    @Override
    public String toString() {
        return displayName;
    }
}
