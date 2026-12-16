package ui;

import model.BetDecision;
import model.BetSizingConfig;
import model.Action;
import model.ActionOutcome;
import model.CalculationMode;
import model.DoubleRule;
import model.HandAnalysisResult;
import model.HoleCardRule;
import model.Rules;
import model.SessionStats;
import model.WagerResultType;

import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.util.Locale;
import java.util.Map;

/*
 * Painel principal da UI.
 *
 * Responsabilidades:
 * - construir todos os sub-painéis (controlos gerais, mão atual,
 *   cartas expostas, contagem, análise, cash out, bankroll/sessão)
 * - expor métodos "update", "clear" e "sync" para o MainFrame
 *   atualizar a UI sem o painel ter lógica de negócio própria
 *
 * O painel não decide nada sozinho: só reencaminha ações do
 * utilizador (cliques, texto) para o MainFrame, e reflete o
 * estado que o MainFrame lhe manda.
 */
public class CountPanel extends JPanel {

    private final MainFrame mainFrame;

    // Evita que listeners disparem chamadas ao MainFrame quando estamos
    // apenas a sincronizar a UI a partir do estado guardado (loadPersistedState).
    private boolean syncingControls = false;

    private JComboBox<String> modeCombo;
    private JButton plusButton;
    private JButton minusButton;
    private JButton resetButton;

    private JSpinner totalDecksSpinner;
    private JSpinner decksRemainingSpinner;

    private JComboBox<String> soft17Combo;
    private JCheckBox surrenderCheckBox;
    private JCheckBox dasCheckBox;
    private JCheckBox surrenderVsAceCheckBox;
    private JComboBox<String> payoutCombo;
    private JComboBox<HoleCardRule> holeCardCombo;
    private JComboBox<DoubleRule> doubleRuleCombo;
    private JComboBox<String> maxSplitHandsCombo;
    private JCheckBox resplitAcesCheckBox;
    private JCheckBox hitSplitAcesCheckBox;

    private JTextField playerHandField;
    private JTextField dealerCardField;
    private JButton confirmCurrentHandButton;
    private JButton endCurrentHandButton;

    private JTextField exposedCardsField;
    private JButton addExposedCardsButton;

    private JLabel runningCountLabel;
    private JLabel trueCountLabel;
    private JLabel playerEdgeLabel;
    private JLabel winLabel;
    private JLabel pushLabel;
    private JLabel loseLabel;

    private JLabel knownPlayerEdgeLabel;
    private JLabel knownTrueCountLabel;
    private JLabel knownDecksRemainingLabel;

    private JLabel nextWinLabel;
    private JLabel nextPushLabel;
    private JLabel nextLoseLabel;

    private JLabel bestActionLabel;
    private JLabel bestEvLabel;
    private JLabel engineLabel;
    private JLabel standLabel;
    private JLabel hitLabel;
    private JLabel doubleLabel;
    private JLabel splitLabel;
    private JLabel surrenderLabel;
    private JLabel analysisMessageLabel;
    private JLabel chartLabel;
    private JLabel insuranceLabel;
    private JLabel noteLabel;

    // --- Cash Out ---
    // checkbox liga/desliga a funcionalidade consoante o casino a tenha ou não
    private JCheckBox cashOutEnabledCheckBox;
    private JTextField cashOutOfferField;
    private JButton evaluateCashOutButton;
    private JLabel cashOutOfferLabel;
    private JLabel cashOutContinuationLabel;
    private JLabel cashOutRecommendationLabel;

    private JTextField bankrollInitialField;
    private JTextField minBetField;
    private JTextField maxBetField;
    private JTextField chipStepField;
    private JTextField minEdgeField;
    private JTextField bankrollCapPercentField;

    private JButton applySessionConfigButton;
    private JButton newSettingButton;

    private JButton winResultButton;
    private JButton lossResultButton;
    private JButton pushResultButton;
    private JButton blackjackResultButton;
    private JButton doubleWinButton;
    private JButton doubleLossButton;
    private JButton doublePushButton;
    private JButton splitCustomButton;

    private JLabel sessionCurrentEdgeLabel;
    private JLabel currentBankrollLabel;
    private JLabel sessionProfitLabel;
    private JLabel roundsResolvedLabel;
    private JLabel handsResolvedLabel;
    private JLabel sessionWinsLabel;
    private JLabel sessionLossesLabel;
    private JLabel sessionPushesLabel;
    private JLabel sessionBlackjacksLabel;
    private JLabel sessionDoubleWinsLabel;
    private JLabel sessionDoubleLossesLabel;
    private JLabel sessionDoublePushesLabel;
    private JLabel sessionSplitRoundsLabel;
    private JLabel recommendedBetLabel;
    private JLabel shouldPlayLabel;
    private JLabel betReasonLabel;

    public CountPanel(MainFrame mainFrame) {
        this.mainFrame = mainFrame;

        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        // Ordem visual de cima para baixo na janela
        add(buildTopControlPanel());
        add(buildRulesPanel());
        add(buildExactHandPanel());
        add(buildObservedCardsPanel());
        add(buildSummaryPanel());
        add(buildKnownExactStatePanel());
        add(buildNextHandOutlookPanel());
        add(buildAnalysisPanel());   // inclui o painel de Cash Out lá dentro
        add(buildBankrollPanel());
    }

