package ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/*
 * Grupo de botões em "pílula" onde só um pode estar selecionado
 * (substitui as combo boxes no ecrã de regras: tudo fica visível de uma vez).
 */
public class SegmentedControl<T> extends JPanel {

    private final List<T> values = new ArrayList<>();
    private final List<JToggleButton> buttons = new ArrayList<>();
    private final ButtonGroup group = new ButtonGroup();
    private Consumer<T> listener;
    private boolean silent = false;

    public SegmentedControl(List<T> values, List<String> labels) {
        super(new GridLayout(1, values.size(), 6, 0));
        setOpaque(false);

        for (int i = 0; i < values.size(); i++) {
            T value = values.get(i);
            PillToggle button = new PillToggle(labels.get(i));
            button.addActionListener(e -> {
                if (!silent && listener != null) {
                    listener.accept(value);
                }
            });
            group.add(button);
            buttons.add(button);
            this.values.add(value);
            add(button);
        }

        if (!buttons.isEmpty()) {
            buttons.get(0).setSelected(true);
        }
    }

    public void setOnChange(Consumer<T> listener) {
        this.listener = listener;
    }

    public T getSelected() {
        for (int i = 0; i < buttons.size(); i++) {
            if (buttons.get(i).isSelected()) {
                return values.get(i);
            }
        }
        return values.isEmpty() ? null : values.get(0);
    }

    /*
     * Seleciona sem disparar o listener.
     */
    public void setSelected(T value) {
        silent = true;
        try {
            for (int i = 0; i < values.size(); i++) {
                if (Objects.equals(values.get(i), value)) {
                    buttons.get(i).setSelected(true);
                }
            }
        } finally {
            silent = false;
        }
        repaint();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        for (JToggleButton b : buttons) {
            b.setEnabled(enabled);
        }
    }

    /*
     * Botão de alternar com fundo dourado quando selecionado.
     */
    static class PillToggle extends JToggleButton {

        PillToggle(String text) {
            super(text);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setFont(Theme.BODY_BOLD);
            setBorder(new EmptyBorder(8, 12, 8, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.enableAntialiasing(g2);

            Color bg;
            Color fg;
            if (isSelected()) {
                bg = isEnabled() ? Theme.GOLD : Theme.BORDER;
                fg = Theme.GOLD_DARK;
            } else {
                bg = getModel().isRollover() && isEnabled() ? Theme.SURFACE_ALT : Theme.INPUT;
                fg = isEnabled() ? Theme.TEXT_MUTED : Theme.TEXT_DIM;
            }
            setForeground(fg);

            g2.setColor(bg);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            if (!isSelected()) {
                g2.setColor(Theme.BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
