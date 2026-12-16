package strategy;

import model.Rules;

/*
 * Com que frequência aparece cada vantagem, para as regras de uma mesa.
 *
 * Serve para estimar o risco e o ganho de um método de aposta antes de jogar.
 * Junta duas coisas:
 * - a vantagem em função da contagem verdadeira, tirada do motor (contagem
 *   neutra e contagem +4, com uma reta entre as duas);
 * - a frequência de cada contagem, com a aproximação normal: o running count
 *   depois de n cartas em N tem variância n x 10/13 x (N - n) / (N - 1).
 *
 * Assume que o dealer distribui 75% do sapato antes de baralhar.
 */
public class EdgeModel {

    private static final double PENETRATION = 0.75;
    private static final double BIN = 0.1;        // largura de cada intervalo de vantagem, em %
    private static final int BINS = 400;
    private static final double LOWEST = -20.0;

    private final double baseEdge;
    private final double edgePerCount;
    private final double[] probability = new double[BINS];
    private final double[] meanEdge = new double[BINS];

    private static Rules cachedRules;
    private static EdgeModel cached;

    /*
     * Guarda o último, porque as mesmas regras são pedidas muitas vezes.
     */
    public static synchronized EdgeModel of(Rules rules) {
        if (cached == null || !cachedRules.sameAs(rules)) {
            cached = new EdgeModel(rules);
            cachedRules = rules.copy();
        }
        return cached;
    }

    private EdgeModel(Rules rules) {
        double half = rules.getNumberOfDecks() / 2.0;
        ShoeFactory shoes = new ShoeFactory();
        PlayerEdgeCalculator calculator = new PlayerEdgeCalculator();
        baseEdge = calculator.compute(shoes.buildCountBalancedApproxShoe(rules, half, 0), rules).getPlayerEdgePercent();
        int count = (int) Math.round(4 * half);
        double high = calculator.compute(shoes.buildCountBalancedApproxShoe(rules, half, count), rules).getPlayerEdgePercent();
        edgePerCount = (high - baseEdge) / (count / half);
        fillDistribution(rules.getNumberOfDecks() * 52);
    }

    private void fillDistribution(int cards) {
        double total = 0.0;
        for (int seen = 0; seen <= cards * PENETRATION; seen += 6) {
            double sd = Math.sqrt(seen * (10.0 / 13.0) * (cards - seen) / (cards - 1.0));
            double decksLeft = (cards - seen) / 52.0;
            for (double z = -5.0; z <= 5.0001; z += 0.05) {
                double weight = Math.exp(-z * z / 2.0);
                double edge = baseEdge + edgePerCount * z * sd / decksLeft;
                int bin = (int) Math.max(0, Math.min(BINS - 1, Math.floor((edge - LOWEST) / BIN)));
                probability[bin] += weight;
                meanEdge[bin] += weight * edge;
                total += weight;
            }
        }
        for (int i = 0; i < BINS; i++) {
            if (probability[i] > 0) {
                meanEdge[i] /= probability[i];
                probability[i] /= total;
            }
        }
    }

    public int size() {
        return BINS;
    }

    public double probability(int bin) {
        return probability[bin];
    }

    public double edgePercent(int bin) {
        return meanEdge[bin];
    }

    public double getBaseEdge() {
        return baseEdge;
    }

    public double getEdgePerCount() {
        return edgePerCount;
    }

    /*
     * Fração das mãos com pelo menos esta vantagem.
     */
    public double shareAbove(double edgePercent) {
        double share = 0.0;
        for (int i = 0; i < BINS; i++) {
            if (probability[i] > 0 && meanEdge[i] >= edgePercent) {
                share += probability[i];
            }
        }
        return share;
    }
}
