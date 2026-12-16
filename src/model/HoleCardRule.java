package model;

/*
 * Como o dealer trata a hole card (segunda carta).
 *
 * PEEK:
 * - jogo americano: com Ás ou 10 à vista o dealer espreita.
 *   Se tiver blackjack a mão acaba logo e o jogador só perde a aposta original.
 *   Quando o jogador decide, já sabe que o dealer NÃO tem blackjack,
 *   por isso os EV das jogadas são condicionados a isso.
 *
 * ENHC:
 * - European No Hole Card: o dealer só tira a 2.ª carta no fim.
 *   Se fizer blackjack, o jogador perde tudo o que apostou (doubles e splits incluídos).
 *
 * ENHC_OBO:
 * - sem hole card, mas "Original Bets Only": contra blackjack do dealer
 *   o jogador só perde a aposta original (devolvem-se doubles e splits).
 *   Estrategicamente equivale ao PEEK.
 */
public enum HoleCardRule {

    PEEK("Peek (americano)"),
    ENHC("ENHC (perde tudo vs BJ)"),
    ENHC_OBO("ENHC + OBO");

    private final String displayName;

    HoleCardRule(String displayName) {
        this.displayName = displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
