package ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/*
 * Botão "flat" arredondado, com cor de fundo por estilo e efeito de hover.
 */
public class FlatButton extends JButton {

    public enum Style {
        PRIMARY(Theme.GOLD, Theme.GOLD_DARK),
        SUCCESS(new Color(0x25764E), Theme.TEXT),
        DANGER(new Color(0xB2443B), Theme.TEXT),
        INFO(new Color(0x2F6EA8), Theme.TEXT),
        NEUTRAL(Theme.SURFACE_ALT, Theme.TEXT),
        GHOST(new Color(0, 0, 0, 0), Theme.TEXT_MUTED);

        final Color background;
        final Color foreground;

        Style(Color background, Color foreground) {
            this.background = background;
            this.foreground = foreground;
        }
    }

    private Style style;

    public FlatButton(String text, Style style) {
        super(text);
        this.style = style;
        setContentAreaFilled(false);
        setFocusPainted(false);
        setBorderPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setFont(Theme.BODY_BOLD);
        setForeground(style.foreground);
        setBorder(new EmptyBorder(9, 16, 9, 16));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    public void setStyle(Style style) {
        this.style = style;
        setForeground(style.foreground);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.enableAntialiasing(g2);

        ButtonModel model = getModel();
        Color bg = style.background;
        if (!isEnabled()) {
            bg = Theme.SURFACE;
            setForeground(Theme.TEXT_DIM);
        } else {
            setForeground(style.foreground);
            if (model.isPressed()) {
                bg = shade(bg, 0.82f);
            } else if (model.isRollover()) {
                bg = style == Style.GHOST ? Theme.SURFACE_ALT : shade(bg, 1.12f);
            }
        }

        g2.setColor(bg);
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
        if (style == Style.GHOST || style == Style.NEUTRAL || !isEnabled()) {
            g2.setColor(Theme.BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
        }
        g2.dispose();
        super.paintComponent(g);
    }

    private static Color shade(Color c, float factor) {
        if (c.getAlpha() == 0) {
            return c;
        }
        int r = Math.min(255, Math.round(c.getRed() * factor));
        int g = Math.min(255, Math.round(c.getGreen() * factor));
        int b = Math.min(255, Math.round(c.getBlue() * factor));
        return new Color(r, g, b, c.getAlpha());
    }
}
