package strategy;

import model.Action;
import model.Hand;
import model.HoleCardRule;
import model.Rules;
import model.Shoe;

import java.util.EnumMap;
import java.util.HashMap;

/*
 * Núcleo do cálculo de EV de uma mão, para UMA upcard do dealer e UM sapato.
 *
 * Cada instância serve para uma análise e depois é deitada fora:
 * as caches vivem só durante essa análise (não crescem ao longo da sessão).
 *
 * ------------------------------------------------------------------
 * Blackjack do dealer (natural)
 * ------------------------------------------------------------------
 * A distribuição final do dealer separa o "natural" (Ás + 10 nas 2 primeiras
 * cartas) do 21 normal:
 * - contra o natural do dealer, qualquer 21 de 3+ cartas perde;
 * - o natural do jogador ganha (3:2 ou o configurado) contra um 21 de 3+ cartas
 *   do dealer, e empata contra o natural do dealer.
 *
 * PEEK e ENHC_OBO: trabalhamos com valores "não normalizados", ou seja
 *   E[ganho x 1{dealer sem natural}]. A hole card continua a ser uma das cartas
 *   desconhecidas do sapato (por permutabilidade podemos tirá-la no fim),
 *   e no fim:
 *   - PEEK (o jogador decide depois do peek): divide-se por P(sem natural);
 *   - OBO, ou visão "antes da mão": soma-se P(natural) x (-1 aposta original).
 *   Escolher a melhor jogada sobre os valores não normalizados é equivalente a
 *   escolher sobre os condicionados, porque o fator é o mesmo em cada nó.
 *
 * ENHC: o natural do dealer conta como derrota de TUDO o que está em jogo
 *   (a aposta dobrada perde 2, cada mão de split perde a sua aposta).
 *
 * ------------------------------------------------------------------
 * Remoção de cartas
 * ------------------------------------------------------------------
 * removeCards = true: cada carta comprada (jogador e dealer) sai do sapato.
 *   É o cálculo exato pela composição (modo usado na análise da mão atual).
 * removeCards = false: as probabilidades ficam fixas no sapato dado.
 *   Usado no cálculo da vantagem do jogador (centenas de mãos iniciais),
 *   onde só se retiram as 3 cartas iniciais.
 *
 * ------------------------------------------------------------------
 * Split
 * ------------------------------------------------------------------
 * EV do split = soma do EV das mãos que resultam, com re-split até
 * rules.getMaxSplitHands() mãos:
 * - cada mão começa com a carta do par e compra a 2.ª carta de um sapato
 *   sem as duas cartas do par; depois retira as suas próprias cartas;
 * - o número esperado de mãos (e de mãos que recebem outra carta do par mas
 *   já não podem separar) calcula-se tirando cartas do par do sapato à medida
 *   que vão saindo;
 * - aproximação: as cartas que as OUTRAS mãos do split compram não são
 *   retiradas do sapato de cada mão (efeito pequeno, mais visível em 1-2 baralhos).
 * - ases separados: 1 carta por mão (salvo hitSplitAces), e Ás + 10 é 21, paga 1:1.
 */
final class EvCalculator {

    static final int EV = 0;
    static final int WIN = 1;
    static final int PUSH = 2;
    static final int LOSE = 3;

    // Índices da distribuição do dealer: 0..4 = 17..21, 5 = bust, 6 = natural
    private static final int D_BUST = 5;
    private static final int D_NATURAL = 6;

    private static final double[] DEALER_BUST = {0, 0, 0, 0, 0, 1, 0};
    private static final double[][] DEALER_STAND = {
            {1, 0, 0, 0, 0, 0, 0},
            {0, 1, 0, 0, 0, 0, 0},
            {0, 0, 1, 0, 0, 0, 0},
            {0, 0, 0, 1, 0, 0, 0},
            {0, 0, 0, 0, 1, 0, 0}
    };

    private final Rules rules;
    private final int up;
    private final int naturalRank;          // carta que dá natural ao dealer (0 = impossível)
    private final boolean naturalLosesAll;  // ENHC
    private final boolean removeCards;

    private final int[] counts = new int[11];
    private int total;
    private long key;
    private final long[] weight = new long[11];

