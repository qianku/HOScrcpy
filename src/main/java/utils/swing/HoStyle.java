package utils.swing;

import utils.I18n;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;

/** HoKit 风格扁平工具栏按钮、矢量图标与帧率徽标 */
public class HoStyle {
    public static final Color BAR_BG = new Color(0xf5, 0xf5, 0xf5);
    public static final Color BAR_BORDER = new Color(0xe0, 0xe0, 0xe0);
    public static final Color DIVIDER_COLOR = new Color(0xd8, 0xd8, 0xd8);
    public static final Color TEXT_DARK = new Color(0x1a, 0x1a, 0x1a);
    public static final Color ICON_NORMAL = new Color(0x66, 0x66, 0x66);
    public static final Color ICON_HOVER = new Color(0x33, 0x33, 0x33);
    public static final Color ACTIVE_BG = new Color(0x3b, 0x82, 0xf6, 0x33);
    public static final Color ACTIVE_FG = new Color(0x3b, 0x82, 0xf6);
    public static final Color POWER_RED = new Color(0xdc, 0x50, 0x50);
    public static final Color PRIMARY_GREEN = new Color(0x18, 0xa0, 0x58);

    private HoStyle() {
    }

    public static void styleIconButton(AbstractButton b, String kind) {
        b.setIcon(new HoIcon(kind));
        b.setText("");
        stylePlainBase(b);
    }

    public static void stylePlainBase(AbstractButton b) {
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setOpaque(false);
        b.setBorder(BorderFactory.createEmptyBorder());
        b.setMargin(new Insets(0, 0, 0, 0));
        b.setHorizontalAlignment(SwingConstants.CENTER);
        b.setVerticalAlignment(SwingConstants.CENTER);
        Dimension d = new Dimension(30, 30);
        b.setPreferredSize(d);
        b.setMinimumSize(d);
        b.setMaximumSize(d);
        b.setAlignmentX(Component.CENTER_ALIGNMENT);
    }

    public static JSeparator divider() {
        JSeparator sep = new JSeparator(SwingConstants.HORIZONTAL);
        sep.setForeground(DIVIDER_COLOR);
        Dimension d = new Dimension(20, 1);
        sep.setPreferredSize(d);
        sep.setMinimumSize(d);
        sep.setMaximumSize(d);
        sep.setAlignmentX(Component.CENTER_ALIGNMENT);
        return sep;
    }

    public static class ActionButton extends JButton {
        public static final int PLAIN = 0;
        public static final int ADAPTIVE_CAPTURE = 1;
        private final int kind;

        public ActionButton(String text, int kind) {
            super(text);
            this.kind = kind;
            setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(getFont());
            int w = fm.stringWidth(getText() == null ? "" : getText()) + 24;
            return new Dimension(Math.max(64, w), 28);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(240, 28);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            ButtonModel model = getModel();
            boolean rollover = model.isRollover();
            boolean pressed = model.isPressed();
            Color bg;
            Color fg;
            if (kind == ADAPTIVE_CAPTURE) {
                boolean isStop = getText() != null && getText().equals(I18n.get("btn.stopCapture"));
                if (isStop) {
                    bg = pressed ? new Color(220, 80, 80, 62) : (rollover ? new Color(220, 80, 80, 42) : new Color(220, 80, 80, 24));
                    fg = POWER_RED;
                } else {
                    bg = pressed ? new Color(0x12, 0x82, 0x47) : (rollover ? new Color(0x1f, 0xb5, 0x67) : PRIMARY_GREEN);
                    fg = Color.WHITE;
                }
            } else {
                bg = pressed ? new Color(0, 0, 0, 31) : (rollover ? new Color(0, 0, 0, 20) : new Color(0, 0, 0, 0));
                fg = TEXT_DARK;
            }
            if (!isEnabled()) {
                bg = new Color(0, 0, 0, 10);
                fg = new Color(0xa0, 0xa0, 0xa0);
            }
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            String text = getText() == null ? "" : getText();
            int x = (getWidth() - fm.stringWidth(text)) / 2;
            int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
            g2.setColor(fg);
            g2.drawString(text, x, y);
            g2.dispose();
        }
    }

