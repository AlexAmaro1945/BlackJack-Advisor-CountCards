package strategy;

import model.InsuranceOffer;
import model.SessionSettlement;
import model.WagerResultType;

public class SettlementFactory {

    /*
     * blackjackPayout: pagamento do blackjack configurado na mesa (1.5 = 3:2, 1.2 = 6:5).
     */
    public SessionSettlement single(double baseBet, WagerResultType type, double blackjackPayout) {
        return buildSingle(baseBet, type, blackjackPayout);
    }

    /*
     * Num split não há blackjack: um Ás + 10 numa mão separada é um 21 normal (paga 1:1).
     */
    public SessionSettlement split(double baseBet,
                                   WagerResultType firstHand,
                                   WagerResultType secondHand) {

        SessionSettlement left = buildSingle(baseBet, asSplitResult(firstHand), 1.0);
        SessionSettlement right = buildSingle(baseBet, asSplitResult(secondHand), 1.0);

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

    /*
     * Lucro do seguro: paga 2:1 se o dealer tiver blackjack, senão perde-se.
     */
    public double insuranceProfit(double insuranceStake, boolean dealerBlackjack) {
        return dealerBlackjack ? insuranceStake * InsuranceOffer.PAYOUT : -insuranceStake;
    }

    /*
     * A mesma ronda com mais este lucro. O seguro não conta como mão ganha ou perdida.
     */
    public SessionSettlement withExtraProfit(SessionSettlement s, double extra) {
        return new SessionSettlement(s.getDescription(), s.getNetProfit() + extra, s.getResolvedHands(),
                s.getWins(), s.getLosses(), s.getPushes(), s.getBlackjacks(),
                s.getDoubleWins(), s.getDoubleLosses(), s.getDoublePushes(), s.getSplitRounds());
    }

    private WagerResultType asSplitResult(WagerResultType type) {
        return type == WagerResultType.BLACKJACK ? WagerResultType.WIN : type;
    }

    private SessionSettlement buildSingle(double baseBet, WagerResultType type, double blackjackPayout) {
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
                    "Blackjack " + payoutLabel(blackjackPayout),
                    baseBet * blackjackPayout,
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

    private static String payoutLabel(double payout) {
        if (Math.abs(payout - 1.5) < 1e-9) {
            return "3:2";
        }
        if (Math.abs(payout - 1.2) < 1e-9) {
            return "6:5";
        }
        if (Math.abs(payout - 1.0) < 1e-9) {
            return "1:1";
        }
        return String.format(java.util.Locale.US, "x%.2f", payout);
    }
}
