import model.Action;
import model.BettingMethod;
import model.BettingPlan;
import model.Card;
import model.DoubleRule;
import model.Hand;
import model.HandAnalysisResult;
import model.HoleCardRule;
import model.RoundOutlook;
import model.InsuranceOffer;
import model.Rules;
import model.SessionSettlement;
import model.Shoe;
import model.TableLimits;
import model.WagerResultType;
import strategy.BankrollManager;
import strategy.BasicStrategyEngine;
import strategy.BettingAdvisor;
import strategy.DeviationEngine;
import strategy.EdgeModel;
import strategy.ExactBlackjackEngine;
import strategy.PlayerEdgeCalculator;
import strategy.SettlementFactory;
import strategy.ShoeFactory;
import strategy.ShoeValidator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/*
 * Verificações automáticas dos cálculos (sem dependências externas).
 *
 * Correr a partir da raiz do repositório:
 *   javac -d out $(find src test -name '*.java')
 *   java -cp out EngineChecks
 *
 * Os valores de referência vêm de tabelas publicadas (ex.: Wizard of Odds)
 * para 6 baralhos, S17, DAS, peek, re-split até 4 mãos, sem RSA.
 */
public class EngineChecks {

    private static int failures = 0;
    private static int checks = 0;

    public static void main(String[] args) {
        blackjackAfterSplitPaysEvenMoney();
        dealerNaturalHandling();
        peekVersusEnhcDecisions();
        resplitChangesSplitValue();
        houseEdgeFromRules();
        edgeFollowsTheCount();
        estimatedShoeMatchesRunningCount();
        shoeValidatorLimits();
        basicStrategyCells();
        deviations();
        engineAgreesWithBasicStrategy();
        doubleRestrictions();
        settlements();
        bettingMethods();
        insurance();

        System.out.println();
        System.out.println(checks + " verificações, " + failures + " falhas");
        if (failures > 0) {
            System.exit(1);
        }
    }

    // ------------------------------------------------------------------

    static void insurance() {
        Rules with = standard();
        Rules without = standard();
        without.setInsuranceAllowed(false);

        // 6 baralhos sem o Ás do dealer, o 9 e o 7: 96 dezes em 309 cartas
        InsuranceOffer offer = analyze(with, 1, 9, 7).getInsurance();
        check("seguro: EV = 3 x 96/309 - 1", Math.abs(offer.evPerUnit() - (3.0 * 96 / 309 - 1)) < 1e-9, offer.evPerUnit());
        check("seguro: recusar com o sapato inteiro", !offer.recommended());
        check("sem seguro na mesa não há proposta", analyze(without, 1, 9, 7).getInsurance() == null);
        check("só com Ás do dealer", analyze(with, 10, 9, 7).getInsurance() == null);
        check("só com as duas primeiras cartas", analyze(with, 1, 5, 4, 7).getInsurance() == null);

        // Só muda alguma coisa quando a contagem é alta
        ShoeFactory shoes = new ShoeFactory();
        PlayerEdgeCalculator edge = new PlayerEdgeCalculator();
        Shoe high = shoes.buildCountBalancedApproxShoe(with, 3.0, 18);
        check("com TC +6 o seguro aumenta a vantagem",
                edge.compute(high, with).getPlayerEdgePercent() > edge.compute(high, without).getPlayerEdgePercent() + 0.05);
        Shoe neutral = shoes.buildCountBalancedApproxShoe(with, 3.0, 0);
        check("com TC 0 o seguro não muda nada", Math.abs(edge.compute(neutral, with).getPlayerEdgePercent()
                - edge.compute(neutral, without).getPlayerEdgePercent()) < 1e-9);

        SettlementFactory factory = new SettlementFactory();
        check("seguro de 5 ganho dá +10, perdido dá -5",
                factory.insuranceProfit(5, true) == 10.0 && factory.insuranceProfit(5, false) == -5.0);
        double evenMoneyWin = factory.withExtraProfit(factory.single(10, WagerResultType.BLACKJACK, 1.5),
                factory.insuranceProfit(5, false)).getNetProfit();
        double evenMoneyPush = factory.withExtraProfit(factory.single(10, WagerResultType.PUSH, 1.5),
                factory.insuranceProfit(5, true)).getNetProfit();
        check("even money dá sempre 1:1", evenMoneyWin == 10.0 && evenMoneyPush == 10.0);

        InsuranceOffer enhc = new InsuranceOffer(0.35, 0.05, false, HoleCardRule.ENHC);
        InsuranceOffer natural = new InsuranceOffer(0.35, 0.05, true, HoleCardRule.PEEK);
        check("ganhar: o dealer não tinha blackjack", Boolean.FALSE.equals(offer.dealerBlackjack(List.of(WagerResultType.WIN))));
        check("perder: é preciso perguntar", offer.dealerBlackjack(List.of(WagerResultType.LOSS)) == null);
        check("dobrar e perder: com peek não, com ENHC é preciso perguntar",
                Boolean.FALSE.equals(offer.dealerBlackjack(List.of(WagerResultType.DOUBLE_LOSS)))
                        && enhc.dealerBlackjack(List.of(WagerResultType.DOUBLE_LOSS)) == null);
        check("empatar: só se o jogador tinha blackjack",
                Boolean.FALSE.equals(offer.dealerBlackjack(List.of(WagerResultType.PUSH)))
                        && Boolean.TRUE.equals(natural.dealerBlackjack(List.of(WagerResultType.PUSH))));
    }

