package ui;

import model.Action;
import model.ActionOutcome;
import model.BetCheck;
import model.BetComparison;
import model.BetDecision;
import model.BetSizingConfig;
import model.BettingMethod;
import model.BettingPlan;
import model.CalculationMode;
import model.CasinoProfile;
import model.Card;
import model.DoubleRule;
import model.Hand;
import model.HandAnalysisResult;
import model.HandLogEntry;
import model.HoleCardRule;
import model.RoundOutlook;
import model.InsuranceOffer;
import model.Rules;
import model.Shoe;
import model.SessionSettlement;
import model.SessionStats;
import model.ShoeValidationResult;
import model.WagerResultType;
import persistence.AppState;
import persistence.AppStateRepository;
import persistence.BankArchiveRepository;
import persistence.CasinoProfileRepository;
import strategy.BankrollManager;
import strategy.BasicStrategyEngine;
import strategy.BettingAdvisor;
import strategy.CardCountingUtils;
import strategy.DeviationEngine;
import strategy.EdgeModel;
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
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.DoubleFunction;

/*
 * Classe central da aplicação (controller).
 *
 * Guarda todo o estado (regras, contagem, mão atual, sessão, cash out)
 * e orquestra: parsing de input -> cálculo via engines -> atualização da UI.
 *
 * O CountPanel nunca fala diretamente com as engines; passa sempre
 * por aqui.
 */
public class MainFrame extends JFrame implements RulesPanel.Listener {

    private final HiLoCounter hiLoCounter;
    private final TrueCountCalculator trueCountCalculator;
    private final Rules rules;

    private final CountPanel countPanel;
    private final RulesPanel rulesPanel;

    // Dois ecrãs: regras (primeiro ao abrir) e mesa de jogo
    private static final String SCREEN_RULES = "rules";
    private static final String SCREEN_GAME = "game";
    private final CardLayout screens = new CardLayout();
    private final JPanel screenContainer = new JPanel(screens);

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
    private final CasinoProfileRepository profileRepository;
    private final BankArchiveRepository bankArchiveRepository = new BankArchiveRepository();

    // Perfil de casino em uso ("" = nenhum)
    private String activeProfileId = "";

    private BetSizingConfig betSizingConfig;
    private SessionStats sessionStats;
    private BetDecision lastBetDecision;
    private BetComparison betComparison = new BetComparison();

    // Jogadas registadas na banca atual
    private final List<HandLogEntry> handLog = new ArrayList<>();

    /*
     * Indicação (apostar ou esperar) que conta para a mão em curso.
     * Fica fixa quando o utilizador diz se apostou ou analisa a mão, porque
     * a contagem muda com as cartas dessa mesma mão e a aposta é feita antes.
     * null = ainda não há mão em curso, vale a indicação atual.
     */
    private BetDecision handIndication;
    private boolean fixIndicationWhenReady = false;
    private boolean handEnded = false;

    /*
     * Seguro proposto na mão em curso (null = não há). Acompanha as cartas que
     * vão sendo escritas até o utilizador mexer no seguro, pedir carta ou
     * terminar a mão. Depois de registado o resultado não volta a ser proposto.
     */
    private InsuranceOffer handInsurance;
    private boolean insuranceFixed = false;
    private boolean handSettled = false;
    private long appliedGeneration = -1;

    private HandAnalysisResult lastAnalysis;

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
        profileRepository = new CasinoProfileRepository();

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
        rulesPanel = new RulesPanel(this, profileRepository);

        screenContainer.add(rulesPanel, SCREEN_RULES);
        screenContainer.add(countPanel, SCREEN_GAME);

        setLayout(new BorderLayout());
        add(screenContainer, BorderLayout.CENTER);
        getContentPane().setBackground(Theme.BACKGROUND);

