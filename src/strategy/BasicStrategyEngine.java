package strategy;

import model.Action;
import model.Hand;
import model.HoleCardRule;
import model.Rules;

/*
 * Estratégia básica para 4-8 baralhos (tabelas padrão), ajustada às regras:
 * - S17 / H17
 * - DAS ou não
 * - late surrender (e se é permitido contra Ás)
 * - ENHC sem OBO (não dobrar 11 vs 10/Ás, não separar 8,8 vs 10/Ás nem A,A vs Ás)
 * - restrições de double (9-11, 10-11)
 *
 * A análise da mão atual é feita por EV no ExactBlackjackEngine; isto é a
 * "tabela" que o jogador usa à mesa, e que serve de base aos desvios Hi-Lo.
 *
 * Códigos das tabelas (colunas: dealer 2,3,4,5,6,7,8,9,10,A):
 *  H  = hit            S  = stand
 *  D  = double, senão hit       Ds = double, senão stand
 *  P  = split          Ph = split se houver DAS, senão hit
 *  R  = surrender, senão hit    Rs = surrender, senão stand
 *  Rp = surrender, senão split
 */
public class BasicStrategyEngine {

    private static final String[] HARD = new String[22];
    private static final String[] SOFT = new String[22];
    private static final String[] PAIRS = new String[11];

    static {
        for (int t = 4; t <= 8; t++) {
            HARD[t] = "H H H H H H H H H H";
        }
        HARD[9] = "H D D D D H H H H H";
        HARD[10] = "D D D D D D D D H H";
        HARD[11] = "D D D D D D D D D H";
        HARD[12] = "H H S S S H H H H H";
        HARD[13] = "S S S S S H H H H H";
        HARD[14] = "S S S S S H H H H H";
        HARD[15] = "S S S S S H H H R H";
        HARD[16] = "S S S S S H H R R R";
        for (int t = 17; t <= 21; t++) {
            HARD[t] = "S S S S S S S S S S";
        }

        SOFT[13] = "H H H D D H H H H H";
        SOFT[14] = "H H H D D H H H H H";
        SOFT[15] = "H H D D D H H H H H";
        SOFT[16] = "H H D D D H H H H H";
        SOFT[17] = "H D D D D H H H H H";
        SOFT[18] = "S Ds Ds Ds Ds S S H H H";
        SOFT[19] = "S S S S S S S S S S";
        SOFT[20] = "S S S S S S S S S S";
        SOFT[21] = "S S S S S S S S S S";

        PAIRS[1] = "P P P P P P P P P P";
        PAIRS[2] = "Ph Ph P P P P H H H H";
        PAIRS[3] = "Ph Ph P P P P H H H H";
        PAIRS[4] = "H H H Ph Ph H H H H H";
        PAIRS[5] = null; // 5,5 joga-se como hard 10
        PAIRS[6] = "Ph P P P P H H H H H";
        PAIRS[7] = "P P P P P P H H H H";
        PAIRS[8] = "P P P P P P P P P P";
        PAIRS[9] = "P P P P P S P P S S";
        PAIRS[10] = "S S S S S S S S S S";
    }

    /*
     * Jogada da tabela para a mão e a upcard (rank 1 = Ás), já legal
     * para as regras e para a mão (ex.: com 3 cartas não há double).
     */
    public Action recommend(Hand hand, int dealerUpRank, Rules rules) {
        String code = code(hand, dealerUpRank, rules);
        return resolve(code, hand, dealerUpRank, rules);
    }