    static void blackjackAfterSplitPaysEvenMoney() {
        Hand afterSplit = new Hand(true);
        afterSplit.addCard(new Card(1));
        afterSplit.addCard(new Card(10));
        check("A,10 depois de split não é blackjack", !afterSplit.isBlackjack());
        check("A,10 inicial é blackjack", hand(1, 10).isBlackjack());

        // Antes: split de A,A vs 6 dava +0.96 por contar os 21 como BJ 3:2
        double split = analyze(standard(), 6, 1, 1).getOutcomes().get(Action.SPLIT).getEv();
        check("split A,A vs 6 (2 mãos) ≈ +0.68, era +0.96", between(split, 0.62, 0.74), split);
    }

    static void dealerNaturalHandling() {
        Rules enhc = standard();
        enhc.setHoleCardRule(HoleCardRule.ENHC);

        // BJ do jogador vs 10 em ENHC: empata se o dealer tiver Ás na 2.ª carta
        Hand bj = hand(1, 10);
        Shoe shoe = shoe(enhc, bj, 10);
        double pAce = shoe.getCount(1) / (double) shoe.getTotalCards();
        double ev = new ExactBlackjackEngine().analyze(bj, new Card(10), shoe, enhc, "t")
                .getOutcomes().get(Action.STAND).getEv();
        check("BJ vs 10 em ENHC = 1.5 x P(sem BJ do dealer)", Math.abs(ev - 1.5 * (1 - pAce)) < 1e-9, ev);

        // Com peek, o BJ do jogador já é pago 3:2 (o dealer não tem BJ)
        double peekEv = analyze(standard(), 10, 1, 10).getOutcomes().get(Action.STAND).getEv();
        check("BJ vs 10 com peek = +1.5", Math.abs(peekEv - 1.5) < 1e-9, peekEv);

        // 21 de 3 cartas perde contra o BJ do dealer (ENHC)
        Hand three = hand(7, 7, 7);
        Shoe s3 = shoe(enhc, three, 1);
        double pTen = s3.getCount(10) / (double) s3.getTotalCards();
        double lose = new ExactBlackjackEngine().analyze(three, new Card(1), s3, enhc, "t")
                .getOutcomes().get(Action.STAND).getLoseProbability();
        check("7,7,7 vs Ás em ENHC perde quando o dealer faz BJ", lose >= pTen - 1e-9, lose);

        // Pagamento 6:5
        Rules sixFive = standard();
        sixFive.setBlackjackPayout(1.2);
        double ev65 = analyze(sixFive, 9, 1, 10).getOutcomes().get(Action.STAND).getEv();
        check("BJ vs 9 a 6:5 = +1.2", Math.abs(ev65 - 1.2) < 1e-9, ev65);
    }

