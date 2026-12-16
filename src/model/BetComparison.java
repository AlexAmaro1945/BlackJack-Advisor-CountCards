package model;

import java.util.EnumMap;
import java.util.Map;

/*
 * Divide a banca em dois lados, conforme cada aposta seguiu ou não o método:
 * - method:    apostou o valor certo no momento certo
 * - deviation: apostou a mais, a menos, ou quando devia esperar
 *
 * A soma dos lucros dos dois lados é o lucro real da banca. As mãos sem aposta
 * não mexem em dinheiro: só contam nas contagens por tipo (getCount).
 *
 * O seguro é uma aposta à parte: o seu lucro vai para o lado certo conforme a
 * app o recomendava ou não, seja qual for o lado da aposta principal.
 *
 * alwaysMethodProfit é o lucro de quem tivesse seguido o método em todas as
 * mãos registadas, incluindo as que o utilizador não apostou.
 */
public class BetComparison {

    public static class Side {
        private int bets;
        private int wins;
        private int losses;
        private int pushes;
        private double profit;

        public void restore(int bets, int wins, int losses, int pushes, double profit) {
            this.bets = bets;
            this.wins = wins;
            this.losses = losses;
            this.pushes = pushes;
            this.profit = profit;
        }

        public int getBets() {
            return bets;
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

        public double getProfit() {
            return profit;
        }
    }

    /*
     * Seguros: tomados quando a app dizia (good), tomados contra a indicação
     * (bad) e recusados quando a app dizia para tomar (missed).
     */
    public static class Insurance {
        private int good;
        private int bad;
        private int missed;
        private double profit;

        public void restore(int good, int bad, int missed, double profit) {
            this.good = good;
            this.bad = bad;
            this.missed = missed;
            this.profit = profit;
        }

        public int getGood() {
            return good;
        }

        public int getBad() {
            return bad;
        }

        public int getMissed() {
            return missed;
        }

        public double getProfit() {
            return profit;
        }

        public boolean isEmpty() {
            return good == 0 && bad == 0 && missed == 0;
        }
    }

    private final Insurance insurance = new Insurance();
    private final Side method = new Side();
    private final Side deviation = new Side();
    private final Map<BetCheck, Integer> counts = new EnumMap<>(BetCheck.class);
    private double alwaysMethodProfit;

    /*
     * reference: resultado com a aposta recomendada (ignorado se era para esperar).
     * real: resultado com o valor apostado, ou null se não houve aposta.
     */
    public void register(BetCheck check, boolean signalToBet, SessionSettlement reference, SessionSettlement real) {
        counts.merge(check, 1, Integer::sum);
        if (signalToBet) {
            alwaysMethodProfit += reference.getNetProfit();
        }
        if (real != null) {
            Side side = check == BetCheck.FOLLOWED ? method : deviation;
            side.bets++;
            side.wins += real.getWins();
            side.losses += real.getLosses();
            side.pushes += real.getPushes();
            side.profit += real.getNetProfit();
        }
    }

    /*
     * Seguro de uma mão com aposta. profit = null se o utilizador não o tomou.
     */
    public void registerInsurance(boolean recommended, Double profit) {
        if (profit == null) {
            if (recommended) {
                insurance.missed++;
            }
            return;
        }
        Side side = recommended ? method : deviation;
        side.profit += profit;
        insurance.profit += profit;
        if (recommended) {
            insurance.good++;
        } else {
            insurance.bad++;
        }
    }

    public Insurance getInsurance() {
        return insurance;
    }

    public void reset() {
        insurance.restore(0, 0, 0, 0.0);
        method.restore(0, 0, 0, 0, 0.0);
        deviation.restore(0, 0, 0, 0, 0.0);
        counts.clear();
        alwaysMethodProfit = 0.0;
    }

    public Side getMethod() {
        return method;
    }

    public Side getDeviation() {
        return deviation;
    }

    public int getCount(BetCheck check) {
        return counts.getOrDefault(check, 0);
    }

    public void setCount(BetCheck check, int count) {
        counts.put(check, count);
    }

    public double getAlwaysMethodProfit() {
        return alwaysMethodProfit;
    }

    public void setAlwaysMethodProfit(double profit) {
        this.alwaysMethodProfit = profit;
    }

    /*
     * Rondas registadas, com ou sem aposta.
     */
    public int getRounds() {
        return counts.values().stream().mapToInt(Integer::intValue).sum();
    }

    /*
     * Vezes em que a app disse para esperar e o utilizador esperou.
     */
    public int getGoodWaits() {
        return Math.max(0, getCount(BetCheck.FOLLOWED) - method.bets);
    }
}
