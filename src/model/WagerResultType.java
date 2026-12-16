package model;

public enum WagerResultType {
    WIN("Win"),
    LOSS("Loss"),
    PUSH("Push"),
    BLACKJACK("Blackjack 3:2"),
    DOUBLE_WIN("Double Win"),
    DOUBLE_LOSS("Double Loss"),
    DOUBLE_PUSH("Double Push");

    private final String label;

    WagerResultType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}