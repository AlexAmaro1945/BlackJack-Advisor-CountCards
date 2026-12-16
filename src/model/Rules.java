package model;

/*
 * Regras da mesa.
 *
 * - número de baralhos
 * - dealer hits soft 17 (H17) ou stands (S17)
 * - double after split (DAS)
 * - surrender (late) permitido, e se também é permitido contra Ás
 *   (o "desistir" do regulamento português não é permitido contra Ás)
 * - pagamento do blackjack (1.5 = 3:2, 1.2 = 6:5)
 * - regra da hole card (peek / ENHC / ENHC+OBO)
 * - restrição de double (qualquer, 9-11, 10-11)
 * - número máximo de mãos por split (2 = sem re-split)
 * - re-split de ases e hit em ases separados
 * - seguro com Ás à vista (até metade da aposta, paga 2:1)
 */
public class Rules {

    private int numberOfDecks;
    private boolean dealerHitsSoft17;
    private boolean doubleAfterSplitAllowed;
    private boolean surrenderAllowed;

    private boolean surrenderVsAceAllowed = true;
    private double blackjackPayout = 1.5;
    private HoleCardRule holeCardRule = HoleCardRule.PEEK;
    private DoubleRule doubleRule = DoubleRule.ANY_TWO;
    private int maxSplitHands = 4;
    private boolean resplitAcesAllowed = false;
    private boolean hitSplitAcesAllowed = false;
    private boolean insuranceAllowed = true;

    public Rules(int numberOfDecks,
                 boolean dealerHitsSoft17,
                 boolean doubleAfterSplitAllowed,
                 boolean surrenderAllowed) {
        this.numberOfDecks = numberOfDecks;
        this.dealerHitsSoft17 = dealerHitsSoft17;
        this.doubleAfterSplitAllowed = doubleAfterSplitAllowed;
        this.surrenderAllowed = surrenderAllowed;
    }

    /*
     * Cópia independente: os cálculos correm numa thread separada
     * e não devem ver alterações feitas a meio pela UI.
     */
    public Rules copy() {
        Rules copy = new Rules(numberOfDecks, dealerHitsSoft17, doubleAfterSplitAllowed, surrenderAllowed);
        copy.surrenderVsAceAllowed = surrenderVsAceAllowed;
        copy.blackjackPayout = blackjackPayout;
        copy.holeCardRule = holeCardRule;
        copy.doubleRule = doubleRule;
        copy.maxSplitHands = maxSplitHands;
        copy.resplitAcesAllowed = resplitAcesAllowed;
        copy.hitSplitAcesAllowed = hitSplitAcesAllowed;
        copy.insuranceAllowed = insuranceAllowed;
        return copy;
    }

    public boolean sameAs(Rules other) {
        return numberOfDecks == other.numberOfDecks
                && dealerHitsSoft17 == other.dealerHitsSoft17
                && doubleAfterSplitAllowed == other.doubleAfterSplitAllowed
                && surrenderAllowed == other.surrenderAllowed
                && surrenderVsAceAllowed == other.surrenderVsAceAllowed
                && Math.abs(blackjackPayout - other.blackjackPayout) < 1e-9
                && holeCardRule == other.holeCardRule
                && doubleRule == other.doubleRule
                && maxSplitHands == other.maxSplitHands
                && resplitAcesAllowed == other.resplitAcesAllowed
                && hitSplitAcesAllowed == other.hitSplitAcesAllowed
                && insuranceAllowed == other.insuranceAllowed;
    }

    public int getNumberOfDecks() {
        return numberOfDecks;
    }

    public void setNumberOfDecks(int numberOfDecks) {
        this.numberOfDecks = numberOfDecks;
    }

    public boolean isDealerHitsSoft17() {
        return dealerHitsSoft17;
    }

    public void setDealerHitsSoft17(boolean dealerHitsSoft17) {
        this.dealerHitsSoft17 = dealerHitsSoft17;
    }

    public boolean isDoubleAfterSplitAllowed() {
        return doubleAfterSplitAllowed;
    }

    public void setDoubleAfterSplitAllowed(boolean doubleAfterSplitAllowed) {
        this.doubleAfterSplitAllowed = doubleAfterSplitAllowed;
    }

    public boolean isSurrenderAllowed() {
        return surrenderAllowed;
    }

    public void setSurrenderAllowed(boolean surrenderAllowed) {
        this.surrenderAllowed = surrenderAllowed;
    }

    public boolean isSurrenderVsAceAllowed() {
        return surrenderVsAceAllowed;
    }

    public void setSurrenderVsAceAllowed(boolean surrenderVsAceAllowed) {
        this.surrenderVsAceAllowed = surrenderVsAceAllowed;
    }

    /*
     * Surrender permitido contra esta upcard (rank 1 = Ás)?
     */
    public boolean isSurrenderAllowedAgainst(int dealerUpRank) {
        return surrenderAllowed && (dealerUpRank != 1 || surrenderVsAceAllowed);
    }

    public double getBlackjackPayout() {
        return blackjackPayout;
    }

    public void setBlackjackPayout(double blackjackPayout) {
        this.blackjackPayout = blackjackPayout;
    }

    public HoleCardRule getHoleCardRule() {
        return holeCardRule;
    }

    public void setHoleCardRule(HoleCardRule holeCardRule) {
        this.holeCardRule = holeCardRule == null ? HoleCardRule.PEEK : holeCardRule;
    }

    public DoubleRule getDoubleRule() {
        return doubleRule;
    }

    public void setDoubleRule(DoubleRule doubleRule) {
        this.doubleRule = doubleRule == null ? DoubleRule.ANY_TWO : doubleRule;
    }

    public int getMaxSplitHands() {
        return maxSplitHands;
    }

    public void setMaxSplitHands(int maxSplitHands) {
        this.maxSplitHands = Math.max(2, maxSplitHands);
    }

    public boolean isResplitAcesAllowed() {
        return resplitAcesAllowed;
    }

    public void setResplitAcesAllowed(boolean resplitAcesAllowed) {
        this.resplitAcesAllowed = resplitAcesAllowed;
    }

    public boolean isHitSplitAcesAllowed() {
        return hitSplitAcesAllowed;
    }

    public void setHitSplitAcesAllowed(boolean hitSplitAcesAllowed) {
        this.hitSplitAcesAllowed = hitSplitAcesAllowed;
    }

    public boolean isInsuranceAllowed() {
        return insuranceAllowed;
    }

    public void setInsuranceAllowed(boolean insuranceAllowed) {
        this.insuranceAllowed = insuranceAllowed;
    }
}
