package strategy;

import model.Card;
import model.Hand;

import java.util.ArrayList;
import java.util.List;

/*
 * Parser simples para mãos e listas de cartas.
 *
 * Exemplos aceites:
 * - "A,7"
 * - "10 6"
 * - "A-6"
 * - "K,Q"
 * - "V,D,R"
 *
 * Cartas de valor 10 aceites:
 * - 10
 * - T
 * - J
 * - Q
 * - K
 * - V (valete)
 * - D (dama)
 * - R (rei)
 */
public class HandParser {

    public Hand parseHand(String text) {
        List<Card> cards = parseCards(text);

        if (cards.isEmpty()) {
            throw new IllegalArgumentException("A mão do jogador não pode estar vazia.");
        }

        Hand hand = new Hand(false);

        for (Card card : cards) {
            hand.addCard(card);
        }

        return hand;
    }

    public Hand parseOptionalHand(String text) {
        List<Card> cards = parseCards(text);

        if (cards.isEmpty()) {
            return null;
        }

        Hand hand = new Hand(false);

        for (Card card : cards) {
            hand.addCard(card);
        }

        return hand;
    }

    public Card parseSingleCard(String text) {
        List<Card> cards = parseCards(text);

        if (cards.size() != 1) {
            throw new IllegalArgumentException("Deves indicar exatamente 1 carta para o dealer.");
        }

        return cards.get(0);
    }

    public Card parseOptionalSingleCard(String text) {
        List<Card> cards = parseCards(text);

        if (cards.isEmpty()) {
            return null;
        }

        if (cards.size() != 1) {
            throw new IllegalArgumentException("Deves indicar exatamente 1 carta para o dealer.");
        }

        return cards.get(0);
    }

    public List<Card> parseCardList(String text) {
        return parseCards(text);
    }

    private List<Card> parseCards(String text) {
        List<Card> cards = new ArrayList<>();

        if (text == null || text.trim().isEmpty()) {
            return cards;
        }

        String[] parts = text.trim().toUpperCase().split("[,;\\s\\-_/]+");

        for (String part : parts) {
            if (part.isBlank()) {
                continue;
            }
            cards.add(new Card(parseRank(part)));
        }

        return cards;
    }

    private int parseRank(String token) {
        return switch (token) {
            case "A" -> 1;

            case "10", "T",
                 "J", "Q", "K",
                 "V", "D", "R" -> 10;

            case "2", "3", "4", "5", "6", "7", "8", "9" -> Integer.parseInt(token);

            default -> throw new IllegalArgumentException("Carta inválida: " + token);
        };
    }
}