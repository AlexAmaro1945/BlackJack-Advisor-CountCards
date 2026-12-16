package ui;

import model.BetSizingConfig;
import model.BettingMethod;
import model.BettingPlan;
import model.CalculationMode;
import model.CasinoProfile;
import model.DoubleRule;
import model.HoleCardRule;
import model.Rules;
import model.TableLimits;
import persistence.CasinoProfileRepository;
import strategy.BettingAdvisor;
import strategy.EdgeModel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

/*
 * Ecrã inicial: perfil do casino, regras, banca e método de jogo.
 *
 * - É o primeiro ecrã ao abrir a app (já preenchido com o que ficou guardado).
 * - Volta a aparecer quando o utilizador carrega em "Rules" no ecrã de jogo.
 *
 * Nada é aplicado enquanto o utilizador não confirma: só no botão
 * "Entrar na mesa" / "Guardar e voltar" é que o MainFrame recebe as
 * novas regras e a nova configuração da banca (e grava tudo em disco).
 * A exceção são os perfis de casino: criar, guardar, mudar o nome e apagar
 * ficam logo gravados.
 */
public class RulesPanel extends JPanel {

    /*
     * O que o utilizador escolheu neste ecrã.
     */
    public record Setup(Rules rules,
                        double initialBankroll,
                        double minBet,
                        double maxBet,
                        double chipStep,
                        BettingPlan bettingPlan,
                        boolean cashOutEnabled,
                        CalculationMode calculationMode,
                        boolean newSession,
                        CasinoProfile profile) {
    }

    public interface Listener {
        void onRulesConfirmed(Setup setup);

        void onRulesCancelled();

        void onHistoryRequested();
    }

    private final Listener listener;
    private final CasinoProfileRepository profileRepository;

