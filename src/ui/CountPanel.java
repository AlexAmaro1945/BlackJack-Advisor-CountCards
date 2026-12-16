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
import model.DoubleRule;
import model.HandAnalysisResult;
import model.HoleCardRule;
import model.InsuranceOffer;
import model.Rules;
import model.SessionStats;
import model.WagerResultType;
import strategy.BettingAdvisor;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/*
 * Ecrã de jogo ("a mesa").
 *
 * Layout em 3 colunas:
 * - esquerda: contagem (Hi-Lo manual ou exata) e perspetiva da próxima mão
 * - centro:   mão atual + jogada recomendada (EV de cada ação)
 * - direita:  banca, registo de resultados, estatísticas da sessão e cash out
 *
 * As regras da mesa já não estão aqui: definem-se no ecrã de regras
 * (RulesPanel), que se abre pelo botão "Rules" no cabeçalho.
 *
 * Tal como antes, o painel não decide nada: reencaminha as ações para
 * o MainFrame e mostra o estado que o MainFrame lhe manda.
 */
public class CountPanel extends JPanel {

    private final MainFrame mainFrame;

    private boolean syncingControls = false;

    // --- Cabeçalho ---
    private final JLabel rulesSummaryLabel = Theme.label(" ", Theme.BODY, Theme.TEXT_MUTED);

    // --- Contagem ---
    private SegmentedControl<CalculationMode> modeControl;
    private JLabel runningCountLabel;
    private JLabel trueCountLabel;
    private JLabel countHintLabel;
    private FlatButton plusButton;
    private FlatButton minusButton;
    private JSpinner decksRemainingSpinner;
    private JLabel exactDecksLabel;
    private JPanel decksRemainingRow;

    // --- Próxima mão ---
    private JLabel playerEdgeLabel;
    private JLabel outlookDetailLabel;
    private EvBar outlookBar;

    // --- Mão atual ---
    private JTextField playerHandField;
    private JTextField dealerCardField;
    private JTextField exposedCardsField;

    // --- Análise ---
    private JLabel bestActionLabel;
    private JLabel bestEvLabel;
    private JLabel chartLabel;
    private JLabel insuranceLabel;
    private JLabel noteLabel;
    private JLabel engineLabel;
    private JLabel analysisMessageLabel;
    private final Map<Action, EvBar> actionBars = new EnumMap<>(Action.class);

    // --- Banca ---
    private JLabel currentBankrollLabel;
    private JLabel sessionProfitLabel;
    private JLabel goodBankLabel;
    private JLabel goodBankProfitLabel;
    private JLabel badBankLabel;
    private JLabel badBankProfitLabel;
    private JLabel banksHintLabel;
    private JLabel recommendedBetLabel;
    private JLabel shouldPlayLabel;
    private JLabel betReasonLabel;
    private JLabel betLimitsLabel;
    private JLabel minEdgeLabel;

    // --- Aposta da mão em curso ---
    private JTextField stakeField;
    private JLabel indicationLabel;
    private JLabel betEffectLabel;
    private boolean betChoiceTouched = false; // o utilizador já mexeu nesta mão
    private boolean syncingBetChoice = false;

    // --- Seguro da mão em curso (só aparece quando o dealer mostra Ás) ---
    private JPanel insurancePanel;
    private JLabel insuranceIndicationLabel;
    private JTextField insuranceField;
    private JLabel insuranceEffectLabel;
    private boolean syncingInsurance = false;
    private JLabel insuranceStatsLabel;

    // --- Comparação: segundo o método ou fora dele ---
    private JLabel methodProfitLabel;
    private JLabel methodCountsLabel;
    private JLabel methodWaitsLabel;
    private JLabel deviationProfitLabel;
    private JLabel deviationCountsLabel;
    private JLabel deviationTypesLabel;
    private JLabel deviationSkippedLabel;
    private JLabel alwaysMethodLabel;

    // --- Sessão ---
    private JLabel roundsLabel;
    private JLabel handsLabel;
    private JLabel winsLabel;
    private JLabel lossesLabel;
    private JLabel pushesLabel;
    private JLabel blackjacksLabel;
    private JLabel doublesLabel;
    private JLabel splitsLabel;

    // --- Cash out ---
    private RoundedPanel cashOutCard;
    private JTextField cashOutOfferField;
    private JLabel cashOutOfferLabel;
    private JLabel cashOutContinuationLabel;
    private JLabel cashOutRecommendationLabel;

