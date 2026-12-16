package ui;

import model.ActionOutcome;
import model.BetDecision;
import model.BetSizingConfig;
import model.CalculationMode;
import model.Card;
import model.Hand;
import model.HandAnalysisResult;
import model.Rules;
import model.SessionSettlement;
import model.SessionStats;
import model.ShoeValidationResult;
import model.WagerResultType;
import persistence.AppState;
import persistence.AppStateRepository;
import strategy.ApproxHandAnalysisEngine;
import strategy.BankrollManager;
import strategy.CardCountingUtils;
import strategy.ExactBlackjackEngine;
import strategy.HandParser;
import strategy.HiLoCounter;
import strategy.SettlementFactory;
import strategy.ShoeFactory;
import strategy.ShoeValidator;
import strategy.TrueCountCalculator;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;

/*
 * Classe central da aplicação (controller).
 *
 * Guarda todo o estado (regras, contagem, mão atual, sessão, cash out)
 * e orquestra: parsing de input -> cálculo via engines -> atualização da UI.
 *
 * O CountPanel nunca fala diretamente com as engines; passa sempre
 * por aqui.
 */
public class MainFrame extends JFrame {

    private final HiLoCounter hiLoCounter;
    private final TrueCountCalculator trueCountCalculator;
    private final Rules rules;

    private final CountPanel countPanel;

    private final HandParser handParser;
    private final ShoeFactory shoeFactory;
    private final ExactBlackjackEngine exactBlackjackEngine;
    private final ApproxHandAnalysisEngine approxHandAnalysisEngine;

    private final BankrollManager bankrollManager;
    private final SettlementFactory settlementFactory;
    private final ShoeValidator shoeValidator;

    private final AppStateRepository appStateRepository;

    private BetSizingConfig betSizingConfig;
    private SessionStats sessionStats;
    private BetDecision lastBetDecision;

    private double manualDecksRemaining = 6.0;
    private CalculationMode calculationMode = CalculationMode.TC_APPROX_SHOE;

    private String currentPlayerHandInput = "";
    private String currentDealerCardInput = "";

    // --- Cash Out ---
    // currentCashOutInput: texto bruto introduzido pelo utilizador (ainda não validado)
    // cashOutEnabled: se o casino atual tem esta funcionalidade (controlado pelo checkbox na UI)
    private String currentCashOutInput = "";
    private boolean cashOutEnabled = false;

    private final List<Card> accumulatedKnownCards = new ArrayList<>();

    private double latestDisplayedPlayerEdgePercent = 0.0;