        setSize(1360, 900);
        setMinimumSize(new Dimension(1100, 700));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        loadPersistedState();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                savePersistedState();
            }
        });

        // Grava também se a app for terminada de outra forma (ex.: Ctrl+C, shutdown)
        Runtime.getRuntime().addShutdownHook(new Thread(this::savePersistedState, "save-on-exit"));

        syncUiControlsFromState();
        updateApplicationState();
        refreshBankrollPanel();

        // Primeiro ecrã: regras e banca (preenchidas com o que ficou guardado)
        rulesPanel.load(rules, betSizingConfig, cashOutEnabled, calculationMode, activeProfileOrNull(), true);
        showScreen(SCREEN_RULES);

        setVisible(true);
    }

    // ---------------------------------------------------------------------
    // Ecrã de regras
    // ---------------------------------------------------------------------

    /*
     * Botão "Rules" no ecrã de jogo.
     */
    public void openRulesScreen() {
        rulesPanel.load(rules, betSizingConfig, cashOutEnabled, calculationMode, activeProfileOrNull(), false);
        showScreen(SCREEN_RULES);
    }

    /*
     * O perfil em uso, desde que as regras da mesa ainda sejam as dele
     * (pode ter sido apagado ou alterado no ecrã de regras sem confirmar).
     */
    private CasinoProfile activeProfileOrNull() {
        CasinoProfile profile = profileRepository.findById(activeProfileId);
        if (profile == null || !profile.hasSettings(rules, betSizingConfig.getMinBet(),
                betSizingConfig.getMaxBet(), betSizingConfig.getChipStep(), cashOutEnabled)) {
            return null;
        }
        return profile;
    }

    private void refreshRulesSummary() {
        CasinoProfile profile = activeProfileOrNull();
        countPanel.updateRulesSummary(rules, profile == null ? null : profile.name());
    }

    @Override
    public void onRulesCancelled() {
        refreshRulesSummary();
        showScreen(SCREEN_GAME);
    }

    /*
     * O utilizador confirmou o ecrã de regras: aplica regras + banca,
     * grava em disco e mostra a mesa.
     */
    @Override
    public void onRulesConfirmed(RulesPanel.Setup setup) {
        Rules previous = rules.copy();
        int oldDecks = rules.getNumberOfDecks();

        copyRules(setup.rules(), rules);

        try {
            validateAccumulatedShoeOrThrow();
        } catch (Exception ex) {
            copyRules(previous, rules);
            rulesPanel.showError("Com " + setup.rules().getNumberOfDecks()
                    + " baralhos as cartas já vistas são impossíveis (" + ex.getMessage()
                    + "). Baralha primeiro ou escolhe mais baralhos.");
            return;
        }

        if (setup.profile() != null) {
            try {
                profileRepository.save(setup.profile());
            } catch (IOException ex) {
                copyRules(previous, rules);
                rulesPanel.showError("Não foi possível gravar o perfil: " + ex.getMessage());
                return;
            }
        }
        // Só depois de as regras estarem validadas; cancelar deixa a mesa como estava
        if (setup.newSession() && hasRegisteredHands() && !askWhatToDoWithCurrentBank()) {
            copyRules(previous, rules);
            return;
        }

        activeProfileId = setup.profile() == null ? "" : setup.profile().id();
        calculationMode = setup.calculationMode();

        if (rules.getNumberOfDecks() != oldDecks) {
            boolean freshShoe = hiLoCounter.getRunningCount() == 0 && accumulatedKnownCards.isEmpty();
            if (freshShoe || manualDecksRemaining > rules.getNumberOfDecks()) {
                manualDecksRemaining = rules.getNumberOfDecks();
            }
        }

        betSizingConfig.setInitialBankroll(setup.initialBankroll());
        betSizingConfig.setMinBet(setup.minBet());
        betSizingConfig.setMaxBet(setup.maxBet());
        betSizingConfig.setChipStep(setup.chipStep());
        betSizingConfig.setPlan(setup.bettingPlan());
        if (setup.newSession()) {
            resetSession();
        } else if (Math.abs(sessionStats.getInitialBankroll() - setup.initialBankroll()) > 1e-9) {
            sessionStats.applyNewInitialBankrollKeepingProfit(setup.initialBankroll());
        }
        betSizingConfig.setCurrentBankroll(sessionStats.getCurrentBankroll());

        cashOutEnabled = setup.cashOutEnabled();
        if (!cashOutEnabled) {
            currentCashOutInput = "";
        }

        syncUiControlsFromState();
        updateApplicationState();
        refreshBankrollPanel();
        savePersistedState();

        showScreen(SCREEN_GAME);
    }

    private void showScreen(String name) {
        screens.show(screenContainer, name);
        screenContainer.revalidate();
        screenContainer.repaint();
    }

    private static void copyRules(Rules from, Rules to) {
        to.setNumberOfDecks(from.getNumberOfDecks());
        to.setDealerHitsSoft17(from.isDealerHitsSoft17());
        to.setDoubleAfterSplitAllowed(from.isDoubleAfterSplitAllowed());
        to.setSurrenderAllowed(from.isSurrenderAllowed());
        to.setSurrenderVsAceAllowed(from.isSurrenderVsAceAllowed());
        to.setBlackjackPayout(from.getBlackjackPayout());
        to.setHoleCardRule(from.getHoleCardRule());
        to.setDoubleRule(from.getDoubleRule());
        to.setMaxSplitHands(from.getMaxSplitHands());
        to.setResplitAcesAllowed(from.isResplitAcesAllowed());
        to.setHitSplitAcesAllowed(from.isHitSplitAcesAllowed());
        to.setInsuranceAllowed(from.isInsuranceAllowed());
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
        } else {
            countPanel.updateAnalysis(output.analysis());
        }
        lastAnalysis = output.analysis();
        updateHandInsurance(input);

        recalculateBetRecommendation();
        appliedGeneration = input.generation();
        if (fixIndicationWhenReady) {
            fixIndicationWhenReady = false;
            handIndication = lastBetDecision;
        }
        refreshBankrollPanel();

        // Depois de atualizar a aposta, porque a avaliação depende do valor em jogo
        evaluateCashOutOffer(lastAnalysis);
    }

    private void updateHandInsurance(CalculationInput input) {
        boolean dealerAce = input.dealerUpCard() != null && input.dealerUpCard().isAce();
        if (handSettled || !input.rules().isInsuranceAllowed()) {
            handInsurance = null;
        } else if (!handEnded && (!dealerAce || input.playerHand() == null)) {
            // Corrigiu a mão: afinal não há Ás
            handInsurance = null;
            insuranceFixed = false;
        } else if (!handEnded && !insuranceFixed && lastAnalysis != null && lastAnalysis.getInsurance() != null) {
            handInsurance = lastAnalysis.getInsurance();
        }
    }

    /*
     * O utilizador mudou o valor posto no seguro.
     */
    public void onInsuranceChanged() {
        insuranceFixed = true;
        countPanel.updateInsurance(handInsurance, rules.getBlackjackPayout());
    }

    /*
     * Avalia se compensa aceitar a oferta de cash out do casino.
     *
     * Lógica:
     * - só corre se cashOutEnabled estiver ativo (checkbox na UI)
     * - a aposta em jogo é o valor indicado em "Apostei";
     *   sem aposta não há nada para avaliar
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

        Double currentStake = parseStakeOrNull(countPanel.getStakeText());
        if (currentStake == null || currentStake == 0) {
            countPanel.clearCashOutEvaluation();
            return;
        }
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
        return parseAmountOrNull(currentCashOutInput);
    }

    /*
     * Valor apostado numa mão: vazio ou 0 = não apostou; null = inválido.
     */
    static Double parseStakeOrNull(String text) {
        if (text == null || text.isBlank()) {
            return 0.0;
        }
        Double value = parseAmountOrNull(text);
        return value == null || value < 0 ? null : value;
    }

    private static Double parseAmountOrNull(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }

        try {
            double value = Double.parseDouble(text.trim().replace(",", "."));
            return Double.isFinite(value) ? value : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /*
     * Fixa a indicação da mão em curso, se ainda não estiver fixa. Se houver
     * um cálculo a decorrer, espera pelo resultado dele.
     */
    private void fixHandIndication() {
        if (handIndication != null) {
            return;
        }
        if (appliedGeneration == calculationGeneration) {
            handIndication = lastBetDecision;
        } else {
            fixIndicationWhenReady = true;
        }
    }

    private void clearHandIndication() {
        handIndication = null;
        fixIndicationWhenReady = false;
        handEnded = false;
        handInsurance = null;
        insuranceFixed = false;
        countPanel.resetBetChoice();
    }

    /*
     * O utilizador mudou o valor apostado.
     */
    public void onBetChoiceChanged() {
        fixHandIndication();
        refreshBankrollPanel();
        evaluateCashOutOffer(lastAnalysis);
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
            handSettled = false;
            updateApplicationState();
            if (!currentPlayerHandInput.isEmpty()) {
                if (handEnded) {
                    // A mão anterior terminou sem resultado registado: esta é outra
                    clearHandIndication();
                }
                fixHandIndication();
            }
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
            // A indicação mantém-se até o resultado ser registado
            this.handEnded = handIndication != null || fixIndicationWhenReady || handInsurance != null;
            this.handSettled = false;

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

            countPanel.clearObservedCardsInput();
            updateApplicationState();
            savePersistedState();

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erro ao adicionar cartas vistas: " + ex.getMessage(),
                    "Erro",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    /*
     * "Nova banca": pergunta o que fazer à atual (guardar no histórico ou
     * apagar) e com quanto começa a nova. As regras e o sapato mantêm-se.
     */
    public void startNewBank() {
        Double amount = askNewBankAmount();
        if (amount == null || (hasRegisteredHands() && !askWhatToDoWithCurrentBank())) {
            return;
        }

        // Quem segue os valores sugeridos passa a seguir os da banca nova
        BettingPlan plan = betSizingConfig.getPlan();
        boolean followsSuggested = plan.sameAs(bettingAdvisor().suggest(plan.method()));
        betSizingConfig.setInitialBankroll(amount);
        if (followsSuggested) {
            betSizingConfig.setPlan(bettingAdvisor().suggest(plan.method()));
        }
        resetSession();
        rulesPanel.showBankroll(betSizingConfig);

        recalculateBetRecommendation();
        refreshBankrollPanel();
        savePersistedState();
    }

    /*
     * Menu do método de aposta, aberto a partir da mesa.
     */
    public void openBettingMethod() {
        BettingMethodDialog dialog = new BettingMethodDialog(this, betSizingConfig.getInitialBankroll(),
                betSizingConfig.getTableLimits(), EdgeModel.of(rules), betSizingConfig.getPlan());
        dialog.setVisible(true);
        if (dialog.getResult() == null) {
            return;
        }
        betSizingConfig.setPlan(dialog.getResult());
        recalculateBetRecommendation();
        refreshBankrollPanel();
        savePersistedState();
    }

    private BettingAdvisor bettingAdvisor() {
        return new BettingAdvisor(EdgeModel.of(rules), betSizingConfig.getInitialBankroll(), betSizingConfig.getTableLimits());
    }

    public void openBankHistory() {
        new BankHistoryDialog(this, bankArchiveRepository, currentState(), this::startNewBank).setVisible(true);
    }

    @Override
    public void onHistoryRequested() {
        openBankHistory();
    }

    private boolean hasRegisteredHands() {
        return betComparison.getRounds() > 0 || sessionStats.getRoundsResolved() > 0;
    }

    private Double askNewBankAmount() {
        String value = String.format(Locale.US, "%.2f", betSizingConfig.getInitialBankroll());
        String message = "Com quanto começa a banca nova (€)?";
        while (true) {
            Object answer = JOptionPane.showInputDialog(this, message, "Nova banca",
                    JOptionPane.PLAIN_MESSAGE, null, null, value);
            if (answer == null) {
                return null;
            }
            value = answer.toString();
            Double amount = parseAmountOrNull(value);
            if (amount != null && amount > 0) {
                return amount;
            }
            message = "Escreve um valor maior que zero.\nCom quanto começa a banca nova (€)?";
        }
    }

    /*
     * Devolve true se a banca atual já pode ser substituída (foi guardada, ou o
     * utilizador escolheu apagá-la) e false se cancelou ou não deu para guardar.
     */
    private boolean askWhatToDoWithCurrentBank() {
        JTextField nameField = Theme.textField(
                "Banca até " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), 24);
        Object[] options = {"Guardar no histórico", "Apagar sem guardar", "Cancelar"};
        String question = String.format(Locale.US,
                "A banca atual tem %.2f € (lucro %+.2f €). Nome para a guardar:",
                sessionStats.getCurrentBankroll(), sessionStats.getProfit());
        String problem = null;

        while (true) {
            Object[] message = problem == null
                    ? new Object[]{question, nameField}
                    : new Object[]{problem, question, nameField};
            int answer = JOptionPane.showOptionDialog(this, message, "Nova banca",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);

            if (answer == 1) {
                int sure = JOptionPane.showConfirmDialog(this,
                        "Apagar as jogadas, o lucro e as estatísticas da banca atual? Não dá para desfazer.",
                        "Nova banca", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (sure == JOptionPane.YES_OPTION) {
                    return true;
                }
                continue;
            }
            if (answer != 0) {
                return false;
            }

            String name = nameField.getText().trim();
            if (name.isEmpty()) {
                problem = "O nome não pode ficar vazio.";
            } else if (bankArchiveRepository.isNameTaken(name, null)) {
                problem = "Já existe uma banca com esse nome.";
            } else {
                try {
                    bankArchiveRepository.archive(name, currentState());
                    return true;
                } catch (IOException ex) {
                    problem = "Não foi possível guardar: " + ex.getMessage();
                }
            }
        }
    }
    private void resetSession() {
        sessionStats.reset(betSizingConfig.getInitialBankroll());
        betSizingConfig.setCurrentBankroll(betSizingConfig.getInitialBankroll());
        betComparison.reset();
        handLog.clear();
        clearHandIndication();
    }

    public void registerSingleSettlement(WagerResultType type, String stakeText) {
        registerRound(
                bet -> settlementFactory.single(bet, type, rules.getBlackjackPayout()),
                resultLabel(type),
                List.of(type),
                stakeText);
    }

    public void registerSplitSettlement(WagerResultType first,
                                        WagerResultType second,
                                        String stakeText) {
        registerRound(
                bet -> settlementFactory.split(bet, first, second),
                "Split: " + resultLabel(first) + " / " + resultLabel(second),
                List.of(first, second),
                stakeText);
    }

    /*
     * Regista uma ronda, com ou sem aposta.
     *
     * - com aposta: conta na banca e nas estatísticas da sessão, pelo valor
     *   que o utilizador diz que apostou;
     * - sem aposta: a banca não muda;
     * - nos dois casos compara-se o valor com o que o método mandava para
     *   essa mão, para saber de que lado da banca conta (ver BetCheck);
     * - o seguro é julgado à parte: tomá-lo conta como jogar bem só se a app
     *   o recomendava.
     */
    private void registerRound(DoubleFunction<SessionSettlement> settlementForBet,
                               String result,
                               List<WagerResultType> results,
                               String stakeText) {
        if (appliedGeneration < 0) {
            showWarning("A app ainda está a calcular a indicação desta mão. Tenta outra vez dentro de momentos.");
            return;
        }

        Double typedStake = parseStakeOrNull(stakeText);
        if (typedStake == null) {
            showWarning("O valor apostado não é válido. Escreve um número, ou 0 se não apostaste.");
            return;
        }
        Double stake = typedStake > 0 ? typedStake : null;

        BetDecision indication = handIndication != null ? handIndication : lastBetDecision;
        double referenceBet = indication.shouldPlay()
                ? indication.getRecommendedBet()
                : betSizingConfig.getMinBet();

        InsuranceOffer offer = handInsurance;
        double insuranceStake = 0.0;
        if (offer != null) {
            Double typedInsurance = parseStakeOrNull(countPanel.getInsuranceText());
            if (typedInsurance == null) {
                showWarning("O valor do seguro não é válido. Escreve um número, ou 0 se não o tomaste.");
                return;
            }
            if (typedInsurance > InsuranceOffer.maxStake(typedStake) + 0.005) {
                showWarning(stake == null
                        ? "Não apostaste nesta mão, por isso não pode haver seguro. Põe 0 no seguro."
                        : "O seguro não pode passar de metade da aposta.");
                return;
            }
            insuranceStake = typedInsurance;
        }

        // Só interessa saber se o dealer tinha blackjack quando há um seguro a pagar, real ou de referência
        boolean referenceInsured = offer != null && offer.recommended() && indication.shouldPlay();
        boolean dealerBlackjack = false;
        if (insuranceStake > 0 || referenceInsured) {
            Boolean known = offer.dealerBlackjack(results);
            if (known == null) {
                int answer = JOptionPane.showConfirmDialog(this,
                        "O dealer tinha blackjack?\nÉ para saber se o seguro foi pago.",
                        "Seguro", JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
                if (answer != JOptionPane.YES_OPTION && answer != JOptionPane.NO_OPTION) {
                    return;
                }
                known = answer == JOptionPane.YES_OPTION;
            }
            dealerBlackjack = known;
        }

        SessionSettlement real = stake == null ? null : settlementForBet.apply(stake);
        SessionSettlement reference = settlementForBet.apply(referenceBet);
        if (referenceInsured) {
            reference = settlementFactory.withExtraProfit(reference,
                    settlementFactory.insuranceProfit(InsuranceOffer.maxStake(referenceBet), dealerBlackjack));
        }        BetCheck check = BetCheck.of(indication.shouldPlay(), referenceBet, typedStake);
        betComparison.register(check, indication.shouldPlay(), reference, real);
        if (real != null && offer != null) {
            Double insuranceProfit = insuranceStake > 0
                    ? (Double) settlementFactory.insuranceProfit(insuranceStake, dealerBlackjack) : null;
            betComparison.registerInsurance(offer.recommended(), insuranceProfit);
            if (insuranceProfit != null) {
                real = settlementFactory.withExtraProfit(real, insuranceProfit);
                result += String.format(Locale.US, " · seguro %+.2f € (%s)", insuranceProfit,
                        offer.recommended() ? "bem" : "mal");
            }
        }
        if (real != null) {
            sessionStats.registerSettlement(indication.getPlayerEdgePercent(), stake, real);
        }

        CasinoProfile profile = activeProfileOrNull();
        handLog.add(new HandLogEntry(
                LocalDateTime.now().withNano(0),
                indication.shouldPlay(),
                referenceBet,
                stake,
                result,
                real == null ? 0.0 : real.getNetProfit(),
                reference.getNetProfit(),
                sessionStats.getCurrentBankroll(),
                profile == null ? "" : profile.name()));

        clearHandIndication();
        handSettled = true;
        recalculateBetRecommendation();
        refreshBankrollPanel();
        savePersistedState();
    }

    private static String resultLabel(WagerResultType type) {
        return switch (type) {
            case WIN -> "Ganhei";
            case LOSS -> "Perdi";
            case PUSH -> "Push";
            case BLACKJACK -> "Blackjack";
            case DOUBLE_WIN -> "Dobrei e ganhei";
            case DOUBLE_LOSS -> "Dobrei e perdi";
            case DOUBLE_PUSH -> "Dobrei, push";
        };
    }

    private void showWarning(String message) {
        JOptionPane.showMessageDialog(this, message, "Aviso", JOptionPane.WARNING_MESSAGE);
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
                latestDisplayedPlayerEdgePercent,
                bettingAdvisor().warnings(betSizingConfig.getPlan())
        );
        countPanel.updateBetChoice(
                handIndication != null ? handIndication : lastBetDecision,
                handIndication != null
        );
        countPanel.updateInsurance(handInsurance, rules.getBlackjackPayout());
        countPanel.updateComparison(sessionStats, betComparison);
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
        handSettled = false;
        clearHandIndication();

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
        refreshRulesSummary();
        countPanel.syncCurrentHandInputs(currentPlayerHandInput, currentDealerCardInput);
        countPanel.syncCashOutEnabled(cashOutEnabled);
        refreshBankrollPanel();
    }

    /*
     * Persiste o estado da aplicação em disco (AppStateRepository):
     * regras, banca, estatísticas, contagem, cartas vistas e se o casino
     * tem cash out. É chamado a cada alteração e ao fechar a janela,
     * por isso o utilizador nunca perde a configuração.
     * A oferta de cash out em si não é guardada (é só daquela mão).
     */
    private void savePersistedState() {
        try {
            appStateRepository.save(currentState());
        } catch (Exception ignored) {
            // Falha ao gravar não deve bloquear a app — apenas não persiste desta vez
        }
    }

    private AppState currentState() {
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
        state.setInsuranceAllowed(rules.isInsuranceAllowed());

        state.setCurrentPlayerHandInput(currentPlayerHandInput);
        state.setCurrentDealerCardInput(currentDealerCardInput);
        state.setKnownCards(cardsToText(accumulatedKnownCards));
        state.setCashOutEnabled(cashOutEnabled);

        state.setConfigInitialBankroll(betSizingConfig.getInitialBankroll());
        state.setConfigCurrentBankroll(betSizingConfig.getCurrentBankroll());
        state.setConfigMinBet(betSizingConfig.getMinBet());
        state.setConfigMaxBet(betSizingConfig.getMaxBet());
        state.setConfigChipStep(betSizingConfig.getChipStep());
        state.setConfigMinEdgeToPlay(betSizingConfig.getMinEdgeToPlay());
        state.setConfigMaxBetPercentOfBankroll(betSizingConfig.getMaxBetPercentOfBankroll());
        BettingPlan plan = betSizingConfig.getPlan();
        state.setConfigBettingMethod(plan.method().name());
        state.setConfigOwnMinBet(plan.minBet());
        state.setConfigOwnMaxBet(plan.maxBet());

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
        state.setBetComparison(betComparison);
        state.setActiveProfileId(activeProfileId);
        state.setHandLog(handLog);

        return state;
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
            rules.setInsuranceAllowed(state.isInsuranceAllowed());

            manualDecksRemaining = state.getManualDecksRemaining() > 0.0
                    ? state.getManualDecksRemaining()
                    : rules.getNumberOfDecks();

            currentPlayerHandInput = safeString(state.getCurrentPlayerHandInput());
            currentDealerCardInput = safeString(state.getCurrentDealerCardInput());
            cashOutEnabled = state.isCashOutEnabled();

            accumulatedKnownCards.clear();
            String knownCards = safeString(state.getKnownCards());
            if (!knownCards.isBlank()) {
                try {
                    accumulatedKnownCards.addAll(handParser.parseCardList(knownCards));
                    validateAccumulatedShoeOrThrow();
                } catch (Exception invalidCards) {
                    accumulatedKnownCards.clear();
                }
            }

            betSizingConfig.setInitialBankroll(defaultIfZero(state.getConfigInitialBankroll(), betSizingConfig.getInitialBankroll()));
            betSizingConfig.setCurrentBankroll(defaultIfZero(state.getConfigCurrentBankroll(), betSizingConfig.getCurrentBankroll()));
            betSizingConfig.setMinBet(defaultIfZero(state.getConfigMinBet(), betSizingConfig.getMinBet()));
            betSizingConfig.setMaxBet(defaultIfZero(state.getConfigMaxBet(), betSizingConfig.getMaxBet()));
            betSizingConfig.setChipStep(defaultIfZero(state.getConfigChipStep(), betSizingConfig.getChipStep()));
            betSizingConfig.setMinEdgeToPlay(state.getConfigMinEdgeToPlay());
            betSizingConfig.setMaxBetPercentOfBankroll(
                    defaultIfZero(state.getConfigMaxBetPercentOfBankroll(), betSizingConfig.getMaxBetPercentOfBankroll())
            );

            sessionStats.restoreState(
                    defaultIfZero(state.getStatsInitialBankroll(), betSizingConfig.getInitialBankroll()),
                    state.getStatsCurrentBankroll(),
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

            betComparison = state.getBetComparison();
            handLog.clear();
            handLog.addAll(state.getHandLog());
            activeProfileId = safeString(state.getActiveProfileId());

            restoreRunningCount(state.getRunningCount());
            betSizingConfig.setCurrentBankroll(sessionStats.getCurrentBankroll());
            restorePlan(state);

        } catch (Exception ex) {
            // Estado gravado corrompido ou incompatível: começa do zero em vez de crashar
            hiLoCounter.reset();
            manualDecksRemaining = rules.getNumberOfDecks();
            currentPlayerHandInput = "";
            currentDealerCardInput = "";
            sessionStats.reset(betSizingConfig.getInitialBankroll());
            betComparison.reset();
            handLog.clear();
            betSizingConfig.setCurrentBankroll(sessionStats.getCurrentBankroll());
        }
    }

    /*
     * As versões anteriores só tinham meio Kelly, com os limites da mesa e a
     * % máxima da banca. Continua igual: a aposta máxima passa a ser o valor
     * que essa % dá na banca atual.
     */
    private void restorePlan(AppState state) {
        BettingMethod method = parseEnum(BettingMethod.class, state.getConfigBettingMethod(), null);
        double min = state.getConfigOwnMinBet();
        double max = state.getConfigOwnMaxBet();
        if (method == null || min <= 0 || max <= 0) {
            method = BettingMethod.KELLY_HALF;
            min = betSizingConfig.getMinBet();
            double chip = betSizingConfig.getChipStep();
            max = Math.floor(betSizingConfig.getCurrentBankroll() * betSizingConfig.getMaxBetPercentOfBankroll() / chip + 1e-9) * chip;
        }
        betSizingConfig.setPlan(new BettingPlan(method, min, max,
                betSizingConfig.getMinEdgeToPlay(), betSizingConfig.getMaxBetPercentOfBankroll())
                .within(betSizingConfig.getTableLimits()));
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

    private static String cardsToText(List<Card> cards) {
        StringBuilder sb = new StringBuilder();
        for (Card card : cards) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(card);
        }
        return sb.toString();
    }

    private String safeString(String value) {
        return value == null ? "" : value;
    }
}