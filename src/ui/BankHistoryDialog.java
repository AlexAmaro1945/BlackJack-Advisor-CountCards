package ui;

import model.BetComparison;
import model.HandLogEntry;
import persistence.AppState;
import persistence.BankArchive;
import persistence.BankArchiveRepository;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/*
 * Histórico de bancas: à esquerda a banca atual e as guardadas, à direita o
 * resumo e a lista de jogadas da que estiver escolhida. As bancas guardadas
 * podem mudar de nome ou ser apagadas; o que lá está registado não muda.
 */
public class BankHistoryDialog extends JDialog {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /*
     * archive = null na banca atual.
     */
    private record Item(BankArchive archive, AppState state) {
        double profit() {
            return state.getStatsCurrentBankroll() - state.getStatsInitialBankroll();
        }

        @Override
        public String toString() {
            String name = archive == null ? "Banca atual" : archive.name();
            return name + "   " + signed(profit());
        }
    }

    private final BankArchiveRepository repository;
    private final AppState currentState;

    private final DefaultListModel<Item> items = new DefaultListModel<>();
    private final JList<Item> list = new JList<>(items);

    private final JLabel nameLabel = Theme.label(" ", Theme.TITLE, Theme.TEXT);
    private final JLabel dateLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_DIM);
    private final JLabel moneyLabel = Theme.label(" ", Theme.NUMBER_SMALL, Theme.TEXT);
    private final JLabel statsLabel = Theme.label(" ", Theme.BODY, Theme.TEXT_MUTED);
    private final JLabel comparisonLabel = Theme.label(" ", Theme.BODY, Theme.TEXT_MUTED);
    private final JLabel handsNoteLabel = Theme.label(" ", Theme.SMALL, Theme.TEXT_DIM);
    private final FlatButton renameButton = new FlatButton("Mudar nome…", FlatButton.Style.NEUTRAL);
    private final FlatButton deleteButton = new FlatButton("Apagar…", FlatButton.Style.GHOST);

    private final DefaultTableModel handsModel = new DefaultTableModel(
            new Object[]{"Data", "Casino", "A app disse", "Apostei", "Método", "Resultado", "Lucro", "Banca"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    public BankHistoryDialog(Frame owner, BankArchiveRepository repository, AppState currentState) {
        super(owner, "Histórico de bancas", true);
        this.repository = repository;
        this.currentState = currentState;

        JPanel content = new JPanel(new BorderLayout(18, 0));
        content.setBorder(new EmptyBorder(18, 18, 18, 18));
        content.add(buildList(), BorderLayout.WEST);
        content.add(buildDetail(), BorderLayout.CENTER);
        setContentPane(content);

        list.addListSelectionListener(e -> showSelected());
        renameButton.addActionListener(e -> rename());
        deleteButton.addActionListener(e -> delete());

        refresh(null);
        setSize(1060, 640);
        setLocationRelativeTo(owner);
    }

    private JComponent buildList() {
        RoundedPanel card = Theme.card("Bancas");
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setBackground(Theme.SURFACE);
        list.setForeground(Theme.TEXT);
        list.setSelectionBackground(Theme.GOLD);
        list.setSelectionForeground(Theme.GOLD_DARK);
        list.setFont(Theme.BODY_BOLD);
        list.setFixedCellHeight(34);
        JScrollPane scroll = scroll(list, Theme.SURFACE);
        scroll.setPreferredSize(new Dimension(250, 100));
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildDetail() {
        RoundedPanel card = Theme.card(null);

        JPanel summary = Theme.transparent(new GridLayout(0, 1, 0, 5));
        summary.add(nameLabel);
        summary.add(dateLabel);
        summary.add(moneyLabel);

        // Linhas compridas: ocupam a largura toda, por baixo dos botões
        JPanel totals = Theme.transparent(new GridLayout(0, 1, 0, 5));
        totals.setBorder(new EmptyBorder(6, 0, 0, 0));
        totals.add(statsLabel);
        totals.add(comparisonLabel);

        JPanel buttons = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(renameButton);
        buttons.add(deleteButton);

        JPanel top = Theme.transparent(new BorderLayout());
        top.add(summary, BorderLayout.CENTER);
        top.add(buttons, BorderLayout.EAST);
        top.add(totals, BorderLayout.SOUTH);
        top.setBorder(new EmptyBorder(0, 0, 12, 0));
        card.add(top, BorderLayout.NORTH);

        JTable table = new JTable(handsModel);
        table.setBackground(Theme.SURFACE);
        table.setForeground(Theme.TEXT);
        table.setFont(Theme.BODY);
        table.setRowHeight(26);
        table.setGridColor(Theme.BORDER);
        table.setShowVerticalLines(false);
        table.setSelectionBackground(Theme.SURFACE_ALT);
        table.setSelectionForeground(Theme.TEXT);
        DefaultTableCellRenderer header = new DefaultTableCellRenderer();
        header.setBackground(Theme.SURFACE_ALT);
        header.setForeground(Theme.TEXT_MUTED);
        table.getTableHeader().setDefaultRenderer(header);
        table.getTableHeader().setReorderingAllowed(false);
        table.getColumnModel().getColumn(0).setPreferredWidth(120);
        table.getColumnModel().getColumn(4).setPreferredWidth(150);
        table.getColumnModel().getColumn(5).setPreferredWidth(120);
        card.add(scroll(table, Theme.SURFACE), BorderLayout.CENTER);

        handsNoteLabel.setBorder(new EmptyBorder(8, 0, 0, 0));
        card.add(handsNoteLabel, BorderLayout.SOUTH);
        return card;
    }

    private static JScrollPane scroll(JComponent view, Color background) {
        JScrollPane scroll = new JScrollPane(view);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(background);
        return scroll;
    }

    private void refresh(String selectId) {
        items.clear();
        items.addElement(new Item(null, currentState));
        int selected = 0;
        for (BankArchive archive : repository.getAll()) {
            if (archive.id().equals(selectId)) {
                selected = items.size();
            }
            items.addElement(new Item(archive, archive.state()));
        }
        list.setSelectedIndex(selected);
    }

    private void showSelected() {
        Item item = list.getSelectedValue();
        if (item == null) {
            return;
        }
        BankArchive archive = item.archive();
        AppState s = item.state();
        renameButton.setVisible(archive != null);
        deleteButton.setVisible(archive != null);

        nameLabel.setText(archive == null ? "Banca atual" : archive.name());
        dateLabel.setText(archive == null ? "Em jogo" : "Guardada em " + archive.archivedAt().format(DATE));
        moneyLabel.setText("Começou com " + money(s.getStatsInitialBankroll())
                + "  →  " + money(s.getStatsCurrentBankroll()) + "   (" + signed(item.profit()) + ")");
        moneyLabel.setForeground(Theme.colorForSigned(item.profit()));
        statsLabel.setText("Com aposta: " + s.getRoundsResolved() + " rondas · " + s.getWins() + " ganhas · "
                + s.getLosses() + " perdidas · " + s.getPushes() + " push · " + s.getBlackjacks() + " blackjacks · doubles "
                + s.getDoubleWins() + "/" + s.getDoubleLosses() + "/" + s.getDoublePushes()
                + " · " + s.getSplitRounds() + " splits");

        BetComparison c = s.getBetComparison();
        int rounds = c.getRounds();
        comparisonLabel.setText("Segundo o método: " + signed(c.getMethod().getProfit())
                + "  ·  fora do método: " + signed(c.getDeviation().getProfit())
                + "  ·  se seguisses sempre o método: " + signed(c.getAlwaysMethodProfit()));

        handsModel.setRowCount(0);
        List<HandLogEntry> hands = s.getHandLog();
        for (int i = hands.size() - 1; i >= 0; i--) {
            HandLogEntry h = hands.get(i);
            handsModel.addRow(new Object[]{
                    h.time().format(DATE_TIME),
                    h.casino().isEmpty() ? "—" : h.casino(),
                    h.signalToBet() ? "apostar " + money(h.referenceBet()) : "esperar",
                    h.stake() == null ? "não" : money(h.stake()),
                    h.check().getLabel(),
                    h.result(),
                    h.stake() == null ? "—" : signed(h.netProfit()),
                    money(h.bankrollAfter())
            });
        }
        int missing = rounds - hands.size();
        handsNoteLabel.setText(missing > 0
                ? missing + " rondas são de antes de a app guardar a lista de jogadas: contam só nos totais."
                : " ");
    }

    private void rename() {
        Item item = list.getSelectedValue();
        if (item == null || item.archive() == null) {
            return;
        }
        Object answer = JOptionPane.showInputDialog(this, "Novo nome da banca:", "Histórico de bancas",
                JOptionPane.PLAIN_MESSAGE, null, null, item.archive().name());
        if (answer == null) {
            return;
        }
        String name = answer.toString().trim();
        if (name.isEmpty() || repository.isNameTaken(name, item.archive().id())) {
            showError(name.isEmpty() ? "O nome não pode ficar vazio." : "Já existe uma banca com esse nome.");
            return;
        }
        try {
            repository.save(item.archive().withName(name));
        } catch (IOException ex) {
            showError("Não foi possível gravar: " + ex.getMessage());
        }
        refresh(item.archive().id());
    }

    private void delete() {
        Item item = list.getSelectedValue();
        if (item == null || item.archive() == null) {
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this,
                "Apagar a banca \"" + item.archive().name() + "\" e as suas jogadas? Não dá para desfazer.",
                "Apagar banca", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (answer != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            repository.delete(item.archive().id());
        } catch (IOException ex) {
            showError("Não foi possível apagar: " + ex.getMessage());
        }
        refresh(null);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Aviso", JOptionPane.WARNING_MESSAGE);
    }

    private static String money(double value) {
        return String.format(Locale.US, "%.2f €", value);
    }

    private static String signed(double value) {
        double rounded = Math.round(value * 100.0) / 100.0;
        return (rounded > 0 ? "+" : "") + money(rounded);
    }
}
