package ui;

import model.Action;
import model.ActionOutcome;
import model.BetDecision;
import model.BetSizingConfig;
import model.CalculationMode;
import model.Card;
import model.DoubleRule;
import model.Hand;
import model.HandAnalysisResult;
import model.HoleCardRule;
import model.RoundOutlook;
import model.Rules;
import model.Shoe;
import model.SessionSettlement;
import model.SessionStats;
import model.ShoeValidationResult;
import model.WagerResultType;
import persistence.AppState;
import persistence.AppStateRepository;
import strategy.BankrollManager;
import strategy.BasicStrategyEngine;
import strategy.CardCountingUtils;
import strategy.DeviationEngine;
import strategy.ExactBlackjackEngine;
import strategy.HandParser;
import strategy.HiLoCounter;
import strategy.PlayerEdgeCalculator;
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
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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
    private final PlayerEdgeCalculator playerEdgeCalculator;
    private final BasicStrategyEngine basicStrategyEngine;
    private final DeviationEngine deviationEngine;

    /*
     * Os cálculos pesados (EV da mão, vantagem do jogador) correm nesta thread,
     * para não bloquear a janela. Só o resultado do pedido mais recente é mostrado.
     */
    private final ExecutorService calculationExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "blackjack-calculations");
        thread.setDaemon(true);
        return thread;
    });
    private volatile long calculationGeneration = 0;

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
        playerEdgeCalculator = new PlayerEdgeCalculator();
        basicStrategyEngine = new BasicStrategyEngine();
        deviationEngine = new DeviationEngine();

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
     *
     * A parte rápida (contagem, TC) é feita já; a parte pesada (vantagem do
     * jogador e EV da mão) corre na thread de cálculo e volta à UI no fim.
     */
    private void updateApplicationState() {
        final CalculationInput input;

        try {
            validateAccumulatedShoeOrThrow();

            Hand currentPlayerHand = parseCurrentPlayerHandOrNull();
            Card currentDealerUpCard = parseCurrentDealerCardOrNull();

            int runningCount;
            double trueCount;
            double decksRemaining;

            if (calculationMode == CalculationMode.EXACT_COMPOSITION) {
                runningCount = CardCountingUtils.countCards(accumulatedKnownCards);
                int remainingCards = Math.max(0, rules.getNumberOfDecks() * 52 - accumulatedKnownCards.size());
                decksRemaining = remainingCards / 52.0;
                trueCount = CardCountingUtils.calculateTrueCount(runningCount, decksRemaining);
                countPanel.updateCountLabels(runningCount, trueCount, null, null, null, null);
                countPanel.updateKnownExactState(null, trueCount, decksRemaining);
            } else {
                runningCount = hiLoCounter.getRunningCount();
                decksRemaining = manualDecksRemaining;
                trueCount = trueCountCalculator.calculate(runningCount, decksRemaining);
                countPanel.updateCountLabels(runningCount, trueCount, null, null, null, null);
                countPanel.clearKnownExactState();
            }

            input = new CalculationInput(
                    ++calculationGeneration,
                    calculationMode,
                    rules.copy(),
                    new ArrayList<>(accumulatedKnownCards),
                    runningCount,
                    trueCount,
                    decksRemaining,
                    currentPlayerHand,
                    currentDealerUpCard
            );

        } catch (Exception ex) {
            calculationGeneration++;
            countPanel.showAnalysisError(ex.getMessage());
            return;
        }

        countPanel.showCalculating();

        calculationExecutor.submit(() -> {
            if (input.generation() != currentGeneration()) {
                return; // já há um pedido mais recente
            }

            CalculationOutput output;
            try {
                output = calculate(input);
            } catch (Exception ex) {
                output = new CalculationOutput(null, null, ex.getMessage() == null ? ex.toString() : ex.getMessage());
            }

            CalculationOutput finalOutput = output;
            SwingUtilities.invokeLater(() -> applyCalculation(input, finalOutput));
        });
    }

    private long currentGeneration() {
        return calculationGeneration;
    }

    private record CalculationInput(long generation,
                                    CalculationMode mode,
                                    Rules rules,
                                    List<Card> knownCards,
                                    int runningCount,
                                    double trueCount,
                                    double decksRemaining,
                                    Hand playerHand,
                                    Card dealerUpCard) {
    }

    private record CalculationOutput(RoundOutlook outlook,
                                     HandAnalysisResult analysis,
                                     String error) {
    }

    /*
     * Corre fora da thread da UI: não pode tocar em componentes Swing.
     */
    private CalculationOutput calculate(CalculationInput input) {
        boolean exact = input.mode() == CalculationMode.EXACT_COMPOSITION;

        // Vantagem para a próxima ronda: sapato sem as cartas da mão atual
        Shoe nextRoundShoe = exact
                ? shoeFactory.buildExactShoeFromExposedOnly(input.rules(), input.knownCards())
                : shoeFactory.buildCountBalancedApproxShoe(input.rules(), input.decksRemaining(), input.runningCount());
        RoundOutlook outlook = playerEdgeCalculator.compute(nextRoundShoe, input.rules());

        if (input.playerHand() == null || input.dealerUpCard() == null) {
            return new CalculationOutput(outlook, null, null);
        }

        Shoe handShoe = exact
                ? shoeFactory.buildExactShoe(input.rules(), input.playerHand(), input.dealerUpCard(), input.knownCards())
                : shoeFactory.buildCountBalancedApproxShoe(
                        input.rules(),
                        input.decksRemaining(),
                        input.runningCount(),
                        input.playerHand(),
                        input.dealerUpCard(),
                        null
                );

        HandAnalysisResult result = exactBlackjackEngine.analyze(
                input.playerHand(),
                input.dealerUpCard(),
                handShoe,
                input.rules(),
                exact ? "Exato (cartas conhecidas)" : "Exato sobre sapato estimado pela contagem"
        );

        int upRank = input.dealerUpCard().getRank();
        Action base = basicStrategyEngine.recommend(input.playerHand(), upRank, input.rules());
        DeviationEngine.Recommendation chart = deviationEngine.apply(
                input.playerHand(), upRank, base, input.trueCount(), input.rules());

        String chartText = String.format(Locale.US, "%s (TC %+.1f, %s)",
                chart.action(), input.trueCount(), chart.reason());
        if (upRank == 1) {
            chartText += deviationEngine.shouldTakeInsurance(input.trueCount())
                    ? " · seguro: SIM (TC >= +3)"
                    : " · seguro: não";
        }
        result.setChart(chart.action(), chartText);

        return new CalculationOutput(outlook, result, null);
    }

    private void applyCalculation(CalculationInput input, CalculationOutput output) {
        if (input.generation() != calculationGeneration) {
            return;
        }

        if (output.error() != null) {
            countPanel.showAnalysisError(output.error());
            return;
        }

        RoundOutlook outlook = output.outlook();
        latestDisplayedPlayerEdgePercent = outlook.getPlayerEdgePercent();

        if (input.mode() == CalculationMode.EXACT_COMPOSITION) {
            countPanel.updateCountLabels(input.runningCount(), input.trueCount(), null, null, null, null);
            countPanel.updateKnownExactState(outlook.getPlayerEdgePercent(), input.trueCount(), input.decksRemaining());
        } else {
            countPanel.updateCountLabels(
                    input.runningCount(),
                    input.trueCount(),
                    outlook.getPlayerEdgePercent(),
                    outlook.getWinProbability(),
                    outlook.getPushProbability(),
                    outlook.getLoseProbability()
            );
        }
        countPanel.updateNextHandOutlook(
                outlook.getWinProbability(),
                outlook.getPushProbability(),
                outlook.getLoseProbability()
        );

        if (output.analysis() == null) {
            countPanel.clearAnalysis("Confirma a mão atual e a carta do dealer para analisar a jogada.");
            countPanel.clearCashOutEvaluation();
        } else {
            countPanel.updateAnalysis(output.analysis());
            // Cash out é reavaliado sempre que a análise da mão é recalculada
            evaluateCashOutOffer(output.analysis());
        }

        recalculateBetRecommendation();
        refreshBankrollPanel();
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

    public void setSurrenderVsAceAllowed(boolean allowed) {
        rules.setSurrenderVsAceAllowed(allowed);
        updateApplicationState();
        savePersistedState();
    }

    public void setBlackjackPayout(double payout) {
        rules.setBlackjackPayout(payout);
        updateApplicationState();
        savePersistedState();
    }

    public void setHoleCardRule(HoleCardRule holeCardRule) {
        rules.setHoleCardRule(holeCardRule);
        updateApplicationState();
        savePersistedState();
    }

    public void setDoubleRule(DoubleRule doubleRule) {
        rules.setDoubleRule(doubleRule);
        updateApplicationState();
        savePersistedState();
    }

    public void setMaxSplitHands(int maxSplitHands) {
        rules.setMaxSplitHands(maxSplitHands);
        updateApplicationState();
        savePersistedState();
    }

    public void setResplitAcesAllowed(boolean allowed) {
        rules.setResplitAcesAllowed(allowed);
        updateApplicationState();
        savePersistedState();
    }

    public void setHitSplitAcesAllowed(boolean allowed) {
        rules.setHitSplitAcesAllowed(allowed);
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
                type,
                rules.getBlackjackPayout()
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
        countPanel.syncTopControls(calculationMode, manualDecksRemaining, rules);
        countPanel.clearNextHandOutlook();
        countPanel.clearKnownExactState();
        countPanel.clearAnalysis("Confirma a mão atual e a carta do dealer para analisar a jogada.");
        countPanel.clearCashOutEvaluation();
    }

    private void syncUiControlsFromState() {
        countPanel.syncTopControls(calculationMode, manualDecksRemaining, rules);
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
            state.setHoleCardRule(rules.getHoleCardRule().name());
            state.setBlackjackPayout(rules.getBlackjackPayout());
            state.setDoubleRule(rules.getDoubleRule().name());
            state.setMaxSplitHands(rules.getMaxSplitHands());
            state.setResplitAcesAllowed(rules.isResplitAcesAllowed());
            state.setHitSplitAcesAllowed(rules.isHitSplitAcesAllowed());
            state.setSurrenderVsAceAllowed(rules.isSurrenderVsAceAllowed());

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
            rules.setHoleCardRule(parseEnum(HoleCardRule.class, state.getHoleCardRule(), HoleCardRule.PEEK));
            rules.setBlackjackPayout(state.getBlackjackPayout() > 0 ? state.getBlackjackPayout() : 1.5);
            rules.setDoubleRule(parseEnum(DoubleRule.class, state.getDoubleRule(), DoubleRule.ANY_TWO));
            rules.setMaxSplitHands(state.getMaxSplitHands());
            rules.setResplitAcesAllowed(state.isResplitAcesAllowed());
            rules.setHitSplitAcesAllowed(state.isHitSplitAcesAllowed());
            rules.setSurrenderVsAceAllowed(state.isSurrenderVsAceAllowed());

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

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String value, E fallback) {
        try {
            return value == null || value.isBlank() ? fallback : Enum.valueOf(type, value);
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    private double defaultIfZero(double value, double fallback) {
        return Math.abs(value) < 0.0000001 ? fallback : value;
    }

    private String safeString(String value) {
        return value == null ? "" : value;
    }
}