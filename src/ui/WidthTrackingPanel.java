package ui;

import javax.swing.*;
import java.awt.*;

/*
 * Painel para pôr dentro de um JScrollPane: acompanha a largura da janela
 * (sem barra horizontal) e só faz scroll na vertical quando não cabe.
 */
public class WidthTrackingPanel extends JPanel implements Scrollable {

    public WidthTrackingPanel(LayoutManager layout) {
        super(layout);
        setOpaque(false);
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
        return 16;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
        return orientation == SwingConstants.VERTICAL ? visibleRect.height - 32 : visibleRect.width - 32;
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        Container parent = getParent();
        return parent instanceof JViewport viewport && viewport.getHeight() > getPreferredSize().height;
    }
}