    static void peekVersusEnhcDecisions() {
        Rules peek = standard();
        peek.setSurrenderAllowed(true);
        check("8,8 vs 10 com peek + surrender: SPLIT (antes dava Surrender)",
                analyze(peek, 10, 8, 8).getBestAction() == Action.SPLIT);

        Rules enhc = peek.copy();
        enhc.setHoleCardRule(HoleCardRule.ENHC);
        check("8,8 vs 10 em ENHC + surrender: SURRENDER", analyze(enhc, 10, 8, 8).getBestAction() == Action.SURRENDER);

        enhc.setSurrenderAllowed(false);
        check("8,8 vs 10 em ENHC sem surrender: HIT", analyze(enhc, 10, 8, 8).getBestAction() == Action.HIT);
        check("11 vs 10 em ENHC: HIT", analyze(enhc, 10, 6, 5).getBestAction() == Action.HIT);
        check("A,A vs Ás em ENHC: HIT", analyze(enhc, 1, 1, 1).getBestAction() == Action.HIT);

        Rules obo = enhc.copy();
        obo.setHoleCardRule(HoleCardRule.ENHC_OBO);
        check("11 vs 10 em ENHC+OBO: DOUBLE", analyze(obo, 10, 6, 5).getBestAction() == Action.DOUBLE);

        double s88 = analyze(peek, 10, 8, 8).getOutcomes().get(Action.SPLIT).getEv();
        check("split 8,8 vs 10 (peek) ≈ -0.48", between(s88, -0.50, -0.45), s88);

        Rules pt = peek.copy();
        pt.setSurrenderVsAceAllowed(false);
        check("surrender proibido contra Ás (desistir PT)",
                !analyze(pt, 1, 10, 6).getOutcomes().get(Action.SURRENDER).isLegal());
    }

    static void resplitChangesSplitValue() {
        Rules noResplit = standard();
        noResplit.setMaxSplitHands(2);
        double one = analyze(noResplit, 6, 8, 8).getOutcomes().get(Action.SPLIT).getEv();
        double four = analyze(standard(), 6, 8, 8).getOutcomes().get(Action.SPLIT).getEv();
        check("re-split até 4 mãos vale mais que sem re-split (8,8 vs 6)", four > one + 0.005, four - one);

        Rules rsa = standard();
        rsa.setResplitAcesAllowed(true);
        double aces = analyze(standard(), 6, 1, 1).getOutcomes().get(Action.SPLIT).getEv();
        double acesRsa = analyze(rsa, 6, 1, 1).getOutcomes().get(Action.SPLIT).getEv();
        check("RSA aumenta o EV do split de ases", acesRsa > aces, acesRsa - aces);
    }

    static void houseEdgeFromRules() {
        check("6D S17 DAS peek ≈ -0.40%", between(edge(standard(), 6), -0.46, -0.36), edge(standard(), 6));

        Rules h17 = standard();
        h17.setDealerHitsSoft17(true);
        double dH17 = edge(h17, 6) - edge(standard(), 6);
        check("H17 custa ≈ 0.2%", between(dH17, -0.26, -0.18), dH17);

        Rules sixFive = standard();
        sixFive.setBlackjackPayout(1.2);
        double d65 = edge(sixFive, 6) - edge(standard(), 6);
        check("BJ 6:5 custa ≈ 1.36%", between(d65, -1.45, -1.30), d65);

        Rules enhc = standard();
        enhc.setHoleCardRule(HoleCardRule.ENHC);
        double dEnhc = edge(enhc, 6) - edge(standard(), 6);
        check("ENHC custa ≈ 0.11%", between(dEnhc, -0.16, -0.07), dEnhc);

        Rules ls = standard();
        ls.setSurrenderAllowed(true);
        double dLs = edge(ls, 6) - edge(standard(), 6);
        check("late surrender vale ≈ 0.07%", between(dLs, 0.04, 0.10), dLs);

        check("menos baralhos = melhor para o jogador", edge(standard(), 1) > edge(standard(), 2)
                && edge(standard(), 2) > edge(standard(), 6) && edge(standard(), 6) > edge(standard(), 8));
    }

    static void edgeFollowsTheCount() {
        Rules rules = standard();
        ShoeFactory factory = new ShoeFactory();
        PlayerEdgeCalculator calc = new PlayerEdgeCalculator();
        double tc0 = calc.compute(factory.buildCountBalancedApproxShoe(rules, 3.0, 0), rules).getPlayerEdgePercent();
        double tc4 = calc.compute(factory.buildCountBalancedApproxShoe(rules, 3.0, 12), rules).getPlayerEdgePercent();
        double perTc = (tc4 - tc0) / 4.0;
        check("cada ponto de TC vale ≈ 0.5% de vantagem", between(perTc, 0.4, 0.6), perTc);

        RoundOutlook o = calc.compute(new Shoe(6), rules);
        double sum = o.getWinProbability() + o.getPushProbability() + o.getLoseProbability();
        check("W + P + L da próxima mão = 1", Math.abs(sum - 1.0) < 1e-6, sum);
    }

