package persistence;

import model.BetComparison;
import model.HandLogEntry;

import java.util.ArrayList;
import java.util.List;

public class AppState {

    private String calculationMode;

    private int runningCount;
    private double manualDecksRemaining;

    private int totalDecks;
    private boolean dealerHitsSoft17;
    private boolean surrenderAllowed;
    private boolean doubleAfterSplitAllowed;

    private String holeCardRule = "PEEK";
    private double blackjackPayout = 1.5;
    private String doubleRule = "ANY_TWO";
    private int maxSplitHands = 4;
    private boolean resplitAcesAllowed = false;
    private boolean hitSplitAcesAllowed = false;
    private boolean surrenderVsAceAllowed = true;
    private boolean insuranceAllowed = true;

    private String knownCards = "";
    private boolean cashOutEnabled;
    private String currentPlayerHandInput;
    private String currentDealerCardInput;

    private double configInitialBankroll;
    private double configCurrentBankroll;
    private double configMinBet;
    private double configMaxBet;
    private double configChipStep;
    private double configMinEdgeToPlay;
    private double configMaxBetPercentOfBankroll;

    // Método e apostas do utilizador; vazio / 0 nos ficheiros de versões anteriores
    private String configBettingMethod = "";
    private double configOwnMinBet;
    private double configOwnMaxBet;

    private double statsInitialBankroll;
    private double statsCurrentBankroll;
    private int roundsResolved;
    private int handsResolved;
    private int wins;
    private int losses;
    private int pushes;
    private int blackjacks;
    private int doubleWins;
    private int doubleLosses;
    private int doublePushes;
    private int splitRounds;

    private BetComparison betComparison = new BetComparison();

    // Perfil de casino em uso (id), ou vazio se não houver nenhum
    private String activeProfileId = "";

    // Jogadas registadas na banca atual, da mais antiga para a mais recente
    private List<HandLogEntry> handLog = new ArrayList<>();

    public List<HandLogEntry> getHandLog() {
        return handLog;
    }

    public void setHandLog(List<HandLogEntry> handLog) {
        this.handLog = new ArrayList<>(handLog);
    }

    public BetComparison getBetComparison() {
        return betComparison;
    }

    public void setBetComparison(BetComparison betComparison) {
        this.betComparison = betComparison;
    }

    public String getActiveProfileId() {
        return activeProfileId;
    }

    public void setActiveProfileId(String activeProfileId) {
        this.activeProfileId = activeProfileId;
    }

    public String getCalculationMode() {
        return calculationMode;
    }

    public void setCalculationMode(String calculationMode) {
        this.calculationMode = calculationMode;
    }

    public int getRunningCount() {
        return runningCount;
    }

    public void setRunningCount(int runningCount) {
        this.runningCount = runningCount;
    }

    public double getManualDecksRemaining() {
        return manualDecksRemaining;
    }

    public void setManualDecksRemaining(double manualDecksRemaining) {
        this.manualDecksRemaining = manualDecksRemaining;
    }

    public int getTotalDecks() {
        return totalDecks;
    }

    public void setTotalDecks(int totalDecks) {
        this.totalDecks = totalDecks;
    }

    public boolean isDealerHitsSoft17() {
        return dealerHitsSoft17;
    }

    public void setDealerHitsSoft17(boolean dealerHitsSoft17) {
        this.dealerHitsSoft17 = dealerHitsSoft17;
    }

    public boolean isSurrenderAllowed() {
        return surrenderAllowed;
    }

    public void setSurrenderAllowed(boolean surrenderAllowed) {
        this.surrenderAllowed = surrenderAllowed;
    }

    public boolean isDoubleAfterSplitAllowed() {
        return doubleAfterSplitAllowed;
    }

    public void setDoubleAfterSplitAllowed(boolean doubleAfterSplitAllowed) {
        this.doubleAfterSplitAllowed = doubleAfterSplitAllowed;
    }

    public String getCurrentPlayerHandInput() {
        return currentPlayerHandInput;
    }

    public void setCurrentPlayerHandInput(String currentPlayerHandInput) {
        this.currentPlayerHandInput = currentPlayerHandInput;
    }

    public String getCurrentDealerCardInput() {
        return currentDealerCardInput;
    }

    public void setCurrentDealerCardInput(String currentDealerCardInput) {
        this.currentDealerCardInput = currentDealerCardInput;
    }

    public double getConfigInitialBankroll() {
        return configInitialBankroll;
    }

    public void setConfigInitialBankroll(double configInitialBankroll) {
        this.configInitialBankroll = configInitialBankroll;
    }

    public double getConfigCurrentBankroll() {
        return configCurrentBankroll;
    }

    public void setConfigCurrentBankroll(double configCurrentBankroll) {
        this.configCurrentBankroll = configCurrentBankroll;
    }

    public double getConfigMinBet() {
        return configMinBet;
    }

    public void setConfigMinBet(double configMinBet) {
        this.configMinBet = configMinBet;
    }

