package ui;

import javax.swing.*;
import java.awt.*;
import java.util.Locale;

/*
 * Linha de uma ação na análise: nome, barra W/P/L e EV.
 * A melhor ação fica destacada a dourado; ações ilegais ficam a cinzento.
 */
public class EvBar extends JComponent {

    private final String actionName;
    private boolean legal = false;
    private boolean best = false;
    private boolean hasValue = false;
    private double ev;
    private double win;
    private double push;
    private double lose;

    public EvBar(String actionName) {
        this.actionName = actionName;
        setPreferredSize(new Dimension(360, 34));
        setMinimumSize(new Dimension(200, 34));
        setOpaque(false);
    }

    public void clear() {
        hasValue = false;
        best = false;
        repaint();
    }

    public void setIllegal() {
        hasValue = true;
        legal = false;
        best = false;
        repaint();
    }

    public void setValue(double ev, double win, double push, double lose, boolean best) {
        this.hasValue = true;
        this.legal = true;
        this.ev = ev;
        this.win = win;
        this.push = push;
        this.lose = lose;
        this.best = best;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.enableAntialiasing(g2);

        int w = getWidth();
        int h = getHeight();

        if (best) {
            g2.setColor(new Color(Theme.GOLD.getRed(), Theme.GOLD.getGreen(), Theme.GOLD.getBlue(), 40));
            g2.fillRoundRect(0, 1, w - 1, h - 3, 10, 10);
            g2.setColor(Theme.GOLD);
            g2.drawRoundRect(0, 1, w - 1, h - 3, 10, 10);
        }

        int nameWidth = 96;
        int evWidth = 82;
        FontMetrics fm;

        g2.setFont(best ? Theme.BODY_BOLD : Theme.BODY);
        fm = g2.getFontMetrics();
        int baseline = (h - fm.getHeight()) / 2 + fm.getAscent();
        g2.setColor(!hasValue || legal ? (best ? Theme.GOLD : Theme.TEXT) : Theme.TEXT_DIM);
        g2.drawString(actionName, 10, baseline);

        int barX = nameWidth;
        int barW = Math.max(20, w - nameWidth - evWidth - 10);
        int barH = 8;
        int barY = (h - barH) / 2;

        g2.setColor(Theme.INPUT);
        g2.fillRoundRect(barX, barY, barW, barH, barH, barH);

        String evText;
        Color evColor;

        if (!hasValue) {
            evText = "—";
            evColor = Theme.TEXT_DIM;
        } else if (!legal) {
            evText = "n/d";
            evColor = Theme.TEXT_DIM;
        } else {
            double total = Math.max(1e-9, win + push + lose);
            int wW = (int) Math.round(barW * win / total);
            int wP = (int) Math.round(barW * push / total);
            int wL = Math.max(0, barW - wW - wP);

            Shape oldClip = g2.getClip();
            g2.setClip(new java.awt.geom.RoundRectangle2D.Float(barX, barY, barW, barH, barH, barH));
            g2.setColor(Theme.POSITIVE);
            g2.fillRect(barX, barY, wW, barH);
            g2.setColor(Theme.TEXT_DIM);
            g2.fillRect(barX + wW, barY, wP, barH);
            g2.setColor(Theme.NEGATIVE);
            g2.fillRect(barX + wW + wP, barY, wL, barH);
            g2.setClip(oldClip);

            evText = String.format(Locale.US, "%+.3f", ev);
            evColor = Theme.colorForSigned(ev);

            setToolTipText(String.format(Locale.US,
                    "%s — ganha %.1f%% · empata %.1f%% · perde %.1f%%",
                    actionName, win * 100, push * 100, lose * 100));
        }

        g2.setFont(Theme.BODY_BOLD);
        fm = g2.getFontMetrics();
        g2.setColor(evColor);
        g2.drawString(evText, w - 10 - fm.stringWidth(evText), baseline);
        g2.dispose();
    }
}