    static void estimatedShoeMatchesRunningCount() {
        Rules rules = new Rules(8, false, true, false);
        ShoeFactory factory = new ShoeFactory();
        for (int rc : new int[]{-20, -7, 0, 5, 13, 25}) {
            Shoe s = factory.buildCountBalancedApproxShoe(rules, 4.5, rc);
            check("sapato estimado RC " + rc + ": Hi-Lo restante = -RC e 234 cartas",
                    s.getHiLoCountOfRemainingShoe() == -rc && s.getTotalCards() == 234);
        }
    }

    static void shoeValidatorLimits() {
        ShoeValidator validator = new ShoeValidator();
        List<Card> fiveAces = new ArrayList<>(Collections.nCopies(5, new Card(1)));
        check("5 ases em 1 baralho é impossível", !validator.validateKnownCards(fiveAces, 1).isValid());
        List<Card> sixteenTens = new ArrayList<>(Collections.nCopies(16, new Card(10)));
        check("16 dezes em 1 baralho é possível", validator.validateKnownCards(sixteenTens, 1).isValid());
        sixteenTens.add(new Card(10));
        check("17 dezes em 1 baralho é impossível", !validator.validateKnownCards(sixteenTens, 1).isValid());
    }

    static void basicStrategyCells() {
        BasicStrategyEngine bs = new BasicStrategyEngine();
        Rules s17 = standard();
        Rules h17 = standard();
        h17.setDealerHitsSoft17(true);
        Rules ls = standard();
        ls.setSurrenderAllowed(true);
        Rules noDas = standard();
        noDas.setDoubleAfterSplitAllowed(false);

        check("A,7 vs Ás S17: HIT", bs.recommend(hand(1, 7), 1, s17) == Action.HIT);
        check("A,7 vs 2 H17: DOUBLE", bs.recommend(hand(1, 7), 2, h17) == Action.DOUBLE);
        check("A,6 vs 3: DOUBLE", bs.recommend(hand(1, 6), 3, s17) == Action.DOUBLE);
        check("A,4 vs 4: DOUBLE", bs.recommend(hand(1, 4), 4, s17) == Action.DOUBLE);
        check("11 vs Ás S17: HIT", bs.recommend(hand(6, 5), 1, s17) == Action.HIT);
        check("11 vs Ás H17: DOUBLE", bs.recommend(hand(6, 5), 1, h17) == Action.DOUBLE);
        check("6,6 vs 2 sem DAS: HIT", bs.recommend(hand(6, 6), 2, noDas) == Action.HIT);
        check("6,6 vs 2 com DAS: SPLIT", bs.recommend(hand(6, 6), 2, s17) == Action.SPLIT);
        check("16 vs 10 com surrender: SURRENDER", bs.recommend(hand(10, 6), 10, ls) == Action.SURRENDER);
        check("A,7 com 3 cartas vs 4: STAND (Ds sem poder dobrar)", bs.recommend(hand(1, 3, 4), 4, s17) == Action.STAND);
    }

    static void deviations() {
        DeviationEngine dev = new DeviationEngine();
        BasicStrategyEngine bs = new BasicStrategyEngine();
        Rules s17 = standard();

        check("seguro a partir de TC +3", dev.shouldTakeInsurance(3.0) && !dev.shouldTakeInsurance(2.9));
        check("16 vs 10 fica em TC 0", deviation(dev, bs, s17, 0.0, 10, 10, 6) == Action.STAND);
        check("16 vs 10 pede em TC -1", deviation(dev, bs, s17, -1.0, 10, 10, 6) == Action.HIT);
        check("15 vs 10 fica em TC +4", deviation(dev, bs, s17, 4.0, 10, 9, 6) == Action.STAND);
        check("10,10 vs 6 separa em TC +4", deviation(dev, bs, s17, 4.0, 6, 10, 10) == Action.SPLIT);
        check("10,10 vs 5 fica em TC +4", deviation(dev, bs, s17, 4.0, 5, 10, 10) == Action.STAND);
        check("12 vs 3 fica em TC +2", deviation(dev, bs, s17, 2.0, 3, 10, 2) == Action.STAND);
        check("12 vs 4 pede em TC -1", deviation(dev, bs, s17, -1.0, 4, 10, 2) == Action.HIT);
        check("11 vs Ás dobra em TC +1 (S17)", deviation(dev, bs, s17, 1.0, 1, 6, 5) == Action.DOUBLE);
        check("9 vs 7 dobra em TC +3", deviation(dev, bs, s17, 3.0, 7, 5, 4) == Action.DOUBLE);
        check("13 vs 2 pede em TC -2", deviation(dev, bs, s17, -2.0, 2, 10, 3) == Action.HIT);

        Rules ls = standard();
        ls.setSurrenderAllowed(true);
        check("14 vs 10 desiste em TC +3", deviation(dev, bs, ls, 3.0, 10, 10, 4) == Action.SURRENDER);
        check("15 vs 10 pede (não desiste) em TC -1", deviation(dev, bs, ls, -1.0, 10, 10, 5) == Action.HIT);
    }

