package ui;

import model.BetSizingConfig;
import model.DoubleRule;
import model.HoleCardRule;
import model.Rules;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;
import java.util.Locale;

/*
 * Ecrã de regras e banca.
 *
 * - É o primeiro ecrã ao abrir a app (já preenchido com o que ficou guardado).
 * - Volta a aparecer quando o utilizador carrega em "Rules" no ecrã de jogo.
 *
 * Nada é aplicado enquanto o utilizador não confirma: só no botão
 * "Entrar na mesa" / "Guardar e voltar" é que o MainFrame recebe as
 * novas regras e a nova configuração da banca (e grava tudo em disco).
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
                        double minEdgeToPlay,
                        double maxBetFractionOfBankroll,
                        boolean cashOutEnabled) {
    }

    public interface Listener {
        void onRulesConfirmed(Setup setup);

        void onRulesCancelled();
    }

    private final Listener listener;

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
    private final ToggleSwitch cashOutSwitch = new ToggleSwitch(false);

    private final JTextField bankrollField = Theme.textField("50", 7);
    private final JTextField minBetField = Theme.textField("1", 7);
    private final JTextField maxBetField = Theme.textField("2500", 7);
    private final JTextField chipStepField = Theme.textField("0.20", 7);
    private final JTextField minEdgeField = Theme.textField("0.50", 7);
    private final JTextField capField = Theme.textField("4", 7);

    private final JLabel subtitleLabel = Theme.label(" ", Theme.BODY, Theme.TEXT_MUTED);
    private final JLabel errorLabel = Theme.label(" ", Theme.BODY_BOLD, Theme.NEGATIVE);
    private final FlatButton confirmButton = new FlatButton("Entrar na mesa  →", FlatButton.Style.PRIMARY);
    private final FlatButton cancelButton = new FlatButton("Cancelar", FlatButton.Style.GHOST);

    public RulesPanel(Listener listener) {
        this.listener = listener;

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
    }

    /*
     * Preenche o ecrã com as regras/banca atuais.
     * firstScreen = true no arranque da app (não há "Cancelar" porque ainda não há mesa).
     */
    public void load(Rules rules, BetSizingConfig config, boolean cashOutEnabled, boolean firstScreen) {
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
        cashOutSwitch.setSelected(cashOutEnabled);

        bankrollField.setText(plain(config.getInitialBankroll()));
        minBetField.setText(plain(config.getMinBet()));
        maxBetField.setText(plain(config.getMaxBet()));
        chipStepField.setText(plain(config.getChipStep()));
        minEdgeField.setText(plain(config.getMinEdgeToPlay()));
        capField.setText(plain(config.getMaxBetPercentOfBankroll() * 100.0));

        errorLabel.setText(" ");
        cancelButton.setVisible(!firstScreen);
        confirmButton.setText(firstScreen ? "Entrar na mesa  →" : "Guardar e voltar à mesa");
        subtitleLabel.setText(firstScreen
                ? "Confirma as regras da mesa e a banca antes de começar. Ficam guardadas para a próxima vez."
                : "Altera o que precisares. As mudanças são aplicadas e guardadas quando voltares à mesa.");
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
        hero.add(titles, BorderLayout.CENTER);

        JPanel presets = Theme.transparent(new FlowLayout(FlowLayout.LEFT, 8, 0));
        presets.setBorder(new EmptyBorder(14, 0, 0, 0));
        presets.add(Theme.label("Perfis rápidos:", Theme.BODY_BOLD, Theme.TEXT_MUTED));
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
        r = addRow(rows, r, "Re-split de ases", null, resplitAcesSwitch);
        addRow(rows, r, "Pedir carta em ases separados", null, hitSplitAcesSwitch);

        card.add(rows, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildBankrollCard() {
        RoundedPanel card = Theme.card("Banca e apostas");
        JPanel grid = Theme.transparent(new GridLayout(0, 2, 12, 10));

        grid.add(field("Banca inicial (€)", bankrollField));
        grid.add(field("Ficha / step (€)", chipStepField));
        grid.add(field("Aposta mínima (€)", minBetField));
        grid.add(field("Aposta máxima (€)", maxBetField));
        grid.add(field("Vantagem mínima para jogar (%)", minEdgeField));
        grid.add(field("Aposta máx. em % da banca", capField));

        card.add(grid, BorderLayout.CENTER);

        JLabel hint = Theme.label(
                "<html>Mudar a banca inicial mantém o lucro já feito. Para começar do zero usa \"Nova sessão\" na mesa.</html>",
                Theme.SMALL, Theme.TEXT_DIM);
        hint.setBorder(new EmptyBorder(12, 0, 0, 0));
        card.add(hint, BorderLayout.SOUTH);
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
    }

    // ---------------------------------------------------------------------
    // Confirmar
    // ---------------------------------------------------------------------

    private void confirm() {
        try {
            double bankroll = parse(bankrollField, "Banca inicial");
            double minBet = parse(minBetField, "Aposta mínima");
            double maxBet = parse(maxBetField, "Aposta máxima");
            double chip = parse(chipStepField, "Ficha / step");
            double minEdge = parseAllowNegative(minEdgeField, "Vantagem mínima");
            double cap = parse(capField, "Aposta máx. em % da banca");

            if (minBet > maxBet) {
                throw new IllegalArgumentException("A aposta mínima não pode ser maior que a máxima.");
            }
            if (cap > 100) {
                throw new IllegalArgumentException("A % máxima da banca tem de ser no máximo 100.");
            }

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

            errorLabel.setText(" ");
            listener.onRulesConfirmed(new Setup(
                    rules, bankroll, minBet, maxBet, chip, minEdge, cap / 100.0, cashOutSwitch.isSelected()));
        } catch (IllegalArgumentException ex) {
            errorLabel.setText(ex.getMessage());
        }
    }

    public void showError(String message) {
        errorLabel.setText(message);
    }

    private double parse(JTextField field, String name) {
        double value = parseAllowNegative(field, name);
        if (value <= 0) {
            throw new IllegalArgumentException(name + " tem de ser maior que zero.");
        }
        return value;
    }

    private double parseAllowNegative(JTextField field, String name) {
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