    // --- Perfis de casino ---
    private static final String NO_PROFILE = "Sem perfil";
    private final JComboBox<Object> profileCombo = new JComboBox<>();
    private final FlatButton createProfileButton = new FlatButton("Criar perfil…", FlatButton.Style.INFO);
    private final FlatButton saveProfileButton = new FlatButton("Guardar alterações", FlatButton.Style.NEUTRAL);
    private final FlatButton renameProfileButton = new FlatButton("Mudar nome…", FlatButton.Style.GHOST);
    private final FlatButton deleteProfileButton = new FlatButton("Apagar", FlatButton.Style.GHOST);
    private final JLabel profileHintLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_DIM);
    private CasinoProfile selectedProfile;
    private boolean syncingProfiles = false;

    private final SegmentedControl<CalculationMode> modeControl = new SegmentedControl<>(
            List.of(CalculationMode.TC_APPROX_SHOE, CalculationMode.EXACT_COMPOSITION),
            List.of("Contagem Hi-Lo", "Cartas exatas"));
    private final ToggleSwitch newSessionSwitch = new ToggleSwitch(false);

    // --- Método de aposta ---
    private final JLabel planLabel = Theme.label(" ", Theme.BODY, Theme.TEXT);
    private final JLabel planNoteLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_DIM);
    private final FlatButton methodButton = new FlatButton("Escolher método de aposta…", FlatButton.Style.INFO);
    private BettingPlan chosenPlan;
    // true = os valores são os sugeridos, e acompanham a banca e os limites da mesa
    private boolean followsSuggested;
    private boolean loading = false;
    private final JLabel bankrollHintLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_DIM);

    private final SegmentedControl<Integer> decksControl = new SegmentedControl<>(
            List.of(1, 2, 4, 6, 8), List.of("1", "2", "4", "6", "8"));
    private final SegmentedControl<Boolean> soft17Control = new SegmentedControl<>(
            List.of(false, true), List.of("Fica (S17)", "Pede (H17)"));
    private final SegmentedControl<Double> payoutControl = new SegmentedControl<>(
            List.of(1.5, 1.2, 1.0), List.of("3:2", "6:5", "1:1"));
    private final SegmentedControl<HoleCardRule> holeCardControl = new SegmentedControl<>(
            List.of(HoleCardRule.PEEK, HoleCardRule.ENHC, HoleCardRule.ENHC_OBO),
            List.of("Peek", "ENHC", "OBO"));
    private final SegmentedControl<DoubleRule> doubleControl = new SegmentedControl<>(
            List.of(DoubleRule.ANY_TWO, DoubleRule.NINE_TO_ELEVEN, DoubleRule.TEN_ELEVEN),
            List.of("Qualquer", "9 – 11", "10 – 11"));
    private final SegmentedControl<Integer> splitControl = new SegmentedControl<>(
            List.of(2, 3, 4), List.of("2 mãos", "3 mãos", "4 mãos"));

    private final ToggleSwitch dasSwitch = new ToggleSwitch(true);
    private final ToggleSwitch surrenderSwitch = new ToggleSwitch(false);
    private final ToggleSwitch surrenderVsAceSwitch = new ToggleSwitch(true);
    private final ToggleSwitch resplitAcesSwitch = new ToggleSwitch(false);
    private final ToggleSwitch hitSplitAcesSwitch = new ToggleSwitch(false);
    private final ToggleSwitch insuranceSwitch = new ToggleSwitch(true);
    private final ToggleSwitch cashOutSwitch = new ToggleSwitch(false);

    private final JTextField bankrollField = Theme.textField("50", 7);
    private final JTextField minBetField = Theme.textField("1", 7);
    private final JTextField maxBetField = Theme.textField("2500", 7);
    private final JTextField chipStepField = Theme.textField("0.20", 7);

    private final JLabel subtitleLabel = Theme.label(" ", Theme.BODY, Theme.TEXT_MUTED);
    private final JLabel errorLabel = Theme.label(" ", Theme.BODY_BOLD, Theme.NEGATIVE);
    private final FlatButton confirmButton = new FlatButton("Entrar na mesa  →", FlatButton.Style.PRIMARY);
    private final FlatButton cancelButton = new FlatButton("Cancelar", FlatButton.Style.GHOST);

    public RulesPanel(Listener listener, CasinoProfileRepository profileRepository) {
        this.listener = listener;
        this.profileRepository = profileRepository;

        setLayout(new BorderLayout());
        setBackground(Theme.BACKGROUND);

        JPanel content = new WidthTrackingPanel(new BorderLayout(0, 18));
        content.setBorder(new EmptyBorder(28, 36, 24, 36));
        content.add(buildHero(), BorderLayout.NORTH);
        content.add(buildColumns(), BorderLayout.CENTER);

        JScrollPane scroll = new JScrollPane(content,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(Theme.BACKGROUND);
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        add(scroll, BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);

        surrenderSwitch.setOnChange(on -> surrenderVsAceSwitch.setEnabled(on));
        surrenderVsAceSwitch.setEnabled(false);

        confirmButton.addActionListener(e -> confirm());
        cancelButton.addActionListener(e -> listener.onRulesCancelled());

        profileCombo.addActionListener(e -> {
            if (!syncingProfiles) {
                onProfileChosen();
            }
        });
        createProfileButton.addActionListener(e -> createProfile());
        saveProfileButton.addActionListener(e -> saveSelectedProfile());
        renameProfileButton.addActionListener(e -> renameSelectedProfile());
        deleteProfileButton.addActionListener(e -> deleteSelectedProfile());

        DocumentListener planUpdater = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                refreshPlan();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                refreshPlan();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                refreshPlan();
            }
        };
        for (JTextField field : List.of(bankrollField, minBetField, maxBetField, chipStepField)) {
            field.getDocument().addDocumentListener(planUpdater);
        }
        methodButton.addActionListener(e -> chooseMethod());
    }

    /*
     * Preenche o ecrã com as regras/banca atuais.
     * firstScreen = true no arranque da app (não há "Cancelar" porque ainda não há mesa).
     */
    public void load(Rules rules, BetSizingConfig config, boolean cashOutEnabled,
                     CalculationMode mode, CasinoProfile activeProfile, boolean firstScreen) {
        loading = true;
        try {
            showTableSettings(rules, config.getMinBet(), config.getMaxBet(), config.getChipStep(), cashOutEnabled);
            refreshProfiles(activeProfile);
            showBankroll(config);
            chosenPlan = config.getPlan();
            followsSuggested = chosenPlan.sameAs(new BettingAdvisor(EdgeModel.of(readRules()),
                    config.getInitialBankroll(), config.getTableLimits()).suggest(chosenPlan.method()));
        } finally {
            loading = false;
        }
        refreshPlan();
        modeControl.setSelected(mode);

        errorLabel.setText(" ");
        cancelButton.setVisible(!firstScreen);
        confirmButton.setText(firstScreen ? "Entrar na mesa  →" : "Guardar e voltar à mesa");
        subtitleLabel.setText(firstScreen
                ? "Escolhe o casino, a banca e o método de jogo antes de começar. Fica tudo guardado para a próxima vez."
                : "Altera o que precisares. As mudanças são aplicadas e guardadas quando voltares à mesa.");
    }

    /*
     * Só a parte da banca, para não perder o resto do que está escrito no ecrã
     * quando se começa uma banca nova a partir do histórico.
     */
    public void showBankroll(BetSizingConfig config) {
        newSessionSwitch.setSelected(false);
        bankrollField.setText(plain(config.getInitialBankroll()));
        bankrollHintLabel.setText("<html>Banca atual: " + plain(config.getCurrentBankroll())
                + " €. Mudar a banca inicial mantém o lucro já feito, a não ser que comeces uma banca nova.</html>");
        refreshPlan();
    }

    /*
     * Faz as contas para a banca inicial, a mesa e as regras que estão no ecrã.
     */
    private BettingAdvisor readAdvisor() {
        return new BettingAdvisor(EdgeModel.of(readRules()), parse(bankrollField, "Banca inicial"), readLimits());
    }

    private TableLimits readLimits() {
        double min = parse(minBetField, "Mínimo da mesa");
        double max = parse(maxBetField, "Máximo da mesa");
        double chip = parse(chipStepField, "Ficha / step");
        if (min > max) {
            throw new IllegalArgumentException("O mínimo da mesa não pode ser maior que o máximo.");
        }
        return new TableLimits(min, max, chip);
    }

    private BettingPlan currentPlan(BettingAdvisor advisor) {
        return followsSuggested ? advisor.suggest(chosenPlan.method()) : chosenPlan.within(readLimits());
    }

    private void refreshPlan() {
        if (loading || chosenPlan == null) {
            return;
        }
        try {
            BettingAdvisor advisor = readAdvisor();
            BettingPlan plan = currentPlan(advisor);
            boolean flat = plan.method().getType() == BettingMethod.Type.FLAT || plan.maxBet() <= plan.minBet();
            planLabel.setText("<html><b>" + plan.method().getLabel() + "</b><br>"
                    + (flat ? "Aposta de " + plain(plan.minBet()) : "Apostas de " + plain(plan.minBet()) + " a " + plain(plan.maxBet()))
                    + " €, com vantagem a partir de " + plain(plan.minEdgePercent()) + "%</html>");
            if (plan.minBet() > parse(bankrollField, "Banca inicial") * plan.maxFractionOfBankroll() + 1e-9) {
                planNoteLabel.setText("<html>⚠ Com esta banca a app manda sempre esperar: a aposta mínima passa o limite de "
                        + plain(plan.maxFractionOfBankroll() * 100.0)
                        + "% por mão. Abre o método de aposta e carrega em \"Usar os sugeridos\".</html>");
                planNoteLabel.setForeground(Theme.WARNING);
                return;
            }
            boolean risky = !advisor.warnings(plan).isEmpty();
            String risk = "Risco de a banca cair para metade: "
                    + BettingAdvisor.chance(advisor.risk(plan).halfLossChance()) + ".";
            planNoteLabel.setText("<html>" + (risky ? "⚠ Valores teus, com mais risco do que os sugeridos. "
                    : followsSuggested ? "Valores sugeridos para esta banca. " : "Valores escolhidos por ti. ") + risk + "</html>");
            planNoteLabel.setForeground(risky ? Theme.WARNING : Theme.TEXT_DIM);
        } catch (IllegalArgumentException invalid) {
            planLabel.setText(chosenPlan.method().getLabel());
            planNoteLabel.setText("Preenche a banca e os limites da mesa para ver as apostas sugeridas.");
            planNoteLabel.setForeground(Theme.TEXT_DIM);
        }
    }

    private void chooseMethod() {
        try {
            BettingAdvisor advisor = readAdvisor();
            BettingMethodDialog dialog = new BettingMethodDialog(SwingUtilities.getWindowAncestor(this),
                    parse(bankrollField, "Banca inicial"), readLimits(), EdgeModel.of(readRules()), currentPlan(advisor));
            errorLabel.setText(" ");
            dialog.setVisible(true);
            if (dialog.getResult() != null) {
                chosenPlan = dialog.getResult();
                followsSuggested = chosenPlan.sameAs(advisor.suggest(chosenPlan.method()));
                refreshPlan();
            }
        } catch (IllegalArgumentException ex) {
            errorLabel.setText(ex.getMessage());
        }
    }

    /*
     * Preenche tudo o que depende do casino (o que um perfil guarda).
     */
    private void showTableSettings(Rules rules, double minBet, double maxBet, double chipStep, boolean cashOutEnabled) {
        decksControl.setSelected(closest(rules.getNumberOfDecks(), new int[]{1, 2, 4, 6, 8}));
        soft17Control.setSelected(rules.isDealerHitsSoft17());
        payoutControl.setSelected(closestPayout(rules.getBlackjackPayout()));
        holeCardControl.setSelected(rules.getHoleCardRule());
        doubleControl.setSelected(rules.getDoubleRule());
        splitControl.setSelected(Math.max(2, Math.min(4, rules.getMaxSplitHands())));

        dasSwitch.setSelected(rules.isDoubleAfterSplitAllowed());
        surrenderSwitch.setSelected(rules.isSurrenderAllowed());
        surrenderVsAceSwitch.setSelected(rules.isSurrenderVsAceAllowed());
        surrenderVsAceSwitch.setEnabled(rules.isSurrenderAllowed());
        resplitAcesSwitch.setSelected(rules.isResplitAcesAllowed());
        hitSplitAcesSwitch.setSelected(rules.isHitSplitAcesAllowed());
        insuranceSwitch.setSelected(rules.isInsuranceAllowed());
        cashOutSwitch.setSelected(cashOutEnabled);

        minBetField.setText(plain(minBet));
        maxBetField.setText(plain(maxBet));
        chipStepField.setText(plain(chipStep));
    }

    // ---------------------------------------------------------------------
    // Construção
    // ---------------------------------------------------------------------

    private JComponent buildHero() {
        JPanel hero = Theme.transparent(new BorderLayout(0, 6));

        JLabel title = Theme.label("♠  Blackjack Advisor", Theme.HERO, Theme.TEXT);
        JPanel titles = Theme.transparent(new GridLayout(0, 1, 0, 4));
        titles.add(title);
        titles.add(subtitleLabel);
        FlatButton historyButton = new FlatButton("Histórico de bancas", FlatButton.Style.NEUTRAL);
        historyButton.setToolTipText("Ver as bancas guardadas, ou guardar a atual e começar outra");
        historyButton.addActionListener(e -> listener.onHistoryRequested());
        JPanel historyWrap = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 0, 4));
        historyWrap.add(historyButton);
        JPanel titleRow = Theme.transparent(new BorderLayout());
        titleRow.add(titles, BorderLayout.CENTER);
        titleRow.add(historyWrap, BorderLayout.EAST);
        hero.add(titleRow, BorderLayout.NORTH);
        hero.add(buildProfileCard(), BorderLayout.CENTER);

        JPanel presets = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 8, 0));
        presets.setBorder(new EmptyBorder(14, 0, 0, 0));
        presets.add(Theme.label("Regras de partida:", Theme.BODY_BOLD, Theme.TEXT_MUTED));
        presets.add(presetButton("Casino português", this::presetPortugal,
                "Portaria 1364/2001: 6 baralhos, S17, 3:2, double 9-11, DAS, desistir exceto vs Ás"));
        presets.add(presetButton("Las Vegas (Strip)", this::presetVegas,
                "6 baralhos, H17, 3:2, peek, double qualquer, DAS, re-split de ases, late surrender"));
        presets.add(presetButton("Europeu sem hole card", this::presetEuropean,
                "6 baralhos, S17, 3:2, ENHC, double 9-11, DAS, sem re-split, sem surrender"));
        hero.add(presets, BorderLayout.SOUTH);

        return hero;
    }

    private FlatButton presetButton(String text, Runnable action, String tooltip) {
        FlatButton button = new FlatButton(text, FlatButton.Style.GHOST);
        button.setToolTipText(tooltip);
        button.addActionListener(e -> {
            if (!confirmLeavingProfile()) {
                return;
            }
            // Um modelo é só um ponto de partida: nunca altera o perfil que estava escolhido
            refreshProfiles(null);
            action.run();
            errorLabel.setText(" ");
        });
        return button;
    }

    private JComponent buildColumns() {
        JPanel columns = Theme.transparent(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.anchor = GridBagConstraints.NORTH;
        gbc.weighty = 1.0;

        gbc.gridx = 0;
        gbc.weightx = 0.6;
        gbc.insets = new Insets(0, 0, 0, 10);
        columns.add(buildRulesCard(), gbc);

        JPanel right = Theme.transparent(new BorderLayout(0, 16));
        right.add(buildBankrollCard(), BorderLayout.NORTH);
        right.add(buildExtrasCard(), BorderLayout.CENTER);

        gbc.gridx = 1;
        gbc.weightx = 0.4;
        gbc.insets = new Insets(0, 10, 0, 0);
        columns.add(right, gbc);

        return columns;
    }

    private JComponent buildRulesCard() {
        RoundedPanel card = Theme.card("Regras da mesa");
        JPanel rows = Theme.transparent(new GridBagLayout());

        int r = 0;
        r = addRow(rows, r, "Baralhos no sapato", "Quantos baralhos tem o sapato", decksControl);
        r = addRow(rows, r, "Dealer com soft 17", "S17 é melhor para o jogador", soft17Control);
        r = addRow(rows, r, "Blackjack paga", "Evita mesas 6:5 (custam ~1,4%)", payoutControl);
        r = addRow(rows, r, "Hole card", "Peek: dealer espreita · ENHC: perdes tudo vs BJ · OBO: ENHC mas só perdes a aposta original", holeCardControl);
        r = addRow(rows, r, "Double permitido em", "Com que totais podes dobrar", doubleControl);
        r = addRow(rows, r, "Split até", "Número máximo de mãos após separar", splitControl);
        r = addRow(rows, r, "Double depois de split (DAS)", null, dasSwitch);
        r = addRow(rows, r, "Surrender (desistir)", "Perdes metade da aposta", surrenderSwitch);
        r = addRow(rows, r, "Surrender também contra Ás", "Em Portugal o \"desistir\" não é permitido vs Ás", surrenderVsAceSwitch);
        r = addRow(rows, r, "Seguro (insurance)", "Com Ás do dealer: até metade da aposta, paga 2:1. Inclui o even money", insuranceSwitch);
        r = addRow(rows, r, "Re-split de ases", null, resplitAcesSwitch);
        addRow(rows, r, "Pedir carta em ases separados", null, hitSplitAcesSwitch);

        card.add(rows, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildBankrollCard() {
        RoundedPanel card = Theme.card("Banca e método de jogo");
        JPanel method = Theme.transparent(new BorderLayout(0, 4));
        method.setBorder(new EmptyBorder(0, 0, 12, 0));
        method.add(Theme.label("Método de jogo", Theme.SMALL_BOLD, Theme.TEXT_MUTED), BorderLayout.NORTH);
        method.add(modeControl, BorderLayout.CENTER);
        method.add(Theme.label("Hi-Lo: contas com +1/−1  ·  Exatas: escreves as cartas que saem",
                Theme.SMALL, Theme.TEXT_DIM), BorderLayout.SOUTH);

        JPanel grid = Theme.transparent(new GridLayout(0, 2, 12, 10));

        grid.add(field("Banca inicial (€)", bankrollField));
        grid.add(field("Ficha / step (€)", chipStepField));
        grid.add(field("Mínimo da mesa (€)", minBetField));
        grid.add(field("Máximo da mesa (€)", maxBetField));

        JPanel center = Theme.transparent(new BorderLayout());
        center.add(method, BorderLayout.NORTH);
        center.add(grid, BorderLayout.CENTER);

        JPanel betting = Theme.transparent(new BorderLayout(0, 6));
        betting.setBorder(new EmptyBorder(14, 0, 4, 0));
        JPanel planText = Theme.transparent(new BorderLayout(0, 4));
        planText.add(Theme.label("Método de aposta", Theme.SMALL_BOLD, Theme.TEXT_MUTED), BorderLayout.NORTH);
        planText.add(planLabel, BorderLayout.CENTER);
        planText.add(planNoteLabel, BorderLayout.SOUTH);
        betting.add(planText, BorderLayout.CENTER);
        betting.add(methodButton, BorderLayout.SOUTH);
        center.add(betting, BorderLayout.SOUTH);
        card.add(center, BorderLayout.CENTER);

        JPanel south = Theme.transparent(new GridBagLayout());
        south.setBorder(new EmptyBorder(8, 0, 0, 0));
        int r = addRow(south, 0, "Começar banca nova", "Podes guardar a atual no histórico, com um nome", newSessionSwitch);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = r;
        gbc.gridwidth = 2;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        south.add(bankrollHintLabel, gbc);
        card.add(south, BorderLayout.SOUTH);
        return card;
    }

    private JComponent buildExtrasCard() {
        RoundedPanel card = Theme.card("Extras do casino");
        JPanel rows = Theme.transparent(new GridBagLayout());
        int r = addRow(rows, 0, "Cash out disponível", "Mostra o avaliador de ofertas de cash out na mesa", cashOutSwitch);

        GridBagConstraints filler = new GridBagConstraints();
        filler.gridy = r;
        filler.weighty = 1.0;
        rows.add(Box.createVerticalGlue(), filler);

        card.add(rows, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(Theme.HEADER);
        footer.setBorder(new EmptyBorder(14, 36, 14, 36));

        footer.add(errorLabel, BorderLayout.CENTER);

        JPanel buttons = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.add(cancelButton);
        confirmButton.setFont(Theme.BODY_BOLD.deriveFont(15f));
        confirmButton.setBorder(new EmptyBorder(12, 26, 12, 26));
        buttons.add(confirmButton);
        footer.add(buttons, BorderLayout.EAST);
        return footer;
    }

    private int addRow(JPanel panel, int row, String title, String hint, JComponent control) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = row;
        gbc.insets = new Insets(7, 0, 7, 16);
        gbc.anchor = GridBagConstraints.WEST;

        JPanel text = Theme.transparent(new GridLayout(0, 1, 0, 2));
        text.add(Theme.label(title, Theme.BODY_BOLD, Theme.TEXT));
        if (hint != null) {
            text.add(Theme.label(hint, Theme.SMALL, Theme.TEXT_DIM));
        }

        gbc.gridx = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        panel.add(text, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.0;
        gbc.insets = new Insets(7, 0, 7, 0);
        gbc.anchor = GridBagConstraints.EAST;
        gbc.fill = control instanceof ToggleSwitch ? GridBagConstraints.NONE : GridBagConstraints.HORIZONTAL;
        if (!(control instanceof ToggleSwitch)) {
            control.setPreferredSize(new Dimension(320, 36));
        }
        panel.add(control, gbc);

        return row + 1;
    }

    private JComponent field(String label, JTextField field) {
        JPanel panel = Theme.transparent(new BorderLayout(0, 4));
        panel.add(Theme.label(label, Theme.SMALL_BOLD, Theme.TEXT_MUTED), BorderLayout.NORTH);
        panel.add(field, BorderLayout.CENTER);
        return panel;
    }

    // ---------------------------------------------------------------------
    // Perfis rápidos
    // ---------------------------------------------------------------------

    private void presetPortugal() {
        decksControl.setSelected(6);
        soft17Control.setSelected(false);
        payoutControl.setSelected(1.5);
        holeCardControl.setSelected(HoleCardRule.PEEK);
        doubleControl.setSelected(DoubleRule.NINE_TO_ELEVEN);
        splitControl.setSelected(4);
        dasSwitch.setSelected(true);
        surrenderSwitch.setSelected(true);
        surrenderVsAceSwitch.setSelected(false);
        surrenderVsAceSwitch.setEnabled(true);
        resplitAcesSwitch.setSelected(false);
        hitSplitAcesSwitch.setSelected(false);
        insuranceSwitch.setSelected(true);
    }

    private void presetVegas() {
        decksControl.setSelected(6);
        soft17Control.setSelected(true);
        payoutControl.setSelected(1.5);
        holeCardControl.setSelected(HoleCardRule.PEEK);
        doubleControl.setSelected(DoubleRule.ANY_TWO);
        splitControl.setSelected(4);
        dasSwitch.setSelected(true);
        surrenderSwitch.setSelected(true);
        surrenderVsAceSwitch.setSelected(true);
        surrenderVsAceSwitch.setEnabled(true);
        resplitAcesSwitch.setSelected(true);
        hitSplitAcesSwitch.setSelected(false);
        insuranceSwitch.setSelected(true);
    }

    private void presetEuropean() {
        decksControl.setSelected(6);
        soft17Control.setSelected(false);
        payoutControl.setSelected(1.5);
        holeCardControl.setSelected(HoleCardRule.ENHC);
        doubleControl.setSelected(DoubleRule.NINE_TO_ELEVEN);
        splitControl.setSelected(2);
        dasSwitch.setSelected(true);
        surrenderSwitch.setSelected(false);
        surrenderVsAceSwitch.setEnabled(false);
        resplitAcesSwitch.setSelected(false);
        hitSplitAcesSwitch.setSelected(false);
        insuranceSwitch.setSelected(true);
    }

    // ---------------------------------------------------------------------
    // Confirmar
    // ---------------------------------------------------------------------

    private void confirm() {
        try {
            double bankroll = parse(bankrollField, "Banca inicial");

            // Também valida os limites de aposta, mesmo sem perfil escolhido
            CasinoProfile table = readTable(
                    selectedProfile == null ? "" : selectedProfile.id(),
                    selectedProfile == null ? "" : selectedProfile.name());

            errorLabel.setText(" ");
            listener.onRulesConfirmed(new Setup(
                    table.rules(), bankroll, table.minBet(), table.maxBet(), table.chipStep(),
                    currentPlan(readAdvisor()), table.cashOutEnabled(),
                    modeControl.getSelected(), newSessionSwitch.isSelected(),
                    selectedProfile == null ? null : table));
        } catch (IllegalArgumentException ex) {
            errorLabel.setText(ex.getMessage());
        }
    }

    /*
     * Lê do ecrã tudo o que um perfil de casino guarda.
     */
    private CasinoProfile readTable(String id, String name) {
        TableLimits limits = readLimits();
        return new CasinoProfile(id, name, readRules(), limits.min(), limits.max(), limits.chip(), cashOutSwitch.isSelected());
    }

    private Rules readRules() {
        Rules rules = new Rules(
                decksControl.getSelected(),
                soft17Control.getSelected(),
                dasSwitch.isSelected(),
                surrenderSwitch.isSelected()
        );
        rules.setSurrenderVsAceAllowed(surrenderVsAceSwitch.isSelected());
        rules.setBlackjackPayout(payoutControl.getSelected());
        rules.setHoleCardRule(holeCardControl.getSelected());
        rules.setDoubleRule(doubleControl.getSelected());
        rules.setMaxSplitHands(splitControl.getSelected());
        rules.setResplitAcesAllowed(resplitAcesSwitch.isSelected());
        rules.setHitSplitAcesAllowed(hitSplitAcesSwitch.isSelected());
        rules.setInsuranceAllowed(insuranceSwitch.isSelected());

        return rules;
    }

    // ---------------------------------------------------------------------
    // Perfis de casino
    // ---------------------------------------------------------------------

    private JComponent buildProfileCard() {
        RoundedPanel card = Theme.card("O meu casino");

        JPanel row = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 8, 0));
        profileCombo.setPreferredSize(new Dimension(260, 36));
        profileCombo.setFont(Theme.BODY_BOLD);
        row.add(profileCombo);
        row.add(createProfileButton);
        row.add(saveProfileButton);
        row.add(renameProfileButton);
        row.add(deleteProfileButton);
        card.add(row, BorderLayout.CENTER);

        profileHintLabel.setBorder(new EmptyBorder(8, 8, 0, 0));
        card.add(profileHintLabel, BorderLayout.SOUTH);

        JPanel wrap = Theme.transparent(new BorderLayout());
        wrap.setBorder(new EmptyBorder(10, 0, 0, 0));
        wrap.add(card, BorderLayout.CENTER);
        return wrap;
    }

    /*
     * Volta a encher a lista e escolhe o perfil dado (null = sem perfil).
     * Não mexe nas regras que estão no ecrã.
     */
    private void refreshProfiles(CasinoProfile selected) {
        syncingProfiles = true;
        try {
            profileCombo.removeAllItems();
            profileCombo.addItem(NO_PROFILE);
            Object toSelect = NO_PROFILE;
            for (CasinoProfile profile : profileRepository.getAll()) {
                profileCombo.addItem(profile);
                if (selected != null && profile.id().equals(selected.id())) {
                    toSelect = profile;
                }
            }
            profileCombo.setSelectedItem(toSelect);
            selectedProfile = toSelect instanceof CasinoProfile profile ? profile : null;
        } finally {
            syncingProfiles = false;
        }

        boolean hasProfile = selectedProfile != null;
        saveProfileButton.setEnabled(hasProfile);
        renameProfileButton.setEnabled(hasProfile);
        deleteProfileButton.setEnabled(hasProfile);
        profileHintLabel.setText(hasProfile
                ? "Se mudares regras ou limites, ficam guardados neste perfil quando entrares na mesa."
                : "Escolhe as regras e os limites do teu casino e carrega em \"Criar perfil…\" para os guardar com um nome.");
    }

    private void onProfileChosen() {
        CasinoProfile chosen = profileCombo.getSelectedItem() instanceof CasinoProfile profile ? profile : null;

        if (!confirmLeavingProfile()) {
            refreshProfiles(selectedProfile);
            return;
        }

        // Relê do repositório: o perfil pode ter acabado de ser guardado
        chosen = chosen == null ? null : profileRepository.findById(chosen.id());
        refreshProfiles(chosen);
        if (chosen != null) {
            showTableSettings(chosen.rules(), chosen.minBet(), chosen.maxBet(), chosen.chipStep(), chosen.cashOutEnabled());
        }
        errorLabel.setText(" ");
    }

    /*
     * Se o perfil escolhido tem alterações por guardar, pergunta o que fazer.
     * Devolve false se o utilizador quiser ficar onde está.
     */
    private boolean confirmLeavingProfile() {
        if (selectedProfile == null) {
            return true;
        }
        try {
            CasinoProfile onScreen = readTable(selectedProfile.id(), selectedProfile.name());
            if (selectedProfile.hasSettings(onScreen.rules(), onScreen.minBet(), onScreen.maxBet(),
                    onScreen.chipStep(), onScreen.cashOutEnabled())) {
                return true;
            }
        } catch (IllegalArgumentException invalidField) {
            // Há um valor inválido escrito: conta como alteração por guardar
        }

        Object[] options = {"Guardar", "Não guardar", "Cancelar"};
        int answer = JOptionPane.showOptionDialog(this,
                "O perfil \"" + selectedProfile.name() + "\" tem alterações por guardar.",
                "Perfil do casino", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
                null, options, options[0]);
        if (answer == 0) {
            return saveSelectedProfile();
        }
        return answer == 1;
    }

    private void createProfile() {
        String name = askProfileName("Nome do perfil (por exemplo, o nome do casino):", "", null);
        if (name == null) {
            return;
        }
        try {
            store(readTable(CasinoProfileRepository.newId(), name), "Perfil \"" + name + "\" criado.");
        } catch (IllegalArgumentException ex) {
            errorLabel.setText(ex.getMessage());
        }
    }

    private boolean saveSelectedProfile() {
        if (selectedProfile == null) {
            return false;
        }
        try {
            return store(readTable(selectedProfile.id(), selectedProfile.name()),
                    "Perfil \"" + selectedProfile.name() + "\" guardado.");
        } catch (IllegalArgumentException ex) {
            errorLabel.setText(ex.getMessage());
            return false;
        }
    }

    private void renameSelectedProfile() {
        if (selectedProfile == null) {
            return;
        }
        String name = askProfileName("Novo nome do perfil:", selectedProfile.name(), selectedProfile.id());
        if (name != null) {
            store(selectedProfile.withName(name), "O perfil chama-se agora \"" + name + "\".");
        }
    }

    private void deleteSelectedProfile() {
        if (selectedProfile == null) {
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this,
                "Apagar o perfil \"" + selectedProfile.name() + "\"? Não dá para desfazer.",
                "Apagar perfil", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            profileRepository.delete(selectedProfile.id());
            refreshProfiles(null);
            profileHintLabel.setText("Perfil apagado. As regras continuam no ecrã.");
            errorLabel.setText(" ");
        } catch (IOException ex) {
            errorLabel.setText("Não foi possível apagar o perfil: " + ex.getMessage());
        }
    }

    private boolean store(CasinoProfile profile, String message) {
        try {
            profileRepository.save(profile);
        } catch (IOException ex) {
            errorLabel.setText("Não foi possível gravar o perfil: " + ex.getMessage());
            return false;
        }
        refreshProfiles(profile);
        profileHintLabel.setText(message);
        errorLabel.setText(" ");
        return true;
    }

    /*
     * Pede um nome até ser válido. Devolve null se o utilizador cancelar.
     */
    private String askProfileName(String message, String initial, String exceptId) {
        String name = initial;
        String text = message;
        while (true) {
            Object answer = JOptionPane.showInputDialog(this, text, "Perfil do casino",
                    JOptionPane.PLAIN_MESSAGE, null, null, name);
            if (answer == null) {
                return null;
            }
            name = answer.toString().trim();
            if (name.isEmpty()) {
                text = "O nome não pode ficar vazio.\n" + message;
            } else if (profileRepository.isNameTaken(name, exceptId)) {
                text = "Já existe um perfil com esse nome.\n" + message;
            } else {
                return name;
            }
        }
    }
    public void showError(String message) {
        errorLabel.setText(message);
    }

    private double parse(JTextField field, String name) {
        double value = parseNumber(field, name);
        if (value <= 0) {
            throw new IllegalArgumentException(name + " tem de ser maior que zero.");
        }
        return value;
    }

    private double parseNumber(JTextField field, String name) {
        try {
            return Double.parseDouble(field.getText().trim().replace(",", "."));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(name + ": valor inválido \"" + field.getText().trim() + "\".");
        }
    }

    private static int closest(int value, int[] options) {
        int best = options[0];
        for (int option : options) {
            if (Math.abs(option - value) < Math.abs(best - value)) {
                best = option;
            }
        }
        return best;
    }

    private static double closestPayout(double payout) {
        double[] options = {1.5, 1.2, 1.0};
        double best = 1.5;
        for (double option : options) {
            if (Math.abs(option - payout) < Math.abs(best - payout)) {
                best = option;
            }
        }
        return best;
    }

    private static String plain(double value) {
        if (Math.abs(value - Math.round(value)) < 1e-7) {
            return String.valueOf(Math.round(value));
        }
        return String.format(Locale.US, "%.2f", value);
    }
}
