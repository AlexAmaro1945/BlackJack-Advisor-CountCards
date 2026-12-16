package ui;

import model.BettingMethod;
import model.BettingPlan;
import model.TableLimits;
import strategy.BankrollManager;
import strategy.BettingAdvisor;
import strategy.EdgeModel;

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
 * Menu de escolha do método de aposta.
 *
 * À esquerda os métodos, com o risco que cada um tem para esta banca. À direita
 * os valores, já preenchidos com as sugestões, que o utilizador pode mudar. Se
 * ficarem mais arriscados, aparece um aviso, mas são as regras que ele decidiu
 * seguir: cumpri-las conta como jogar bem.
 */
public class BettingMethodDialog extends JDialog {

    private static final double[] PREVIEW_STEPS = {0.0, 0.5, 1.0, 1.5, 2.0, 3.0};

    private final double bankroll;
    private final TableLimits table;
    private final BettingAdvisor advisor;

    private final Map<BettingMethod, MethodButton> methodButtons = new EnumMap<>(BettingMethod.class);
    private BettingMethod method;

    private final JTextField minBetField = Theme.textField("", 6);
    private final JTextField maxBetField = Theme.textField("", 6);
    private final JTextField minEdgeField = Theme.textField("", 6);
    private final JTextField limitField = Theme.textField("", 6);
    private final JLabel minBetTitle = Theme.label("Aposta mínima (€)", Theme.SMALL_BOLD, Theme.TEXT_MUTED);
    private final JLabel minBetHint = hint();
    private final JLabel maxBetHint = hint();
    private final JLabel minEdgeHint = hint();
    private final JLabel limitHint = hint();

    private final JPanel preview = Theme.transparent(new GridLayout(2, PREVIEW_STEPS.length, 6, 2));
    private final JLabel riskLabel = Theme.label(" ", Theme.BODY, Theme.TEXT);
    private final JLabel noticeLabel = Theme.label(" ", Theme.BODY, Theme.TEXT_MUTED);
    private final JLabel errorLabel = Theme.label(" ", Theme.BODY_BOLD, Theme.NEGATIVE);
    private final FlatButton useSuggestedButton = new FlatButton("Usar os sugeridos", FlatButton.Style.NEUTRAL);
    private final FlatButton confirmButton = new FlatButton("Usar este método", FlatButton.Style.PRIMARY);

    private boolean syncing = false;
    private BettingPlan result;

