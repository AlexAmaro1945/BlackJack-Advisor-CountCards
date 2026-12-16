package strategy;

import model.BetDecision;
import model.BetSizingConfig;

public class BankrollManager {

    private static final double BLACKJACK_VARIANCE = 1.3;
    private static final double KELLY_FRACTION = 0.50;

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