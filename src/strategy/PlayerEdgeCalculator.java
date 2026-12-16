package strategy;

import model.Action;
import model.Card;
import model.Hand;
import model.RoundOutlook;
import model.Rules;
import model.Shoe;

import java.util.Map;

/*
 * Vantagem do jogador para a próxima ronda, calculada a partir das regras
 * e do sapato (real ou estimado), em vez de uma fórmula fixa.
 *
 * Percorre todas as mãos iniciais possíveis (2 cartas do jogador + upcard),
 * com as probabilidades exatas do sapato, e para cada uma escolhe a melhor
 * jogada (stand/hit/double/split/surrender) pelo EV.
 *
 * Para ser rápido (corre sempre que a contagem muda), depois de retirar as
 * 3 cartas iniciais as probabilidades ficam fixas dentro da mão
 * (EvCalculator com removeCards = false). Isto apanha o pagamento do BJ,
 * H17/S17, DAS, surrender, peek/ENHC, re-split, nº de baralhos e a
 * composição do sapato.
 *
 * Se a mesa tiver seguro, inclui-o quando compensa (P(10) > 1/3), como faria um contador.
 */
public class PlayerEdgeCalculator {

    public RoundOutlook compute(Shoe shoe, Rules rules) {
        int[] counts = new int[11];
        int total = 0;
        for (int rank = 1; rank <= 10; rank++) {
            counts[rank] = shoe.getCount(rank);
            total += counts[rank];
        }

        if (total < 4) {
            return new RoundOutlook(0.0, 0.0, 0.0, 0.0);
        }

        double ev = 0.0;
        double win = 0.0;
        double push = 0.0;
        double lose = 0.0;

        for (int up = 1; up <= 10; up++) {
            if (counts[up] == 0) {
                continue;
            }
            double pUp = counts[up] / (double) total;
            counts[up]--;
            int afterUp = total - 1;

            for (int c1 = 1; c1 <= 10; c1++) {
                if (counts[c1] == 0) {
                    continue;
                }
                double p1 = counts[c1] / (double) afterUp;
                counts[c1]--;

                for (int c2 = c1; c2 <= 10; c2++) {
                    if (counts[c2] == 0) {
                        continue;
                    }
                    double p2 = counts[c2] / (double) (afterUp - 1);
                    // ordem das duas cartas: (c1,c2) e (c2,c1) dão a mesma mão
                    double pDeal = pUp * p1 * p2 * (c1 == c2 ? 1.0 : 2.0);
                    counts[c2]--;

                    double[] best = bestRoundValue(counts, up, c1, c2, rules);
                    ev += pDeal * best[EvCalculator.EV];
                    win += pDeal * best[EvCalculator.WIN];
                    push += pDeal * best[EvCalculator.PUSH];
                    lose += pDeal * best[EvCalculator.LOSE];

                    counts[c2]++;
                }

                counts[c1]++;
            }

            counts[up]++;
        }

        return new RoundOutlook(ev * 100.0, win, push, lose);
    }

    private double[] bestRoundValue(int[] counts, int up, int c1, int c2, Rules rules) {
        Shoe shoe = new Shoe(rules.getNumberOfDecks());
        for (int rank = 1; rank <= 10; rank++) {
            shoe.setCount(rank, counts[rank]);
        }

        Hand hand = new Hand(false);
        hand.addCard(new Card(c1));
        hand.addCard(new Card(c2));

        EvCalculator calculator = new EvCalculator(shoe, up, rules, false);
        Map<Action, double[]> values = calculator.evaluate(hand, false);

        double[] best = null;
        for (double[] v : values.values()) {
            if (best == null || v[EvCalculator.EV] > best[EvCalculator.EV]) {
                best = v;
            }
        }

        double[] result = best.clone();

        if (up == 1 && rules.isInsuranceAllowed()) {
            double insuranceEv = 3.0 * calculator.tenProbability() - 1.0;
            if (insuranceEv > 0.0) {
                // seguro de meia aposta
                result[EvCalculator.EV] += 0.5 * insuranceEv;
            }
        }

        return result;
    }
}