    private final HashMap<Long, double[]> dealerFinalCache = new HashMap<>();
    private final HashMap<Long, double[]>[] dealerStateCache;
    private final HashMap<Long, double[]>[] continuationCache;

    @SuppressWarnings("unchecked")
    EvCalculator(Shoe shoe, int dealerUpRank, Rules rules, boolean removeCards) {
        this.rules = rules;
        this.up = dealerUpRank;
        this.removeCards = removeCards;
        this.naturalRank = dealerUpRank == 1 ? 10 : (dealerUpRank == 10 ? 1 : 0);
        this.naturalLosesAll = rules.getHoleCardRule() == HoleCardRule.ENHC;

        long w = 1;
        for (int rank = 1; rank <= 10; rank++) {
            counts[rank] = shoe.getCount(rank);
            total += counts[rank];

            int full = (rank == 10 ? 16 : 4) * Math.max(1, rules.getNumberOfDecks());
            int radix = Math.max(full, counts[rank]) + 1;

            weight[rank] = w;
            key += w * counts[rank];
            w = Math.multiplyExact(w, (long) radix);
        }

        dealerStateCache = new HashMap[64];
        continuationCache = new HashMap[64];
        for (int i = 0; i < 64; i++) {
            dealerStateCache[i] = new HashMap<>();
            continuationCache[i] = new HashMap<>();
        }
    }

    // ------------------------------------------------------------------
    // API
    // ------------------------------------------------------------------

    /*
     * Probabilidade de o dealer ter natural, vista ANTES do peek,
     * com o sapato atual (que inclui a hole card).
     */
    double naturalProbability() {
        if (naturalRank == 0 || total == 0) {
            return 0.0;
        }
        return counts[naturalRank] / (double) total;
    }

    /*
     * Probabilidade de a hole card ser um 10 (seguro), com o sapato atual.
     */
    double tenProbability() {
        return total == 0 ? 0.0 : counts[10] / (double) total;
    }

    /*
     * Avalia todas as ações para a mão dada.
     *
     * O sapato deste calculador já não pode conter as cartas da mão nem a upcard.
     *
     * conditionalOnNoDealerNatural:
     * - true: com PEEK, devolve EV condicionados a o dealer não ter natural
     *   (é o que o jogador vê ao decidir, depois do peek);
     * - false: EV "antes da mão" (inclui a perda contra o natural do dealer).
     *   Com ENHC e OBO o resultado é sempre deste tipo.
     *
     * Devolve vetores {ev, win, push, lose}; null = ação ilegal.
     */
    EnumMap<Action, double[]> evaluate(Hand hand, boolean conditionalOnNoDealerNatural) {
        EnumMap<Action, double[]> result = new EnumMap<>(Action.class);

        double pNatural = naturalProbability();
        boolean peekConditional = conditionalOnNoDealerNatural
                && rules.getHoleCardRule() == HoleCardRule.PEEK
                && pNatural > 0.0;

        int hard = hand.getHardTotal();
        boolean ace = hand.containsAce();
        int best = bestTotal(hard, ace);
        boolean soft = isSoft(hard, ace);
        boolean twoCards = hand.size() == 2;

        if (hand.isBlackjack()) {
            double payout = rules.getBlackjackPayout();
            if (peekConditional) {
                result.put(Action.STAND, new double[]{payout, 1.0, 0.0, 0.0});
            } else {
                result.put(Action.STAND, new double[]{payout * (1.0 - pNatural), 1.0 - pNatural, pNatural, 0.0});
            }
            return result;
        }

        // Valores não normalizados (PEEK/OBO) ou finais (ENHC)
        EnumMap<Action, double[]> raw = new EnumMap<>(Action.class);

        raw.put(Action.STAND, hard > 21 ? bustVec() : standVec(best));

        if (best < 21 && total > 0) {
            raw.put(Action.HIT, hitVec(hard, ace));
        }

        boolean doubleAllowed = twoCards
                && best < 21
                && total > 0
                && (!hand.isSplitHand() || rules.isDoubleAfterSplitAllowed())
                && rules.getDoubleRule().allows(hard, soft);
        if (doubleAllowed) {
            raw.put(Action.DOUBLE, doubleVec(hard, ace));
        }

        if (hand.canSplit() && !hand.isSplitHand() && total > 0) {
            raw.put(Action.SPLIT, splitVec(hand.getCards().get(0).getRank()));
        }

        for (Action action : Action.values()) {
            double[] v = raw.get(action);
            if (v == null) {
                continue;
            }
            result.put(action, finalizeVec(v, pNatural, peekConditional));
        }

        if (twoCards && !hand.isSplitHand() && rules.isSurrenderAllowedAgainst(up)) {
            result.put(Action.SURRENDER, surrenderVec(pNatural, peekConditional));
        }

        return result;
    }