    /*
     * Painel do topo: modo de cálculo, contagem manual (+1/-1/reset),
     * número de decks, decks restantes, regras da mesa (soft17, surrender, DAS).
     */
    private JPanel buildTopControlPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));

        modeCombo = new JComboBox<>(new String[]{
                "Approx shoe from count",
                "Exact composition"
        });

        plusButton = new JButton("+1");
        minusButton = new JButton("-1");
        resetButton = new JButton("Reset");

        totalDecksSpinner = new JSpinner(new SpinnerNumberModel(6, 1, 8, 1));
        decksRemainingSpinner = new JSpinner(new SpinnerNumberModel(6.0, 0.5, 8.0, 0.5));

        soft17Combo = new JComboBox<>(new String[]{"S17", "H17"});
        surrenderCheckBox = new JCheckBox("Surrender");
        dasCheckBox = new JCheckBox("DAS", true);

        panel.add(new JLabel("Mode:"));
        panel.add(modeCombo);
        panel.add(plusButton);
        panel.add(minusButton);
        panel.add(resetButton);

        panel.add(new JLabel("Total Decks:"));
        panel.add(totalDecksSpinner);

        panel.add(new JLabel("Decks Remaining:"));
        panel.add(decksRemainingSpinner);

        panel.add(new JLabel("Soft 17:"));
        panel.add(soft17Combo);

        panel.add(surrenderCheckBox);
        panel.add(dasCheckBox);

        // Cada listener ignora o evento se estivermos a sincronizar (ver syncingControls)
        modeCombo.addActionListener(e -> {
            if (syncingControls) {
                return;
            }
            if (modeCombo.getSelectedIndex() == 0) {
                mainFrame.setCalculationMode(CalculationMode.TC_APPROX_SHOE);
            } else {
                mainFrame.setCalculationMode(CalculationMode.EXACT_COMPOSITION);
            }
        });

        plusButton.addActionListener(e -> mainFrame.incrementCount());
        minusButton.addActionListener(e -> mainFrame.decrementCount());
        resetButton.addActionListener(e -> mainFrame.resetShoeOnly());

        totalDecksSpinner.addChangeListener(e -> {
            if (syncingControls) {
                return;
            }
            mainFrame.setTotalDecks((Integer) totalDecksSpinner.getValue());
        });

        decksRemainingSpinner.addChangeListener(e -> {
            if (syncingControls) {
                return;
            }
            mainFrame.setDecksRemaining((Double) decksRemainingSpinner.getValue());
        });

        soft17Combo.addActionListener(e -> {
            if (syncingControls) {
                return;
            }
            boolean dealerHitsSoft17 = "H17".equals(soft17Combo.getSelectedItem());
            mainFrame.setDealerHitsSoft17(dealerHitsSoft17);
        });

        surrenderCheckBox.addActionListener(e -> {
            if (syncingControls) {
                return;
            }
            mainFrame.setSurrenderAllowed(surrenderCheckBox.isSelected());
        });

        dasCheckBox.addActionListener(e -> {
            if (syncingControls) {
                return;
            }
            mainFrame.setDoubleAfterSplitAllowed(dasCheckBox.isSelected());
        });

        return panel;
    }

    /*
     * Regras da mesa que mudam os cálculos: pagamento do blackjack,
     * hole card (peek / ENHC / OBO), restrições de double, re-split,
     * e se o surrender é permitido contra Ás ("desistir" português não é).
     */
    private JPanel buildRulesPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panel.setBorder(new TitledBorder("Regras da mesa"));

        payoutCombo = new JComboBox<>(PAYOUT_LABELS);
        holeCardCombo = new JComboBox<>(HoleCardRule.values());
        doubleRuleCombo = new JComboBox<>(DoubleRule.values());
        maxSplitHandsCombo = new JComboBox<>(new String[]{"2 mãos (sem re-split)", "3 mãos", "4 mãos"});
        maxSplitHandsCombo.setSelectedIndex(2);
        resplitAcesCheckBox = new JCheckBox("Re-split de ases");
        hitSplitAcesCheckBox = new JCheckBox("Hit em ases separados");
        surrenderVsAceCheckBox = new JCheckBox("Surrender vs Ás", true);

        panel.add(new JLabel("BJ paga:"));
        panel.add(payoutCombo);
        panel.add(new JLabel("Hole card:"));
        panel.add(holeCardCombo);
        panel.add(doubleRuleCombo);
        panel.add(new JLabel("Split até:"));
        panel.add(maxSplitHandsCombo);
        panel.add(resplitAcesCheckBox);
        panel.add(hitSplitAcesCheckBox);
        panel.add(surrenderVsAceCheckBox);

        payoutCombo.addActionListener(e -> {
            if (!syncingControls) {
                mainFrame.setBlackjackPayout(PAYOUT_VALUES[payoutCombo.getSelectedIndex()]);
            }
        });
        holeCardCombo.addActionListener(e -> {
            if (!syncingControls) {
                mainFrame.setHoleCardRule((HoleCardRule) holeCardCombo.getSelectedItem());
            }
        });
        doubleRuleCombo.addActionListener(e -> {
            if (!syncingControls) {
                mainFrame.setDoubleRule((DoubleRule) doubleRuleCombo.getSelectedItem());
            }
        });
        maxSplitHandsCombo.addActionListener(e -> {
            if (!syncingControls) {
                mainFrame.setMaxSplitHands(maxSplitHandsCombo.getSelectedIndex() + 2);
            }
        });
        resplitAcesCheckBox.addActionListener(e -> {
            if (!syncingControls) {
                mainFrame.setResplitAcesAllowed(resplitAcesCheckBox.isSelected());
            }
        });
        hitSplitAcesCheckBox.addActionListener(e -> {
            if (!syncingControls) {
                mainFrame.setHitSplitAcesAllowed(hitSplitAcesCheckBox.isSelected());
            }
        });
        surrenderVsAceCheckBox.addActionListener(e -> {
            if (!syncingControls) {
                mainFrame.setSurrenderVsAceAllowed(surrenderVsAceCheckBox.isSelected());
            }
        });

        return panel;
    }

    private static final String[] PAYOUT_LABELS = {"3:2", "6:5", "1:1"};
    private static final double[] PAYOUT_VALUES = {1.5, 1.2, 1.0};

    /*
     * "Current Hand": onde o utilizador insere a mão do jogador e a
     * upcard do dealer, e confirma/termina a mão.
     */
    private JPanel buildExactHandPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(new TitledBorder("Current Hand"));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        playerHandField = new JTextField(12);
        dealerCardField = new JTextField(8);

        confirmCurrentHandButton = new JButton("Confirm Current Hand");
        endCurrentHandButton = new JButton("End Current Hand");

        gbc.gridx = 0;
        gbc.gridy = 0;
        panel.add(new JLabel("Player hand:"), gbc);

        gbc.gridx = 1;
        panel.add(playerHandField, gbc);

        gbc.gridx = 2;
        panel.add(new JLabel("Dealer upcard:"), gbc);

        gbc.gridx = 3;
        panel.add(dealerCardField, gbc);

        gbc.gridx = 1;
        gbc.gridy = 1;
        panel.add(confirmCurrentHandButton, gbc);

        gbc.gridx = 3;
        panel.add(endCurrentHandButton, gbc);

        confirmCurrentHandButton.addActionListener(e ->
                mainFrame.confirmCurrentHand(
                        playerHandField.getText(),
                        dealerCardField.getText()
                ));

        endCurrentHandButton.addActionListener(e -> {
            mainFrame.endCurrentHand();
            playerHandField.setText("");
            dealerCardField.setText("");
        });

        return panel;
    }

    /*
     * "Observed Cards": para registar cartas vistas mas que não fazem
     * parte da mão atual (ex.: cartas de outros jogadores na mesa),
     * de forma a manter o shoe exato atualizado.
     */
    private JPanel buildObservedCardsPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(new TitledBorder("Observed Cards"));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        exposedCardsField = new JTextField(20);
        addExposedCardsButton = new JButton("Add Exposed Cards");
        addExposedCardsButton.setPreferredSize(new Dimension(170, 32));

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0.0;
        panel.add(new JLabel("New exposed cards:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.0;
        panel.add(exposedCardsField, gbc);

        gbc.gridx = 2;
        gbc.weightx = 0.0;
        panel.add(addExposedCardsButton, gbc);

        gbc.gridx = 3;
        gbc.weightx = 1.0;
        panel.add(Box.createHorizontalStrut(1), gbc);

        addExposedCardsButton.addActionListener(e -> {
            String text = exposedCardsField.getText();

            if (text == null || text.trim().isEmpty()) {
                JOptionPane.showMessageDialog(
                        this,
                        "Insere cartas antes de adicionar.",
                        "Aviso",
                        JOptionPane.WARNING_MESSAGE
                );
                return;
            }

            mainFrame.addExposedCards(text);
            exposedCardsField.setText("");
        });

        return panel;
    }

    /*
     * "Manual Summary": contagem manual (Hi-Lo) e edge estimado
     * quando o modo é "Approx shoe from count".
     */
    private JPanel buildSummaryPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panel.setBorder(new TitledBorder("Manual Summary"));

        runningCountLabel = new JLabel("Running: 0");
        trueCountLabel = new JLabel("TC: 0.00");
        playerEdgeLabel = new JLabel("Player Edge: 0.00%");
        winLabel = new JLabel("W: 0.0%");
        pushLabel = new JLabel("P: 0.0%");
        loseLabel = new JLabel("L: 0.0%");

        panel.add(runningCountLabel);
        panel.add(Box.createHorizontalStrut(12));
        panel.add(trueCountLabel);
        panel.add(Box.createHorizontalStrut(12));
        panel.add(playerEdgeLabel);
        panel.add(Box.createHorizontalStrut(12));
        panel.add(winLabel);
        panel.add(Box.createHorizontalStrut(12));
        panel.add(pushLabel);
        panel.add(Box.createHorizontalStrut(12));
        panel.add(loseLabel);

        return panel;
    }

    /*
     * "Exact Shoe State": edge exato, TC exato e decks restantes
     * calculados a partir de todas as cartas conhecidas (modo Exact composition).
     */
    private JPanel buildKnownExactStatePanel() {
        JPanel panel = new JPanel(new GridLayout(1, 3, 10, 10));
        panel.setBorder(new TitledBorder("Exact Shoe State"));

        knownPlayerEdgeLabel = centerLabel("Player Edge: -");
        knownTrueCountLabel = centerLabel("Known TC: -");
        knownDecksRemainingLabel = centerLabel("Decks Remaining: -");

        panel.add(wrapCard(knownPlayerEdgeLabel));
        panel.add(wrapCard(knownTrueCountLabel));
        panel.add(wrapCard(knownDecksRemainingLabel));

        return panel;
    }

    /*
     * "Next Hand Outlook": estimativa de W/P/L para a PRÓXIMA mão
     * (ainda não a mão atual em análise).
     */
    private JPanel buildNextHandOutlookPanel() {
        JPanel panel = new JPanel(new GridLayout(1, 3, 10, 10));
        panel.setBorder(new TitledBorder("Next Hand Outlook"));

        nextWinLabel = centerLabel("Next W: -");
        nextPushLabel = centerLabel("Next P: -");
        nextLoseLabel = centerLabel("Next L: -");

        panel.add(wrapCard(nextWinLabel));
        panel.add(wrapCard(nextPushLabel));
        panel.add(wrapCard(nextLoseLabel));

        return panel;
    }

    /*
     * "Analysis": resultado da análise da mão atual (Best/Best EV/Engine
     * + EV de cada ação) e, por baixo, o painel de Cash Out.
     */
    private JPanel buildAnalysisPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(new TitledBorder("Analysis"));

        JPanel top = new JPanel(new GridLayout(6, 1));
        bestActionLabel = centerLabel("Best: -");
        bestEvLabel = centerLabel("Best EV: -");
        engineLabel = centerLabel("Engine: -");
        chartLabel = new JLabel("Tabela: -", SwingConstants.CENTER);
        insuranceLabel = new JLabel(" ", SwingConstants.CENTER);
        noteLabel = new JLabel(" ", SwingConstants.CENTER);
        noteLabel.setForeground(Color.DARK_GRAY);

        top.add(bestActionLabel);
        top.add(bestEvLabel);
        top.add(engineLabel);
        top.add(chartLabel);
        top.add(insuranceLabel);
        top.add(noteLabel);

        JPanel actionsPanel = new JPanel(new GridLayout(2, 3, 12, 8));
        standLabel = new JLabel("Stand: -");
        hitLabel = new JLabel("Hit: -");
        doubleLabel = new JLabel("Double: -");
        splitLabel = new JLabel("Split: -");
        surrenderLabel = new JLabel("Surrender: -");

        actionsPanel.add(standLabel);
        actionsPanel.add(hitLabel);
        actionsPanel.add(doubleLabel);
        actionsPanel.add(splitLabel);
        actionsPanel.add(surrenderLabel);
        actionsPanel.add(new JLabel(""));

        JPanel cashOutPanel = buildCashOutPanel();

        analysisMessageLabel = new JLabel(" ");
        analysisMessageLabel.setHorizontalAlignment(SwingConstants.CENTER);
        analysisMessageLabel.setForeground(new Color(180, 40, 40));

        // Cash Out fica por cima da mensagem de erro/aviso da análise
        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.add(cashOutPanel, BorderLayout.NORTH);
        bottomPanel.add(analysisMessageLabel, BorderLayout.SOUTH);

        panel.add(top, BorderLayout.NORTH);
        panel.add(actionsPanel, BorderLayout.CENTER);
        panel.add(bottomPanel, BorderLayout.SOUTH);

        return panel;
    }

    /*
     * Painel de Cash Out:
     * - checkbox "Cash Out disponível" liga/desliga a funcionalidade
     *   (alguns casinos não têm esta opção)
     * - campo de texto para o valor (€) que o casino oferece nesse momento
     * - botão "Evaluate Cash Out" envia o valor ao MainFrame, que compara
     *   com o valor esperado de continuar a jogar a mão
     * - as 3 labels mostram: a oferta, o valor esperado de continuar,
     *   e a recomendação final (aceitar ou continuar)
     */
    private JPanel buildCashOutPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(new TitledBorder("Cash Out"));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        cashOutEnabledCheckBox = new JCheckBox("Cash Out disponível neste casino", false);

        cashOutOfferField = new JTextField(8);
        evaluateCashOutButton = new JButton("Evaluate Cash Out");

        cashOutOfferLabel = centerLabel("Offer: -");
        cashOutContinuationLabel = centerLabel("Continuar (valor esperado): -");
        cashOutRecommendationLabel = centerLabel("Recomendação: -");
        cashOutRecommendationLabel.setFont(cashOutRecommendationLabel.getFont().deriveFont(Font.BOLD, 16f));

        // Linha 0: checkbox a ocupar as 3 colunas
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 3;
        panel.add(cashOutEnabledCheckBox, gbc);

        // Linha 1: label + campo + botão
        gbc.gridwidth = 1;
        gbc.gridy = 1;

        gbc.gridx = 0;
        panel.add(new JLabel("Cash out offer (€):"), gbc);

        gbc.gridx = 1;
        panel.add(cashOutOfferField, gbc);

        gbc.gridx = 2;
        panel.add(evaluateCashOutButton, gbc);

        // Linha 2: resultado (offer / valor esperado / recomendação)
        JPanel resultRow = new JPanel(new GridLayout(1, 3, 10, 4));
        resultRow.add(cashOutOfferLabel);
        resultRow.add(cashOutContinuationLabel);
        resultRow.add(cashOutRecommendationLabel);

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 3;
        panel.add(resultRow, gbc);

        // Ao (des)ligar o checkbox, ativa/desativa os controlos e avisa o MainFrame
        cashOutEnabledCheckBox.addActionListener(e -> {
            boolean enabled = cashOutEnabledCheckBox.isSelected();
            setCashOutControlsEnabled(enabled);
            mainFrame.setCashOutEnabled(enabled);
        });

        evaluateCashOutButton.addActionListener(e ->
                mainFrame.setCashOutOffer(cashOutOfferField.getText()));

        // Por defeito começa desligado (nem todos os casinos têm cash out)
        setCashOutControlsEnabled(false);

        return panel;
    }

    /*
     * Ativa/desativa visualmente os controlos de cash out.
     * Quando desativa, limpa também o campo e os resultados já mostrados,
     * para não ficar informação "presa" de um casino diferente.
     */
    private void setCashOutControlsEnabled(boolean enabled) {
        cashOutOfferField.setEnabled(enabled);
        evaluateCashOutButton.setEnabled(enabled);

        if (!enabled) {
            cashOutOfferField.setText("");
            clearCashOutEvaluation();
        }
    }

    /*
     * "Bankroll / Session": configuração da banca (min/max bet, chip step,
     * edge mínima, cap da banca), botões para registar resultados de mãos,
     * e estatísticas acumuladas da sessão.
     */
    private JPanel buildBankrollPanel() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBorder(new TitledBorder("Bankroll / Session"));

        JPanel configPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        bankrollInitialField = new JTextField("50", 6);
        minBetField = new JTextField("1", 6);
        maxBetField = new JTextField("2500", 6);
        chipStepField = new JTextField("0.20", 6);
        minEdgeField = new JTextField("0.50", 6);
        bankrollCapPercentField = new JTextField("4", 6);

        applySessionConfigButton = new JButton("Apply Config");
        newSettingButton = new JButton("New Setting");

        winResultButton = new JButton("Ganhei");
        lossResultButton = new JButton("Perdi");
        pushResultButton = new JButton("Push");
        blackjackResultButton = new JButton("Blackjack");
        doubleWinButton = new JButton("Dobrei e ganhei");
        doubleLossButton = new JButton("Dobrei e perdi");
        doublePushButton = new JButton("Dobrei e push");
        splitCustomButton = new JButton("Split / custom");

        int row = 0;

        gbc.gridx = 0; gbc.gridy = row;
        configPanel.add(new JLabel("Banca inicial:"), gbc);
        gbc.gridx = 1;
        configPanel.add(bankrollInitialField, gbc);

        gbc.gridx = 2;
        configPanel.add(new JLabel("Aposta mínima:"), gbc);
        gbc.gridx = 3;
        configPanel.add(minBetField, gbc);

        gbc.gridx = 4;
        configPanel.add(new JLabel("Aposta máxima:"), gbc);
        gbc.gridx = 5;
        configPanel.add(maxBetField, gbc);

        row++;
        gbc.gridx = 0; gbc.gridy = row;
        configPanel.add(new JLabel("Ficha / step:"), gbc);
        gbc.gridx = 1;
        configPanel.add(chipStepField, gbc);

        gbc.gridx = 2;
        configPanel.add(new JLabel("Edge mínima %:"), gbc);
        gbc.gridx = 3;
        configPanel.add(minEdgeField, gbc);

        gbc.gridx = 4;
        configPanel.add(new JLabel("Cap banca %:"), gbc);
        gbc.gridx = 5;
        configPanel.add(bankrollCapPercentField, gbc);

        row++;
        gbc.gridx = 0; gbc.gridy = row;
        configPanel.add(applySessionConfigButton, gbc);

        gbc.gridx = 1;
        configPanel.add(newSettingButton, gbc);

        gbc.gridx = 2;
        configPanel.add(winResultButton, gbc);

        gbc.gridx = 3;
        configPanel.add(lossResultButton, gbc);

        gbc.gridx = 4;
        configPanel.add(pushResultButton, gbc);

        gbc.gridx = 5;
        configPanel.add(blackjackResultButton, gbc);

        row++;
        gbc.gridx = 2; gbc.gridy = row;
        configPanel.add(doubleWinButton, gbc);

        gbc.gridx = 3;
        configPanel.add(doubleLossButton, gbc);

        gbc.gridx = 4;
        configPanel.add(doublePushButton, gbc);

        gbc.gridx = 5;
        configPanel.add(splitCustomButton, gbc);

        JPanel statsPanel = new JPanel(new GridLayout(5, 3, 10, 8));

        sessionCurrentEdgeLabel = new JLabel("Edge atual: -");
        currentBankrollLabel = new JLabel("Banca atual: -");
        sessionProfitLabel = new JLabel("Lucro: -");

        roundsResolvedLabel = new JLabel("Rounds: 0");
        handsResolvedLabel = new JLabel("Hands: 0");
        sessionWinsLabel = new JLabel("Wins: 0");

        sessionLossesLabel = new JLabel("Losses: 0");
        sessionPushesLabel = new JLabel("Pushes: 0");
        sessionBlackjacksLabel = new JLabel("Blackjacks: 0");

        sessionDoubleWinsLabel = new JLabel("Double wins: 0");
        sessionDoubleLossesLabel = new JLabel("Double losses: 0");
        sessionDoublePushesLabel = new JLabel("Double pushes: 0");

        sessionSplitRoundsLabel = new JLabel("Split rounds: 0");
        shouldPlayLabel = new JLabel("Jogar? -");
        recommendedBetLabel = new JLabel("Próxima aposta: -");

        betReasonLabel = new JLabel("Motivo: -");

        statsPanel.add(sessionCurrentEdgeLabel);
        statsPanel.add(currentBankrollLabel);
        statsPanel.add(sessionProfitLabel);

        statsPanel.add(roundsResolvedLabel);
        statsPanel.add(handsResolvedLabel);
        statsPanel.add(sessionWinsLabel);

        statsPanel.add(sessionLossesLabel);
        statsPanel.add(sessionPushesLabel);
        statsPanel.add(sessionBlackjacksLabel);

        statsPanel.add(sessionDoubleWinsLabel);
        statsPanel.add(sessionDoubleLossesLabel);
        statsPanel.add(sessionDoublePushesLabel);

        statsPanel.add(sessionSplitRoundsLabel);
        statsPanel.add(shouldPlayLabel);
        statsPanel.add(recommendedBetLabel);

        JPanel bottomReasonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bottomReasonPanel.add(betReasonLabel);

        root.add(configPanel, BorderLayout.NORTH);
        root.add(statsPanel, BorderLayout.CENTER);
        root.add(bottomReasonPanel, BorderLayout.SOUTH);

        applySessionConfigButton.addActionListener(e -> applySessionConfigFromFields());
        newSettingButton.addActionListener(e -> startNewSettingFromFields());

        winResultButton.addActionListener(e -> mainFrame.registerSingleSettlement(WagerResultType.WIN));
        lossResultButton.addActionListener(e -> mainFrame.registerSingleSettlement(WagerResultType.LOSS));
        pushResultButton.addActionListener(e -> mainFrame.registerSingleSettlement(WagerResultType.PUSH));
        blackjackResultButton.addActionListener(e -> mainFrame.registerSingleSettlement(WagerResultType.BLACKJACK));
        doubleWinButton.addActionListener(e -> mainFrame.registerSingleSettlement(WagerResultType.DOUBLE_WIN));
        doubleLossButton.addActionListener(e -> mainFrame.registerSingleSettlement(WagerResultType.DOUBLE_LOSS));
        doublePushButton.addActionListener(e -> mainFrame.registerSingleSettlement(WagerResultType.DOUBLE_PUSH));
        splitCustomButton.addActionListener(e -> showSplitDialog());

        return root;
    }

    /*
     * Diálogo modal para resolver uma mão de split: pede o resultado
     * de cada uma das 2 mãos resultantes.
     */
    private void showSplitDialog() {
        JComboBox<WagerResultType> hand1Combo = new JComboBox<>(WagerResultType.values());
        JComboBox<WagerResultType> hand2Combo = new JComboBox<>(WagerResultType.values());

        JPanel panel = new JPanel(new GridLayout(3, 2, 8, 8));
        panel.add(new JLabel("Mão split 1:"));
        panel.add(hand1Combo);
        panel.add(new JLabel("Mão split 2:"));
        panel.add(hand2Combo);
        panel.add(new JLabel("Se 21 após split não pagar 3:2, usa Win em vez de Blackjack."));
        panel.add(new JLabel(""));

        int result = JOptionPane.showConfirmDialog(
                this,
                panel,
                "Resolver Split / Custom",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result == JOptionPane.OK_OPTION) {
            WagerResultType first = (WagerResultType) hand1Combo.getSelectedItem();
            WagerResultType second = (WagerResultType) hand2Combo.getSelectedItem();

            if (first != null && second != null) {
                mainFrame.registerSplitSettlement(first, second);
            }
        }
    }

    private void applySessionConfigFromFields() {
        try {
            double initialBankroll = parseField(bankrollInitialField);
            double minBet = parseField(minBetField);
            double maxBet = parseField(maxBetField);
            double chipStep = parseField(chipStepField);
            double minEdge = parseField(minEdgeField);
            double capPercent = parseField(bankrollCapPercentField) / 100.0;

            mainFrame.applySessionConfig(
                    initialBankroll,
                    minBet,
                    maxBet,
                    chipStep,
                    minEdge,
                    capPercent
            );
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erro a ler configuração da sessão: " + ex.getMessage(),
                    "Erro",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void startNewSettingFromFields() {
        try {
            double initialBankroll = parseField(bankrollInitialField);
            double minBet = parseField(minBetField);
            double maxBet = parseField(maxBetField);
            double chipStep = parseField(chipStepField);
            double minEdge = parseField(minEdgeField);
            double capPercent = parseField(bankrollCapPercentField) / 100.0;

            mainFrame.startNewSetting(
                    initialBankroll,
                    minBet,
                    maxBet,
                    chipStep,
                    minEdge,
                    capPercent
            );
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Erro a ler configuração da sessão: " + ex.getMessage(),
                    "Erro",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private double parseField(JTextField field) {
        return Double.parseDouble(field.getText().trim().replace(",", "."));
    }

    /*
     * Sincroniza os controlos do topo com o estado atual do MainFrame
     * (usado ao arrancar a app e após alterações vindas de fora, ex.: reset).
     * syncingControls evita que isto dispare os próprios listeners.
     */
    public void syncTopControls(CalculationMode mode,
                                double decksRemaining,
                                Rules rules) {
        syncingControls = true;
        try {
            modeCombo.setSelectedIndex(mode == CalculationMode.EXACT_COMPOSITION ? 1 : 0);
            totalDecksSpinner.setValue(rules.getNumberOfDecks());
            decksRemainingSpinner.setValue(decksRemaining);
            soft17Combo.setSelectedItem(rules.isDealerHitsSoft17() ? "H17" : "S17");
            surrenderCheckBox.setSelected(rules.isSurrenderAllowed());
            dasCheckBox.setSelected(rules.isDoubleAfterSplitAllowed());

            int payoutIndex = 0;
            for (int i = 0; i < PAYOUT_VALUES.length; i++) {
                if (Math.abs(PAYOUT_VALUES[i] - rules.getBlackjackPayout()) < 1e-9) {
                    payoutIndex = i;
                }
            }
            payoutCombo.setSelectedIndex(payoutIndex);
            holeCardCombo.setSelectedItem(rules.getHoleCardRule());
            doubleRuleCombo.setSelectedItem(rules.getDoubleRule());
            maxSplitHandsCombo.setSelectedIndex(Math.max(0, Math.min(2, rules.getMaxSplitHands() - 2)));
            resplitAcesCheckBox.setSelected(rules.isResplitAcesAllowed());
            hitSplitAcesCheckBox.setSelected(rules.isHitSplitAcesAllowed());
            surrenderVsAceCheckBox.setSelected(rules.isSurrenderVsAceAllowed());
        } finally {
            syncingControls = false;
        }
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
        runningCountLabel.setText("Running: " + runningCount);
        trueCountLabel.setText("TC: " + format2(trueCount));
        playerEdgeLabel.setText("Player Edge: " + (playerEdgePercent == null ? "-" : formatPercent(playerEdgePercent)));
        winLabel.setText("W: " + (winProbability == null ? "-" : formatProbabilityPercent(winProbability)));
        pushLabel.setText("P: " + (pushProbability == null ? "-" : formatProbabilityPercent(pushProbability)));
        loseLabel.setText("L: " + (loseProbability == null ? "-" : formatProbabilityPercent(loseProbability)));
    }

    public void updateKnownExactState(Double playerEdgePercent,
                                      double trueCount,
                                      double decksRemaining) {
        knownPlayerEdgeLabel.setText("Player Edge: " + (playerEdgePercent == null ? "-" : formatPercent(playerEdgePercent)));
        knownTrueCountLabel.setText("Known TC: " + format2(trueCount));
        knownDecksRemainingLabel.setText("Decks Remaining: " + format2(decksRemaining));
    }

    public void clearKnownExactState() {
        knownPlayerEdgeLabel.setText("Player Edge: -");
        knownTrueCountLabel.setText("Known TC: -");
        knownDecksRemainingLabel.setText("Decks Remaining: -");
    }

    public void updateNextHandOutlook(double win, double push, double lose) {
        nextWinLabel.setText("Next W: " + formatProbabilityPercent(win));
        nextPushLabel.setText("Next P: " + formatProbabilityPercent(push));
        nextLoseLabel.setText("Next L: " + formatProbabilityPercent(lose));
    }

    public void clearNextHandOutlook() {
        nextWinLabel.setText("Next W: -");
        nextPushLabel.setText("Next P: -");
        nextLoseLabel.setText("Next L: -");
    }

    public void clearAnalysis(String message) {
        bestActionLabel.setText("Best: -");
        bestEvLabel.setText("Best EV: -");
        engineLabel.setText("Engine: -");

        standLabel.setText("Stand: -");
        hitLabel.setText("Hit: -");
        doubleLabel.setText("Double: -");
        splitLabel.setText("Split: -");
        surrenderLabel.setText("Surrender: -");
        chartLabel.setText("Tabela: -");
        insuranceLabel.setText(" ");
        noteLabel.setText(" ");

        analysisMessageLabel.setText(message);
    }

    /*
     * Mostrado enquanto a thread de cálculo trabalha.
     */
    public void showCalculating() {
        noteLabel.setText("A calcular…");
        analysisMessageLabel.setText(" ");
    }

    /*
     * Preenche a secção Analysis com o resultado devolvido pelo motor.
     */
    public void updateAnalysis(HandAnalysisResult result) {
        if (result == null) {
            clearAnalysis("Sem análise disponível.");
            return;
        }

        bestActionLabel.setText("Best: " + safe(result.getBestAction()));
        bestEvLabel.setText("Best EV: " + formatOutcome(result.getBestOutcome()));
        engineLabel.setText("Engine: " + safe(result.getEngineDescription()));

        for (Action action : Action.values()) {
            String value = formatOutcome(result.getOutcomes().get(action));
            switch (action) {
                case STAND -> standLabel.setText("Stand: " + value);
                case HIT -> hitLabel.setText("Hit: " + value);
                case DOUBLE -> doubleLabel.setText("Double: " + value);
                case SPLIT -> splitLabel.setText("Split: " + value);
                case SURRENDER -> surrenderLabel.setText("Surrender: " + value);
            }
        }

        chartLabel.setText("Tabela: " + (result.getChartDescription() == null ? "-" : result.getChartDescription()));

        if (result.hasInsurance()) {
            double ev = result.getInsuranceEv();
            insuranceLabel.setText(String.format(
                    Locale.US,
                    "Seguro: P(10 na hole card) %.1f%% | EV %+.3f por unidade de seguro → %s",
                    result.getInsuranceTenProbability() * 100.0,
                    ev,
                    ev > 0 ? "TOMAR" : "não tomar"
            ));
        } else {
            insuranceLabel.setText(" ");
        }

        String note = result.getNote();
        noteLabel.setText(note == null || note.isBlank() ? " " : note);
        analysisMessageLabel.setText(" ");
    }

    public void showAnalysisError(String message) {
        noteLabel.setText(" ");
        analysisMessageLabel.setText("Erro: " + message);
    }

    /*
     * Mostra o resultado da avaliação de cash out:
     * - offer: valor que o casino ofereceu
     * - continuationValue: valor esperado (em €) de continuar a jogar a mão,
     *   calculado pelo MainFrame a partir do Best EV
     * - shouldCashOut: true se compensar aceitar a oferta
     *
     * A cor da recomendação ajuda a ver de imediato: vermelho = aceitar
     * cash out (o casino está a oferecer mais do que vale continuar),
     * verde = continuar a jogar.
     */
    public void updateCashOutEvaluation(double offer, double continuationValue, boolean shouldCashOut) {
        cashOutOfferLabel.setText("Offer: " + formatMoney(offer));
        cashOutContinuationLabel.setText("Continuar (valor esperado): " + formatMoney(continuationValue));
        cashOutRecommendationLabel.setText(shouldCashOut
                ? "Recomendação: ACEITAR CASH OUT"
                : "Recomendação: CONTINUAR A JOGAR");
        cashOutRecommendationLabel.setForeground(shouldCashOut
                ? new Color(180, 40, 40)   // vermelho: aceitar
                : new Color(30, 120, 30)); // verde: continuar
    }

    /*
     * Repõe os labels de cash out ao estado neutro — usado quando a
     * funcionalidade está desligada, não há oferta válida, ou a mão
     * ainda não foi analisada.
     */
    public void clearCashOutEvaluation() {
        cashOutOfferLabel.setText("Offer: -");
        cashOutContinuationLabel.setText("Continuar (valor esperado): -");
        cashOutRecommendationLabel.setText("Recomendação: -");
        cashOutRecommendationLabel.setForeground(Color.BLACK);
    }

    /*
     * Sincroniza o checkbox e o estado enabled/disabled dos controlos
     * de cash out com o valor guardado no MainFrame (usado ao arrancar
     * a app, caso a preferência venha a ser persistida no futuro).
     */
    public void syncCashOutEnabled(boolean enabled) {
        syncingControls = true;
        try {
            cashOutEnabledCheckBox.setSelected(enabled);
            setCashOutControlsEnabled(enabled);
        } finally {
            syncingControls = false;
        }
    }

    public void updateBankrollInfo(BetSizingConfig config,
                                   SessionStats stats,
                                   BetDecision decision,
                                   double latestEdge) {

        if (config != null) {
            bankrollInitialField.setText(formatPlain(config.getInitialBankroll()));
            minBetField.setText(formatPlain(config.getMinBet()));
            maxBetField.setText(formatPlain(config.getMaxBet()));
            chipStepField.setText(formatPlain(config.getChipStep()));
            minEdgeField.setText(formatPlain(config.getMinEdgeToPlay()));
            bankrollCapPercentField.setText(formatPlain(config.getMaxBetPercentOfBankroll() * 100.0));
        }

        sessionCurrentEdgeLabel.setText("Edge atual: " + formatPercent(latestEdge));

        if (stats != null) {
            currentBankrollLabel.setText("Banca atual: " + formatMoney(stats.getCurrentBankroll()));
            sessionProfitLabel.setText("Lucro: " + formatMoney(stats.getProfit()));

            roundsResolvedLabel.setText("Rounds: " + stats.getRoundsResolved());
            handsResolvedLabel.setText("Hands: " + stats.getHandsResolved());
            sessionWinsLabel.setText("Wins: " + stats.getWins());
            sessionLossesLabel.setText("Losses: " + stats.getLosses());
            sessionPushesLabel.setText("Pushes: " + stats.getPushes());
            sessionBlackjacksLabel.setText("Blackjacks: " + stats.getBlackjacks());

            sessionDoubleWinsLabel.setText("Double wins: " + stats.getDoubleWins());
            sessionDoubleLossesLabel.setText("Double losses: " + stats.getDoubleLosses());
            sessionDoublePushesLabel.setText("Double pushes: " + stats.getDoublePushes());

            sessionSplitRoundsLabel.setText("Split rounds: " + stats.getSplitRounds());
        }

        if (decision != null) {
            shouldPlayLabel.setText("Jogar? " + (decision.shouldPlay() ? "SIM" : "NÃO"));
            recommendedBetLabel.setText("Próxima aposta: " +
                    (decision.shouldPlay() ? formatMoney(decision.getRecommendedBet()) : "0.00€"));
            betReasonLabel.setText("Motivo: " + safe(decision.getReason()));
        } else {
            shouldPlayLabel.setText("Jogar? -");
            recommendedBetLabel.setText("Próxima aposta: -");
            betReasonLabel.setText("Motivo: -");
        }
    }

    /*
     * Formata um ActionOutcome. As probabilidades vêm sempre em fração (0..1).
     */
    private String formatOutcome(ActionOutcome outcome) {
        if (outcome == null) {
            return "-";
        }
        if (!outcome.isLegal()) {
            return "ILLEGAL";
        }

        return String.format(
                Locale.US,
                "EV %+.4f | W %.1f%% / P %.1f%% / L %.1f%%",
                outcome.getEv(),
                outcome.getWinProbability() * 100.0,
                outcome.getPushProbability() * 100.0,
                outcome.getLoseProbability() * 100.0
        );
    }

    private JLabel centerLabel(String text) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 18f));
        return label;
    }

    private JPanel wrapCard(JLabel label) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));
        panel.add(label, BorderLayout.CENTER);
        panel.setPreferredSize(new Dimension(200, 60));
        return panel;
    }

    private String formatPercent(double value) {
        return String.format(Locale.US, "%.2f%%", value);
    }

    // Probabilidade em fração (0..1) mostrada em %
    private String formatProbabilityPercent(double value) {
        return String.format(Locale.US, "%.1f%%", value * 100.0);
    }

    private String format2(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    private String formatMoney(double value) {
        return String.format(Locale.US, "%.2f€", value);
    }

    private String formatPlain(double value) {
        if (Math.abs(value - Math.round(value)) < 0.0000001) {
            return String.valueOf((long) Math.round(value));
        }
        return String.format(Locale.US, "%.2f", value);
    }

    private String safe(Object value) {
        return value == null ? "-" : String.valueOf(value);
    }
}