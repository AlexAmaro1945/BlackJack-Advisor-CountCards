package model;

/*
 * Compara a banca quando se aposta segundo as regras da app ou não.
 *
 * Todas as mãos registadas entram aqui, mesmo as que não tiveram aposta,
 * separadas em dois grupos pela indicação que a app dava para essa mão:
 * - withSignal:    a app dizia para apostar
 * - withoutSignal: a app dizia para esperar
 *
 * Cada grupo guarda dois lucros:
 * - theoreticalProfit: apostando em todas as mãos do grupo
 *   (o valor recomendado, ou a aposta mínima quando não há recomendação)
 * - realProfit: só o que o utilizador disse que apostou mesmo
 *
 * As estatísticas da sessão (SessionStats) continuam a contar só as mãos
 * com aposta real.
 */
public class BetComparison {

    public static class Group {
        private int rounds;
        private int betRounds;
        private int wins;
        private int losses;
        private int pushes;
        private double theoreticalProfit;
        private double realProfit;

        public void restore(int rounds, int betRounds, int wins, int losses, int pushes,
                            double theoreticalProfit, double realProfit) {
            this.rounds = rounds;
            this.betRounds = betRounds;
            this.wins = wins;
            this.losses = losses;
            this.pushes = pushes;
            this.theoreticalProfit = theoreticalProfit;
            this.realProfit = realProfit;
        }

        private void register(SessionSettlement theoretical, SessionSettlement real) {
            rounds++;
            wins += theoretical.getWins();
            losses += theoretical.getLosses();
            pushes += theoretical.getPushes();
            theoreticalProfit += theoretical.getNetProfit();

            if (real != null) {
                betRounds++;
                realProfit += real.getNetProfit();
            }
        }

        public int getRounds() {
            return rounds;
        }

        public int getBetRounds() {
            return betRounds;
        }

        public int getWins() {
            return wins;
        }

        public int getLosses() {
            return losses;
        }

        public int getPushes() {
            return pushes;
        }

        public double getTheoreticalProfit() {
            return theoreticalProfit;
        }

        public double getRealProfit() {
            return realProfit;
        }
    }

    private final Group withSignal = new Group();
    private final Group withoutSignal = new Group();

    /*
     * theoretical: resultado com a aposta de referência.
     * real: resultado com o valor apostado, ou null se não houve aposta.
     */
    public void register(boolean signalToBet, SessionSettlement theoretical, SessionSettlement real) {
        (signalToBet ? withSignal : withoutSignal).register(theoretical, real);
    }

    public void reset() {
        withSignal.restore(0, 0, 0, 0, 0, 0.0, 0.0);
        withoutSignal.restore(0, 0, 0, 0, 0, 0.0, 0.0);
    }

    public Group getWithSignal() {
        return withSignal;
    }

    public Group getWithoutSignal() {
        return withoutSignal;
    }

    /*
     * Lucro de quem aposta só quando a app diz, e o valor que ela diz.
     */
    public double getRulesProfit() {
        return withSignal.theoreticalProfit;
    }

    /*
     * Lucro de quem aposta em todas as mãos registadas.
     */
    public double getAlwaysBetProfit() {
        return withSignal.theoreticalProfit + withoutSignal.theoreticalProfit;
    }
}