    private double[] finalizeVec(double[] v, double pNatural, boolean peekConditional) {
        if (naturalLosesAll || pNatural <= 0.0) {
            return v.clone();
        }

        if (peekConditional) {
            double q = 1.0 - pNatural;
            return new double[]{v[EV] / q, v[WIN] / q, v[PUSH] / q, v[LOSE] / q};
        }

        // OBO, ou PEEK visto antes da mão: perde-se só a aposta original
        return new double[]{v[EV] - pNatural, v[WIN], v[PUSH], v[LOSE] + pNatural};
    }

    private double[] surrenderVec(double pNatural, boolean peekConditional) {
        if (peekConditional || pNatural <= 0.0) {
            return new double[]{-0.5, 0.0, 0.0, 1.0};
        }

        if (rules.getHoleCardRule() == HoleCardRule.PEEK) {
            // Late surrender visto antes da mão: se o dealer tiver natural, perde-se a aposta toda
            return new double[]{-0.5 * (1.0 - pNatural) - pNatural, 0.0, 0.0, 1.0};
        }

        // Sem hole card: desiste-se antes de o dealer tirar a 2.ª carta
        return new double[]{-0.5, 0.0, 0.0, 1.0};
    }

    // ------------------------------------------------------------------
    // Sapato
    // ------------------------------------------------------------------

    private void draw(int rank) {
        if (removeCards) {
            counts[rank]--;
            total--;
            key -= weight[rank];
        }
    }

    private void undraw(int rank) {
        if (removeCards) {
            counts[rank]++;
            total++;
            key += weight[rank];
        }
    }

    private static int bestTotal(int hard, boolean ace) {
        return (ace && hard + 10 <= 21) ? hard + 10 : hard;
    }

    private static boolean isSoft(int hard, boolean ace) {
        return ace && hard + 10 <= 21;
    }

    private static int stateIndex(int hard, boolean ace) {
        return hard * 2 + (ace ? 1 : 0);
    }

    // ------------------------------------------------------------------
    // Dealer
    // ------------------------------------------------------------------

    /*
     * Distribuição final do dealer para o sapato atual:
     * [17, 18, 19, 20, 21 (não natural), bust, natural].
     */
    private double[] dealerFinal() {
        double[] cached = dealerFinalCache.get(key);
        if (cached != null) {
            return cached;
        }

        double[] result = new double[7];

        if (total == 0) {
            result[0] = 1.0;
            dealerFinalCache.put(key, result);
            return result;
        }

        for (int hole = 1; hole <= 10; hole++) {
            int n = counts[hole];
            if (n == 0) {
                continue;
            }
            double p = n / (double) total;

            if (hole == naturalRank) {
                result[D_NATURAL] += p;
                continue;
            }

            draw(hole);
            double[] sub = dealerState(up + hole, up == 1 || hole == 1);
            undraw(hole);

            for (int i = 0; i <= D_BUST; i++) {
                result[i] += p * sub[i];
            }
        }

        dealerFinalCache.put(key, result);
        return result;
    }

    private double[] dealerState(int hard, boolean ace) {
        if (hard > 21) {
            return DEALER_BUST;
        }

        int best = bestTotal(hard, ace);
        boolean soft = isSoft(hard, ace);

        if (best > 17 || (best == 17 && !(soft && rules.isDealerHitsSoft17()))) {
            return DEALER_STAND[best - 17];
        }

        if (total == 0) {
            // Sapato vazio (caso limite): tratamos como 17
            return DEALER_STAND[0];
        }

        HashMap<Long, double[]> cache = dealerStateCache[stateIndex(hard, ace)];
        double[] cached = cache.get(key);
        if (cached != null) {
            return cached;
        }

        double[] result = new double[7];

        for (int rank = 1; rank <= 10; rank++) {
            int n = counts[rank];
            if (n == 0) {
                continue;
            }
            double p = n / (double) total;

            draw(rank);
            double[] sub = dealerState(hard + rank, ace || rank == 1);
            undraw(rank);

            for (int i = 0; i <= D_BUST; i++) {
                result[i] += p * sub[i];
            }
        }

        cache.put(key, result);
        return result;
    }

