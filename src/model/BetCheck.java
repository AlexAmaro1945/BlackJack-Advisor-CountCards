package model;

/*
 * Compara o que o utilizador apostou numa mão com o que o método mandava.
 * Só FOLLOWED conta como "segundo o método"; tudo o resto é um desvio.
 */
public enum BetCheck {
    FOLLOWED("Segundo o método"),
    OVER("Fora: apostei a mais"),
    UNDER("Fora: apostei a menos"),
    SHOULD_WAIT("Fora: devia esperar"),
    SKIPPED("Fora: devia apostar");

    private final String label;

    BetCheck(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /*
     * stake = 0 quer dizer que não houve aposta.
     */
    public static BetCheck of(boolean signalToBet, double recommendedBet, double stake) {
        if (stake <= 0) {
            return signalToBet ? SKIPPED : FOLLOWED;
        }
        if (!signalToBet) {
            return SHOULD_WAIT;
        }
        // Tolerância de meio cêntimo: o valor no ecrã está arredondado a cêntimos
        if (Math.abs(stake - recommendedBet) <= 0.005 + 1e-9) {
            return FOLLOWED;
        }
        return stake > recommendedBet ? OVER : UNDER;
    }
}
