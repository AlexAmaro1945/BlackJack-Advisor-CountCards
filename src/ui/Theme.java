package ui;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.metal.DefaultMetalTheme;
import javax.swing.plaf.metal.MetalLookAndFeel;
import java.awt.*;

/*
 * Tema visual da aplicação: "mesa de casino" escura (verde feltro + dourado).
 *
 * Tudo é Swing puro (sem bibliotecas externas): as cores e fontes
 * são aplicadas via UIManager em install() e os componentes próprios
 * (FlatButton, PillToggle, ToggleSwitch, RoundedPanel) leem daqui.
 */
public final class Theme {

    private Theme() {
    }

    // --- Cores ---
    public static final Color BACKGROUND = new Color(0x0C241A);
    public static final Color HEADER = new Color(0x08190F);
    public static final Color SURFACE = new Color(0x143526);
    public static final Color SURFACE_ALT = new Color(0x1B4331);
    public static final Color INPUT = new Color(0x0F2C20);
    public static final Color BORDER = new Color(0x2A5C44);

    public static final Color TEXT = new Color(0xEEF4EF);
    public static final Color TEXT_MUTED = new Color(0x9DBBA9);
    public static final Color TEXT_DIM = new Color(0x6E8F7D);

    public static final Color GOLD = new Color(0xE6B54D);
    public static final Color GOLD_DARK = new Color(0x2A1F05);
    public static final Color POSITIVE = new Color(0x45C987);
    public static final Color NEGATIVE = new Color(0xEE6257);
    public static final Color INFO = new Color(0x5DA8EE);
    public static final Color WARNING = new Color(0xF0A33C);

    // --- Fontes ---
    private static final String FAMILY = "SansSerif";

    public static final Font BODY = new Font(FAMILY, Font.PLAIN, 13);
    public static final Font BODY_BOLD = new Font(FAMILY, Font.BOLD, 13);
    public static final Font SMALL = new Font(FAMILY, Font.PLAIN, 11);
    public static final Font SMALL_BOLD = new Font(FAMILY, Font.BOLD, 11);
    public static final Font SECTION = new Font(FAMILY, Font.BOLD, 12);
    public static final Font TITLE = new Font(FAMILY, Font.BOLD, 20);
    public static final Font HERO = new Font(FAMILY, Font.BOLD, 30);
    public static final Font NUMBER = new Font(FAMILY, Font.BOLD, 26);
    public static final Font NUMBER_SMALL = new Font(FAMILY, Font.BOLD, 18);

    public static final int RADIUS = 16;

    /*
     * Aplica as cores e fontes por defeito aos componentes Swing standard
     * (painéis, labels, campos de texto, diálogos). Chamar antes de criar a janela.
     */
    public static void install() {
        // O tema normal do Metal pinta gradientes claros por cima das nossas cores
        MetalLookAndFeel.setCurrentTheme(new DarkMetalTheme());
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {
            // Fica o look and feel que já estiver ativo
        }

        put("Panel.background", BACKGROUND);
        put("OptionPane.background", BACKGROUND);
        put("OptionPane.messageForeground", TEXT);
        put("Label.foreground", TEXT);
        put("CheckBox.background", SURFACE);
        put("CheckBox.foreground", TEXT);

        // Botões dos diálogos em português, seja qual for a língua do Windows
        UIManager.put("OptionPane.yesButtonText", "Sim");
        UIManager.put("OptionPane.noButtonText", "Não");
        UIManager.put("OptionPane.cancelButtonText", "Cancelar");
        UIManager.put("OptionPane.okButtonText", "OK");

        put("controlDkShadow", TEXT_MUTED);   // setas dos campos numéricos

        UIManager.put("TextField.border", inputBorder());
        put("TextField.background", INPUT);
        put("TextField.foreground", TEXT);
        put("TextField.caretForeground", GOLD);
        put("TextField.selectionBackground", GOLD);
        put("TextField.selectionForeground", GOLD_DARK);
        put("TextField.inactiveForeground", TEXT_DIM);
        put("FormattedTextField.background", INPUT);
        put("FormattedTextField.foreground", TEXT);
        put("FormattedTextField.caretForeground", GOLD);

        put("ComboBox.background", SURFACE_ALT);
        put("ComboBox.foreground", TEXT);
        put("ComboBox.selectionBackground", GOLD);
        put("ComboBox.selectionForeground", GOLD_DARK);
        put("ComboBox.buttonBackground", SURFACE_ALT);
        put("List.background", INPUT);
        put("List.foreground", TEXT);

        UIManager.put("ButtonUI", ThemeButtonUI.class.getName());
        put("Button.disabledText", TEXT_DIM);
        put("Button.background", SURFACE_ALT);
        put("Button.foreground", TEXT);
        put("Button.select", BORDER);
        put("Button.focus", SURFACE_ALT);

        put("ScrollPane.background", BACKGROUND);
        put("Viewport.background", BACKGROUND);
        put("ScrollBar.background", BACKGROUND);
        put("ScrollBar.thumb", BORDER);
        put("ScrollBar.thumbHighlight", BORDER);
        put("ScrollBar.thumbShadow", BORDER);
        put("ScrollBar.track", BACKGROUND);
        put("ToolTip.background", SURFACE_ALT);
        put("ToolTip.foreground", TEXT);
        UIManager.put("ToolTip.border", BorderFactory.createLineBorder(BORDER));

        UIManager.put("ScrollBar.width", 10);

        for (String key : new String[]{
                "Label.font", "Button.font", "TextField.font", "FormattedTextField.font",
                "ComboBox.font", "CheckBox.font", "OptionPane.messageFont",
                "OptionPane.buttonFont", "List.font", "ToolTip.font", "Spinner.font"}) {
            UIManager.put(key, new FontUIResource(BODY));
        }
    }

