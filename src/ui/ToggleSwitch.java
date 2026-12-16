package ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

/*
 * Interruptor on/off (substitui as checkboxes).
 */
public class ToggleSwitch extends JComponent {

    private boolean selected;
    private Consumer<Boolean> listener;

    public ToggleSwitch(boolean selected) {
        this.selected = selected;
        setPreferredSize(new Dimension(46, 24));
        setMinimumSize(new Dimension(46, 24));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setOpaque(false);

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (!isEnabled()) {
                    return;
                }
                ToggleSwitch.this.selected = !ToggleSwitch.this.selected;
                repaint();
                if (listener != null) {
                    listener.accept(ToggleSwitch.this.selected);
                }
            }
        });
    }

    public boolean isSelected() {
        return selected;
    }

    /*
     * Muda o estado sem disparar o listener.
     */
    public void setSelected(boolean selected) {
        this.selected = selected;
        repaint();
    }

    public void setOnChange(Consumer<Boolean> listener) {
        this.listener = listener;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.enableAntialiasing(g2);

        int w = 44;
        int h = 22;
        int y = (getHeight() - h) / 2;

        boolean on = selected && isEnabled();
        g2.setColor(on ? Theme.GOLD : Theme.INPUT);
        g2.fillRoundRect(0, y, w, h, h, h);
        g2.setColor(on ? Theme.GOLD : Theme.BORDER);
        g2.drawRoundRect(0, y, w, h, h, h);

        int knob = h - 6;
        int x = selected ? w - knob - 3 : 3;
        g2.setColor(on ? Theme.GOLD_DARK : (isEnabled() ? Theme.TEXT_MUTED : Theme.BORDER));
        g2.fillOval(x, y + 3, knob, knob);
        g2.dispose();
    }
}