    /*
     * O motor (EV exato, sapato cheio) e a tabela de estratégia básica têm de
     * concordar em quase todas as células de 2 cartas.
     */
    static void engineAgreesWithBasicStrategy() {
        BasicStrategyEngine bs = new BasicStrategyEngine();
        for (String variant : new String[]{"S17", "H17", "ENHC", "LS", "noDAS"}) {
            Rules rules = standard();
            switch (variant) {
                case "H17" -> rules.setDealerHitsSoft17(true);
                case "ENHC" -> rules.setHoleCardRule(HoleCardRule.ENHC);
                case "LS" -> rules.setSurrenderAllowed(true);
                case "noDAS" -> rules.setDoubleAfterSplitAllowed(false);
                default -> {
                }
            }

            int disagreements = 0;
            for (int c1 = 1; c1 <= 10; c1++) {
                for (int c2 = c1; c2 <= 10; c2++) {
                    for (int up = 1; up <= 10; up++) {
                        Hand h = hand(c1, c2);
                        if (h.isBlackjack()) {
                            continue;
                        }
                        HandAnalysisResult r = analyze(rules, up, c1, c2);
                        Action table = bs.recommend(h, up, rules);
                        if (r.getBestAction() != table) {
                            double gap = r.getBestOutcome().getEv() - r.getOutcomes().get(table).getEv();
                            // diferenças minúsculas são efeitos de composição (ex.: 7,8 vs 10)
                            if (gap > 0.003) {
                                disagreements++;
                                System.out.println("   " + variant + ": " + h + " vs " + up
                                        + " tabela " + table + " motor " + r.getBestAction() + " (" + gap + ")");
                            }
                        }
                    }
                }
            }
            check("motor = estratégia básica (" + variant + ")", disagreements == 0, disagreements);
        }
    }

    static void doubleRestrictions() {
        Rules nineEleven = standard();
        nineEleven.setDoubleRule(DoubleRule.NINE_TO_ELEVEN);
        check("double 9-11: A,6 vs 4 não pode dobrar",
                !analyze(nineEleven, 4, 1, 6).getOutcomes().get(Action.DOUBLE).isLegal());
        check("double 9-11: 6,5 vs 6 pode dobrar",
                analyze(nineEleven, 6, 6, 5).getOutcomes().get(Action.DOUBLE).isLegal());
        check("double 9-11 reduz a vantagem", edge(nineEleven, 6) < edge(standard(), 6));
    }

    static void settlements() {
        SettlementFactory f = new SettlementFactory();
        SessionSettlement bj65 = f.single(10.0, WagerResultType.BLACKJACK, 1.2);
        check("BJ a 6:5 com aposta 10 ganha 12", Math.abs(bj65.getNetProfit() - 12.0) < 1e-9, bj65.getNetProfit());
        SessionSettlement split = f.split(10.0, WagerResultType.BLACKJACK, WagerResultType.LOSS);
        check("no split um 'blackjack' conta como 21 a 1:1", Math.abs(split.getNetProfit()) < 1e-9, split.getNetProfit());
    }