    /*
     * Cores de base do Metal. Tudo o que não tem cor própria em install() (setas,
     * barras, contornos, texto) sai daqui, e assim também fica claro sobre escuro.
     */
    private static class DarkMetalTheme extends DefaultMetalTheme {

        @Override
        public String getName() {
            return "Blackjack Advisor";
        }

        @Override
        protected ColorUIResource getPrimary1() {
            return new ColorUIResource(GOLD);
        }

        @Override
        protected ColorUIResource getPrimary2() {
            return new ColorUIResource(BORDER);
        }

        @Override
        protected ColorUIResource getPrimary3() {
            return new ColorUIResource(BORDER);
        }

        @Override
        protected ColorUIResource getSecondary1() {
            return new ColorUIResource(BORDER);
        }

        @Override
        protected ColorUIResource getSecondary2() {
            return new ColorUIResource(BORDER);
        }

        @Override
        protected ColorUIResource getSecondary3() {
            return new ColorUIResource(SURFACE_ALT);
        }

        @Override
        protected ColorUIResource getWhite() {
            return new ColorUIResource(INPUT);
        }

        @Override
        protected ColorUIResource getBlack() {
            return new ColorUIResource(TEXT);
        }
    }

    private static void put(String key, Color color) {
        UIManager.put(key, new ColorUIResource(color));
    }

    // --- Pequenas fábricas para manter o estilo consistente ---

    public static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    public static JLabel sectionTitle(String text) {
        JLabel label = label(text.toUpperCase(), SECTION, GOLD);
        label.setBorder(new EmptyBorder(0, 0, 10, 0));
        return label;
    }

    public static Border inputBorder() {
        return BorderFactory.createCompoundBorder(
                new RoundedLineBorder(BORDER, 10),
                new EmptyBorder(6, 10, 6, 10)
        );
    }

    public static JTextField textField(String text, int columns) {
        JTextField field = new JTextField(text, columns) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                enableAntialiasing(g2);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        styleTextField(field);
        field.setOpaque(false);
        return field;
    }

    public static void styleTextField(JTextField field) {
        field.setBackground(INPUT);
        field.setForeground(TEXT);
        field.setCaretColor(GOLD);
        field.setFont(BODY);
        field.setBorder(inputBorder());
    }

    public static JSpinner spinner(SpinnerModel model) {
        JSpinner spinner = new JSpinner(model);
        spinner.setBorder(new RoundedLineBorder(BORDER, 10));
        spinner.setBackground(INPUT);
        JComponent editor = spinner.getEditor();
        if (editor instanceof JSpinner.DefaultEditor defaultEditor) {
            JTextField tf = defaultEditor.getTextField();
            tf.setBackground(INPUT);
            tf.setForeground(TEXT);
            tf.setCaretColor(GOLD);
            tf.setFont(BODY_BOLD);
            tf.setBorder(new EmptyBorder(4, 8, 4, 4));
            tf.setColumns(4);
        }
        for (Component c : spinner.getComponents()) {
            if (c instanceof JButton button) {
                button.setBackground(SURFACE_ALT);
                button.setBorder(BorderFactory.createEmptyBorder());
            }
        }
        return spinner;
    }

    /*
     * Painel arredondado ("cartão") com título opcional.
     */
    public static RoundedPanel card(String title) {
        RoundedPanel panel = new RoundedPanel(SURFACE, BORDER, RADIUS);
        panel.setLayout(new BorderLayout());
        panel.setBorder(new EmptyBorder(16, 18, 16, 18));
        if (title != null) {
            panel.add(sectionTitle(title), BorderLayout.NORTH);
        }
        return panel;
    }

    public static JPanel transparent(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    public static Color colorForSigned(double value) {
        if (value > 1e-9) {
            return POSITIVE;
        }
        if (value < -1e-9) {
            return NEGATIVE;
        }
        return TEXT;
    }

    public static void enableAntialiasing(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    /*
     * Borda arredondada simples (linha de 1px).
     */
    public static class RoundedLineBorder implements Border {
        private final Color color;
        private final int radius;

        public RoundedLineBorder(Color color, int radius) {
            this.color = color;
            this.radius = radius;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
            Graphics2D g2 = (Graphics2D) g.create();
            enableAntialiasing(g2);
            g2.setColor(c.hasFocus() ? GOLD : color);
            g2.drawRoundRect(x, y, width - 1, height - 1, radius, radius);
            g2.dispose();
        }

        @Override
        public Insets getBorderInsets(Component c) {
            return new Insets(2, 2, 2, 2);
        }

        @Override
        public boolean isBorderOpaque() {
            return false;
        }
    }
}
