package strategy;

import model.Card;
import model.ShoeValidationResult;

import java.util.List;

/*
 * Verifica se as cartas conhecidas são possíveis para o número de baralhos:
 * no máximo 4 cartas de cada rank por baralho (16 para os 10/J/Q/K)
 * e no máximo 52 cartas por baralho.
 */
public class ShoeValidator {

    public ShoeValidationResult validateKnownCards(List<Card> knownCards, int numberOfDecks) {
        if (numberOfDecks <= 0) {
            return ShoeValidationResult.error("Número de baralhos inválido.");
        }

        int maxTotalCards = numberOfDecks * 52;
        if (knownCards.size() > maxTotalCards) {
            return ShoeValidationResult.error(
                    "Shoe impossível: há " + knownCards.size()
                            + " cartas conhecidas, mas o máximo é "
                            + maxTotalCards + "."
            );
        }

        int[] counts = new int[11];
        for (Card card : knownCards) {
            counts[card.getRank()]++;
        }

        for (int rank = 1; rank <= 10; rank++) {
            int max = maxPerRank(rank, numberOfDecks);
            if (counts[rank] > max) {
                return ShoeValidationResult.error(
                        "Shoe impossível: " + rankName(rank) + " apareceu "
                                + counts[rank] + " vezes, mas com "
                                + numberOfDecks + " baralhos o máximo é "
                                + max + "."
                );
            }
        }

        return ShoeValidationResult.ok();
    }

    public static int maxPerRank(int rank, int numberOfDecks) {
        return (rank == 10 ? 16 : 4) * numberOfDecks;
    }

    private static String rankName(int rank) {
        return switch (rank) {
            case 1 -> "o Ás";
            case 10 -> "o 10/J/Q/K";
            default -> "o " + rank;
        };
    }
}
