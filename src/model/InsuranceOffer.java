package model;

import java.util.List;

/*
 * Seguro proposto numa mão: o dealer mostra Ás e o jogador ainda só tem as
 * duas primeiras cartas. Custa até metade da aposta e paga 2:1 se o dealer
 * fizer blackjack.
 *
 * tenProbability:  probabilidade de a segunda carta do dealer ser um 10
 * evPerUnit:       EV por unidade posta no seguro
 * playerBlackjack: o jogador tem blackjack (o seguro é então o "even money",
 *                  se o blackjack pagar 3:2)
 */
public record InsuranceOffer(double tenProbability,
                             double evPerUnit,
                             boolean playerBlackjack,
                             HoleCardRule holeCardRule) {

    public static final double PAYOUT = 2.0;

    public boolean recommended() {
        return evPerUnit > 0.0;
    }

    public static double maxStake(double bet) {
        return bet / 2.0;
    }

    /*
     * O dealer tinha blackjack? Tira-se do resultado sempre que possível;
     * null quer dizer que é preciso perguntar.
     */
    public Boolean dealerBlackjack(List<WagerResultType> results) {
        boolean onlyLosses = true;
        boolean extraBet = results.size() > 1;
        for (WagerResultType result : results) {
            switch (result) {
                case WIN, BLACKJACK, DOUBLE_WIN, DOUBLE_PUSH -> {
                    return false;
                }
                case PUSH -> onlyLosses = false;
                case DOUBLE_LOSS -> extraBet = true;
                case LOSS -> {
                }
            }
        }
        if (!onlyLosses) {
            // Só um blackjack empata com o blackjack do dealer
            return playerBlackjack;
        }
        // Com peek, só se dobra ou separa depois de o dealer mostrar que não tem blackjack
        return extraBet && holeCardRule == HoleCardRule.PEEK ? Boolean.FALSE : null;
    }
}
