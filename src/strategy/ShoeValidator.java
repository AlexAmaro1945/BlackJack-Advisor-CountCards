package strategy;

import model.Card;
import model.ShoeValidationResult;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ShoeValidator {

    public ShoeValidationResult validateKnownCards(List<Card> knownCards, int numberOfDecks) {
        if (numberOfDecks <= 0) {
            return ShoeValidationResult.error("Número de baralhos inválido.");
        }

        Map<String, Integer> rankCounts = new HashMap<>();

        for (Card card : knownCards) {
            String rankKey = normalizeRank(card);
            rankCounts.put(rankKey, rankCounts.getOrDefault(rankKey, 0) + 1);
        }

        int maxPerRank = numberOfDecks * 20;

        for (Map.Entry<String, Integer> entry : rankCounts.entrySet()) {
            String rank = entry.getKey();
            int count = entry.getValue();

            if (count > maxPerRank) {
                return ShoeValidationResult.error(
                        "Shoe impossível: rank " + rank + " apareceu "
                                + count + " vezes, mas com "
                                + numberOfDecks + " decks o máximo é "
                                + maxPerRank + "."
                );
            }
        }

        int maxTotalCards = numberOfDecks * 52;
        if (knownCards.size() > maxTotalCards) {
            return ShoeValidationResult.error(
                    "Shoe impossível: há " + knownCards.size()
                            + " cartas conhecidas, mas o máximo é "
                            + maxTotalCards + "."
            );
        }

        return ShoeValidationResult.ok();
    }

    private String normalizeRank(Card card) {
        try {
            Method method = card.getClass().getMethod("getRank");
            Object rank = method.invoke(card);
            if (rank != null) {
                return normalizeRawRank(rank.toString());
            }
        } catch (Exception ignored) {
        }

        return normalizeRawRank(String.valueOf(card));
    }

    private String normalizeRawRank(String raw) {
        String value = raw.trim().toUpperCase();

        value = value.replace("♠", "")
                .replace("♥", "")
                .replace("♦", "")
                .replace("♣", "")
                .replace("_OF_SPADES", "")
                .replace("_OF_HEARTS", "")
                .replace("_OF_DIAMONDS", "")
                .replace("_OF_CLUBS", "")
                .replace(" OF SPADES", "")
                .replace(" OF HEARTS", "")
                .replace(" OF DIAMONDS", "")
                .replace(" OF CLUBS", "")
                .trim();

        if (value.equals("ACE") || value.equals("A")) return "A";
        if (value.equals("KING") || value.equals("K")) return "K";
        if (value.equals("QUEEN") || value.equals("Q")) return "Q";
        if (value.equals("JACK") || value.equals("J")) return "J";
        if (value.equals("TEN") || value.equals("10") || value.equals("T")) return "10";
        if (value.equals("NINE") || value.equals("9")) return "9";
        if (value.equals("EIGHT") || value.equals("8")) return "8";
        if (value.equals("SEVEN") || value.equals("7")) return "7";
        if (value.equals("SIX") || value.equals("6")) return "6";
        if (value.equals("FIVE") || value.equals("5")) return "5";
        if (value.equals("FOUR") || value.equals("4")) return "4";
        if (value.equals("THREE") || value.equals("3")) return "3";
        if (value.equals("TWO") || value.equals("2")) return "2";

        return value;
    }
}