    // ------------------------------------------------------------------
    // Jogador
    // ------------------------------------------------------------------

    /*
     * Fator de "sem natural do dealer" para o sapato atual
     * (1 quando não há natural possível ou em ENHC, onde o natural conta à parte).
     */
    private double noNaturalWeight() {
        if (naturalRank == 0 || naturalLosesAll || total == 0) {
            return 1.0;
        }
        return 1.0 - counts[naturalRank] / (double) total;
    }

    private double[] bustVec() {
        double q = noNaturalWeight();
        return new double[]{-q, 0.0, 0.0, q};
    }

    /*
     * Stand com total "não natural" playerTotal (<= 21).
     */
    private double[] standVec(int playerTotal) {
        double[] d = dealerFinal();

        double win = d[D_BUST];
        double push = 0.0;
        double lose = 0.0;

        for (int i = 0; i < 5; i++) {
            int dealerTotal = 17 + i;
            if (playerTotal > dealerTotal) {
                win += d[i];
            } else if (playerTotal == dealerTotal) {
                push += d[i];
            } else {
                lose += d[i];
            }
        }

        if (naturalLosesAll) {
            lose += d[D_NATURAL];
        }

        return new double[]{win - lose, win, push, lose};
    }

    /*
     * Melhor entre stand e hit, depois de já ter pedido pelo menos uma carta.
     */
    private double[] continuation(int hard, boolean ace) {
        if (hard > 21) {
            return bustVec();
        }

        int best = bestTotal(hard, ace);
        double[] stand = standVec(best);

        if (best >= 21 || total == 0) {
            return stand;
        }

        HashMap<Long, double[]> cache = continuationCache[stateIndex(hard, ace)];
        double[] cached = cache.get(key);
        if (cached != null) {
            return cached;
        }

        double[] hit = hitVec(hard, ace);
        double[] result = hit[EV] > stand[EV] ? hit : stand;

        cache.put(key, result);
        return result;
    }

    private double[] hitVec(int hard, boolean ace) {
        double[] result = new double[4];
        int n0 = total;

        for (int rank = 1; rank <= 10; rank++) {
            int n = counts[rank];
            if (n == 0) {
                continue;
            }
            double p = n / (double) n0;

            draw(rank);
            double[] sub = continuation(hard + rank, ace || rank == 1);
            undraw(rank);

            addWeighted(result, sub, p);
        }

        return result;
    }

    private double[] doubleVec(int hard, boolean ace) {
        double[] result = new double[4];
        int n0 = total;

        for (int rank = 1; rank <= 10; rank++) {
            int n = counts[rank];
            if (n == 0) {
                continue;
            }
            double p = n / (double) n0;

            draw(rank);
            int nextHard = hard + rank;
            boolean nextAce = ace || rank == 1;
            double[] sub = nextHard > 21 ? bustVec() : standVec(bestTotal(nextHard, nextAce));
            undraw(rank);

            addWeighted(result, sub, p);
        }

        result[EV] *= 2.0;
        return result;
    }

