package model;

import java.time.LocalDateTime;

/*
 * Uma ronda registada, para a lista de jogadas de uma banca.
 *
 * signalToBet:    a app dizia para apostar?
 * referenceBet:   aposta recomendada (ou a mínima, quando a app dizia para esperar)
 * stake:          valor apostado, ou null se não houve aposta
 * result:         resultado em texto ("Ganhei", "Split: Ganhei / Perdi", ...)
 * netProfit:      lucro real (0 sem aposta)
 * referenceProfit: lucro que teria dado com a aposta de referência
 * bankrollAfter:  banca real depois da ronda
 * casino:         nome do perfil em uso ("" = nenhum)
 */
public record HandLogEntry(LocalDateTime time,
                           boolean signalToBet,
                           double referenceBet,
                           Double stake,
                           String result,
                           double netProfit,
                           double referenceProfit,
                           double bankrollAfter,
                           String casino) {

    public BetCheck check() {
        return BetCheck.of(signalToBet, referenceBet, stake == null ? 0.0 : stake);
    }

    private static final String SEPARATOR = "|";
    private static final int FIELDS = 9;

    /*
     * Uma linha de texto. O casino vai no fim porque é o único campo livre
     * (o nome pode conter o separador).
     */
    public String toLine() {
        return String.join(SEPARATOR,
                time.toString(),
                String.valueOf(signalToBet),
                String.valueOf(referenceBet),
                stake == null ? "" : String.valueOf(stake),
                result,
                String.valueOf(netProfit),
                String.valueOf(referenceProfit),
                String.valueOf(bankrollAfter),
                casino);
    }

    public static HandLogEntry fromLine(String line) {
        String[] f = line.split("\\|", FIELDS);
        if (f.length != FIELDS) {
            throw new IllegalArgumentException("Linha de jogada inválida");
        }
        return new HandLogEntry(
                LocalDateTime.parse(f[0]),
                Boolean.parseBoolean(f[1]),
                Double.parseDouble(f[2]),
                f[3].isEmpty() ? null : Double.valueOf(f[3]),
                f[4],
                Double.parseDouble(f[5]),
                Double.parseDouble(f[6]),
                Double.parseDouble(f[7]),
                f[8]);
    }
}
