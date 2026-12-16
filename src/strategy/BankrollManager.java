package strategy;

import model.BetDecision;
import model.BetSizingConfig;
import model.BettingMethod;
import model.BettingPlan;
import model.TableLimits;

/*
 * Decide se se aposta e quanto, segundo o plano de apostas do utilizador.
 */
public class BankrollManager {

    static final double BLACKJACK_VARIANCE = 1.3;

    private static final double BASE_MIN_EDGE = 0.50;
    private static final double MIN_EDGE_STEP = 0.05;

    // Escada: um degrau por cada +0,5% de vantagem (cerca de +1 na contagem verdadeira)
    private static final double EDGE_PER_STEP = 0.5;
    private static final double[] LADDER = {1, 2, 4, 8, 12, 16};

    /*
     * Vantagem mínima (%) sugerida para apostar.
     *
     * Uma aposta só faz crescer a banca a longo prazo se a vantagem for maior
     * que variância / 2 x (aposta / banca). Com uma banca pequena, a aposta
     * mínima da mesa já é uma fatia grande, por isso é preciso mais vantagem.
     * Nunca sugere menos de 0,5%, para dar margem aos erros de contagem.
     */
    public static double suggestMinEdgePercent(double bankroll, double minBet) {
        if (bankroll <= 0 || minBet <= 0) {
            return BASE_MIN_EDGE;
        }
        double breakEven = BLACKJACK_VARIANCE / 2.0 * (minBet / bankroll) * 100.0;
        double rounded = Math.ceil(breakEven / MIN_EDGE_STEP - 1e-9) * MIN_EDGE_STEP;
        return Math.max(BASE_MIN_EDGE, rounded);
    }

    public BetDecision decideBet(double playerEdgePercent, BetSizingConfig config) {
        BettingPlan plan = config.getPlan();
        double bankroll = config.getCurrentBankroll();
        double bet = betFor(plan, config.getTableLimits(), bankroll, playerEdgePercent);
        if (bet > 0.0) {
            return new BetDecision(true, bet, "Método: " + plan.method().getLabel(), playerEdgePercent);
        }

        String reason;
        if (bankroll < plan.minBet()) {
            reason = "Banca abaixo da aposta mínima";
        } else if (playerEdgePercent < plan.minEdgePercent()) {
            reason = "Vantagem abaixo do mínimo para jogar";
        } else {
            reason = "A aposta mínima passa o limite por mão que definiste";
        }
        return new BetDecision(false, 0.0, reason, playerEdgePercent);
    }

    /*
     * Aposta para esta vantagem, ou 0 para esperar.
     */
    public static double betFor(BettingPlan plan, TableLimits table, double bankroll, double edgePercent) {
        double handLimit = bankroll * plan.maxFractionOfBankroll();
        if (bankroll < plan.minBet()
                || edgePercent < plan.minEdgePercent()
                || plan.minBet() > handLimit + 1e-9) {
            return 0.0;
        }

        double raw = switch (plan.method().getType()) {
            case KELLY -> bankroll * (edgePercent / 100.0) / BLACKJACK_VARIANCE * plan.method().getKellyFraction();
            case SPREAD -> plan.minBet() * ladderUnits(edgePercent, plan.minEdgePercent());
            case FLAT -> plan.minBet();
        };
        double top = Math.min(handLimit, Math.min(plan.maxBet(), table.max()));
        return Math.max(plan.minBet(), roundDownToChip(Math.min(raw, top), table.chip()));
    }

    /*
     * Degraus contados a partir da vantagem mínima. Se ela for negativa (jogar
     * todas as mãos), só se sobe a partir de vantagem zero.
     */
    private static double ladderUnits(double edgePercent, double minEdgePercent) {
        int step = (int) Math.floor((edgePercent - Math.max(0.0, minEdgePercent)) / EDGE_PER_STEP + 1e-9);
        return LADDER[Math.max(0, Math.min(LADDER.length - 1, step))];
    }

    static double roundDownToChip(double value, double chipStep) {
        if (chipStep <= 0.0) {
            return value;
        }
        // Passa por cêntimos para 0,60 / 0,20 não dar 2,9999
        return Math.round(Math.floor(value / chipStep + 1e-9) * chipStep * 100.0) / 100.0;
    }
}