    /*
     * Split do par de rank pairRank.
     * Devolve {EV total de todas as mãos, W/P/L médios por mão}.
     */
    private double[] splitVec(int pairRank) {
        boolean aces = pairRank == 1;
        boolean resplit = rules.getMaxSplitHands() > 2 && (!aces || rules.isResplitAcesAllowed());

        int n0 = total;
        double[] nonPair = new double[4];
        double nonPairProbability = 0.0;
        double[] pairHand = null;
        double pairProbability = 0.0;

        for (int rank = 1; rank <= 10; rank++) {
            int n = counts[rank];
            if (n == 0) {
                continue;
            }
            double p = n / (double) n0;

            draw(rank);
            double[] value = postSplitHand(pairRank, rank);
            undraw(rank);

            if (resplit && rank == pairRank) {
                pairHand = value;
                pairProbability = p;
            } else {
                addWeighted(nonPair, value, p);
                nonPairProbability += p;
            }
        }

        if (!resplit || pairHand == null) {
            // Sem re-split: 2 mãos com o mesmo valor esperado
            return new double[]{2.0 * nonPair[EV], nonPair[WIN], nonPair[PUSH], nonPair[LOSE]};
        }

        double[] conditionalNonPair = new double[4];
        if (nonPairProbability > 0.0) {
            for (int i = 0; i < 4; i++) {
                conditionalNonPair[i] = nonPair[i] / nonPairProbability;
            }
        }

        double[] expected = expectedSplitHands(
                2, 2, 0,
                counts[pairRank],
                n0,
                rules.getMaxSplitHands(),
                new HashMap<>()
        );
        double played = expected[0];
        double stuck = expected[1];
        double hands = played + stuck;

        double ev = played * conditionalNonPair[EV] + stuck * pairHand[EV];
        double win = (played * conditionalNonPair[WIN] + stuck * pairHand[WIN]) / hands;
        double push = (played * conditionalNonPair[PUSH] + stuck * pairHand[PUSH]) / hands;
        double lose = (played * conditionalNonPair[LOSE] + stuck * pairHand[LOSE]) / hands;

        return new double[]{ev, win, push, lose};
    }

    /*
     * Valor de uma mão depois do split: carta do par + secondRank
     * (o secondRank já saiu do sapato). Não volta a separar aqui.
     */
    private double[] postSplitHand(int pairRank, int secondRank) {
        int hard = pairRank + secondRank;
        boolean ace = pairRank == 1 || secondRank == 1;
        int best = bestTotal(hard, ace);

        if (pairRank == 1 && !rules.isHitSplitAcesAllowed()) {
            // Ases separados: uma carta e fica. Ás + 10 = 21 normal (paga 1:1).
            return standVec(best);
        }

        double[] result = standVec(best);

        if (best < 21 && total > 0) {
            double[] hit = hitVec(hard, ace);
            if (hit[EV] > result[EV]) {
                result = hit;
            }

            if (rules.isDoubleAfterSplitAllowed() && rules.getDoubleRule().allows(hard, isSoft(hard, ace))) {
                double[] dbl = doubleVec(hard, ace);
                if (dbl[EV] > result[EV]) {
                    result = dbl;
                }
            }
        }

        return result;
    }

    /*
     * Número esperado de mãos de split que são jogadas com uma 2.ª carta
     * diferente do par [0], e de mãos que recebem outra carta do par mas já
     * não podem separar [1].
     *
     * open: mãos à espera da 2.ª carta; hands: mãos já criadas;
     * drawnPairs: cartas do par já saídas do sapato nos re-splits.
     */
    private static double[] expectedSplitHands(int open,
                                               int hands,
                                               int drawnPairs,
                                               int pairCards,
                                               int totalCards,
                                               int maxHands,
                                               HashMap<Integer, double[]> memo) {
        if (open == 0) {
            return new double[]{0.0, 0.0};
        }

        int memoKey = (open * 64 + hands) * 256 + drawnPairs;
        double[] cached = memo.get(memoKey);
        if (cached != null) {
            return cached;
        }

        int remaining = totalCards - drawnPairs;
        double p = remaining <= 0 ? 0.0 : Math.max(0, pairCards - drawnPairs) / (double) remaining;

        double[] pairBranch;
        if (hands < maxHands) {
            pairBranch = expectedSplitHands(open + 1, hands + 1, drawnPairs + 1, pairCards, totalCards, maxHands, memo);
        } else {
            double[] next = expectedSplitHands(open - 1, hands, drawnPairs + 1, pairCards, totalCards, maxHands, memo);
            pairBranch = new double[]{next[0], next[1] + 1.0};
        }

        double[] next = expectedSplitHands(open - 1, hands, drawnPairs, pairCards, totalCards, maxHands, memo);
        double[] otherBranch = new double[]{next[0] + 1.0, next[1]};

        double[] result = new double[]{
                p * pairBranch[0] + (1 - p) * otherBranch[0],
                p * pairBranch[1] + (1 - p) * otherBranch[1]
        };

        memo.put(memoKey, result);
        return result;
    }

    private static void addWeighted(double[] target, double[] source, double weight) {
        for (int i = 0; i < 4; i++) {
            target[i] += weight * source[i];
        }
    }
}