    /*
     * Código bruto da tabela (antes de ver se a ação é legal).
     */
    String code(Hand hand, int dealerUpRank, Rules rules) {
        int col = dealerUpRank == 1 ? 9 : dealerUpRank - 2;
        boolean h17 = rules.isDealerHitsSoft17();
        boolean enhc = rules.getHoleCardRule() == HoleCardRule.ENHC;

        if (isSplittablePair(hand)) {
            int pairRank = hand.getCards().get(0).getRank();
            String row = PAIRS[pairRank];
            if (row != null) {
                String code = cell(row, col);

                if (pairRank == 8 && dealerUpRank == 1 && h17) {
                    code = "Rp";
                }
                if (enhc) {
                    if (pairRank == 8 && (dealerUpRank == 10 || dealerUpRank == 1)) {
                        code = "R";
                    }
                    if (pairRank == 1 && dealerUpRank == 1) {
                        code = "H";
                    }
                }
                return code;
            }
        }

        int best = hand.getBestValue();

        if (hand.isSoft() && best <= 21) {
            if (best <= 12) {
                return "H"; // A,A sem poder separar
            }
            String code = cell(SOFT[best], col);
            if (h17 && best == 18 && dealerUpRank == 2) {
                code = "Ds";
            }
            if (h17 && best == 19 && dealerUpRank == 6) {
                code = "Ds";
            }
            return code;
        }

        if (best >= 21) {
            return "S";
        }

        int row = Math.max(4, best);
        String code = cell(HARD[row], col);

        if (h17) {
            if (best == 11 && dealerUpRank == 1) {
                code = "D";
            }
            if (best == 15 && dealerUpRank == 1) {
                code = "R";
            }
            if (best == 17 && dealerUpRank == 1) {
                code = "Rs";
            }
        }

        if (enhc && best == 11 && (dealerUpRank == 10 || dealerUpRank == 1)) {
            code = "H";
        }

        return code;
    }

    Action resolve(String code, Hand hand, int dealerUpRank, Rules rules) {
        boolean canDouble = canDouble(hand, rules);
        boolean canSurrender = canSurrender(hand, dealerUpRank, rules);
        boolean canSplit = isSplittablePair(hand);

        return switch (code) {
            case "S" -> Action.STAND;
            case "D" -> canDouble ? Action.DOUBLE : Action.HIT;
            case "Ds" -> canDouble ? Action.DOUBLE : Action.STAND;
            case "P" -> canSplit ? Action.SPLIT : withoutSplit(hand, dealerUpRank, rules);
            case "Ph" -> canSplit && rules.isDoubleAfterSplitAllowed() ? Action.SPLIT : withoutSplit(hand, dealerUpRank, rules);
            case "R" -> canSurrender ? Action.SURRENDER : Action.HIT;
            case "Rs" -> canSurrender ? Action.SURRENDER : Action.STAND;
            case "Rp" -> canSurrender ? Action.SURRENDER : (canSplit ? Action.SPLIT : Action.HIT);
            default -> Action.HIT;
        };
    }

    private Action withoutSplit(Hand hand, int dealerUpRank, Rules rules) {
        // Joga o par como mão normal (ex.: 4,4 sem DAS = hard 8)
        Hand asTotal = new Hand(true);
        for (var card : hand.getCards()) {
            asTotal.addCard(card);
        }
        String code = code(asTotal, dealerUpRank, rules);
        if (code.startsWith("P")) {
            return Action.HIT;
        }
        boolean canDouble = canDouble(hand, rules);
        boolean canSurrender = canSurrender(hand, dealerUpRank, rules);
        return switch (code) {
            case "S" -> Action.STAND;
            case "D" -> canDouble ? Action.DOUBLE : Action.HIT;
            case "Ds" -> canDouble ? Action.DOUBLE : Action.STAND;
            case "R" -> canSurrender ? Action.SURRENDER : Action.HIT;
            case "Rs" -> canSurrender ? Action.SURRENDER : Action.STAND;
            default -> Action.HIT;
        };
    }

    static boolean canDouble(Hand hand, Rules rules) {
        return hand.size() == 2
                && (!hand.isSplitHand() || rules.isDoubleAfterSplitAllowed())
                && rules.getDoubleRule().allows(hand.getHardTotal(), hand.isSoft());
    }

    static boolean canSurrender(Hand hand, int dealerUpRank, Rules rules) {
        return hand.size() == 2 && !hand.isSplitHand() && rules.isSurrenderAllowedAgainst(dealerUpRank);
    }

    static boolean isSplittablePair(Hand hand) {
        return hand.canSplit() && !hand.isSplitHand();
    }

    private static String cell(String row, int col) {
        return row.trim().split("\\s+")[col];
    }
}
