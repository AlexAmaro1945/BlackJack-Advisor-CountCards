package strategy;

import model.BetDecision;
import model.BetSizingConfig;

public class BankrollManager {

    private static final double BLACKJACK_VARIANCE = 1.3;
    private static final double KELLY_FRACTION = 0.50;

    private static final double BASE_MIN_EDGE = 0.50;
    private static final double MIN_EDGE_STEP = 0.05;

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

        if (config.getCurrentBankroll() < config.getMinBet()) {
            return new BetDecision(
                    false,
                    0.0,
                    "Banca abaixo da aposta mínima",
                    playerEdgePercent
            );
        }

        if (playerEdgePercent < config.getMinEdgeToPlay()) {
            return new BetDecision(
                    false,
                    0.0,
                    "Edge abaixo do mínimo para jogar",
                    playerEdgePercent
            );
        }

        double edgeDecimal = playerEdgePercent / 100.0;

        double rawBet = config.getCurrentBankroll()
                * (edgeDecimal / BLACKJACK_VARIANCE)
                * KELLY_FRACTION;

        double maxAllowedByBankroll = config.getCurrentBankroll()
                * config.getMaxBetPercentOfBankroll();

        if (config.getMinBet() > maxAllowedByBankroll) {
            return new BetDecision(
                    false,
                    0.0,
                    "Aposta mínima excede o limite de banca definido",
                    playerEdgePercent
            );
        }

        double finalBet = Math.min(rawBet, maxAllowedByBankroll);
        finalBet = Math.min(finalBet, config.getMaxBet());
        finalBet = roundDownToChipStep(finalBet, config.getChipStep());

        if (finalBet < config.getMinBet()) {
            finalBet = config.getMinBet();
        }

        finalBet = Math.min(finalBet, config.getMaxBet());
        finalBet = roundDownToChipStep(finalBet, config.getChipStep());

        if (finalBet < config.getMinBet()) {
            return new BetDecision(
                    false,
                    0.0,
                    "Aposta final abaixo da mínima",
                    playerEdgePercent
            );
        }

        return new BetDecision(
                true,
                finalBet,
                "Aposta calculada por Kelly fracionado + limites de banca",
                playerEdgePercent
        );
    }

    private double roundDownToChipStep(double value, double chipStep) {
        if (chipStep <= 0.0) {
            return value;
        }
        return Math.floor(value / chipStep) * chipStep;
    }
}