    public BettingMethodDialog(Window owner, double bankroll, TableLimits table, EdgeModel edges, BettingPlan current) {
        super(owner, "Método de aposta", ModalityType.APPLICATION_MODAL);
        this.bankroll = bankroll;
        this.table = table;
        this.advisor = new BettingAdvisor(edges, bankroll, table);

        JPanel content = new JPanel(new BorderLayout(0, 14));
        content.setBorder(new EmptyBorder(18, 18, 16, 18));
        content.add(buildHeader(), BorderLayout.NORTH);
        JPanel columns = Theme.transparent(new GridLayout(1, 2, 16, 0));
        columns.add(buildMethods());
        columns.add(buildValues());
        content.add(columns, BorderLayout.CENTER);
        content.add(buildFooter(), BorderLayout.SOUTH);
        setContentPane(content);

        DocumentListener updater = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                refresh();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                refresh();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                refresh();
            }
        };
        for (JTextField field : List.of(minBetField, maxBetField, minEdgeField, limitField)) {
            field.getDocument().addDocumentListener(updater);
        }
        useSuggestedButton.addActionListener(e -> show(advisor.suggest(method)));
        confirmButton.addActionListener(e -> confirm());
        getRootPane().registerKeyboardAction(e -> dispose(),
                KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);

        show(current);
        setSize(1080, 730);
        setLocationRelativeTo(owner);
    }

    /*
     * O plano escolhido, ou null se o utilizador cancelou.
     */
    public BettingPlan getResult() {
        return result;
    }

    // ---------------------------------------------------------------------
    // Construção
    // ---------------------------------------------------------------------

    private JComponent buildHeader() {
        JPanel header = Theme.transparent(new GridLayout(0, 1, 0, 4));
        header.add(Theme.label("Como queres apostar?", Theme.TITLE, Theme.TEXT));
        header.add(Theme.label("Tudo calculado para uma banca inicial de " + money(bankroll)
                + " numa mesa de " + money(table.min()) + " a " + money(table.max())
                + ". Podes mudar qualquer valor.", Theme.BODY, Theme.TEXT_MUTED));
        return header;
    }

    private JComponent buildMethods() {
        JPanel list = Theme.transparent(new GridLayout(0, 1, 0, 8));
        ButtonGroup group = new ButtonGroup();
        for (BettingMethod option : BettingMethod.values()) {
            BettingAdvisor.Risk risk = advisor.risk(advisor.suggest(option));
            String name = option.getLabel()
                    + (option == BettingAdvisor.RECOMMENDED ? "  ·  recomendado" : "");
            MethodButton button = new MethodButton(name, option.getDescription(),
                    "Risco de a banca cair para metade: " + BettingAdvisor.chance(risk.halfLossChance()));
            button.addActionListener(e -> show(advisor.suggest(option)));
            group.add(button);
            methodButtons.put(option, button);
            list.add(button);
        }
        return list;
    }

    private JComponent buildValues() {
        RoundedPanel card = Theme.card(null);
        JPanel titleRow = Theme.transparent(new BorderLayout());
        titleRow.setBorder(new EmptyBorder(0, 0, 8, 0));
        titleRow.setPreferredSize(new Dimension(100, 44));
        titleRow.add(Theme.sectionTitle("Os teus valores"), BorderLayout.WEST);
        titleRow.add(useSuggestedButton, BorderLayout.EAST);
        card.add(titleRow, BorderLayout.NORTH);

        JPanel grid = Theme.transparent(new GridLayout(0, 2, 12, 10));
        grid.add(field(minBetTitle, minBetField, minBetHint));
        grid.add(field(title("Aposta máxima (€)"), maxBetField, maxBetHint));
        grid.add(field(title("Vantagem mínima para jogar (EV, %)"), minEdgeField, minEdgeHint));
        grid.add(field(title("Limite por mão (% da banca atual)"), limitField, limitHint));

        JPanel previewBox = Theme.transparent(new BorderLayout(0, 4));
        previewBox.setBorder(new EmptyBorder(14, 0, 0, 0));
        previewBox.add(title("Quanto apostas, conforme a vantagem"), BorderLayout.NORTH);
        previewBox.add(preview, BorderLayout.CENTER);

        JPanel top = Theme.transparent(new BorderLayout());
        top.add(grid, BorderLayout.NORTH);
        top.add(previewBox, BorderLayout.SOUTH);

        JPanel messages = Theme.transparent(new BorderLayout(0, 10));
        messages.setBorder(new EmptyBorder(14, 0, 0, 0));
        messages.add(riskLabel, BorderLayout.NORTH);
        noticeLabel.setVerticalAlignment(SwingConstants.TOP);
        messages.add(noticeLabel, BorderLayout.CENTER);

        JPanel body = Theme.transparent(new BorderLayout());
        body.add(top, BorderLayout.NORTH);
        body.add(messages, BorderLayout.CENTER);
        card.add(body, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildFooter() {
        JPanel footer = Theme.transparent(new BorderLayout(10, 0));
        footer.add(errorLabel, BorderLayout.CENTER);
        JPanel buttons = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        FlatButton cancel = new FlatButton("Cancelar", FlatButton.Style.GHOST);
        cancel.addActionListener(e -> dispose());
        buttons.add(cancel);
        buttons.add(confirmButton);
        footer.add(buttons, BorderLayout.EAST);
        return footer;
    }

    private static JComponent field(JLabel title, JTextField field, JLabel hint) {
        JPanel panel = Theme.transparent(new BorderLayout(0, 4));
        panel.add(title, BorderLayout.NORTH);
        panel.add(field, BorderLayout.CENTER);
        panel.add(hint, BorderLayout.SOUTH);
        return panel;
    }

    private static JLabel title(String text) {
        return Theme.label(text, Theme.SMALL_BOLD, Theme.TEXT_MUTED);
    }

    private static JLabel hint() {
        return Theme.label(" ", Theme.SMALL, Theme.TEXT_DIM);
    }

    // ---------------------------------------------------------------------
    // Comportamento
    // ---------------------------------------------------------------------

    private void show(BettingPlan plan) {
        syncing = true;
        try {
            method = plan.method();
            methodButtons.get(method).setSelected(true);
            minBetField.setText(BettingAdvisor.number(plan.minBet()));
            maxBetField.setText(BettingAdvisor.number(plan.maxBet()));
            minEdgeField.setText(BettingAdvisor.number(plan.minEdgePercent()));
            limitField.setText(BettingAdvisor.number(plan.maxFractionOfBankroll() * 100.0));
            boolean flat = method.getType() == BettingMethod.Type.FLAT;
            minBetTitle.setText(flat ? "Aposta (€)" : "Aposta mínima (€)");
            maxBetField.setEnabled(!flat);
        } finally {
            syncing = false;
        }
        refresh();
    }

    private void refresh() {
        if (syncing) {
            return;
        }
        BettingPlan suggested = advisor.suggest(method);
        minBetHint.setText("Sugerida: " + money(suggested.minBet()));
        maxBetHint.setText(method.getType() == BettingMethod.Type.FLAT
                ? "Na aposta fixa é igual" : "Sugerida: " + money(suggested.maxBet()));
        minEdgeHint.setText("Sugerida: " + BettingAdvisor.number(suggested.minEdgePercent()) + "%");
        limitHint.setText("Sugerido: " + BettingAdvisor.number(suggested.maxFractionOfBankroll() * 100.0) + "%");

        BettingPlan plan;
        try {
            plan = read();
        } catch (IllegalArgumentException invalid) {
            errorLabel.setText(invalid.getMessage());
            confirmButton.setEnabled(false);
            useSuggestedButton.setVisible(true);
            riskLabel.setText(" ");
            noticeLabel.setText(" ");
            fillPreview(null);
            return;
        }
        errorLabel.setText(" ");
        confirmButton.setEnabled(true);
        useSuggestedButton.setVisible(!plan.sameAs(suggested));
        fillPreview(plan);

        BettingAdvisor.Risk risk = advisor.risk(plan);
        riskLabel.setText(html("Risco de a banca cair para metade: " + BettingAdvisor.chance(risk.halfLossChance())
                + "<br>Ganho médio esperado: " + String.format(Locale.US, "%+.2f €", risk.profitPer100Hands())
                + " por cada 100 mãos vistas"));
        showNotice(plan, suggested, risk);
    }

    private void showNotice(BettingPlan plan, BettingPlan suggested, BettingAdvisor.Risk risk) {
        List<String> warnings = advisor.warnings(plan);
        if (!warnings.isEmpty()) {
            double before = advisor.risk(suggested).halfLossChance();
            StringBuilder text = new StringBuilder("<b>⚠ Mais risco do que o sugerido</b>");
            for (String warning : warnings) {
                text.append("<br>• ").append(warning);
            }
            if (!BettingAdvisor.chance(before).equals(BettingAdvisor.chance(risk.halfLossChance()))) {
                text.append("<br>O risco de a banca cair para metade passa de ").append(BettingAdvisor.chance(before))
                        .append(" para ").append(BettingAdvisor.chance(risk.halfLossChance())).append(".");
            }
            text.append("<br><br>Podes usar na mesma: passam a ser as tuas regras, e cumpri-las conta como jogar bem.");
            noticeLabel.setForeground(Theme.WARNING);
            noticeLabel.setText(html(text.toString()));
            return;
        }

        noticeLabel.setForeground(Theme.TEXT_MUTED);
        double needed = advisor.bankrollForMethod(method);
        if (needed > 0) {
            noticeLabel.setText(html("A tua banca é pequena para esta mesa: apostar o mínimo já pesa muito, "
                    + "por isso o risco é alto mesmo com os valores sugeridos. Para o risco normal deste método, "
                    + "a banca devia andar pelos " + money(needed) + "."));
        } else if (method == BettingMethod.KELLY_FULL) {
            noticeLabel.setForeground(Theme.WARNING);
            noticeLabel.setText(html("⚠ Este método já é arriscado por si. Com meio Kelly ganhas cerca de 3/4 do mesmo "
                    + "crescimento, com muito menos quedas."));
        } else {
            noticeLabel.setText(html("São estimativas: contam com uma contagem sem erros e com 75% do sapato jogado."));
        }
    }

    private void fillPreview(BettingPlan plan) {
        preview.removeAll();
        double start = plan == null ? 0.0 : Math.max(0.0, plan.minEdgePercent());
        for (double step : PREVIEW_STEPS) {
            preview.add(centered(plan == null ? " " : String.format(Locale.US, "%.2f%%", start + step),
                    Theme.SMALL, Theme.TEXT_DIM));
        }
        for (double step : PREVIEW_STEPS) {
            double bet = plan == null ? 0.0 : BankrollManager.betFor(plan, table, bankroll, start + step);
            preview.add(centered(plan == null ? " " : bet > 0 ? money(bet) : "esperar",
                    Theme.BODY_BOLD, bet > 0 ? Theme.GOLD : Theme.TEXT_MUTED));
        }
        preview.revalidate();
        preview.repaint();
    }

    private static JLabel centered(String text, Font font, Color color) {
        JLabel label = Theme.label(text, font, color);
        label.setHorizontalAlignment(SwingConstants.CENTER);
        return label;
    }

    private BettingPlan read() {
        double min = parse(minBetField, "Aposta");
        double max = method.getType() == BettingMethod.Type.FLAT ? min : parse(maxBetField, "Aposta máxima");
        double edge = parse(minEdgeField, "Vantagem mínima");
        double limit = parse(limitField, "Limite por mão");
        if (min < table.min() - 1e-9 || max > table.max() + 1e-9) {
            throw new IllegalArgumentException("As apostas têm de ficar entre " + money(table.min())
                    + " e " + money(table.max()) + ", os limites da mesa.");
        }
        if (min > max) {
            throw new IllegalArgumentException("A aposta mínima não pode ser maior que a máxima.");
        }
        if (limit <= 0 || limit > 100) {
            throw new IllegalArgumentException("O limite por mão tem de ser maior que 0% e no máximo 100%.");
        }
        if (min > bankroll * limit / 100.0 + 1e-9) {
            throw new IllegalArgumentException("Com este limite por mão nunca apostavas: a aposta mínima já o passa.");
        }
        return new BettingPlan(method, min, max, edge, limit / 100.0);
    }

    private static double parse(JTextField field, String name) {
        try {
            double value = Double.parseDouble(field.getText().trim().replace(",", "."));
            if (Double.isFinite(value)) {
                return value;
            }
        } catch (NumberFormatException ignored) {
            // cai na mensagem de baixo
        }
        throw new IllegalArgumentException(name + ": escreve um número.");
    }

    /*
     * Se o risco ficou acima do sugerido, confirma antes de aceitar.
     */
    private void confirm() {
        BettingPlan plan;
        try {
            plan = read();
        } catch (IllegalArgumentException invalid) {
            errorLabel.setText(invalid.getMessage());
            return;
        }
        List<String> warnings = advisor.warnings(plan);
        if (!warnings.isEmpty()) {
            Object[] options = {"Usar os sugeridos", "Manter os meus valores", "Voltar"};
            StringBuilder text = new StringBuilder("Os teus valores têm mais risco do que os sugeridos:");
            for (String warning : warnings) {
                text.append("\n• ").append(warning);
            }
            text.append("\n\nSe os mantiveres, passam a ser as tuas regras e cumpri-las conta como jogar bem.");
            int answer = JOptionPane.showOptionDialog(this, text.toString(), "Mais risco",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
            if (answer == 0) {
                plan = advisor.suggest(method);
            } else if (answer != 1) {
                return;
            }
        }
        result = plan;
        dispose();
    }

    private static String html(String text) {
        return "<html><body style='width:350px'>" + text + "</body></html>";
    }

    private static String money(double value) {
        return BettingAdvisor.number(value) + " €";
    }

    /*
     * Um método da lista. É um botão de alternar, por isso também funciona com
     * o teclado.
     */
    private static class MethodButton extends JToggleButton {

        private final JLabel name;
        private final JLabel risk;

        MethodButton(String title, String description, String riskText) {
            setLayout(new BorderLayout(0, 3));
            setContentAreaFilled(false);
            setBorder(new EmptyBorder(9, 14, 9, 14));
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleName(title);

            name = Theme.label(title, Theme.BODY_BOLD, Theme.TEXT);
            risk = Theme.label(riskText, Theme.SMALL_BOLD, Theme.TEXT_MUTED);
            JLabel text = Theme.label("<html><body style='width:345px'>" + description + "</body></html>",
                    Theme.SMALL, Theme.TEXT_MUTED);
            add(name, BorderLayout.NORTH);
            add(text, BorderLayout.CENTER);
            add(risk, BorderLayout.SOUTH);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.enableAntialiasing(g2);
            name.setForeground(isSelected() ? Theme.GOLD : Theme.TEXT);
            g2.setColor(isSelected() || getModel().isRollover() ? Theme.SURFACE_ALT : Theme.SURFACE);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            g2.setColor(isSelected() ? Theme.GOLD : hasFocus() ? Theme.TEXT_MUTED : Theme.BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            g2.dispose();
        }

        @Override
        protected void paintBorder(Graphics g) {
            // A moldura é desenhada com o fundo
        }
    }
}