    public CountPanel(MainFrame mainFrame) {
        this.mainFrame = mainFrame;

        setLayout(new BorderLayout());
        setBackground(Theme.BACKGROUND);

        add(buildHeader(), BorderLayout.NORTH);

        JPanel body = new WidthTrackingPanel(new GridBagLayout());
        body.setBorder(new EmptyBorder(18, 18, 18, 18));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.anchor = GridBagConstraints.NORTH;
        gbc.weighty = 1.0;
        gbc.gridy = 0;

        gbc.gridx = 0;
        gbc.weightx = 0.0;
        gbc.insets = new Insets(0, 0, 0, 9);
        body.add(fixedWidth(stack(buildCountCard(), buildOutlookCard(), buildComparisonCard()), 310), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(0, 9, 0, 9);
        body.add(stack(buildHandCard(), buildAnalysisCard()), gbc);

        gbc.gridx = 2;
        gbc.weightx = 0.0;
        gbc.insets = new Insets(0, 9, 0, 0);
        body.add(fixedWidth(stack(buildBankrollCard(), buildResultsCard(), buildCashOutCard(), buildStatsCard()), 340), gbc);

        JScrollPane scroll = new JScrollPane(body,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(Theme.BACKGROUND);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);
    }

    // ---------------------------------------------------------------------
    // Cabeçalho
    // ---------------------------------------------------------------------

    private JComponent buildHeader() {
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setBackground(Theme.HEADER);
        header.setBorder(new EmptyBorder(12, 22, 12, 22));

        JPanel left = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        JLabel title = Theme.label("♠  Blackjack Advisor", Theme.TITLE, Theme.TEXT);
        title.setBorder(new EmptyBorder(0, 0, 0, 18));
        left.add(title);
        left.add(rulesSummaryLabel);
        header.add(left, BorderLayout.CENTER);

        FlatButton rulesButton = new FlatButton("⚙  Rules", FlatButton.Style.PRIMARY);
        rulesButton.setToolTipText("Ver ou mudar as regras da mesa e a configuração da banca");
        rulesButton.addActionListener(e -> mainFrame.openRulesScreen());

        FlatButton newBankButton = new FlatButton("Nova banca…", FlatButton.Style.NEUTRAL);
        newBankButton.setToolTipText("Guarda a banca atual no histórico, com um nome, e começa outra");
        newBankButton.addActionListener(e -> mainFrame.startNewBank());
        FlatButton historyButton = new FlatButton("Histórico de bancas", FlatButton.Style.NEUTRAL);
        historyButton.setToolTipText("Ver as bancas guardadas e as jogadas de cada uma");
        historyButton.addActionListener(e -> mainFrame.openBankHistory());

        JPanel buttons = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(newBankButton);
        buttons.add(historyButton);
        buttons.add(rulesButton);
        header.add(buttons, BorderLayout.EAST);

        return header;
    }

    public void updateRulesSummary(Rules rules, String profileName) {
        StringBuilder sb = new StringBuilder();
        if (profileName != null) {
            sb.append(profileName).append("  ·  ");
        }
        sb.append(rules.getNumberOfDecks()).append(rules.getNumberOfDecks() == 1 ? " baralho" : " baralhos");
        sb.append("  ·  ").append(rules.isDealerHitsSoft17() ? "H17" : "S17");
        sb.append("  ·  BJ ").append(payoutLabel(rules.getBlackjackPayout()));
        sb.append("  ·  ").append(holeCardShort(rules.getHoleCardRule()));
        sb.append("  ·  ").append(doubleShort(rules.getDoubleRule()));
        if (rules.isDoubleAfterSplitAllowed()) {
            sb.append("  ·  DAS");
        }
        if (rules.isSurrenderAllowed()) {
            sb.append(rules.isSurrenderVsAceAllowed() ? "  ·  Surrender" : "  ·  Surrender (exc. Ás)");
        }
        if (!rules.isInsuranceAllowed()) {
            sb.append("  ·  Sem seguro");
        }
        rulesSummaryLabel.setText(sb.toString());
    }

    private static String payoutLabel(double payout) {
        if (Math.abs(payout - 1.5) < 1e-9) {
            return "3:2";
        }
        if (Math.abs(payout - 1.2) < 1e-9) {
            return "6:5";
        }
        if (Math.abs(payout - 1.0) < 1e-9) {
            return "1:1";
        }
        return String.format(Locale.US, "%.2fx", payout);
    }

    private static String holeCardShort(HoleCardRule rule) {
        return switch (rule) {
            case PEEK -> "Peek";
            case ENHC -> "ENHC";
            case ENHC_OBO -> "ENHC+OBO";
        };
    }

    private static String doubleShort(DoubleRule rule) {
        return switch (rule) {
            case ANY_TWO -> "Double qualquer";
            case NINE_TO_ELEVEN -> "Double 9-11";
            case TEN_ELEVEN -> "Double 10-11";
        };
    }

    // ---------------------------------------------------------------------
    // Coluna esquerda: contagem
    // ---------------------------------------------------------------------

    private JComponent buildCountCard() {
        RoundedPanel card = Theme.card("Contagem");
        JPanel content = Theme.transparent(new GridBagLayout());
        GridBagConstraints gbc = vertical();

        modeControl = new SegmentedControl<>(
                List.of(CalculationMode.TC_APPROX_SHOE, CalculationMode.EXACT_COMPOSITION),
                List.of("Hi-Lo", "Cartas exatas"));
        modeControl.setToolTipText("Hi-Lo: contas com +1/-1 · Cartas exatas: escreves as cartas que saem");
        modeControl.setOnChange(mode -> {
            if (!syncingControls) {
                mainFrame.setCalculationMode(mode);
            }
        });
        content.add(modeControl, gbc);

        JPanel tiles = Theme.transparent(new GridLayout(1, 2, 10, 0));
        runningCountLabel = Theme.label("0", Theme.NUMBER, Theme.TEXT);
        trueCountLabel = Theme.label("0.00", Theme.NUMBER, Theme.TEXT);
        tiles.add(tile("Running count", runningCountLabel));
        tiles.add(tile("True count", trueCountLabel));
        gbc.insets = new Insets(14, 0, 0, 0);
        content.add(tiles, gbc);

        JPanel plusMinus = Theme.transparent(new GridLayout(1, 2, 10, 0));
        minusButton = new FlatButton("−1   (10, A)", FlatButton.Style.DANGER);
        plusButton = new FlatButton("+1   (2 – 6)", FlatButton.Style.SUCCESS);
        minusButton.setFont(Theme.NUMBER_SMALL.deriveFont(15f));
        plusButton.setFont(Theme.NUMBER_SMALL.deriveFont(15f));
        minusButton.setBorder(new EmptyBorder(14, 8, 14, 8));
        plusButton.setBorder(new EmptyBorder(14, 8, 14, 8));
        minusButton.addActionListener(e -> mainFrame.decrementCount());
        plusButton.addActionListener(e -> mainFrame.incrementCount());
        plusMinus.add(minusButton);
        plusMinus.add(plusButton);
        gbc.insets = new Insets(12, 0, 0, 0);
        content.add(plusMinus, gbc);

        decksRemainingRow = Theme.transparent(new BorderLayout(10, 0));
        decksRemainingRow.add(Theme.label("Baralhos por jogar", Theme.BODY_BOLD, Theme.TEXT_MUTED), BorderLayout.CENTER);
        decksRemainingSpinner = Theme.spinner(new SpinnerNumberModel(6.0, 0.5, 8.0, 0.5));
        decksRemainingSpinner.addChangeListener(e -> {
            if (!syncingControls) {
                mainFrame.setDecksRemaining((Double) decksRemainingSpinner.getValue());
            }
        });
        exactDecksLabel = Theme.label("-", Theme.BODY_BOLD, Theme.TEXT);
        exactDecksLabel.setVisible(false);
        JPanel decksValue = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        decksValue.add(decksRemainingSpinner);
        decksValue.add(exactDecksLabel);
        decksRemainingRow.add(decksValue, BorderLayout.EAST);
        gbc.insets = new Insets(14, 0, 0, 0);
        content.add(decksRemainingRow, gbc);

        countHintLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_DIM);
        gbc.insets = new Insets(8, 0, 0, 0);
        content.add(countHintLabel, gbc);

        FlatButton resetButton = new FlatButton("Baralhar (novo sapato)", FlatButton.Style.GHOST);
        resetButton.setToolTipText("Põe a contagem a zero e esquece as cartas vistas. A banca não muda.");
        resetButton.addActionListener(e -> mainFrame.resetShoeOnly());
        gbc.insets = new Insets(12, 0, 0, 0);
        content.add(resetButton, gbc);

        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildOutlookCard() {
        RoundedPanel card = Theme.card("Próxima mão");
        JPanel content = Theme.transparent(new GridBagLayout());
        GridBagConstraints gbc = vertical();

        JPanel edgeRow = Theme.transparent(new BorderLayout());
        edgeRow.add(Theme.label("Vantagem do jogador", Theme.BODY_BOLD, Theme.TEXT_MUTED), BorderLayout.WEST);
        playerEdgeLabel = Theme.label("-", Theme.NUMBER_SMALL, Theme.TEXT);
        edgeRow.add(playerEdgeLabel, BorderLayout.EAST);
        content.add(edgeRow, gbc);

        outlookBar = new EvBar("Ronda");
        gbc.insets = new Insets(10, 0, 0, 0);
        content.add(outlookBar, gbc);

        outlookDetailLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_DIM);
        gbc.insets = new Insets(4, 0, 0, 0);
        content.add(outlookDetailLabel, gbc);

        card.add(content, BorderLayout.CENTER);
        return card;
    }

    // ---------------------------------------------------------------------
    // Coluna central: mão atual e análise
    // ---------------------------------------------------------------------

