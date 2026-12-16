package model;

/*
 * Perfil de um casino criado pelo utilizador: o nome que ele escolheu e tudo
 * o que depende da mesa (regras, limites de aposta, ficha e cash out).
 *
 * A banca, a vantagem mínima e o método de jogo não fazem parte do perfil:
 * são do jogador, não do casino, e escolhem-se no ecrã inicial.
 *
 * O id nunca muda, por isso o perfil pode mudar de nome sem se perder.
 */
public record CasinoProfile(String id,
                            String name,
                            Rules rules,
                            double minBet,
                            double maxBet,
                            double chipStep,
                            boolean cashOutEnabled) {

    public CasinoProfile withName(String newName) {
        return new CasinoProfile(id, newName, rules, minBet, maxBet, chipStep, cashOutEnabled);
    }

    /*
     * Mesmas regras e limites (ignora o id e o nome)?
     */
    public boolean hasSettings(Rules otherRules,
                               double otherMinBet,
                               double otherMaxBet,
                               double otherChipStep,
                               boolean otherCashOut) {
        return rules.sameAs(otherRules)
                && Math.abs(minBet - otherMinBet) < 1e-9
                && Math.abs(maxBet - otherMaxBet) < 1e-9
                && Math.abs(chipStep - otherChipStep) < 1e-9
                && cashOutEnabled == otherCashOut;
    }

    @Override
    public String toString() {
        return name;
    }
}