    public static class FpsBadge extends JLabel {
        public FpsBadge() {
            super("0");
            setFont(new Font(Font.MONOSPACED, Font.BOLD, 10));
            setForeground(new Color(0x10, 0xb9, 0x81));
            setHorizontalAlignment(SwingConstants.CENTER);
            setOpaque(false);
            Dimension d = new Dimension(30, 22);
            setPreferredSize(d);
            setMinimumSize(d);
            setMaximumSize(d);
            setAlignmentX(Component.CENTER_ALIGNMENT);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(new Color(0x10, 0xb9, 0x81, 0x1a));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 5, 5);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static class HoIcon implements Icon {
        private final String kind;
        private static final int SIZE = 30;

        public HoIcon(String kind) {
            this.kind = kind;
        }

        @Override
        public int getIconWidth() {
            return SIZE;
        }

        @Override
        public int getIconHeight() {
            return SIZE;
        }

        @Override
        public void paintIcon(Component c, Graphics g0, int x, int y) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean selected = c instanceof AbstractButton && ((AbstractButton) c).isSelected();
            boolean rollover = c instanceof AbstractButton && ((AbstractButton) c).getModel().isRollover();
            boolean pressed = c instanceof AbstractButton && ((AbstractButton) c).getModel().isPressed();
            boolean enabled = !(c instanceof AbstractButton) || ((AbstractButton) c).isEnabled();
            boolean power = "power".equals(kind);

            int w = c.getWidth() > 0 ? c.getWidth() : SIZE;
            int h = c.getHeight() > 0 ? c.getHeight() : SIZE;
            if (power && rollover && enabled) {
                g.setColor(new Color(220, 80, 80, 26));
                g.fillRoundRect(0, 0, w, h, 6, 6);
            } else if (selected && enabled) {
                g.setColor(ACTIVE_BG);
                g.fillRoundRect(0, 0, w, h, 6, 6);
            } else if ((pressed || rollover) && enabled) {
                g.setColor(pressed ? new Color(0, 0, 0, 31) : new Color(0, 0, 0, 20));
                g.fillRoundRect(0, 0, w, h, 6, 6);
            }

            Color fg;
            if (!enabled) {
                fg = new Color(0xc0, 0xc0, 0xc0);
            } else if (power) {
                fg = rollover ? new Color(0xd0, 0x3a, 0x3a) : POWER_RED;
            } else if ("pin".equals(kind) && selected) {
                fg = new Color(0xea, 0x58, 0x0c);
            } else if (selected) {
                fg = ACTIVE_FG;
            } else if (rollover) {
                fg = ICON_HOVER;
            } else {
                fg = ICON_NORMAL;
            }
            g.setColor(fg);
            g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.translate(x, y);
            drawGlyph(g, kind, c);
            g.dispose();
        }

