package strategy;

/*
 * Calcula o true count.
 *
 * Fórmula:
 * true count = running count / decks restantes
 */
public class TrueCountCalculator {

    public double calculate(int runningCount, double remainingDecks) {

        /*
         * Evita divisões por zero ou valores absurdos
         * quando os decks restantes estão demasiado baixos.
         */
        if (remainingDecks <= 0.1) {
            return runningCount;
        }

        return runningCount / remainingDecks;
    }
}