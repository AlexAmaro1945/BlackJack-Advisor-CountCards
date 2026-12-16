package strategy;

import model.BettingMethod;
import model.BettingPlan;
import model.TableLimits;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/*
 * Sugere as apostas a partir da banca inicial e mede o risco de um plano.
 *
 * O risco de qualquer método é posto na mesma escala, a fração de Kelly
 * equivalente: k = variância das apostas / (banca x ganho médio). Com ela, a
 * probabilidade de a banca alguma vez cair para uma fração a é a^(2/k - 1)
 * (Chin e Ingenoso, "Risk Formulae for Proportional Betting"). É uma
 * estimativa: supõe uma contagem sem erros e apostas ajustadas à banca.
 */
public class BettingAdvisor {

    public static final BettingMethod RECOMMENDED = BettingMethod.KELLY_HALF;

    private static final double TOP_EDGE = 3.0;                 // acima disto (%) a vantagem é rara
    private static final double[] SPREADS = {8, 6, 4, 2, 1};
    private static final double TOLERANCE = 1e-9;
    private static final double HUGE_BANKROLL = 1e9;

    private final EdgeModel edges;
    private final double bankroll;
    private final TableLimits table;

    /*
     * chance de cair para metade (0-1) e ganho médio (€) por cada 100 mãos vistas,
     * com ou sem aposta.
     */
    public record Risk(double kellyEquivalent, double halfLossChance, double profitPer100Hands) {
    }

    public BettingAdvisor(EdgeModel edges, double bankroll, TableLimits table) {
        this.edges = edges;
        this.bankroll = bankroll;
        this.table = table;
    }

    // ---------------------------------------------------------------------
    // Sugestões
    // ---------------------------------------------------------------------

    public BettingPlan suggest(BettingMethod method) {
        double minEdge = BankrollManager.suggestMinEdgePercent(bankroll, table.min());
        return switch (method.getType()) {
            case KELLY -> suggestKelly(method, minEdge);
            case SPREAD -> suggestSpread(method, minEdge);
            case FLAT -> plan(method, scaledUnit(method, 1, minEdge), 1, minEdge);
        };
    }

    private BettingPlan suggestKelly(BettingMethod method, double minEdge) {
        double top = bankroll * TOP_EDGE / 100.0 / BankrollManager.BLACKJACK_VARIANCE * method.getKellyFraction();
        double max = Math.max(table.min(), Math.min(table.max(), BankrollManager.roundDownToChip(top, table.chip())));
        return new BettingPlan(method, table.min(), max, minEdge, suggestLimit(max));
    }

    /*
     * A escada mais alta que cabe no risco do método. Se nem a mais baixa
     * couber (banca pequena para a mesa), fica a de menor risco.
     */
    private BettingPlan suggestSpread(BettingMethod method, double minEdge) {
        BettingPlan safest = null;
        for (double spread : SPREADS) {
            BettingPlan plan = plan(method, scaledUnit(method, spread, minEdge), spread, minEdge);
            double k = risk(plan).kellyEquivalent();
            if (k <= method.getKellyFraction() + TOLERANCE) {
                return plan;
            }
            if (safest == null || k < risk(safest).kellyEquivalent()) {
                safest = plan;
            }
        }
        return safest;
    }

    /*
     * Aposta base que dá o risco do método. O risco cresce na proporção da
     * aposta e desce na da banca, por isso mede-se com 1 € numa banca tão
     * grande que nenhum limite trava, e faz-se a conta.
     */
    private double scaledUnit(BettingMethod method, double spread, double minEdge) {
        BettingPlan oneEuro = new BettingPlan(method, 1.0, spread, minEdge, 1.0);
        double k = kellyEquivalent(oneEuro, new TableLimits(0.0, Double.MAX_VALUE, 0.0), HUGE_BANKROLL);
        double unit = k > 0 && Double.isFinite(k) ? method.getKellyFraction() * bankroll / (k * HUGE_BANKROLL) : 0.0;
        return Math.max(table.min(), BankrollManager.roundDownToChip(Math.min(unit, table.max() / spread), table.chip()));
    }

    private BettingPlan plan(BettingMethod method, double unit, double spread, double minEdge) {
        double max = Math.min(table.max(), unit * spread);
        return new BettingPlan(method, unit, max, minEdge, suggestLimit(max));
    }

    /*
     * O dobro do que a aposta máxima pesa na banca inicial: deixa a banca cair
     * até metade antes de travar as apostas.
     */
    private double suggestLimit(double maxBet) {
        double percent = Math.ceil(2.0 * maxBet / bankroll * 100.0 / 0.5 - TOLERANCE) * 0.5;
        return Math.min(100.0, percent) / 100.0;
    }