        private void drawGlyph(Graphics2D g, String kind, Component c) {
            switch (kind) {
                case "pin":
                    Graphics2D gp = (Graphics2D) g.create();
                    gp.rotate(Math.toRadians(45), 15, 15);
                    line(gp, 10, 6, 20, 6);
                    line(gp, 11, 6, 11, 13);
                    line(gp, 19, 6, 19, 13);
                    line(gp, 7, 13, 23, 13);
                    line(gp, 15, 13, 15, 25);
                    gp.dispose();
                    break;
                case "fullscreen":
                    bracket(g, 5, 5, 1, 1, 6);
                    bracket(g, 25, 5, -1, 1, 6);
                    bracket(g, 25, 25, -1, -1, 6);
                    bracket(g, 5, 25, 1, -1, 6);
                    break;
                case "fit":
                    bracket(g, 8, 8, 1, 1, 4.5f);
                    bracket(g, 22, 8, -1, 1, 4.5f);
                    bracket(g, 22, 22, -1, -1, 4.5f);
                    bracket(g, 8, 22, 1, -1, 4.5f);
                    g.fillOval(14, 14, 2, 2);
                    break;
                case "collapse": {
                    boolean collapsed = c instanceof JComponent && Boolean.TRUE.equals(((JComponent) c).getClientProperty("collapsed"));
                    if (collapsed) {
                        poly(g, 15, 9, 20.5f, 15, 15, 21);
                        poly(g, 8, 9, 13.5f, 15, 8, 21);
                    } else {
                        poly(g, 15, 9, 9.5f, 15, 15, 21);
                        poly(g, 22, 9, 16.5f, 15, 22, 21);
                    }
                    break;
                }
                case "mouse":
                    g.drawRoundRect(10, 5, 10, 20, 5, 5);
                    line(g, 15, 8, 15, 12);
                    break;
                case "camera":
                    g.drawRoundRect(4, 10, 22, 15, 3, 3);
                    poly(g, 10, 10, 11.8f, 7, 18.2f, 7, 20, 10);
                    g.drawOval(11, 13, 8, 8);
                    break;
                case "crop":
                    poly(g, 8, 4, 8, 22, 26, 22);
                    poly(g, 4, 8, 22, 8, 22, 26);
                    break;
                case "layers":
                    polyClosed(g, 15, 5, 25, 10.5f, 15, 16, 5, 10.5f);
                    poly(g, 5, 14.5f, 15, 20, 25, 14.5f);
                    poly(g, 5, 18.5f, 15, 24, 25, 18.5f);
                    break;
                case "refresh":
                    g.draw(new Arc2D.Float(6, 6, 18, 18, 40, 290, Arc2D.OPEN));
                    poly(g, 18.5f, 6.5f, 24, 6.2f, 23.2f, 11.8f);
                    break;
                case "sun":
                case "dim": {
                    g.drawOval(10, 10, 10, 10);
                    if ("dim".equals(kind)) {
                        g.fill(new Arc2D.Float(10, 10, 10, 10, 90, 180, Arc2D.PIE));
                    }
                    for (int i = 0; i < 8; i++) {
                        double a = Math.toRadians(i * 45);
                        line(g, (float) (15 + 7.6 * Math.cos(a)), (float) (15 + 7.6 * Math.sin(a)),
                                (float) (15 + 10 * Math.cos(a)), (float) (15 + 10 * Math.sin(a)));
                    }
                    break;
                }
                case "volUp":
                case "volDown":
                    polyClosed(g, 5, 11.5f, 9.5f, 11.5f, 15, 6.5f, 15, 23.5f, 9.5f, 18.5f, 5, 18.5f);
                    g.draw(new Arc2D.Float(15, 10, 6, 10, -50, 100, Arc2D.OPEN));
                    if ("volUp".equals(kind)) {
                        g.draw(new Arc2D.Float(15, 6.5f, 10, 17, -50, 100, Arc2D.OPEN));
                    }
                    break;
                case "back":
                    g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    poly(g, 17, 7, 9.5f, 15, 17, 23);
                    break;
                case "home":
                    g.drawOval(7, 7, 16, 16);
                    break;
                case "recent":
                    g.drawRoundRect(8, 8, 14, 14, 3, 3);
                    break;
                case "power":
                    g.draw(new Arc2D.Float(6, 7, 18, 18, 135, 270, Arc2D.OPEN));
                    g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    line(g, 15, 4, 15, 13);
                    break;
                default:
                    break;
            }
        }

        private static void line(Graphics2D g, float x1, float y1, float x2, float y2) {
            Path2D.Float p = new Path2D.Float();
            p.moveTo(x1, y1);
            p.lineTo(x2, y2);
            g.draw(p);
        }

        private static void bracket(Graphics2D g, float x, float y, float dx, float dy, float len) {
            poly(g, x + dx * len, y, x, y, x, y + dy * len);
        }

        private static void poly(Graphics2D g, float... coords) {
            Path2D.Float p = new Path2D.Float();
            p.moveTo(coords[0], coords[1]);
            for (int i = 2; i < coords.length; i += 2) {
                p.lineTo(coords[i], coords[i + 1]);
            }
            g.draw(p);
        }

        private static void polyClosed(Graphics2D g, float... coords) {
            Path2D.Float p = new Path2D.Float();
            p.moveTo(coords[0], coords[1]);
            for (int i = 2; i < coords.length; i += 2) {
                p.lineTo(coords[i], coords[i + 1]);
            }
            p.closePath();
            g.draw(p);
        }
    }
}