    private JComponent buildHandCard() {
        RoundedPanel card = Theme.card("Mão atual");
        JPanel content = Theme.transparent(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        playerHandField = Theme.textField("", 12);
        dealerCardField = Theme.textField("", 5);
        exposedCardsField = Theme.textField("", 12);

        playerHandField.addActionListener(e -> confirmHand());
        dealerCardField.addActionListener(e -> confirmHand());
        exposedCardsField.addActionListener(e -> addExposed());

        gbc.gridy = 0;
        gbc.gridx = 0;
        gbc.weightx = 0.65;
        gbc.insets = new Insets(0, 0, 0, 10);
        content.add(labeled("As tuas cartas", "ex.: A,7 · 10 6 · 8 8", playerHandField), gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.35;
        gbc.insets = new Insets(0, 0, 0, 0);
        content.add(labeled("Carta do dealer", "ex.: 6 ou A", dealerCardField), gbc);

        JPanel handButtons = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        FlatButton analyzeButton = new FlatButton("Analisar jogada", FlatButton.Style.PRIMARY);
        analyzeButton.addActionListener(e -> confirmHand());
        FlatButton endButton = new FlatButton("Fim da mão", FlatButton.Style.NEUTRAL);
        endButton.setToolTipText("Junta as cartas desta mão às cartas vistas e limpa os campos");
        endButton.addActionListener(e -> mainFrame.endCurrentHand());
        handButtons.add(analyzeButton);
        handButtons.add(Box.createHorizontalStrut(10));
        handButtons.add(endButton);

        gbc.gridy = 1;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(12, 0, 0, 0);
        content.add(handButtons, gbc);

        JSeparator separator = new JSeparator();
        separator.setForeground(Theme.BORDER);
        separator.setBackground(Theme.SURFACE);
        gbc.gridy = 2;
        gbc.insets = new Insets(16, 0, 12, 0);
        content.add(separator, gbc);

        JPanel exposedRow = Theme.transparent(new BorderLayout(10, 0));
        exposedRow.add(labeled("Outras cartas vistas na mesa",
                "cartas dos outros jogadores, hole card do dealer… (modo cartas exatas)",
                exposedCardsField), BorderLayout.CENTER);
        FlatButton addButton = new FlatButton("Adicionar", FlatButton.Style.NEUTRAL);
        addButton.addActionListener(e -> addExposed());
        JPanel addWrap = Theme.transparent(new BorderLayout());
        addWrap.add(addButton, BorderLayout.SOUTH);
        exposedRow.add(addWrap, BorderLayout.EAST);

        gbc.gridy = 3;
        gbc.insets = new Insets(0, 0, 0, 0);
        content.add(exposedRow, gbc);

        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private void confirmHand() {
        mainFrame.confirmCurrentHand(playerHandField.getText(), dealerCardField.getText());
    }

    private void addExposed() {
        String text = exposedCardsField.getText();
        if (text == null || text.trim().isEmpty()) {
            analysisMessageLabel.setText("Escreve as cartas vistas antes de adicionar.");
            return;
        }
        mainFrame.addExposedCards(text);
    }

    private JComponent buildAnalysisCard() {
        RoundedPanel card = Theme.card("Jogada recomendada");
        JPanel content = Theme.transparent(new GridBagLayout());
        GridBagConstraints gbc = vertical();

        RoundedPanel badge = new RoundedPanel(Theme.SURFACE_ALT, Theme.BORDER, 14);
        badge.setLayout(new BorderLayout(12, 0));
        badge.setBorder(new EmptyBorder(14, 18, 14, 18));
        bestActionLabel = Theme.label("—", Theme.HERO, Theme.GOLD);
        bestEvLabel = Theme.label(" ", Theme.NUMBER_SMALL, Theme.TEXT_MUTED);
        bestEvLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        badge.add(bestActionLabel, BorderLayout.WEST);
        badge.add(bestEvLabel, BorderLayout.EAST);
        content.add(badge, gbc);

        chartLabel = Theme.label(" ", Theme.BODY, Theme.TEXT_MUTED);
        gbc.insets = new Insets(10, 2, 0, 0);
        content.add(chartLabel, gbc);

        JPanel bars = Theme.transparent(new GridLayout(0, 1, 0, 2));
        for (Action action : List.of(Action.STAND, Action.HIT, Action.DOUBLE, Action.SPLIT, Action.SURRENDER)) {
            EvBar bar = new EvBar(actionName(action));
            actionBars.put(action, bar);
            bars.add(bar);
        }
        gbc.insets = new Insets(12, 0, 0, 0);
        content.add(bars, gbc);

        JPanel legend = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        legend.add(legendDot(Theme.POSITIVE, "ganha"));
        legend.add(legendDot(Theme.TEXT_DIM, "empata"));
        legend.add(legendDot(Theme.NEGATIVE, "perde"));
        legend.add(Theme.label("   ·   EV por unidade apostada", Theme.SMALL, Theme.TEXT_DIM));
        gbc.insets = new Insets(6, 4, 0, 0);
        content.add(legend, gbc);

        insuranceLabel = Theme.label(" ", Theme.BODY_BOLD, Theme.INFO);
        gbc.insets = new Insets(12, 2, 0, 0);
        content.add(insuranceLabel, gbc);

        noteLabel = Theme.label(" ", Theme.BODY, Theme.TEXT_MUTED);
        gbc.insets = new Insets(6, 2, 0, 0);
        content.add(noteLabel, gbc);

        analysisMessageLabel = Theme.label(" ", Theme.BODY_BOLD, Theme.WARNING);
        content.add(analysisMessageLabel, gbc);

        engineLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_DIM);
        gbc.insets = new Insets(10, 2, 0, 0);
        content.add(engineLabel, gbc);

        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private static String actionName(Action action) {
        return switch (action) {
            case STAND -> "Stand";
            case HIT -> "Hit";
            case DOUBLE -> "Double";
            case SPLIT -> "Split";
            case SURRENDER -> "Surrender";
        };
    }

    private JComponent legendDot(Color color, String text) {
        JLabel label = Theme.label(text + "   ", Theme.SMALL, Theme.TEXT_DIM);
        label.setIcon(new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                Theme.enableAntialiasing(g2);
                g2.setColor(color);
                g2.fillOval(x, y + 1, 8, 8);
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return 12;
            }

            @Override
            public int getIconHeight() {
                return 10;
            }
        });
        return label;
    }

    // ---------------------------------------------------------------------
    // Coluna direita: banca, resultados, sessão, cash out
    // ---------------------------------------------------------------------

    private JComponent buildBankrollCard() {
        RoundedPanel card = Theme.card("Banca");
        JPanel content = Theme.transparent(new GridBagLayout());
        GridBagConstraints gbc = vertical();

        JPanel top = Theme.transparent(new GridLayout(1, 2, 10, 0));
        currentBankrollLabel = Theme.label("-", Theme.NUMBER, Theme.TEXT);
        sessionProfitLabel = Theme.label("-", Theme.NUMBER_SMALL, Theme.TEXT);
        top.add(stat("Banca total", currentBankrollLabel));
        top.add(stat("Lucro total", sessionProfitLabel));
        content.add(top, gbc);

        // Cada lado como se fosse uma banca própria, a começar no mesmo valor
        goodBankLabel = Theme.label("-", Theme.NUMBER_SMALL, Theme.TEXT);
        goodBankProfitLabel = Theme.label("-", Theme.BODY_BOLD, Theme.TEXT);
        badBankLabel = Theme.label("-", Theme.NUMBER_SMALL, Theme.TEXT);
        badBankProfitLabel = Theme.label("-", Theme.BODY_BOLD, Theme.TEXT);
        JPanel sides = Theme.transparent(new GridLayout(1, 2, 10, 0));
        sides.add(bankTile("Jogar bem", goodBankLabel, goodBankProfitLabel));
        sides.add(bankTile("Jogar mal", badBankLabel, badBankProfitLabel));
        gbc.insets = new Insets(12, 0, 0, 0);
        content.add(sides, gbc);

        banksHintLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_DIM);
        gbc.insets = new Insets(6, 2, 0, 0);
        content.add(banksHintLabel, gbc);

        RoundedPanel betBox = new RoundedPanel(Theme.SURFACE_ALT, Theme.BORDER, 14);
        betBox.setLayout(new BorderLayout(0, 4));
        betBox.setBorder(new EmptyBorder(12, 14, 12, 14));
        JPanel betTop = Theme.transparent(new BorderLayout());
        betTop.add(Theme.label("PRÓXIMA APOSTA", Theme.SMALL_BOLD, Theme.TEXT_MUTED), BorderLayout.WEST);
        shouldPlayLabel = Theme.label("-", Theme.SMALL_BOLD, Theme.TEXT_MUTED);
        betTop.add(shouldPlayLabel, BorderLayout.EAST);
        recommendedBetLabel = Theme.label("-", Theme.HERO, Theme.GOLD);
        betReasonLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
        betBox.add(betTop, BorderLayout.NORTH);
        betBox.add(recommendedBetLabel, BorderLayout.CENTER);
        betBox.add(betReasonLabel, BorderLayout.SOUTH);
        gbc.insets = new Insets(14, 0, 0, 0);
        content.add(betBox, gbc);

        betLimitsLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_DIM);
        gbc.insets = new Insets(8, 2, 0, 0);
        content.add(betLimitsLabel, gbc);

        minEdgeLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_DIM);
        gbc.insets = new Insets(3, 2, 0, 0);
        content.add(minEdgeLabel, gbc);

        FlatButton methodButton = new FlatButton("Método de aposta…", FlatButton.Style.NEUTRAL);
        methodButton.setToolTipText("Escolher o método e mudar as apostas, a vantagem mínima e os limites");
        methodButton.addActionListener(e -> mainFrame.openBettingMethod());
        gbc.insets = new Insets(10, 0, 0, 0);
        content.add(methodButton, gbc);

        card.add(content, BorderLayout.CENTER);
        return card;
    }

    /*
     * Indicação da app para esta mão e quanto o utilizador apostou.
     */
    private JComponent buildBetChoice() {
        JPanel content = Theme.transparent(new GridBagLayout());
        GridBagConstraints gbc = vertical();

        indicationLabel = Theme.label(" ", Theme.BODY_BOLD, Theme.TEXT_MUTED);
        content.add(indicationLabel, gbc);

        stakeField = Theme.textField("", 7);
        stakeField.setFont(Theme.NUMBER_SMALL);
        stakeField.setToolTipText("Muda para o valor que apostaste mesmo. 0 = não apostaste.");
        // Ao clicar fica tudo selecionado: basta escrever o valor novo
        stakeField.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                SwingUtilities.invokeLater(stakeField::selectAll);
            }
        });
        stakeField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                onBetChoiceTouched();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                onBetChoiceTouched();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                onBetChoiceTouched();
            }
        });

        JPanel row = Theme.transparent(new BorderLayout(10, 0));
        JPanel left = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 0, 5));
        left.add(Theme.label("Apostei", Theme.BODY_BOLD, Theme.TEXT));
        left.add(Theme.label("   0 = não apostei", Theme.SMALL, Theme.TEXT_DIM));
        row.add(left, BorderLayout.CENTER);
        JPanel amount = Theme.transparent(new BorderLayout(6, 0));
        amount.add(stakeField, BorderLayout.CENTER);
        amount.add(Theme.label("€", Theme.BODY_BOLD, Theme.TEXT_MUTED), BorderLayout.EAST);
        row.add(amount, BorderLayout.EAST);
        gbc.insets = new Insets(8, 0, 0, 0);
        content.add(row, gbc);

        betEffectLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_DIM);
        gbc.insets = new Insets(6, 0, 12, 0);
        content.add(betEffectLabel, gbc);

        insurancePanel = buildInsurancePanel();
        insurancePanel.setVisible(false);
        content.add(insurancePanel, gbc);
        return content;
    }

    private JPanel buildInsurancePanel() {
        RoundedPanel panel = new RoundedPanel(Theme.SURFACE_ALT, Theme.BORDER, 14);
        panel.setLayout(new GridBagLayout());
        panel.setBorder(new EmptyBorder(10, 12, 10, 12));
        GridBagConstraints gbc = vertical();

        insuranceIndicationLabel = Theme.label(" ", Theme.BODY_BOLD, Theme.TEXT);
        panel.add(insuranceIndicationLabel, gbc);

        insuranceField = Theme.textField("0", 5);
        insuranceField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                onInsuranceTouched();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                onInsuranceTouched();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                onInsuranceTouched();
            }
        });
        FlatButton halfButton = new FlatButton("Metade", FlatButton.Style.NEUTRAL);
        halfButton.setToolTipText("Põe no seguro metade do que apostaste");
        halfButton.addActionListener(e -> {
            Double stake = MainFrame.parseStakeOrNull(getStakeText());
            if (stake != null) {
                insuranceField.setText(BettingAdvisor.number(InsuranceOffer.maxStake(stake)));
            }
        });

        JPanel row = Theme.transparent(new BorderLayout(8, 0));
        row.add(Theme.label("<html>Pus no seguro (€)<br><font size='2'>0 = não tomei</font></html>",
                Theme.SMALL_BOLD, Theme.TEXT_MUTED), BorderLayout.CENTER);
        JPanel amount = Theme.transparent(new BorderLayout(6, 0));
        amount.add(insuranceField, BorderLayout.CENTER);
        amount.add(halfButton, BorderLayout.EAST);
        row.add(amount, BorderLayout.EAST);
        gbc.insets = new Insets(8, 0, 0, 0);
        panel.add(row, gbc);

        insuranceEffectLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
        gbc.insets = new Insets(6, 0, 0, 0);
        panel.add(insuranceEffectLabel, gbc);
        return panel;
    }

    private void onInsuranceTouched() {
        if (!syncingInsurance) {
            mainFrame.onInsuranceChanged();
        }
    }

    public String getInsuranceText() {
        return insuranceField.getText();
    }

    /*
     * offer = null esconde o seguro (não há Ás, ou a mesa não o tem).
     */
    public void updateInsurance(InsuranceOffer offer, double blackjackPayout) {
        boolean show = offer != null;
        if (insurancePanel.isVisible() != show) {
            insurancePanel.setVisible(show);
            insurancePanel.getParent().revalidate();
        }
        if (!show) {
            return;
        }

        boolean evenMoney = offer.playerBlackjack() && Math.abs(blackjackPayout - 1.5) < 1e-9;
        insuranceIndicationLabel.setText((evenMoney ? "Even money: " : "Seguro: ")
                + (offer.recommended() ? "a app diz tomar" : "a app diz recusar"));
        insuranceIndicationLabel.setForeground(offer.recommended() ? Theme.POSITIVE : Theme.WARNING);

        Double stake = MainFrame.parseStakeOrNull(getStakeText());
        Double insurance = MainFrame.parseStakeOrNull(getInsuranceText());
        String text;
        Color color = Theme.TEXT_MUTED;
        if (insurance == null) {
            text = "Valor inválido: escreve um número, ou 0.";
            color = Theme.NEGATIVE;
        } else if (stake != null && insurance > InsuranceOffer.maxStake(stake) + 0.005) {
            text = stake == 0 ? "Sem aposta não há seguro." : "O máximo é metade da aposta: "
                    + formatMoney(InsuranceOffer.maxStake(stake)) + ".";
            color = Theme.NEGATIVE;
        } else if (insurance > 0) {
            text = offer.recommended() ? "✓ Jogar bem: tomar o seguro" : "Jogar mal: devias recusar o seguro";
            color = offer.recommended() ? Theme.POSITIVE : Theme.WARNING;
            if (evenMoney) {
                text += ".<br>Se recebeste 1:1 logo, carrega em Blackjack!";
            }
        } else if (stake != null && stake == 0) {
            text = "Não apostaste: não há seguro a tomar.";
        } else {
            text = offer.recommended() ? "Estás a recusar, e devias tomar" : "✓ Jogar bem: recusar o seguro";
            color = offer.recommended() ? Theme.WARNING : Theme.POSITIVE;
        }
        insuranceEffectLabel.setText("<html>" + text + "</html>");
        insuranceEffectLabel.setForeground(color);
    }
    private void onBetChoiceTouched() {
        if (!syncingBetChoice) {
            betChoiceTouched = true;
            mainFrame.onBetChoiceChanged();
        }
    }

    private JComponent buildComparisonCard() {
        RoundedPanel card = Theme.card("As tuas apostas");
        JPanel content = Theme.transparent(new GridBagLayout());
        GridBagConstraints gbc = vertical();

        methodProfitLabel = Theme.label("-", Theme.NUMBER_SMALL, Theme.TEXT);
        methodCountsLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
        methodWaitsLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
        deviationProfitLabel = Theme.label("-", Theme.NUMBER_SMALL, Theme.TEXT);
        deviationCountsLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
        deviationTypesLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
        deviationSkippedLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
        alwaysMethodLabel = Theme.label("-", Theme.BODY_BOLD, Theme.TEXT);

        content.add(comparisonRow("Jogar bem", methodProfitLabel), gbc);
        gbc.insets = new Insets(3, 0, 0, 0);
        content.add(Theme.label("Como o método manda: valor e momento certos.", Theme.SMALL, Theme.TEXT_DIM), gbc);
        content.add(methodCountsLabel, gbc);
        content.add(methodWaitsLabel, gbc);

        gbc.insets = new Insets(16, 0, 0, 0);
        content.add(comparisonRow("Jogar mal", deviationProfitLabel), gbc);
        gbc.insets = new Insets(3, 0, 0, 0);
        content.add(Theme.label("A mais, a menos, ou quando devias esperar.", Theme.SMALL, Theme.TEXT_DIM), gbc);
        content.add(deviationCountsLabel, gbc);
        content.add(deviationTypesLabel, gbc);
        content.add(deviationSkippedLabel, gbc);

        insuranceStatsLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
        insuranceStatsLabel.setToolTipText("O lucro dos seguros já está incluído em jogar bem e jogar mal");
        insuranceStatsLabel.setVisible(false);
        gbc.insets = new Insets(14, 0, 0, 0);
        content.add(insuranceStatsLabel, gbc);

        gbc.insets = new Insets(16, 0, 0, 0);
        content.add(Theme.label("Se seguisses sempre o método, a banca seria", Theme.SMALL, Theme.TEXT_MUTED), gbc);
        gbc.insets = new Insets(3, 0, 0, 0);
        content.add(alwaysMethodLabel, gbc);

        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private static JComponent comparisonRow(String caption, JLabel value) {
        JPanel row = Theme.transparent(new BorderLayout(8, 0));
        row.add(Theme.label(caption, Theme.BODY_BOLD, Theme.TEXT), BorderLayout.WEST);
        row.add(value, BorderLayout.EAST);
        return row;
    }

    private JComponent buildResultsCard() {
        RoundedPanel card = Theme.card("Registar resultado");
        JPanel grid = Theme.transparent(new GridLayout(0, 2, 8, 8));

        grid.add(resultButton("Ganhei", FlatButton.Style.SUCCESS, WagerResultType.WIN));
        grid.add(resultButton("Perdi", FlatButton.Style.DANGER, WagerResultType.LOSS));
        grid.add(resultButton("Push", FlatButton.Style.NEUTRAL, WagerResultType.PUSH));
        grid.add(resultButton("Blackjack!", FlatButton.Style.PRIMARY, WagerResultType.BLACKJACK));
        grid.add(resultButton("Dobrei e ganhei", FlatButton.Style.SUCCESS, WagerResultType.DOUBLE_WIN));
        grid.add(resultButton("Dobrei e perdi", FlatButton.Style.DANGER, WagerResultType.DOUBLE_LOSS));
        grid.add(resultButton("Dobrei, push", FlatButton.Style.NEUTRAL, WagerResultType.DOUBLE_PUSH));

        FlatButton split = new FlatButton("Split…", FlatButton.Style.INFO);
        split.addActionListener(e -> showSplitDialog());
        grid.add(split);

        JPanel center = Theme.transparent(new BorderLayout());
        center.add(buildBetChoice(), BorderLayout.NORTH);
        center.add(grid, BorderLayout.CENTER);
        card.add(center, BorderLayout.CENTER);
        return card;
    }

    private FlatButton resultButton(String text, FlatButton.Style style, WagerResultType type) {
        FlatButton button = new FlatButton(text, style);
        button.setBorder(new EmptyBorder(10, 6, 10, 6));
        button.addActionListener(e -> mainFrame.registerSingleSettlement(type, getStakeText()));
        return button;
    }

    private JComponent buildStatsCard() {
        RoundedPanel card = Theme.card("Sessão (mãos com aposta)");
        JPanel grid = Theme.transparent(new GridLayout(0, 4, 8, 10));

        roundsLabel = Theme.label("0", Theme.NUMBER_SMALL, Theme.TEXT);
        handsLabel = Theme.label("0", Theme.NUMBER_SMALL, Theme.TEXT);
        winsLabel = Theme.label("0", Theme.NUMBER_SMALL, Theme.POSITIVE);
        lossesLabel = Theme.label("0", Theme.NUMBER_SMALL, Theme.NEGATIVE);
        pushesLabel = Theme.label("0", Theme.NUMBER_SMALL, Theme.TEXT);
        blackjacksLabel = Theme.label("0", Theme.NUMBER_SMALL, Theme.GOLD);
        doublesLabel = Theme.label("0/0/0", Theme.NUMBER_SMALL, Theme.TEXT);
        splitsLabel = Theme.label("0", Theme.NUMBER_SMALL, Theme.TEXT);

        grid.add(stat("Rondas", roundsLabel));
        grid.add(stat("Mãos", handsLabel));
        grid.add(stat("Ganhas", winsLabel));
        grid.add(stat("Perdidas", lossesLabel));
        grid.add(stat("Push", pushesLabel));
        grid.add(stat("BJ", blackjacksLabel));
        grid.add(stat("Doubles", doublesLabel));
        doublesLabel.setToolTipText("Doubles ganhos / perdidos / empatados");
        grid.add(stat("Splits", splitsLabel));

        card.add(grid, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildCashOutCard() {
        cashOutCard = Theme.card("Cash out");
        JPanel content = Theme.transparent(new GridBagLayout());
        GridBagConstraints gbc = vertical();

        JPanel row = Theme.transparent(new BorderLayout(8, 0));
        cashOutOfferField = Theme.textField("", 6);
        cashOutOfferField.addActionListener(e -> mainFrame.setCashOutOffer(cashOutOfferField.getText()));
        row.add(labeled("Oferta do casino (€)", null, cashOutOfferField), BorderLayout.CENTER);
        FlatButton evaluate = new FlatButton("Avaliar", FlatButton.Style.NEUTRAL);
        evaluate.addActionListener(e -> mainFrame.setCashOutOffer(cashOutOfferField.getText()));
        JPanel wrap = Theme.transparent(new BorderLayout());
        wrap.add(evaluate, BorderLayout.SOUTH);
        row.add(wrap, BorderLayout.EAST);
        content.add(row, gbc);

        cashOutOfferLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
        cashOutContinuationLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
        cashOutRecommendationLabel = Theme.label(" ", Theme.BODY_BOLD, Theme.TEXT);
        gbc.insets = new Insets(10, 2, 0, 0);
        content.add(cashOutOfferLabel, gbc);
        gbc.insets = new Insets(2, 2, 0, 0);
        content.add(cashOutContinuationLabel, gbc);
        gbc.insets = new Insets(6, 2, 0, 0);
        content.add(cashOutRecommendationLabel, gbc);

        cashOutCard.add(content, BorderLayout.CENTER);
        cashOutCard.setVisible(false);
        return cashOutCard;
    }

    /*
     * Diálogo para resolver uma mão de split: resultado de cada uma das 2 mãos.
     */
    private void showSplitDialog() {
        JComboBox<WagerResultType> hand1Combo = new JComboBox<>(WagerResultType.values());
        JComboBox<WagerResultType> hand2Combo = new JComboBox<>(WagerResultType.values());

        JPanel panel = new JPanel(new GridLayout(0, 2, 8, 8));
        panel.setBackground(Theme.SURFACE);
        panel.add(Theme.label("Mão 1:", Theme.BODY_BOLD, Theme.TEXT));
        panel.add(hand1Combo);
        panel.add(Theme.label("Mão 2:", Theme.BODY_BOLD, Theme.TEXT));
        panel.add(hand2Combo);

        JPanel wrapper = new JPanel(new BorderLayout(0, 10));
        wrapper.setBackground(Theme.SURFACE);
        wrapper.add(panel, BorderLayout.CENTER);
        wrapper.add(Theme.label("21 depois de split paga 1:1: usa Win, não Blackjack.", Theme.SMALL, Theme.TEXT_MUTED),
                BorderLayout.SOUTH);

        int result = JOptionPane.showConfirmDialog(
                this, wrapper, "Resultado do split", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);

        if (result == JOptionPane.OK_OPTION) {
            WagerResultType first = (WagerResultType) hand1Combo.getSelectedItem();
            WagerResultType second = (WagerResultType) hand2Combo.getSelectedItem();
            if (first != null && second != null) {
                mainFrame.registerSplitSettlement(first, second, getStakeText());
            }
        }
    }

    // ---------------------------------------------------------------------
    // Pequenos helpers de layout
    // ---------------------------------------------------------------------

    private static GridBagConstraints vertical() {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = GridBagConstraints.RELATIVE;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        return gbc;
    }

    private static JPanel stack(JComponent... components) {
        JPanel panel = Theme.transparent(new GridBagLayout());
        GridBagConstraints gbc = vertical();
        for (int i = 0; i < components.length; i++) {
            gbc.insets = new Insets(i == 0 ? 0 : 18, 0, 0, 0);
            panel.add(components[i], gbc);
        }
        gbc.weighty = 1.0;
        gbc.insets = new Insets(0, 0, 0, 0);
        panel.add(Box.createVerticalGlue(), gbc);
        return panel;
    }

    /*
     * Coluna de largura fixa; a altura acompanha o conteúdo
     * (ex.: quando o cartão de cash out aparece).
     */
    private static JComponent fixedWidth(JComponent component, int width) {
        JPanel wrap = new JPanel(new BorderLayout()) {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(width, component.getPreferredSize().height);
            }

            @Override
            public Dimension getMinimumSize() {
                return new Dimension(width, component.getMinimumSize().height);
            }
        };
        wrap.setOpaque(false);
        wrap.add(component, BorderLayout.CENTER);
        return wrap;
    }

    private static JComponent tile(String caption, JLabel value) {
        RoundedPanel tile = new RoundedPanel(Theme.INPUT, Theme.BORDER, 14);
        tile.setLayout(new BorderLayout(0, 2));
        tile.setBorder(new EmptyBorder(10, 14, 10, 14));
        tile.add(Theme.label(caption.toUpperCase(), Theme.SMALL_BOLD, Theme.TEXT_MUTED), BorderLayout.NORTH);
        tile.add(value, BorderLayout.CENTER);
        return tile;
    }

    private static JComponent bankTile(String caption, JLabel balance, JLabel profit) {
        JPanel values = Theme.transparent(new GridLayout(0, 1, 0, 2));
        values.add(balance);
        values.add(profit);
        RoundedPanel tile = new RoundedPanel(Theme.INPUT, Theme.BORDER, 14);
        tile.setLayout(new BorderLayout(0, 4));
        tile.setBorder(new EmptyBorder(10, 12, 10, 12));
        tile.add(Theme.label(caption.toUpperCase(), Theme.SMALL_BOLD, Theme.TEXT_MUTED), BorderLayout.NORTH);
        tile.add(values, BorderLayout.CENTER);
        return tile;
    }

    private static JComponent stat(String caption, JLabel value) {
        JPanel panel = Theme.transparent(new BorderLayout(0, 2));
        panel.add(Theme.label(caption, Theme.SMALL, Theme.TEXT_MUTED), BorderLayout.NORTH);
        panel.add(value, BorderLayout.CENTER);
        return panel;
    }

    private static JComponent labeled(String caption, String hint, JComponent field) {
        JPanel panel = Theme.transparent(new BorderLayout(0, 4));
        JPanel captions = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 0, 0));
        captions.add(Theme.label(caption, Theme.SMALL_BOLD, Theme.TEXT_MUTED));
        if (hint != null) {
            captions.add(Theme.label("   " + hint, Theme.SMALL, Theme.TEXT_DIM));
        }
        panel.add(captions, BorderLayout.NORTH);
        panel.add(field, BorderLayout.CENTER);
        return panel;
    }

    // ---------------------------------------------------------------------
    // API usada pelo MainFrame
    // ---------------------------------------------------------------------

    /*
     * Sincroniza modo de contagem e baralhos restantes com o estado do MainFrame,
     * sem disparar os listeners.
     */
    public void syncTopControls(CalculationMode mode, double decksRemaining, Rules rules) {
        syncingControls = true;
        try {
            modeControl.setSelected(mode);
            SpinnerNumberModel model = (SpinnerNumberModel) decksRemainingSpinner.getModel();
            model.setMaximum((double) rules.getNumberOfDecks());
            decksRemainingSpinner.setValue(Math.min(decksRemaining, rules.getNumberOfDecks()));
            applyModeVisibility(mode);
        } finally {
            syncingControls = false;
        }
    }

    private void applyModeVisibility(CalculationMode mode) {
        boolean exact = mode == CalculationMode.EXACT_COMPOSITION;
        plusButton.setEnabled(!exact);
        minusButton.setEnabled(!exact);
        decksRemainingSpinner.setVisible(!exact);
        exactDecksLabel.setVisible(exact);
        countHintLabel.setText(exact
                ? "Conta pelas cartas que escreves na mesa."
                : "+1 nas cartas 2–6 · −1 nos 10, figuras e ases");
        exposedCardsField.setEnabled(exact);
        decksRemainingRow.revalidate();
    }

    public void syncCurrentHandInputs(String playerHand, String dealerCard) {
        playerHandField.setText(playerHand == null ? "" : playerHand);
        dealerCardField.setText(dealerCard == null ? "" : dealerCard);
    }

    public void clearCurrentHandInputs() {
        playerHandField.setText("");
        dealerCardField.setText("");
        cashOutOfferField.setText("");
    }

    public void clearObservedCardsInput() {
        exposedCardsField.setText("");
    }

    public void syncCashOutEnabled(boolean enabled) {
        cashOutCard.setVisible(enabled);
        if (!enabled) {
            cashOutOfferField.setText("");
            clearCashOutEvaluation();
        }
        revalidate();
    }

    /*
     * Valores null mostram "-" (ex.: enquanto a vantagem ainda está a ser calculada).
     * Probabilidades em fração (0..1); edge em %.
     */
    public void updateCountLabels(int runningCount,
                                  double trueCount,
                                  Double playerEdgePercent,
                                  Double winProbability,
                                  Double pushProbability,
                                  Double loseProbability) {
        runningCountLabel.setText(String.format(Locale.US, "%+d", runningCount).replace("+0", "0"));
        runningCountLabel.setForeground(Theme.colorForSigned(runningCount));
        trueCountLabel.setText(String.format(Locale.US, "%+.2f", trueCount).replace("+0.00", "0.00"));
        trueCountLabel.setForeground(Theme.colorForSigned(trueCount));

        if (playerEdgePercent != null) {
            setEdge(playerEdgePercent);
        }
    }

    public void updateKnownExactState(Double playerEdgePercent, double trueCount, double decksRemaining) {
        exactDecksLabel.setText(String.format(Locale.US, "%.2f", decksRemaining));
        if (playerEdgePercent != null) {
            setEdge(playerEdgePercent);
        }
    }

    public void clearKnownExactState() {
        exactDecksLabel.setText("-");
    }

    private void setEdge(double edgePercent) {
        playerEdgeLabel.setText(String.format(Locale.US, "%+.2f%%", edgePercent));
        playerEdgeLabel.setForeground(Theme.colorForSigned(edgePercent));
    }

    public void updateNextHandOutlook(double win, double push, double lose) {
        outlookBar.setValue(win - lose, win, push, lose, false);
        outlookDetailLabel.setText(String.format(Locale.US,
                "Ganha %.1f%%  ·  Empata %.1f%%  ·  Perde %.1f%%", win * 100, push * 100, lose * 100));
    }

    public void clearNextHandOutlook() {
        outlookBar.clear();
        outlookDetailLabel.setText(" ");
        playerEdgeLabel.setText("-");
        playerEdgeLabel.setForeground(Theme.TEXT);
    }

    public void clearAnalysis(String message) {
        bestActionLabel.setText("—");
        bestEvLabel.setText(" ");
        chartLabel.setText(" ");
        insuranceLabel.setText(" ");
        noteLabel.setText(" ");
        engineLabel.setText(" ");
        for (EvBar bar : actionBars.values()) {
            bar.clear();
        }
        analysisMessageLabel.setForeground(Theme.TEXT_MUTED);
        analysisMessageLabel.setText(message == null ? " " : message);
    }

    public void showCalculating() {
        noteLabel.setText("A calcular…");
        analysisMessageLabel.setText(" ");
    }

    public void updateAnalysis(HandAnalysisResult result) {
        if (result == null) {
            clearAnalysis("Sem análise disponível.");
            return;
        }

        Action best = result.getBestAction();
        bestActionLabel.setText(best == null ? "—" : actionName(best).toUpperCase());

        ActionOutcome bestOutcome = result.getBestOutcome();
        if (bestOutcome != null && bestOutcome.isLegal()) {
            bestEvLabel.setText(String.format(Locale.US, "EV %+.3f", bestOutcome.getEv()));
            bestEvLabel.setForeground(Theme.colorForSigned(bestOutcome.getEv()));
        } else {
            bestEvLabel.setText(" ");
        }

        for (Map.Entry<Action, EvBar> entry : actionBars.entrySet()) {
            ActionOutcome outcome = result.getOutcomes().get(entry.getKey());
            EvBar bar = entry.getValue();
            if (outcome == null) {
                bar.clear();
            } else if (!outcome.isLegal()) {
                bar.setIllegal();
            } else {
                bar.setValue(outcome.getEv(),
                        outcome.getWinProbability(),
                        outcome.getPushProbability(),
                        outcome.getLoseProbability(),
                        entry.getKey() == best);
            }
        }

        String chart = result.getChartDescription();
        chartLabel.setText(chart == null ? " " : "Tabela de estratégia: " + chart);

        InsuranceOffer insurance = result.getInsurance();
        if (insurance != null) {
            insuranceLabel.setText(String.format(Locale.US,
                    "Seguro: %s  (%.1f%% de o dealer ter 10, precisa de 33.3%%; EV %+.3f)",
                    insurance.recommended() ? "TOMAR" : "recusar",
                    insurance.tenProbability() * 100.0,
                    insurance.evPerUnit()));
            insuranceLabel.setForeground(insurance.recommended() ? Theme.POSITIVE : Theme.INFO);
        } else {
            insuranceLabel.setText(" ");
        }

        String note = result.getNote();
        noteLabel.setText(note == null || note.isBlank() ? " " : note);
        engineLabel.setText(result.getEngineDescription() == null ? " " : "Motor: " + result.getEngineDescription());
        analysisMessageLabel.setText(" ");
    }

    public void showAnalysisError(String message) {
        noteLabel.setText(" ");
        analysisMessageLabel.setForeground(Theme.NEGATIVE);
        analysisMessageLabel.setText("⚠  " + message);
    }

    public void updateCashOutEvaluation(double offer, double continuationValue, boolean shouldCashOut) {
        cashOutOfferLabel.setText("Oferta: " + formatMoney(offer));
        cashOutContinuationLabel.setText("Valor esperado de continuar: " + formatMoney(continuationValue));
        cashOutRecommendationLabel.setText(shouldCashOut ? "ACEITAR o cash out" : "CONTINUAR a jogar");
        cashOutRecommendationLabel.setForeground(shouldCashOut ? Theme.WARNING : Theme.POSITIVE);
    }

    public void clearCashOutEvaluation() {
        cashOutOfferLabel.setText(" ");
        cashOutContinuationLabel.setText(" ");
        cashOutRecommendationLabel.setText(" ");
    }

    public void updateBankrollInfo(BetSizingConfig config,
                                   SessionStats stats,
                                   BetDecision decision,
                                   double latestEdge,
                                   List<String> riskWarnings) {
        if (config != null) {
            BettingPlan plan = config.getPlan();
            String bets = plan.method().getType() == BettingMethod.Type.FLAT || plan.maxBet() <= plan.minBet()
                    ? plainMoney(plan.minBet())
                    : plainMoney(plan.minBet()) + " – " + plainMoney(plan.maxBet());
            betLimitsLabel.setText(plan.method().getLabel() + " · " + bets
                    + " · máx. " + BettingAdvisor.number(plan.maxFractionOfBankroll() * 100.0) + "% da banca");

            boolean risky = !riskWarnings.isEmpty();
            minEdgeLabel.setText("Vantagem mínima " + BettingAdvisor.number(plan.minEdgePercent()) + "%"
                    + (risky ? " · ⚠ mais risco que o sugerido" : ""));
            minEdgeLabel.setForeground(risky ? Theme.WARNING : Theme.TEXT_DIM);
            minEdgeLabel.setToolTipText(risky
                    ? "<html>" + String.join("<br>", riskWarnings) + "<br>São as tuas regras: cumpri-las conta como jogar bem.</html>"
                    : null);
        }

        if (stats != null) {
            currentBankrollLabel.setText(formatMoney(stats.getCurrentBankroll()));
            double profit = stats.getProfit();
            sessionProfitLabel.setText((profit > 0 ? "+" : "") + formatMoney(profit));
            sessionProfitLabel.setForeground(Theme.colorForSigned(profit));

            roundsLabel.setText(String.valueOf(stats.getRoundsResolved()));
            handsLabel.setText(String.valueOf(stats.getHandsResolved()));
            winsLabel.setText(String.valueOf(stats.getWins()));
            lossesLabel.setText(String.valueOf(stats.getLosses()));
            pushesLabel.setText(String.valueOf(stats.getPushes()));
            blackjacksLabel.setText(String.valueOf(stats.getBlackjacks()));
            doublesLabel.setText(stats.getDoubleWins() + "/" + stats.getDoubleLosses() + "/" + stats.getDoublePushes());
            splitsLabel.setText(String.valueOf(stats.getSplitRounds()));
        }

        if (decision != null) {
            boolean play = decision.shouldPlay();
            recommendedBetLabel.setText(play ? formatMoney(decision.getRecommendedBet()) : "Não apostar");
            recommendedBetLabel.setForeground(play ? Theme.GOLD : Theme.TEXT_MUTED);
            shouldPlayLabel.setText(play ? "● JOGAR" : "● ESPERAR");
            shouldPlayLabel.setForeground(play ? Theme.POSITIVE : Theme.WARNING);
            betReasonLabel.setText("<html><body style='width:270px'>" + escape(decision.getReason()) + "</body></html>");
        } else {
            recommendedBetLabel.setText("-");
            shouldPlayLabel.setText(" ");
            betReasonLabel.setText(" ");
        }
    }

    public String getStakeText() {
        return stakeField.getText();
    }

    /*
     * Mão nova: o valor apostado volta a ser o que a app manda.
     */
    public void resetBetChoice() {
        betChoiceTouched = false;
        syncingInsurance = true;
        try {
            insuranceField.setText("0");
        } finally {
            syncingInsurance = false;
        }
    }

    /*
     * indication: a indicação que conta para esta mão.
     * fixed: true se já ficou fixa (não muda com as cartas desta mão).
     */
    public void updateBetChoice(BetDecision indication, boolean fixed) {
        boolean play = indication.shouldPlay();
        indicationLabel.setText((fixed ? "Nesta mão a app disse: " : "A app diz: ")
                + (play ? "apostar " + formatMoney(indication.getRecommendedBet()) : "esperar"));
        indicationLabel.setForeground(play ? Theme.POSITIVE : Theme.WARNING);

        if (!betChoiceTouched) {
            syncingBetChoice = true;
            try {
                stakeField.setText(play ? String.format(Locale.US, "%.2f", indication.getRecommendedBet()) : "0");
            } finally {
                syncingBetChoice = false;
            }
        }

        Double stake = MainFrame.parseStakeOrNull(getStakeText());
        if (stake == null) {
            betEffectLabel.setText("Valor inválido: escreve um número, ou 0.");
            betEffectLabel.setForeground(Theme.NEGATIVE);
            return;
        }
        BetCheck check = BetCheck.of(play, indication.getRecommendedBet(), stake);
        betEffectLabel.setText(switch (check) {
            case FOLLOWED -> play ? "✓ Jogar bem" : "✓ Jogar bem: não apostar";
            case OVER -> "Jogar mal: mais do que devias";
            case UNDER -> "Jogar mal: menos do que devias";
            case SHOULD_WAIT -> "Jogar mal: devias esperar";
            case SKIPPED -> "Jogar mal: devias apostar";
        });
        betEffectLabel.setForeground(check == BetCheck.FOLLOWED ? Theme.POSITIVE : Theme.WARNING);
    }

    public void updateComparison(SessionStats stats, BetComparison comparison) {
        BetComparison.Side method = comparison.getMethod();
        BetComparison.Side deviation = comparison.getDeviation();

        double initial = stats.getInitialBankroll();
        goodBankLabel.setText(formatMoney(initial + method.getProfit()));
        setProfit(goodBankProfitLabel, method.getProfit());
        badBankLabel.setText(formatMoney(initial + deviation.getProfit()));
        setProfit(badBankProfitLabel, deviation.getProfit());
        banksHintLabel.setText("Todas começam em " + formatMoney(initial) + ". Lucro total = bem + mal.");

        setProfit(methodProfitLabel, method.getProfit());
        methodCountsLabel.setText(sideCounts(method));
        methodWaitsLabel.setText("Esperaste quando devias: " + comparison.getGoodWaits());

        setProfit(deviationProfitLabel, deviation.getProfit());
        deviationCountsLabel.setText(sideCounts(deviation));
        deviationTypesLabel.setText("A mais: " + comparison.getCount(BetCheck.OVER)
                + "  ·  a menos: " + comparison.getCount(BetCheck.UNDER)
                + "  ·  devias esperar: " + comparison.getCount(BetCheck.SHOULD_WAIT));
        deviationSkippedLabel.setText("Não apostaste e devias: " + comparison.getCount(BetCheck.SKIPPED));

        BetComparison.Insurance insurance = comparison.getInsurance();
        insuranceStatsLabel.setVisible(!insurance.isEmpty());
        insuranceStatsLabel.setText("<html>Seguros: " + signedMoney(insurance.getProfit()) + "<br>bem " + insurance.getGood()
                + "  ·  mal " + insurance.getBad() + "  ·  devias ter tomado " + insurance.getMissed() + "</html>");

        double always = comparison.getAlwaysMethodProfit();
        alwaysMethodLabel.setText(formatMoney(initial + always) + "  (" + signedMoney(always) + ")");
    }

    private static void setProfit(JLabel label, double profit) {
        label.setText(signedMoney(profit));
        label.setForeground(Theme.colorForSigned(profit));
    }

    private static String sideCounts(BetComparison.Side side) {
        return side.getBets() + (side.getBets() == 1 ? " aposta" : " apostas")
                + "  ·  ganhas " + side.getWins() + ", perdidas " + side.getLosses() + ", push " + side.getPushes();
    }

    private static String signedMoney(double value) {
        double rounded = Math.round(value * 100.0) / 100.0;
        return (rounded > 0 ? "+" : "") + formatMoney(rounded);
    }

    private static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String plainMoney(double value) {
        if (Math.abs(value - Math.round(value)) < 1e-9) {
            return Math.round(value) + "€";
        }
        return String.format(Locale.US, "%.2f€", value);
    }

    private static String formatMoney(double value) {
        return String.format(Locale.US, "%.2f €", value);
    }
}
