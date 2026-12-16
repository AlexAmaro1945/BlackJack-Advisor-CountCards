package strategy;

import model.SessionSettlement;
import model.WagerResultType;

public class SettlementFactory {

    public SessionSettlement single(double baseBet, WagerResultType type) {
        return buildSingle(baseBet, type);
    }

    public SessionSettlement split(double baseBet,
                                   WagerResultType firstHand,
                                   WagerResultType secondHand) {

        SessionSettlement left = buildSingle(baseBet, firstHand);
        SessionSettlement right = buildSingle(baseBet, secondHand);

        return new SessionSettlement(
                "Split [" + firstHand.getLabel() + " | " + secondHand.getLabel() + "]",
                left.getNetProfit() + right.getNetProfit(),
                left.getResolvedHands() + right.getResolvedHands(),
                left.getWins() + right.getWins(),
                left.getLosses() + right.getLosses(),
                left.getPushes() + right.getPushes(),
                left.getBlackjacks() + right.getBlackjacks(),
                left.getDoubleWins() + right.getDoubleWins(),
                left.getDoubleLosses() + right.getDoubleLosses(),
                left.getDoublePushes() + right.getDoublePushes(),
                1
        );
    }

    private SessionSettlement buildSingle(double baseBet, WagerResultType type) {
        return switch (type) {
            case WIN -> new SessionSettlement(
                    "Win",
                    baseBet,
                    1,
                    1, 0, 0, 0,
                    0, 0, 0,
                    0
            );

            case LOSS -> new SessionSettlement(
                    "Loss",
                    -baseBet,
                    1,
                    0, 1, 0, 0,
                    0, 0, 0,
                    0
            );

            case PUSH -> new SessionSettlement(
                    "Push",
                    0.0,
                    1,
                    0, 0, 1, 0,
                    0, 0, 0,
                    0
            );

            case BLACKJACK -> new SessionSettlement(
                    "Blackjack 3:2",
                    baseBet * 1.5,
                    1,
                    1, 0, 0, 1,
                    0, 0, 0,
                    0
            );

            case DOUBLE_WIN -> new SessionSettlement(
                    "Double Win",
                    baseBet * 2.0,
                    1,
                    1, 0, 0, 0,
                    1, 0, 0,
                    0
            );

            case DOUBLE_LOSS -> new SessionSettlement(
                    "Double Loss",
                    -baseBet * 2.0,
                    1,
                    0, 1, 0, 0,
                    0, 1, 0,
                    0
            );

            case DOUBLE_PUSH -> new SessionSettlement(
                    "Double Push",
                    0.0,
                    1,
                    0, 0, 1, 0,
                    0, 0, 1,
                    0
            );
        };
    }
}