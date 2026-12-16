package strategy;

import model.Action;
import model.Hand;
import model.HoleCardRule;
import model.Rules;

import java.util.Locale;

/*
 * Desvios de índice Hi-Lo (multi-baralho) sobre a estratégia básica:
 * Illustrious 18 (incluindo o seguro) + Fab 4 de surrender.
 *
 * Índices de referência (Schlesinger, 4-8 baralhos, S17; ajustes H17 onde mudam):
 *  Seguro ................. TC >= +3
 *  16 vs 10 ............... fica em TC >= 0
 *  15 vs 10 ............... fica em TC >= +4
 *  10,10 vs 5 / vs 6 ...... separa em TC >= +5 / +4
 *  10 vs 10 ............... dobra em TC >= +4
 *  12 vs 3 / 12 vs 2 ...... fica em TC >= +2 / +3
 *  11 vs Ás ............... dobra em TC >= +1 (S17; com H17 já é básica)
 *  9 vs 2 / 9 vs 7 ........ dobra em TC >= +1 / +3
 *  10 vs Ás ............... dobra em TC >= +4 (S17) / +3 (H17)
 *  16 vs 9 ................ fica em TC >= +5
 *  13 vs 2 / 13 vs 3 ...... fica em TC >= -1 / -2 (abaixo pede)
 *  12 vs 4 / 5 / 6 ........ fica em TC >= 0 / -2 / -1 (abaixo pede)
 *  Fab 4 (surrender): 14 vs 10 (+3), 15 vs 10 (0), 15 vs 9 (+2), 15 vs Ás (+1 S17, -1 H17)
 *
 * Em ENHC sem OBO não se aplicam os desvios de double contra 10/Ás
 * (os índices assumem peek).
 */
public class DeviationEngine {

    public static final double INSURANCE_INDEX = 3.0;

    public record Recommendation(Action action, String reason) {
    }

    public boolean shouldTakeInsurance(double trueCount) {
        return trueCount >= INSURANCE_INDEX;
    }

    public Recommendation apply(Hand hand, int dealerUpRank, Action baseAction, double trueCount, Rules rules) {
        boolean h17 = rules.isDealerHitsSoft17();
        boolean enhc = rules.getHoleCardRule() == HoleCardRule.ENHC;
        boolean canDouble = BasicStrategyEngine.canDouble(hand, rules);
        boolean canSurrender = BasicStrategyEngine.canSurrender(hand, dealerUpRank, rules);
        boolean pair = BasicStrategyEngine.isSplittablePair(hand);
        int up = dealerUpRank;

        if (pair && hand.getCards().get(0).getRank() == 10) {
            if (up == 5 && trueCount >= 5) {
                return dev(Action.SPLIT, "10,10 vs 5 separa a partir de TC +5");
            }
            if (up == 6 && trueCount >= 4) {
                return dev(Action.SPLIT, "10,10 vs 6 separa a partir de TC +4");
            }
            return base(baseAction);
        }

        if (baseAction == Action.SPLIT || hand.isSoft()) {
            return base(baseAction);
        }

        int t = hand.getBestValue();

        // Fab 4 (surrender)
        if (canSurrender) {
            if (t == 14 && up == 10 && trueCount >= 3) {
                return dev(Action.SURRENDER, "14 vs 10 desiste a partir de TC +3");
            }
            if (t == 15 && up == 10) {
                return trueCount >= 0
                        ? base(Action.SURRENDER)
                        : dev(Action.HIT, "15 vs 10 só desiste a partir de TC 0");
            }
            if (t == 15 && up == 9 && trueCount >= 2) {
                return dev(Action.SURRENDER, "15 vs 9 desiste a partir de TC +2");
            }
            if (t == 15 && up == 1) {
                double index = h17 ? -1 : 1;
                if (trueCount >= index && baseAction != Action.SURRENDER) {
                    return dev(Action.SURRENDER, "15 vs Ás desiste a partir de TC " + fmt(index));
                }
                if (trueCount < index && baseAction == Action.SURRENDER) {
                    return dev(Action.HIT, "15 vs Ás só desiste a partir de TC " + fmt(index));
                }
            }
        }

        if (baseAction == Action.SURRENDER) {
            return base(baseAction);
        }

        // Stand / hit
        if (t == 16 && up == 10) {
            return trueCount >= 0 ? dev(Action.STAND, "16 vs 10 fica a partir de TC 0") : base(Action.HIT);
        }
        if (t == 16 && up == 9 && trueCount >= 5) {
            return dev(Action.STAND, "16 vs 9 fica a partir de TC +5");
        }
        if (t == 15 && up == 10 && trueCount >= 4) {
            return dev(Action.STAND, "15 vs 10 fica a partir de TC +4");
        }
        if (t == 13 && up == 2 && trueCount < -1) {
            return dev(Action.HIT, "13 vs 2 pede abaixo de TC -1");
        }
        if (t == 13 && up == 3 && trueCount < -2) {
            return dev(Action.HIT, "13 vs 3 pede abaixo de TC -2");
        }
        if (t == 12 && up == 2 && trueCount >= 3) {
            return dev(Action.STAND, "12 vs 2 fica a partir de TC +3");
        }
        if (t == 12 && up == 3 && trueCount >= 2) {
            return dev(Action.STAND, "12 vs 3 fica a partir de TC +2");
        }
        if (t == 12 && up == 4 && trueCount < 0) {
            return dev(Action.HIT, "12 vs 4 pede abaixo de TC 0");
        }
        if (t == 12 && up == 5 && trueCount < -2) {
            return dev(Action.HIT, "12 vs 5 pede abaixo de TC -2");
        }
        if (t == 12 && up == 6 && trueCount < -1) {
            return dev(Action.HIT, "12 vs 6 pede abaixo de TC -1");
        }

        // Doubles
        if (canDouble) {
            if (t == 11 && up == 1 && !h17 && !enhc && trueCount >= 1) {
                return dev(Action.DOUBLE, "11 vs Ás dobra a partir de TC +1");
            }
            if (t == 10 && up == 10 && !enhc && trueCount >= 4) {
                return dev(Action.DOUBLE, "10 vs 10 dobra a partir de TC +4");
            }
            if (t == 10 && up == 1 && !enhc) {
                double index = h17 ? 3 : 4;
                if (trueCount >= index) {
                    return dev(Action.DOUBLE, "10 vs Ás dobra a partir de TC " + fmt(index));
                }
            }
            if (t == 9 && up == 2 && trueCount >= 1) {
                return dev(Action.DOUBLE, "9 vs 2 dobra a partir de TC +1");
            }
            if (t == 9 && up == 7 && trueCount >= 3) {
                return dev(Action.DOUBLE, "9 vs 7 dobra a partir de TC +3");
            }
        }

        return base(baseAction);
    }

    private static Recommendation base(Action action) {
        return new Recommendation(action, "estratégia básica");
    }

    private static Recommendation dev(Action action, String reason) {
        return new Recommendation(action, "desvio: " + reason);
    }

    private static String fmt(double index) {
        return String.format(Locale.US, "%+.0f", index);
    }
}
