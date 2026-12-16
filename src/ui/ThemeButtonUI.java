package ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicGraphicsUtils;
import java.awt.*;

/*
 * Aspeto dos botões normais do Swing, como os que os diálogos (JOptionPane)
 * criam sozinhos: fundo escuro e letra clara, iguais aos FlatButton.
 *
 * Os FlatButton pintam o próprio fundo, por isso aqui só recebem o texto.
 */
public class ThemeButtonUI extends BasicButtonUI {

    // O Swing procura este método pelo nome
    public static ComponentUI createUI(JComponent component) {
        return new ThemeButtonUI();
    }

    @Override
    public void installDefaults(AbstractButton button) {
        super.installDefaults(button);
        button.setRolloverEnabled(true);
        button.setOpaque(false);
        button.setBorder(new EmptyBorder(9, 16, 9, 16));
        button.setFont(Theme.BODY_BOLD);
    }

    @Override
    public void paint(Graphics g, JComponent component) {
        AbstractButton button = (AbstractButton) component;
        if (button.isContentAreaFilled()) {
            ButtonModel model = button.getModel();
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.enableAntialiasing(g2);
            g2.setColor(!model.isEnabled() ? Theme.SURFACE
                    : model.isPressed() || model.isRollover() ? Theme.BORDER : Theme.SURFACE_ALT);
            g2.fillRoundRect(0, 0, component.getWidth() - 1, component.getHeight() - 1, 12, 12);
            g2.setColor(button.hasFocus() ? Theme.GOLD : Theme.BORDER);
            g2.drawRoundRect(0, 0, component.getWidth() - 1, component.getHeight() - 1, 12, 12);
            g2.dispose();
        }
        super.paint(g, component);
    }

    /*
     * O Swing desenha o texto dos botões desativados em relevo, que sobre fundo
     * escuro quase não se vê.
     */
    @Override
    protected void paintText(Graphics g, AbstractButton button, Rectangle area, String text) {
        if (button.isEnabled()) {
            super.paintText(g, button, area, text);
            return;
        }
        FontMetrics metrics = button.getFontMetrics(button.getFont());
        g.setColor(Theme.TEXT_DIM);
        BasicGraphicsUtils.drawString(button, (Graphics2D) g, text, area.x, area.y + metrics.getAscent());
    }

    @Override
    protected void paintButtonPressed(Graphics g, AbstractButton button) {
        // O fundo já muda de cor em paint()
    }
}