    /*
     * Banca a partir da qual os valores sugeridos ficam com o risco normal do
     * método nesta mesa (aproximada), ou 0 se a atual já chega.
     */
    public double bankrollForMethod(BettingMethod method) {
        double limit = Math.max(method.getKellyFraction() * 1.15, 0.5);
        if (risk(suggest(method)).kellyEquivalent() <= limit) {
            return 0.0;
        }
        for (double candidate = bankroll * 1.1; candidate < bankroll * 1e5; candidate *= 1.1) {
            BettingAdvisor other = new BettingAdvisor(edges, candidate, table);
            if (other.risk(other.suggest(method)).kellyEquivalent() <= limit) {
                double step = Math.pow(10, Math.floor(Math.log10(candidate))) / 2.0;
                return Math.ceil(candidate / step) * step;
            }
        }
        return 0.0;
    }

    // ---------------------------------------------------------------------
    // Risco
    // ---------------------------------------------------------------------

    public Risk risk(BettingPlan plan) {
        double k = kellyEquivalent(plan, table, bankroll);
        return new Risk(k, halfLossChance(k), 100.0 * meanProfit(plan, table, bankroll));
    }

    private double kellyEquivalent(BettingPlan plan, TableLimits limits, double money) {
        double squares = 0.0;
        for (int i = 0; i < edges.size(); i++) {
            double bet = bet(plan, limits, money, i);
            squares += edges.probability(i) * bet * bet;
        }
        if (squares == 0.0) {
            return 0.0; // nunca aposta
        }
        double mean = meanProfit(plan, limits, money);
        return mean <= 0 ? Double.POSITIVE_INFINITY : squares * BankrollManager.BLACKJACK_VARIANCE / (money * mean);
    }

    private double meanProfit(BettingPlan plan, TableLimits limits, double money) {
        double mean = 0.0;
        for (int i = 0; i < edges.size(); i++) {
            mean += edges.probability(i) * bet(plan, limits, money, i) * edges.edgePercent(i) / 100.0;
        }
        return mean;
    }

    private double bet(BettingPlan plan, TableLimits limits, double money, int bin) {
        return edges.probability(bin) == 0.0 ? 0.0
                : BankrollManager.betFor(plan, limits, money, edges.edgePercent(bin));
    }

    /*
     * Probabilidade de a banca alguma vez cair para metade.
     */
    public static double halfLossChance(double kellyEquivalent) {
        if (kellyEquivalent <= 0) {
            return 0.0;
        }
        return Math.min(1.0, Math.pow(0.5, 2.0 / kellyEquivalent - 1.0));
    }

    /*
     * O que no plano é mais arriscado do que os valores sugeridos para o mesmo
     * método. Lista vazia = não há nada a avisar.
     */
    public List<String> warnings(BettingPlan plan) {
        BettingPlan suggested = suggest(plan.method());
        List<String> result = new ArrayList<>();

        if (plan.minEdgePercent() < suggested.minEdgePercent() - 0.005) {
            result.add(String.format(Locale.US,
                    "Vantagem mínima %s%% (sugerida %s%%): jogas mãos com pouca vantagem.",
                    number(plan.minEdgePercent()), number(suggested.minEdgePercent())));
        }
        if (plan.method().getType() == BettingMethod.Type.FLAT) {
            if (plan.minBet() > suggested.minBet() + 0.005) {
                result.add(String.format(Locale.US,
                        "Aposta %s € (sugerida %s €): cada mão leva %.1f%% da banca.",
                        number(plan.minBet()), number(suggested.minBet()), plan.minBet() / bankroll * 100.0));
            }
        } else {
            if (plan.minBet() > suggested.minBet() + 0.005) {
                result.add(String.format(Locale.US,
                        "Aposta mínima %s € (sugerida %s €): cada mão leva %.1f%% da banca.",
                        number(plan.minBet()), number(suggested.minBet()), plan.minBet() / bankroll * 100.0));
            }
            if (plan.maxBet() > suggested.maxBet() + 0.005) {
                result.add(String.format(Locale.US,
                        "Aposta máxima %s € (sugerida %s €): uma série má tira-te mais.",
                        number(plan.maxBet()), number(suggested.maxBet())));
            }
        }
        if (plan.maxFractionOfBankroll() > suggested.maxFractionOfBankroll() + 0.00005) {
            result.add(String.format(Locale.US,
                    "Limite por mão %s%% (sugerido %s%%): a app trava mais tarde.",
                    number(plan.maxFractionOfBankroll() * 100.0), number(suggested.maxFractionOfBankroll() * 100.0)));
        }
        return result;
    }

    /*
     * Número curto: 1, 0.2, 1.25.
     */
    public static String number(double value) {
        if (Math.abs(value - Math.round(value)) < 0.005) {
            return String.valueOf(Math.round(value));
        }
        return String.format(Locale.US, "%.2f", value);
    }

    /*
     * Probabilidade para mostrar no ecrã, sem falsa precisão.
     */
    public static String chance(double probability) {
        double percent = probability * 100.0;
        if (percent < 1.0) {
            return "menos de 1%";
        }
        return percent >= 99.0 ? "quase certo" : Math.round(percent) + "%";
    }
}
