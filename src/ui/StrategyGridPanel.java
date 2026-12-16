package ui;

import model.Action;
import model.CalculationMode;
import model.Card;
import model.Rules;
import model.StrategyCell;
import strategy.GridAdvisorEngine;

import javax.swing.*;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.util.List;

/*
 * Grelha principal.
 *
 * - No modo manual: mostra a grelha normal
 * - No modo exato: mostra apenas uma área limpa
 */
public class StrategyGridPanel extends JPanel {

    private static final String[] DEALER_COLUMNS = {"2", "3", "4", "5", "6", "7", "8", "9", "10", "A"};

    private static final String[] HARD_ROWS = {
            "17+", "16", "15", "14", "13", "12", "11", "10", "9", "5 thru 8"
    };

    private static final String[] SOFT_ROWS = {
            "A,9", "A,8", "A,7", "A,6", "A,5", "A,4", "A,3", "A,2"
    };

    private static final String[] PAIR_ROWS = {
            "A,A", "10,10", "9,9", "8,8", "7,7", "6,6", "5,5", "4,4", "3,3", "2,2"
    };

    private final JPanel contentPanel;
    private final GridAdvisorEngine approxGridEngine;

    private double currentTrueCount = 0.0;
    private Rules currentRules = null;
    private CalculationMode currentMode = CalculationMode.TC_APPROX_SHOE;

    public StrategyGridPanel() {

        setLayout(new BorderLayout());

        approxGridEngine = new GridAdvisorEngine();
        contentPanel = new JPanel(new BorderLayout());

        add(contentPanel, BorderLayout.CENTER);
    }

    public void updateGrid(CalculationMode mode,
                           double trueCount,
                           Rules rules,
                           List<Card> exposedCards) {
        this.currentMode = mode;
        this.currentTrueCount = trueCount;
        this.currentRules = rules;
        rebuildContent();
    }

    private void rebuildContent() {
        contentPanel.removeAll();

        if (currentRules == null) {
            contentPanel.revalidate();
            contentPanel.repaint();
            return;
        }

        if (currentMode == CalculationMode.EXACT_COMPOSITION) {
            contentPanel.add(new JPanel(), BorderLayout.CENTER);
        } else {
            contentPanel.add(createManualGridScrollPane(), BorderLayout.CENTER);
        }

        contentPanel.revalidate();
        contentPanel.repaint();
    }

    private JComponent createManualGridScrollPane() {
        JPanel gridPanel = new JPanel(new GridBagLayout());

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.insets = new Insets(1, 1, 1, 1);
        gbc.weightx = 1.0;
        gbc.weighty = 1.0;

        int row = 0;

        gbc.gridx = 0;
        gbc.gridy = row;
        gridPanel.add(createHeaderCell("Player / Dealer"), gbc);

        for (int i = 0; i < DEALER_COLUMNS.length; i++) {
            gbc.gridx = i + 1;
            gridPanel.add(createHeaderCell(DEALER_COLUMNS[i]), gbc);
        }

        row++;
        row = addSection(gridPanel, "HARD", HARD_ROWS, row, gbc);
        row = addSection(gridPanel, "SOFT", SOFT_ROWS, row, gbc);
        row = addSection(gridPanel, "PAIRS", PAIR_ROWS, row, gbc);

        return new JScrollPane(gridPanel);
    }

    private int addSection(JPanel gridPanel,
                           String sectionName,
                           String[] rowLabels,
                           int startRow,
                           GridBagConstraints gbc) {

        int row = startRow;

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.gridwidth = DEALER_COLUMNS.length + 1;
        gridPanel.add(createSectionCell(sectionName), gbc);

        row++;
        gbc.gridwidth = 1;

        for (String rowLabel : rowLabels) {

            gbc.gridx = 0;
            gbc.gridy = row;
            gridPanel.add(createRowHeaderCell(rowLabel), gbc);

            for (int col = 0; col < DEALER_COLUMNS.length; col++) {

                StrategyCell cell = approxGridEngine.buildCell(
                        sectionName,
                        rowLabel,
                        DEALER_COLUMNS[col],
                        currentTrueCount,
                        currentRules
                );

                gbc.gridx = col + 1;
                gbc.gridy = row;
                gridPanel.add(createStrategyCell(cell), gbc);
            }

            row++;
        }

        return row;
    }

    private JComponent createHeaderCell(String text) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setOpaque(true);
        label.setBackground(new Color(230, 230, 230));
        label.setBorder(new LineBorder(Color.BLACK));
        label.setFont(new Font("Arial", Font.BOLD, 11));
        return label;
    }

    private JComponent createSectionCell(String text) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setOpaque(true);
        label.setBackground(new Color(210, 210, 210));
        label.setBorder(new LineBorder(Color.BLACK));
        label.setFont(new Font("Arial", Font.BOLD, 12));
        return label;
    }

    private JComponent createRowHeaderCell(String text) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setOpaque(true);
        label.setBackground(new Color(245, 245, 245));
        label.setBorder(new LineBorder(Color.BLACK));
        label.setFont(new Font("Arial", Font.PLAIN, 10));
        return label;
    }

    private JComponent createStrategyCell(StrategyCell cell) {

        JPanel panel = new JPanel(new GridLayout(2, 1));
        panel.setPreferredSize(new Dimension(60, 38));
        panel.setBorder(new LineBorder(Color.BLACK));
        panel.setBackground(getActionColor(cell.getAction()));

        JLabel actionLabel = new JLabel(cell.getAction().getShortName(), SwingConstants.CENTER);
        actionLabel.setFont(new Font("Arial", Font.BOLD, 10));

        JLabel winLabel = new JLabel(String.format("%.0f%%", cell.getWinProbability()), SwingConstants.CENTER);
        winLabel.setFont(new Font("Arial", Font.PLAIN, 9));

        panel.add(actionLabel);
        panel.add(winLabel);

        return panel;
    }

    private Color getActionColor(Action action) {
        return switch (action) {
            case HIT -> new Color(110, 200, 110);
            case STAND -> new Color(220, 90, 90);
            case DOUBLE -> new Color(255, 170, 70);
            case SPLIT -> new Color(90, 150, 255);
            case SURRENDER -> new Color(170, 120, 220);
        };
    }
}