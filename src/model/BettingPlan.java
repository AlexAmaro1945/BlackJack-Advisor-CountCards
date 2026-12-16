package model;

/*
 * As regras de aposta que o utilizador decidiu seguir: o método e os valores.
 *
 * minBet / maxBet        as apostas do utilizador (dentro dos limites da mesa)
 * minEdgePercent         vantagem a partir da qual se aposta
 * maxFractionOfBankroll  o máximo que uma mão pode levar da banca atual
 */
public record BettingPlan(BettingMethod method,
                          double minBet,
                          double maxBet,
                          double minEdgePercent,
                          double maxFractionOfBankroll) {

    /*
     * O mesmo plano, com as apostas dentro dos limites da mesa.
     */
    public BettingPlan within(TableLimits table) {
        double min = Math.max(table.min(), Math.min(table.max(), minBet));
        double max = Math.max(min, Math.min(table.max(), maxBet));
        return new BettingPlan(method, min, max, minEdgePercent, maxFractionOfBankroll);
    }

    public boolean sameAs(BettingPlan other) {
        return other != null
                && method == other.method
                && Math.abs(minBet - other.minBet) < 0.005
                && Math.abs(maxBet - other.maxBet) < 0.005
                && Math.abs(minEdgePercent - other.minEdgePercent) < 0.005
                && Math.abs(maxFractionOfBankroll - other.maxFractionOfBankroll) < 0.00005;
    }
}