    public double getConfigMaxBet() {
        return configMaxBet;
    }

    public void setConfigMaxBet(double configMaxBet) {
        this.configMaxBet = configMaxBet;
    }

    public double getConfigChipStep() {
        return configChipStep;
    }

    public void setConfigChipStep(double configChipStep) {
        this.configChipStep = configChipStep;
    }

    public double getConfigMinEdgeToPlay() {
        return configMinEdgeToPlay;
    }

    public void setConfigMinEdgeToPlay(double configMinEdgeToPlay) {
        this.configMinEdgeToPlay = configMinEdgeToPlay;
    }

    public double getConfigMaxBetPercentOfBankroll() {
        return configMaxBetPercentOfBankroll;
    }

    public void setConfigMaxBetPercentOfBankroll(double configMaxBetPercentOfBankroll) {
        this.configMaxBetPercentOfBankroll = configMaxBetPercentOfBankroll;
    }

    public String getConfigBettingMethod() {
        return configBettingMethod;
    }

    public void setConfigBettingMethod(String configBettingMethod) {
        this.configBettingMethod = configBettingMethod;
    }

    public double getConfigOwnMinBet() {
        return configOwnMinBet;
    }

    public void setConfigOwnMinBet(double configOwnMinBet) {
        this.configOwnMinBet = configOwnMinBet;
    }

    public double getConfigOwnMaxBet() {
        return configOwnMaxBet;
    }

    public void setConfigOwnMaxBet(double configOwnMaxBet) {
        this.configOwnMaxBet = configOwnMaxBet;
    }

    public double getStatsInitialBankroll() {
        return statsInitialBankroll;
    }

    public void setStatsInitialBankroll(double statsInitialBankroll) {
        this.statsInitialBankroll = statsInitialBankroll;
    }

    public double getStatsCurrentBankroll() {
        return statsCurrentBankroll;
    }

    public void setStatsCurrentBankroll(double statsCurrentBankroll) {
        this.statsCurrentBankroll = statsCurrentBankroll;
    }

    public int getRoundsResolved() {
        return roundsResolved;
    }

    public void setRoundsResolved(int roundsResolved) {
        this.roundsResolved = roundsResolved;
    }

    public int getHandsResolved() {
        return handsResolved;
    }

    public void setHandsResolved(int handsResolved) {
        this.handsResolved = handsResolved;
    }

    public int getWins() {
        return wins;
    }

    public void setWins(int wins) {
        this.wins = wins;
    }

    public int getLosses() {
        return losses;
    }

    public void setLosses(int losses) {
        this.losses = losses;
    }

    public int getPushes() {
        return pushes;
    }

    public void setPushes(int pushes) {
        this.pushes = pushes;
    }

    public int getBlackjacks() {
        return blackjacks;
    }

    public void setBlackjacks(int blackjacks) {
        this.blackjacks = blackjacks;
    }

    public int getDoubleWins() {
        return doubleWins;
    }

    public void setDoubleWins(int doubleWins) {
        this.doubleWins = doubleWins;
    }

    public int getDoubleLosses() {
        return doubleLosses;
    }

    public void setDoubleLosses(int doubleLosses) {
        this.doubleLosses = doubleLosses;
    }

    public int getDoublePushes() {
        return doublePushes;
    }

    public void setDoublePushes(int doublePushes) {
        this.doublePushes = doublePushes;
    }

    public int getSplitRounds() {
        return splitRounds;
    }

    public void setSplitRounds(int splitRounds) {
        this.splitRounds = splitRounds;
    }

    public String getHoleCardRule() {
        return holeCardRule;
    }

    public void setHoleCardRule(String holeCardRule) {
        this.holeCardRule = holeCardRule;
    }

    public double getBlackjackPayout() {
        return blackjackPayout;
    }

    public void setBlackjackPayout(double blackjackPayout) {
        this.blackjackPayout = blackjackPayout;
    }

    public String getDoubleRule() {
        return doubleRule;
    }

    public void setDoubleRule(String doubleRule) {
        this.doubleRule = doubleRule;
    }

    public int getMaxSplitHands() {
        return maxSplitHands;
    }

    public void setMaxSplitHands(int maxSplitHands) {
        this.maxSplitHands = maxSplitHands;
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

    public boolean isSurrenderVsAceAllowed() {
        return surrenderVsAceAllowed;
    }

    public void setSurrenderVsAceAllowed(boolean surrenderVsAceAllowed) {
        this.surrenderVsAceAllowed = surrenderVsAceAllowed;
    }

    public String getKnownCards() {
        return knownCards;
    }

    public void setKnownCards(String knownCards) {
        this.knownCards = knownCards;
    }

    public boolean isCashOutEnabled() {
        return cashOutEnabled;
    }

    public void setCashOutEnabled(boolean cashOutEnabled) {
        this.cashOutEnabled = cashOutEnabled;
    }
}
