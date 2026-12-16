package ui;

import javax.swing.*;
import java.awt.*;

/*
 * JPanel com fundo arredondado e borda fina (os "cartões" da interface).
 */
public class RoundedPanel extends JPanel {

    private Color fill;
    private Color stroke;
    private final int radius;

    public RoundedPanel(Color fill, Color stroke, int radius) {
        this.fill = fill;
        this.stroke = stroke;
        this.radius = radius;
        setOpaque(false);
    }

    public void setColors(Color fill, Color stroke) {
        this.fill = fill;
        this.stroke = stroke;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.enableAntialiasing(g2);
        g2.setColor(fill);
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
        if (stroke != null) {
            g2.setColor(stroke);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
        }
        g2.dispose();
        super.paintComponent(g);
    }
}
