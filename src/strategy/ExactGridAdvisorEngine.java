package strategy;

import model.Action;
import model.Card;
import model.Hand;
import model.HandAnalysisResult;
import model.Rules;
import model.Shoe;
import model.StrategyCell;

import java.util.List;

/*
 * Motor exato da grelha.
 *
 * No modo exato:
 * - constrói um shoe base apenas com as cartas expostas removidas
 * - para cada célula da grelha cria uma mão hipotética do jogador
 * - remove também a upcard hipotética do dealer
 * - corre o motor exato
 * - devolve a melhor ação e as probabilidades exatas dessa célula
 *
 * Isto é mais pesado do que a grelha aproximada,
 * mas faz a grelha refletir o shoe real conhecido.
 */
public class ExactGridAdvisorEngine {

    private final ShoeFactory shoeFactory;
    private final ExactBlackjackEngine exactBlackjackEngine;

    public ExactGridAdvisorEngine() {
        this.shoeFactory = new ShoeFactory();
        this.exactBlackjackEngine = new ExactBlackjackEngine();
    }

    public StrategyCell buildCell(String section,
                                  String rowLabel,
                                  String dealerLabel,
                                  Rules rules,
                                  List<Card> exposedCards) {

        try {
            Shoe baseShoe = shoeFactory.buildExactShoeFromExposedOnly(rules, exposedCards);

            Hand playerHand = buildRepresentativeHand(section, rowLabel);
            Card dealerUpCard = dealerFromLabel(dealerLabel);

            Shoe cellShoe = baseShoe.copy();

            for (Card card : playerHand.getCards()) {
                if (cellShoe.getCount(card.getRank()) <= 0) {
                    return impossibleCell();
                }
                cellShoe.removeCard(card.getRank());
            }

            if (cellShoe.getCount(dealerUpCard.getRank()) <= 0) {
                return impossibleCell();
            }
            cellShoe.removeCard(dealerUpCard.getRank());

            HandAnalysisResult result = exactBlackjackEngine.analyze(
                    playerHand,
                    dealerUpCard,
                    cellShoe,
                    rules,
                    "Exact grid"
            );

            Action bestAction = result.getBestAction();
            double win = result.getBestOutcome().getWinProbability();
            double push = result.getBestOutcome().getPushProbability();
            double lose = result.getBestOutcome().getLoseProbability();
            double edge = result.getBestOutcome().getEv() * 100.0;

            return new StrategyCell(bestAction, win, push, lose, edge);

        } catch (Exception ex) {
            return impossibleCell();
        }
    }

    private StrategyCell impossibleCell() {
        return new StrategyCell(Action.HIT, 0.0, 0.0, 100.0, -100.0);
    }

    /*
     * Cria uma mão representativa para cada linha da grelha.
     *
     * Nota:
     * "5 thru 8" continua a ser representado por hard 8.
     */
    private Hand buildRepresentativeHand(String section, String rowLabel) {
        Hand hand = new Hand(false);

        if (section.equals("HARD")) {
            switch (rowLabel) {
                case "17+" -> {
                    hand.addCard(new Card(10));
                    hand.addCard(new Card(7));
                }
                case "16" -> {
                    hand.addCard(new Card(10));
                    hand.addCard(new Card(6));
                }
                case "15" -> {
                    hand.addCard(new Card(10));
                    hand.addCard(new Card(5));
                }
                case "14" -> {
                    hand.addCard(new Card(10));
                    hand.addCard(new Card(4));
                }
                case "13" -> {
                    hand.addCard(new Card(10));
                    hand.addCard(new Card(3));
                }
                case "12" -> {
                    hand.addCard(new Card(10));
                    hand.addCard(new Card(2));
                }
                case "11" -> {
                    hand.addCard(new Card(6));
                    hand.addCard(new Card(5));
                }
                case "10" -> {
                    hand.addCard(new Card(6));
                    hand.addCard(new Card(4));
                }
                case "9" -> {
                    hand.addCard(new Card(5));
                    hand.addCard(new Card(4));
                }
                default -> {
                    hand.addCard(new Card(5));
                    hand.addCard(new Card(3));
                }
            }
            return hand;
        }

        if (section.equals("SOFT")) {
            String[] parts = rowLabel.split(",");
            int second = parseSoftPart(parts[1]);

            hand.addCard(new Card(1));
            hand.addCard(new Card(second));
            return hand;
        }

        /*
         * PAIRS
         */
        String left = rowLabel.split(",")[0];
        int rank = parsePairPart(left);

        hand.addCard(new Card(rank));
        hand.addCard(new Card(rank));

        return hand;
    }

    private int parseSoftPart(String text) {
        text = text.trim();

        if ("A".equals(text)) {
            return 1;
        }

        return Integer.parseInt(text);
    }

    private int parsePairPart(String text) {
        text = text.trim();

        return switch (text) {
            case "A" -> 1;
            default -> {
                int value = Integer.parseInt(text);
                yield Math.min(value, 10);
            }
        };
    }

    private Card dealerFromLabel(String label) {
        return switch (label) {
            case "2" -> new Card(2);
            case "3" -> new Card(3);
            case "4" -> new Card(4);
            case "5" -> new Card(5);
            case "6" -> new Card(6);
            case "7" -> new Card(7);
            case "8" -> new Card(8);
            case "9" -> new Card(9);
            case "10" -> new Card(10);
            case "A" -> new Card(1);
            default -> throw new IllegalArgumentException("Dealer inválido: " + label);
        };
    }
}