    public MainFrame() {
        super("Blackjack Advisor");

        hiLoCounter = new HiLoCounter();
        trueCountCalculator = new TrueCountCalculator();

        handParser = new HandParser();
        shoeFactory = new ShoeFactory();
        exactBlackjackEngine = new ExactBlackjackEngine();
        approxHandAnalysisEngine = new ApproxHandAnalysisEngine();

        bankrollManager = new BankrollManager();
        settlementFactory = new SettlementFactory();
        shoeValidator = new ShoeValidator();
        appStateRepository = new AppStateRepository();

        rules = new Rules(
                6,
                false,
                true,
                false
        );

        betSizingConfig = new BetSizingConfig(
                50.0,
                50.0,
                1.0,
                2500.0,
                0.20,
                0.50,
                0.04
        );

        sessionStats = new SessionStats(50.0);
        lastBetDecision = new BetDecision(false, 0.0, "Sem decisão ainda", 0.0);

        countPanel = new CountPanel(this);

        setLayout(new BorderLayout());
        add(new JScrollPane(countPanel), BorderLayout.CENTER);

        setSize(1280, 980);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        loadPersistedState();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                savePersistedState();
            }
        });

        syncUiControlsFromState();
        updateApplicationState();
        refreshBankrollPanel();
        setVisible(true);
    }

    /*
     * Método central: recalcula TUDO o que depende do estado atual
     * (contagem, edge, análise da mão, cash out, recomendação de aposta)
     * e empurra os resultados para a UI.
     *
     * É chamado sempre que algo muda: contagem, regras, mão confirmada,
     * cartas expostas, oferta de cash out, etc.
     */
    private void updateApplicationState() {
        try {
            validateAccumulatedShoeOrThrow();

            Hand currentPlayerHand = parseCurrentPlayerHandOrNull();
            Card currentDealerUpCard = parseCurrentDealerCardOrNull();

            int manualRunningCount = hiLoCounter.getRunningCount();
            double manualTrueCount = trueCountCalculator.calculate(manualRunningCount, manualDecksRemaining);

            double manualPlayerEdge = estimatePlayerEdgeFromCount(manualTrueCount);
            latestDisplayedPlayerEdgePercent = manualPlayerEdge;

            if (calculationMode == CalculationMode.EXACT_COMPOSITION) {
                int knownRunningCount = CardCountingUtils.countCards(accumulatedKnownCards);

                int totalCards = rules.getNumberOfDecks() * 52;
                int knownCardsCount = accumulatedKnownCards.size();
                int remainingCards = Math.max(0, totalCards - knownCardsCount);
                double knownDecksRemaining = remainingCards / 52.0;

                double knownTrueCount = CardCountingUtils.calculateTrueCount(
                        knownRunningCount,
                        knownDecksRemaining
                );

                double knownPlayerEdge = estimatePlayerEdgeFromCount(knownTrueCount);
                latestDisplayedPlayerEdgePercent = knownPlayerEdge;

                countPanel.updateCountLabels(
                        knownRunningCount,
                        knownTrueCount,
                        0.0,
                        0.0,
                        0.0,
                        0.0
                );

                countPanel.updateKnownExactState(
                        knownPlayerEdge,
                        knownTrueCount,
                        knownDecksRemaining
                );

                double nextWin = estimateNextHandWinFromCount(knownTrueCount);
                double nextPush = 8.0;
                double nextLose = 100.0 - nextWin - nextPush;

                countPanel.updateNextHandOutlook(nextWin, nextPush, nextLose);

            } else {
                double winProbability = estimateNextHandWinFromCount(manualTrueCount);
                double pushProbability = 8.0;
                double loseProbability = 100.0 - winProbability - pushProbability;

                countPanel.updateCountLabels(
                        manualRunningCount,
                        manualTrueCount,
                        manualPlayerEdge,
                        winProbability,
                        pushProbability,
                        loseProbability
                );

                countPanel.clearKnownExactState();
                countPanel.updateNextHandOutlook(winProbability, pushProbability, loseProbability);
            }

            // Sem mão do jogador ou sem upcard do dealer não há análise possível
            if (currentPlayerHand == null || currentDealerUpCard == null) {
                countPanel.clearAnalysis("Confirma a mão atual e a carta do dealer para analisar a jogada.");
                countPanel.clearCashOutEvaluation();
                recalculateBetRecommendation();
                refreshBankrollPanel();
                return;
            }

            HandAnalysisResult result;

            if (calculationMode == CalculationMode.EXACT_COMPOSITION) {
                var exactShoe = shoeFactory.buildExactShoe(
                        rules,
                        currentPlayerHand,
                        currentDealerUpCard,
                        accumulatedKnownCards
                );

                result = exactBlackjackEngine.analyze(
                        currentPlayerHand,
                        currentDealerUpCard,
                        exactShoe,
                        rules,
                        "Exact composition"
                );
            } else {
                result = approxHandAnalysisEngine.analyze(
                        currentPlayerHand,
                        currentDealerUpCard,
                        manualTrueCount,
                        rules,
                        "Approx shoe from count"
                );
            }

            countPanel.updateAnalysis(result);

            // Cash out é reavaliado sempre que a análise da mão é recalculada,
            // ou seja, em todos os momentos de decisão (após cada carta recebida)
            evaluateCashOutOffer(result);

            recalculateBetRecommendation();
            refreshBankrollPanel();

        } catch (Exception ex) {
            countPanel.showAnalysisError(ex.getMessage());
        }
    }

    /*
     * Avalia se compensa aceitar a oferta de cash out do casino.
     *
     * Lógica:
     * - só corre se cashOutEnabled estiver ativo (checkbox na UI)
     * - lastBetDecision.getRecommendedBet() é usado como proxy da aposta
     *   em jogo na mão atual, porque o programa não guarda um valor de
     *   stake dedicado por mão — é a última aposta que o bankroll manager
     *   recomendou
     * - valorContinuar = aposta x (1 + EV da melhor ação disponível)
     *   (o "+1" porque o EV já representa ganho/perda por unidade de
     *   aposta; somando 1 obtém-se o multiplicador total, incluindo
     *   a própria stake de volta)
     * - se a oferta de cash out for maior que esse valor esperado,
     *   recomenda-se aceitar
     */
    private void evaluateCashOutOffer(HandAnalysisResult result) {
        if (!cashOutEnabled) {
            countPanel.clearCashOutEvaluation();
            return;
        }

        Double cashOutOffer = parseCashOutOfferOrNull();

        if (cashOutOffer == null || result == null || result.getBestOutcome() == null) {
            countPanel.clearCashOutEvaluation();
            return;
        }

        ActionOutcome bestOutcome = result.getBestOutcome();

        if (!bestOutcome.isLegal()) {
            countPanel.clearCashOutEvaluation();
            return;
        }

        double currentStake = lastBetDecision != null ? lastBetDecision.getRecommendedBet() : 0.0;
        double continuationValue = currentStake * (1.0 + bestOutcome.getEv());
        boolean shouldCashOut = cashOutOffer > continuationValue;

        countPanel.updateCashOutEvaluation(cashOutOffer, continuationValue, shouldCashOut);
    }

    /*
     * Converte o texto do campo de cash out num Double.
     * Devolve null se estiver vazio ou não for um número válido
     * (aceita vírgula como separador decimal, ex.: "12,50").
     */
    private Double parseCashOutOfferOrNull() {
        if (currentCashOutInput == null || currentCashOutInput.isBlank()) {
            return null;
        }

        try {
            return Double.parseDouble(currentCashOutInput.replace(",", "."));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /*
     * Liga/desliga a funcionalidade de cash out (chamado pelo checkbox
     * "Cash Out disponível neste casino" no CountPanel).
     * Ao desligar, limpa também qualquer oferta previamente introduzida.
     */
    public void setCashOutEnabled(boolean enabled) {
        this.cashOutEnabled = enabled;

        if (!enabled) {
            this.currentCashOutInput = "";
        }

        updateApplicationState();
        savePersistedState();
    }

    /*
     * Recebe o valor de cash out introduzido pelo utilizador (botão
     * "Evaluate Cash Out") e recalcula o estado da aplicação para
     * refletir a nova avaliação.
     */
    public void setCashOutOffer(String cashOutInput) {
        if (!cashOutEnabled) {
            return;
        }

        this.currentCashOutInput = cashOutInput != null ? cashOutInput.trim() : "";
        updateApplicationState();
    }

    private void recalculateBetRecommendation() {
        betSizingConfig.setCurrentBankroll(sessionStats.getCurrentBankroll());

        lastBetDecision = bankrollManager.decideBet(
                latestDisplayedPlayerEdgePercent,
                betSizingConfig
        );
    }

    private void validateAccumulatedShoeOrThrow() {
        ShoeValidationResult validation = shoeValidator.validateKnownCards(
                accumulatedKnownCards,
                rules.getNumberOfDecks()
        );

        if (!validation.isValid()) {
            throw new IllegalStateException(validation.getMessage());
        }
    }

    // Heurística simples: edge base ajustada pelo TC e pelas regras da mesa
    private double estimatePlayerEdgeFromCount(double trueCount) {
        double edge = -0.5 + (trueCount * 0.5);

        if (rules.isDealerHitsSoft17()) {
            edge -= 0.2;
        }
        if (rules.isSurrenderAllowed()) {
            edge += 0.05;
        }
        if (rules.isDoubleAfterSplitAllowed()) {
            edge += 0.05;
        }
        if (rules.getNumberOfDecks() <= 2) {
            edge += 0.15;
        }

        return edge;
    }

    // Heurística simples para estimar W% da próxima mão, com limites 35%-50%
    private double estimateNextHandWinFromCount(double trueCount) {
        double winProbability = 42.0 + (trueCount * 0.3);

        if (rules.isDealerHitsSoft17()) {
            winProbability -= 0.4;
        }
        if (rules.getNumberOfDecks() <= 2) {
            winProbability += 0.3;
        }

        if (winProbability < 35.0) {
            winProbability = 35.0;
        }
        if (winProbability > 50.0) {
            winProbability = 50.0;
        }

        return winProbability;
    }

    private Hand parseCurrentPlayerHandOrNull() {
        return handParser.parseOptionalHand(currentPlayerHandInput);
    }

    private Card parseCurrentDealerCardOrNull() {
        return handParser.parseOptionalSingleCard(currentDealerCardInput);
    }

    public void incrementCount() {
        hiLoCounter.increment();
        updateApplicationState();
        savePersistedState();
    }

    public void decrementCount() {
        hiLoCounter.decrement();
        updateApplicationState();
        savePersistedState();
    }

    public void setDecksRemaining(double decksRemaining) {
        this.manualDecksRemaining = decksRemaining;
        updateApplicationState();
        savePersistedState();
    }

    public void setTotalDecks(int totalDecks) {
        int oldDecks = rules.getNumberOfDecks();
        rules.setNumberOfDecks(totalDecks);

        try {
            validateAccumulatedShoeOrThrow();

            if (manualDecksRemaining > totalDecks) {
                manualDecksRemaining = totalDecks;
            }

            syncUiControlsFromState();
            updateApplicationState();
            savePersistedState();

        } catch (Exception ex) {
            // Reverte se o novo número de decks tornar o shoe conhecido inválido
            rules.setNumberOfDecks(oldDecks);

            JOptionPane.showMessageDialog(
                    this,
                    ex.getMessage(),
                    "Número de decks inválido para o shoe atual",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public void setDealerHitsSoft17(boolean dealerHitsSoft17) {
        rules.setDealerHitsSoft17(dealerHitsSoft17);
        updateApplicationState();
        savePersistedState();
    }

    public void setDoubleAfterSplitAllowed(boolean allowed) {
        rules.setDoubleAfterSplitAllowed(allowed);
        updateApplicationState();
        savePersistedState();
    }

    public void setSurrenderAllowed(boolean allowed) {
        rules.setSurrenderAllowed(allowed);
        updateApplicationState();
        savePersistedState();
    }

    public void setCalculationMode(CalculationMode calculationMode) {
        this.calculationMode = calculationMode;
        updateApplicationState();
        savePersistedState();
    }

    public void confirmCurrentHand(String playerHandInput,
                                   String dealerCardInput) {
        try {
            this.currentPlayerHandInput = playerHandInput != null ? playerHandInput.trim() : "";
            this.currentDealerCardInput = dealerCardInput != null ? dealerCardInput.trim() : "";
            updateApplicationState();
            savePersistedState();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erro ao confirmar mão atual: " + ex.getMessage(),
                    "Erro",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    /*
     * Termina a mão atual: move as cartas da mão do jogador e a upcard
     * do dealer para accumulatedKnownCards (para efeitos de contagem
     * exata), valida o shoe resultante, e limpa os campos da mão atual
     * (incluindo o cash out, já que a oferta era específica desta mão).
     */
    public void endCurrentHand() {
        try {
            Hand currentPlayerHand = parseCurrentPlayerHandOrNull();
            Card currentDealerUpCard = parseCurrentDealerCardOrNull();

            List<Card> backup = new ArrayList<>(accumulatedKnownCards);

            if (currentPlayerHand != null) {
                accumulatedKnownCards.addAll(currentPlayerHand.getCards());
            }

            if (currentDealerUpCard != null) {
                accumulatedKnownCards.add(currentDealerUpCard);
            }

            try {
                validateAccumulatedShoeOrThrow();
            } catch (Exception validationEx) {
                accumulatedKnownCards.clear();
                accumulatedKnownCards.addAll(backup);

                JOptionPane.showMessageDialog(
                        this,
                        validationEx.getMessage(),
                        "Shoe inválido",
                        JOptionPane.ERROR_MESSAGE
                );
                return;
            }

            this.currentPlayerHandInput = "";
            this.currentDealerCardInput = "";
            this.currentCashOutInput = "";

            countPanel.clearCurrentHandInputs();
            updateApplicationState();
            savePersistedState();

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erro ao terminar mão atual: " + ex.getMessage(),
                    "Erro",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public void addExposedCards(String exposedCardsInput) {
        try {
            List<Card> newCards = handParser.parseCardList(exposedCardsInput);

            List<Card> backup = new ArrayList<>(accumulatedKnownCards);
            accumulatedKnownCards.addAll(newCards);

            try {
                validateAccumulatedShoeOrThrow();
            } catch (Exception validationEx) {
                accumulatedKnownCards.clear();
                accumulatedKnownCards.addAll(backup);

                JOptionPane.showMessageDialog(
                        this,
                        validationEx.getMessage(),
                        "Shoe inválido",
                        JOptionPane.ERROR_MESSAGE
                );
                return;
            }

            updateApplicationState();
            savePersistedState();

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erro ao adicionar exposed cards: " + ex.getMessage(),
                    "Erro",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public void applySessionConfig(double initialBankroll,
                                   double minBet,
                                   double maxBet,
                                   double chipStep,
                                   double minEdgeToPlay,
                                   double maxBetPercentOfBankroll) {

        double currentProfit = sessionStats.getProfit();

        betSizingConfig.setInitialBankroll(initialBankroll);
        betSizingConfig.setMinBet(minBet);
        betSizingConfig.setMaxBet(maxBet);
        betSizingConfig.setChipStep(chipStep);
        betSizingConfig.setMinEdgeToPlay(minEdgeToPlay);
        betSizingConfig.setMaxBetPercentOfBankroll(maxBetPercentOfBankroll);

        sessionStats.applyNewInitialBankrollKeepingProfit(initialBankroll);
        betSizingConfig.setCurrentBankroll(sessionStats.getCurrentBankroll());

        recalculateBetRecommendation();
        refreshBankrollPanel();
        savePersistedState();
    }

    public void startNewSetting(double initialBankroll,
                                double minBet,
                                double maxBet,
                                double chipStep,
                                double minEdgeToPlay,
                                double maxBetPercentOfBankroll) {

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Isto vai resetar banca, lucro e estatísticas da sessão.\nQueres continuar?",
                "New Setting",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        betSizingConfig.setInitialBankroll(initialBankroll);
        betSizingConfig.setCurrentBankroll(initialBankroll);
        betSizingConfig.setMinBet(minBet);
        betSizingConfig.setMaxBet(maxBet);
        betSizingConfig.setChipStep(chipStep);
        betSizingConfig.setMinEdgeToPlay(minEdgeToPlay);
        betSizingConfig.setMaxBetPercentOfBankroll(maxBetPercentOfBankroll);

        sessionStats.reset(initialBankroll);

        resetShoeOnlyInternal();

        recalculateBetRecommendation();
        refreshBankrollPanel();
        savePersistedState();
    }

    public void registerSingleSettlement(WagerResultType type) {
        if (!ensureActiveBet()) {
            return;
        }

        SessionSettlement settlement = settlementFactory.single(
                lastBetDecision.getRecommendedBet(),
                type
        );

        sessionStats.registerSettlement(
                lastBetDecision.getPlayerEdgePercent(),
                lastBetDecision.getRecommendedBet(),
                settlement
        );

        betSizingConfig.setCurrentBankroll(sessionStats.getCurrentBankroll());
        recalculateBetRecommendation();
        refreshBankrollPanel();
        savePersistedState();
    }

    public void registerSplitSettlement(WagerResultType first,
                                        WagerResultType second) {
        if (!ensureActiveBet()) {
            return;
        }

        SessionSettlement settlement = settlementFactory.split(
                lastBetDecision.getRecommendedBet(),
                first,
                second
        );

        sessionStats.registerSettlement(
                lastBetDecision.getPlayerEdgePercent(),
                lastBetDecision.getRecommendedBet(),
                settlement
        );

        betSizingConfig.setCurrentBankroll(sessionStats.getCurrentBankroll());
        recalculateBetRecommendation();
        refreshBankrollPanel();
        savePersistedState();
    }

    private boolean ensureActiveBet() {
        if (lastBetDecision == null || !lastBetDecision.shouldPlay()) {
            JOptionPane.showMessageDialog(
                    this,
                    "Não existe aposta ativa recomendada para registar.",
                    "Aviso",
                    JOptionPane.WARNING_MESSAGE
            );
            return false;
        }
        return true;
    }

    public BetSizingConfig getBetSizingConfig() {
        return betSizingConfig;
    }

    public SessionStats getSessionStats() {
        return sessionStats;
    }

    public BetDecision getLastBetDecision() {
        return lastBetDecision;
    }

    public double getLatestDisplayedPlayerEdgePercent() {
        return latestDisplayedPlayerEdgePercent;
    }

    private void refreshBankrollPanel() {
        countPanel.updateBankrollInfo(
                betSizingConfig,
                sessionStats,
                lastBetDecision,
                latestDisplayedPlayerEdgePercent
        );
    }

    public void resetShoeOnly() {
        resetShoeOnlyInternal();
        recalculateBetRecommendation();
        updateApplicationState();
        refreshBankrollPanel();
        savePersistedState();
    }

    /*
     * Reset "leve": limpa contagem, mão atual, cartas conhecidas e
     * avaliação de cash out, mas mantém banca/estatísticas de sessão
     * (usado tanto pelo botão Reset como no início de "New Setting").
     */
    private void resetShoeOnlyInternal() {
        hiLoCounter.reset();
        manualDecksRemaining = rules.getNumberOfDecks();
        currentPlayerHandInput = "";
        currentDealerCardInput = "";
        currentCashOutInput = "";
        accumulatedKnownCards.clear();

        countPanel.clearCurrentHandInputs();
        countPanel.clearObservedCardsInput();
        countPanel.syncTopControls(
                calculationMode,
                rules.getNumberOfDecks(),
                manualDecksRemaining,
                rules.isDealerHitsSoft17(),
                rules.isSurrenderAllowed(),
                rules.isDoubleAfterSplitAllowed()
        );
        countPanel.clearNextHandOutlook();
        countPanel.clearKnownExactState();
        countPanel.clearAnalysis("Confirma a mão atual e a carta do dealer para analisar a jogada.");
        countPanel.clearCashOutEvaluation();
    }

    private void syncUiControlsFromState() {
        countPanel.syncTopControls(
                calculationMode,
                rules.getNumberOfDecks(),
                manualDecksRemaining,
                rules.isDealerHitsSoft17(),
                rules.isSurrenderAllowed(),
                rules.isDoubleAfterSplitAllowed()
        );
        countPanel.syncCurrentHandInputs(currentPlayerHandInput, currentDealerCardInput);
        countPanel.syncCashOutEnabled(cashOutEnabled);
        refreshBankrollPanel();
    }

    /*
     * Persiste o estado da aplicação em disco (AppStateRepository).
     * Nota: cashOutEnabled e currentCashOutInput NÃO são persistidos —
     * o cash out volta sempre desligado ao reabrir o programa, já que
     * é uma característica do casino onde se está a jogar naquele momento.
     */
    private void savePersistedState() {
        try {
            AppState state = new AppState();
            state.setCalculationMode(calculationMode.name());
            state.setRunningCount(hiLoCounter.getRunningCount());
            state.setManualDecksRemaining(manualDecksRemaining);

            state.setTotalDecks(rules.getNumberOfDecks());
            state.setDealerHitsSoft17(rules.isDealerHitsSoft17());
            state.setSurrenderAllowed(rules.isSurrenderAllowed());
            state.setDoubleAfterSplitAllowed(rules.isDoubleAfterSplitAllowed());

            state.setCurrentPlayerHandInput(currentPlayerHandInput);
            state.setCurrentDealerCardInput(currentDealerCardInput);

            state.setConfigInitialBankroll(betSizingConfig.getInitialBankroll());
            state.setConfigCurrentBankroll(betSizingConfig.getCurrentBankroll());
            state.setConfigMinBet(betSizingConfig.getMinBet());
            state.setConfigMaxBet(betSizingConfig.getMaxBet());
            state.setConfigChipStep(betSizingConfig.getChipStep());
            state.setConfigMinEdgeToPlay(betSizingConfig.getMinEdgeToPlay());
            state.setConfigMaxBetPercentOfBankroll(betSizingConfig.getMaxBetPercentOfBankroll());

            state.setStatsInitialBankroll(sessionStats.getInitialBankroll());
            state.setStatsCurrentBankroll(sessionStats.getCurrentBankroll());
            state.setRoundsResolved(sessionStats.getRoundsResolved());
            state.setHandsResolved(sessionStats.getHandsResolved());
            state.setWins(sessionStats.getWins());
            state.setLosses(sessionStats.getLosses());
            state.setPushes(sessionStats.getPushes());
            state.setBlackjacks(sessionStats.getBlackjacks());
            state.setDoubleWins(sessionStats.getDoubleWins());
            state.setDoubleLosses(sessionStats.getDoubleLosses());
            state.setDoublePushes(sessionStats.getDoublePushes());
            state.setSplitRounds(sessionStats.getSplitRounds());

            appStateRepository.save(state);
        } catch (Exception ignored) {
            // Falha ao gravar não deve bloquear a app — apenas não persiste desta vez
        }
    }

    private void loadPersistedState() {
        AppState state = appStateRepository.load();
        if (state == null) {
            return;
        }

        try {
            if (state.getCalculationMode() != null && !state.getCalculationMode().isBlank()) {
                calculationMode = CalculationMode.valueOf(state.getCalculationMode());
            }

            rules.setNumberOfDecks(Math.max(1, state.getTotalDecks() > 0 ? state.getTotalDecks() : rules.getNumberOfDecks()));
            rules.setDealerHitsSoft17(state.isDealerHitsSoft17());
            rules.setSurrenderAllowed(state.isSurrenderAllowed());
            rules.setDoubleAfterSplitAllowed(state.isDoubleAfterSplitAllowed());

            manualDecksRemaining = state.getManualDecksRemaining() > 0.0
                    ? state.getManualDecksRemaining()
                    : rules.getNumberOfDecks();

            currentPlayerHandInput = safeString(state.getCurrentPlayerHandInput());
            currentDealerCardInput = safeString(state.getCurrentDealerCardInput());

            betSizingConfig.setInitialBankroll(defaultIfZero(state.getConfigInitialBankroll(), betSizingConfig.getInitialBankroll()));
            betSizingConfig.setCurrentBankroll(defaultIfZero(state.getConfigCurrentBankroll(), betSizingConfig.getCurrentBankroll()));
            betSizingConfig.setMinBet(defaultIfZero(state.getConfigMinBet(), betSizingConfig.getMinBet()));
            betSizingConfig.setMaxBet(defaultIfZero(state.getConfigMaxBet(), betSizingConfig.getMaxBet()));
            betSizingConfig.setChipStep(defaultIfZero(state.getConfigChipStep(), betSizingConfig.getChipStep()));
            betSizingConfig.setMinEdgeToPlay(defaultIfZero(state.getConfigMinEdgeToPlay(), betSizingConfig.getMinEdgeToPlay()));
            betSizingConfig.setMaxBetPercentOfBankroll(
                    defaultIfZero(state.getConfigMaxBetPercentOfBankroll(), betSizingConfig.getMaxBetPercentOfBankroll())
            );

            sessionStats.restoreState(
                    defaultIfZero(state.getStatsInitialBankroll(), betSizingConfig.getInitialBankroll()),
                    defaultIfZero(state.getStatsCurrentBankroll(), betSizingConfig.getCurrentBankroll()),
                    state.getRoundsResolved(),
                    state.getHandsResolved(),
                    state.getWins(),
                    state.getLosses(),
                    state.getPushes(),
                    state.getBlackjacks(),
                    state.getDoubleWins(),
                    state.getDoubleLosses(),
                    state.getDoublePushes(),
                    state.getSplitRounds()
            );

            restoreRunningCount(state.getRunningCount());
            betSizingConfig.setCurrentBankroll(sessionStats.getCurrentBankroll());

        } catch (Exception ex) {
            // Estado gravado corrompido ou incompatível: começa do zero em vez de crashar
            hiLoCounter.reset();
            manualDecksRemaining = rules.getNumberOfDecks();
            currentPlayerHandInput = "";
            currentDealerCardInput = "";
            sessionStats.reset(betSizingConfig.getInitialBankroll());
            betSizingConfig.setCurrentBankroll(sessionStats.getCurrentBankroll());
        }
    }

    // O HiLoCounter só sabe incrementar/decrementar, por isso reconstrói-se
    // a contagem gravada repetindo esses passos
    private void restoreRunningCount(int runningCount) {
        hiLoCounter.reset();

        if (runningCount > 0) {
            for (int i = 0; i < runningCount; i++) {
                hiLoCounter.increment();
            }
        } else if (runningCount < 0) {
            for (int i = 0; i < Math.abs(runningCount); i++) {
                hiLoCounter.decrement();
            }
        }
    }

    private double defaultIfZero(double value, double fallback) {
        return Math.abs(value) < 0.0000001 ? fallback : value;
    }

    private String safeString(String value) {
        return value == null ? "" : value;
    }
}