    static void bettingMethods() {
        EdgeModel edges = EdgeModel.of(standard());
        // Simulação de 60 000 sapatos: TC >= 2 em 15,5% das mãos e TC >= 4 em 5,0%
        double tc2 = edges.shareAbove(edges.getBaseEdge() + 2 * edges.getEdgePerCount());
        double tc4 = edges.shareAbove(edges.getBaseEdge() + 4 * edges.getEdgePerCount());
        check("frequência de TC >= 2 (6 baralhos, 75%)", between(tc2, 0.145, 0.170), tc2);
        check("frequência de TC >= 4 (6 baralhos, 75%)", between(tc4, 0.043, 0.056), tc4);

        // Chin e Ingenoso: P(cair para a) = a^(2/k - 1)
        check("Kelly completo: 50% de cair para metade", Math.abs(BettingAdvisor.halfLossChance(1.0) - 0.5) < 1e-9);
        check("meio Kelly: 12,5% de cair para metade", Math.abs(BettingAdvisor.halfLossChance(0.5) - 0.125) < 1e-9);

        TableLimits table = new TableLimits(5, 500, 1);
        BettingAdvisor advisor = new BettingAdvisor(edges, 5000, table);
        for (BettingMethod method : BettingMethod.values()) {
            BettingPlan plan = advisor.suggest(method);
            double k = advisor.risk(plan).kellyEquivalent();
            check("sugestão com o risco do método: " + method.getLabel(),
                    between(k, method.getKellyFraction() * 0.8, method.getKellyFraction() * 1.05), k);
            check("sugestão sem avisos: " + method.getLabel(), advisor.warnings(plan).isEmpty());
        }

        BettingPlan half = new BettingPlan(BettingMethod.KELLY_HALF, 5, 500, 0.5, 1.0);
        check("meio Kelly a 2% com 5000 = 38", BankrollManager.betFor(half, table, 5000, 2.0) == 38.0);
        check("abaixo da vantagem mínima espera", BankrollManager.betFor(half, table, 5000, 0.4) == 0.0);
        BettingPlan ladder = new BettingPlan(BettingMethod.SPREAD, 5, 40, 0.5, 1.0);
        check("escada: 1, 2, 4, 8 unidades e para no máximo",
                BankrollManager.betFor(ladder, table, 5000, 0.5) == 5 && BankrollManager.betFor(ladder, table, 5000, 1.0) == 10
                        && BankrollManager.betFor(ladder, table, 5000, 1.5) == 20 && BankrollManager.betFor(ladder, table, 5000, 2.0) == 40
                        && BankrollManager.betFor(ladder, table, 5000, 4.0) == 40);
        check("valores mais arriscados dão avisos e mais risco",
                advisor.warnings(new BettingPlan(BettingMethod.KELLY_HALF, 50, 500, 0.0, 0.5)).size() == 4
                        && advisor.risk(new BettingPlan(BettingMethod.KELLY_HALF, 50, 500, 0.0, 0.5)).halfLossChance()
                        > advisor.risk(advisor.suggest(BettingMethod.KELLY_HALF)).halfLossChance());
    }

    // ------------------------------------------------------------------

    static Rules standard() {
        return new Rules(6, false, true, false);
    }

    static Hand hand(int... ranks) {
        Hand h = new Hand(false);
        for (int r : ranks) {
            h.addCard(new Card(r));
        }
        return h;
    }

    static Shoe shoe(Rules rules, Hand h, int up) {
        return new ShoeFactory().buildExactShoe(rules, h, new Card(up), List.of());
    }

    static HandAnalysisResult analyze(Rules rules, int up, int... ranks) {
        Hand h = hand(ranks);
        return new ExactBlackjackEngine().analyze(h, new Card(up), shoe(rules, h, up), rules, "teste");
    }

    static double edge(Rules rules, int decks) {
        Rules r = rules.copy();
        r.setNumberOfDecks(decks);
        return new PlayerEdgeCalculator().compute(new Shoe(decks), r).getPlayerEdgePercent();
    }

    static Action deviation(DeviationEngine dev, BasicStrategyEngine bs, Rules rules, double tc, int up, int... ranks) {
        Hand h = hand(ranks);
        return dev.apply(h, up, bs.recommend(h, up, rules), tc, rules).action();
    }

    static boolean between(double v, double lo, double hi) {
        return v >= lo && v <= hi;
    }

    static void check(String name, boolean ok) {
        check(name, ok, null);
    }

    static void check(String name, boolean ok, Object value) {
        checks++;
        if (!ok) {
            failures++;
        }
        System.out.println((ok ? "OK    " : "FALHA ") + name + (value == null ? "" : "  [" + value + "]"));
    }
}
