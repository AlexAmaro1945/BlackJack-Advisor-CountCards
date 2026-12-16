package model;

/*
 * Ações possíveis no blackjack.
 *
 * shortName:
 * - usado na grelha e nos painéis
 */
public enum Action {

    HIT("H"),
    STAND("S"),
    DOUBLE("D"),
    SPLIT("SP"),
    SURRENDER("R");

    private final String shortName;

    Action(String shortName) {
        this.shortName = shortName;
    }

    public String getShortName() {
        return shortName;
    }
}