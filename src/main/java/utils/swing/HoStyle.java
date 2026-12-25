package utils.swing;

import utils.I18n;

import javax.swing.*;
import javax.swing.border.Border;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Line2D;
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

    /** 图标在左、文字在右的按钮（矢量图标），带圆角边框；背景由边框整钮填充 */
    public static void styleIconTextButton(AbstractButton b, String kind, String text, int w, int h, int iconSize) {
        HoIcon icon = new HoIcon(kind, iconSize);
        icon.setChip(false);
        b.setIcon(icon);
        styleIconTextButton(b, text, w, h);
    }

    /** 图标+文字横排按钮通用样式（保留调用方已设置的图标），带圆角边框；内容左对齐使各按钮图标成一条竖线 */
    public static void styleIconTextButton(AbstractButton b, String text, int w, int h) {
        stylePlainBase(b);
        if (b.getIcon() instanceof HoIcon) {
            ((HoIcon) b.getIcon()).setChip(false);
        }
        b.setText(text);
        b.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        b.setForeground(TEXT_DARK);
        b.setVerticalTextPosition(SwingConstants.CENTER);
        b.setHorizontalTextPosition(SwingConstants.RIGHT);
        b.setHorizontalAlignment(SwingConstants.LEADING);
        b.setIconTextGap(8);
        b.setRolloverEnabled(true);
        b.setBorderPainted(true);
        b.setBorder(roundBorder());
        FontMetrics fm = b.getFontMetrics(b.getFont());
        int iconW = b.getIcon() != null ? b.getIcon().getIconWidth() : 0;
        int need = 16 + iconW + 8 + (text == null ? 0 : fm.stringWidth(text));
        if (need > w) {
            w = need;
        }
        Dimension d = new Dimension(w, h);
        b.setPreferredSize(d);
        b.setMinimumSize(d);
        b.setMaximumSize(d);
    }

    /** 仅图标按钮：圆角边框 + 矢量图标，文字说明走 tooltip */
    public static void styleIconOnlyButton(AbstractButton b, String kind, int w, int h, int iconSize) {
        stylePlainBase(b);
        HoIcon icon = new HoIcon(kind, iconSize);
        icon.setChip(false);
        b.setIcon(icon);
        b.setText("");
        b.setRolloverEnabled(true);
        b.setBorderPainted(true);
        b.setBorder(roundBorder());
        Dimension d = new Dimension(w, h);
        b.setPreferredSize(d);
        b.setMinimumSize(d);
        b.setMaximumSize(d);
    }

    /** 侧栏按钮：图标贴左、文字贴右的两端对齐（按钮文本置空避免 UI 叠画，文字由边框绘制） */
    public static void styleRailButton(AbstractButton b, String kind, String text, int w, int h) {
        styleIconTextButton(b, kind, text, w, h, 22);
        b.putClientProperty("ho.text", text);
        b.setText("");
        b.setBorder(justifiedBorder());
    }

    /** 圆角描边 + 右端文字 */
    public static Border justifiedBorder() {
        Border base = roundBorder();
        return new Border() {
            @Override
            public void paintBorder(Component c, Graphics g0, int x, int y, int w, int h) {
                base.paintBorder(c, g0, x, y, w, h);
                AbstractButton b = c instanceof AbstractButton ? (AbstractButton) c : null;
                String text = "";
                if (b != null) {
                    Object prop = b.getClientProperty("ho.text");
                    text = b.getText() != null && !b.getText().isEmpty()
                            ? b.getText() : prop == null ? "" : prop.toString();
                }
                if (text.isEmpty()) {
                    return;
                }
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                Color fg;
                boolean enabled = b == null || b.isEnabled();
                boolean selected = b != null && b.isSelected();
                String iconKind = b != null && b.getIcon() instanceof HoIcon ? ((HoIcon) b.getIcon()).kind() : "";
                if (!enabled) {
                    fg = new Color(0xa8, 0xa8, 0xa8);
                } else if (selected && ("record".equals(iconKind) || "power".equals(iconKind))) {
                    fg = POWER_RED;
                } else if (selected) {
                    fg = ACTIVE_FG;
                } else {
                    fg = TEXT_DARK;
                }
                g.setColor(fg);
                g.setFont(c.getFont());
                FontMetrics fm = g.getFontMetrics();
                int tx = x + w - 8 - fm.stringWidth(text);
                int ty = y + (h - fm.getHeight()) / 2 + fm.getAscent();
                g.drawString(text, tx, ty);
                g.dispose();
            }

            @Override
            public Insets getBorderInsets(Component c) {
                return base.getBorderInsets(c);
            }

            @Override
            public boolean isBorderOpaque() {
                return false;
            }
        };
    }

    /** 圆角描边：常态明显灰线，悬停加深，选中蓝色 */
    public static Border roundBorder() {
        return new Border() {
            @Override
            public void paintBorder(Component c, Graphics g0, int x, int y, int w, int h) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                AbstractButton b = c instanceof AbstractButton ? (AbstractButton) c : null;
                boolean enabled = b == null || b.isEnabled();
                String iconKind = b != null && b.getIcon() instanceof HoIcon ? ((HoIcon) b.getIcon()).kind() : "";
                // 整按钮背景填充（ActionButton 自绘背景，跳过）
                if (enabled && !(b instanceof ActionButton)) {
                    Color fill = null;
                    if (b != null && b.isSelected()) {
                        fill = "record".equals(iconKind) ? new Color(220, 80, 80, 36)
                                : "power".equals(iconKind) ? new Color(220, 80, 80, 26)
                                : new Color(0x3b, 0x82, 0xf6, 0x33);
                    } else if (b != null && b.getModel().isPressed()) {
                        fill = "power".equals(iconKind) ? new Color(220, 80, 80, 30) : new Color(0, 0, 0, 26);
                    } else if (b != null && b.getModel().isRollover()) {
                        fill = "power".equals(iconKind) ? new Color(220, 80, 80, 22) : new Color(0, 0, 0, 16);
                    }
                    if (fill != null) {
                        g.setColor(fill);
                        g.fillRoundRect(x, y, w - 1, h - 1, 8, 8);
                    }
                }
                Color color;
                if (!enabled) {
                    color = new Color(0xcf, 0xcf, 0xcf, 0x99);
                } else if (b != null && b.isSelected()) {
                    color = ACTIVE_FG;
                } else if (b != null && (b.getModel().isRollover() || b.getModel().isPressed())) {
                    color = new Color(0x8c, 0x8c, 0x8c);
                } else {
                    color = new Color(0xb0, 0xb0, 0xb0);
                }
                g.setColor(color);
                g.setStroke(new BasicStroke(1f));
                g.drawRoundRect(x, y, w - 1, h - 1, 8, 8);
                g.dispose();
            }

            @Override
            public Insets getBorderInsets(Component c) {
                return new Insets(2, 8, 2, 8);
            }

            @Override
            public boolean isBorderOpaque() {
                return false;
            }
        };
    }

    /** 顶栏等按钮内容整体居中，使图标+文字在边框内左右均衡 */
    public static void centerContent(AbstractButton b) {
        b.setHorizontalAlignment(SwingConstants.CENTER);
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
        // BoxLayout 按最大尺寸定宽，不设上限会被拉成整栏宽
        sep.setMaximumSize(d);
        sep.setAlignmentX(Component.CENTER_ALIGNMENT);
        return sep;
    }

    /** BoxLayout 纵向间隔：必须锁定最大尺寸，否则会被拉伸占满剩余高度 */
    public static Component vstrut(int h) {
        Box.Filler f = new Box.Filler(new Dimension(0, h), new Dimension(0, h), new Dimension(0, h));
        f.setAlignmentX(Component.CENTER_ALIGNMENT);
        return f;
    }

    /** BoxLayout 横向间隔：同上，锁定宽高 */
    public static Component hstrut(int w) {
        Box.Filler f = new Box.Filler(new Dimension(w, 0), new Dimension(w, 0), new Dimension(w, 0));
        f.setAlignmentX(Component.CENTER_ALIGNMENT);
        return f;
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
            setBorderPainted(true);
            setBorder(BorderFactory.createCompoundBorder(roundBorder(),
                    BorderFactory.createEmptyBorder(0, 12, 0, 12)));
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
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
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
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
        private final int size;
        private boolean chip = true;

        public HoIcon(String kind) {
            this(kind, SIZE);
        }

        public HoIcon(String kind, int size) {
            this.kind = kind;
            this.size = size;
        }

        public String kind() {
            return kind;
        }

        public void setChip(boolean chip) {
            this.chip = chip;
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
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

            // 统一在 30x30 坐标系内绘制；FlatLaf 传入的 g 已平移到图标位置，勿再 translate
            g.scale(size / (double) SIZE, size / (double) SIZE);
            if (chip && power && rollover && enabled) {
                g.setColor(new Color(220, 80, 80, 26));
                g.fillRoundRect(0, 0, SIZE, SIZE, 6, 6);
            } else if (chip && selected && enabled) {
                g.setColor("record".equals(kind) ? new Color(220, 80, 80, 30) : ACTIVE_BG);
                g.fillRoundRect(0, 0, SIZE, SIZE, 6, 6);
            } else if (chip && (pressed || rollover) && enabled) {
                g.setColor(pressed ? new Color(0, 0, 0, 31) : new Color(0, 0, 0, 20));
                g.fillRoundRect(0, 0, SIZE, SIZE, 6, 6);
            }

            Color fg;
            if (!enabled) {
                fg = new Color(0xc0, 0xc0, 0xc0);
            } else if (power) {
                fg = rollover ? new Color(0xd0, 0x3a, 0x3a) : POWER_RED;
            } else if ("pin".equals(kind) && selected) {
                fg = new Color(0xea, 0x58, 0x0c);
            } else if ("record".equals(kind) && selected) {
                fg = POWER_RED;
            } else if (selected) {
                fg = ACTIVE_FG;
            } else if (rollover) {
                fg = ICON_HOVER;
            } else {
                fg = ICON_NORMAL;
            }
            g.setColor(fg);
            g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.translate(x, y);
            drawGlyph(g, kind, c, fg);
            g.dispose();
        }

        private static Color dim(Color c) {
            return new Color(c.getRed(), c.getGreen(), c.getBlue(), 110);
        }

        private void drawGlyph(Graphics2D g, String kind, Component c, Color fg) {
            switch (kind) {
                case "menu": {
                    g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.draw(new Line2D.Float(6, 9.5f, 24, 9.5f));
                    g.draw(new Line2D.Float(6, 15, 24, 15));
                    g.draw(new Line2D.Float(6, 20.5f, 24, 20.5f));
                    break;
                }
                case "pin":
                    Graphics2D gp = (Graphics2D) g.create();
                    gp.rotate(Math.toRadians(45), 15, 15);
                    gp.setColor(dim(fg));
                    gp.fillRect(7, 12, 16, 2);
                    gp.setColor(fg);
                    gp.fillRoundRect(10, 5, 10, 8, 3, 3);
                    line(gp, 15, 13, 15, 24);
                    gp.dispose();
                    break;
                case "fullscreen":
                    bracket(g, 5, 5, 1, 1, 7);
                    bracket(g, 25, 5, -1, 1, 7);
                    bracket(g, 25, 25, -1, -1, 7);
                    bracket(g, 5, 25, 1, -1, 7);
                    g.setColor(dim(fg));
                    g.fillRect(13, 13, 4, 4);
                    break;
                case "fit":
                    bracket(g, 8, 8, 1, 1, 5);
                    bracket(g, 22, 8, -1, 1, 5);
                    bracket(g, 22, 22, -1, -1, 5);
                    bracket(g, 8, 22, 1, -1, 5);
                    g.fill(new java.awt.geom.Ellipse2D.Float(13.5f, 13.5f, 3, 3));
                    break;
                case "collapse": {
                    boolean collapsed = c instanceof JComponent && Boolean.TRUE.equals(((JComponent) c).getClientProperty("collapsed"));
                    if (collapsed) {
                        chevron(g, 11.5f, 15, 1);
                        chevron(g, 18, 15, 1);
                    } else {
                        chevron(g, 18.5f, 15, -1);
                        chevron(g, 12, 15, -1);
                    }
                    break;
                }
                case "mouse":
                    g.drawRoundRect(10, 5, 10, 20, 6, 6);
                    g.fillRoundRect(14, 8, 2, 5, 2, 2);
                    break;
                case "camera":
                    g.drawRoundRect(4, 10, 22, 15, 4, 4);
                    poly(g, 10, 10, 11.8f, 7, 18.2f, 7, 20, 10);
                    g.drawOval(11, 13, 8, 8);
                    g.fill(new java.awt.geom.Ellipse2D.Float(13.5f, 15.5f, 3, 3));
                    break;
                case "crop":
                    g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
                    g.setColor(dim(fg));
                    poly(g, 8, 4, 8, 22, 26, 22);
                    g.setColor(fg);
                    poly(g, 4, 8, 22, 8, 22, 26);
                    break;
                case "layers":
                    g.setColor(dim(fg));
                    poly(g, 5, 14.5f, 15, 20, 25, 14.5f);
                    poly(g, 5, 18.5f, 15, 24, 25, 18.5f);
                    g.setColor(fg);
                    Path2D.Float top = new Path2D.Float();
                    top.moveTo(15, 5);
                    top.lineTo(25, 10.5f);
                    top.lineTo(15, 16);
                    top.lineTo(5, 10.5f);
                    top.closePath();
                    g.fill(top);
                    break;
                case "refresh":
                    g.draw(new Arc2D.Float(7, 7, 16, 16, 55, 290, Arc2D.OPEN));
                    java.awt.geom.AffineTransform at =
                            java.awt.geom.AffineTransform.getTranslateInstance(20.6, 9.4);
                    at.rotate(Math.toRadians(35));
                    Path2D.Float head = new Path2D.Float();
                    head.moveTo(3.4f, 0);
                    head.lineTo(-2.4f, -3.3f);
                    head.lineTo(-2.4f, 3.3f);
                    head.closePath();
                    g.fill(at.createTransformedShape(head));
                    break;
                case "tree":
                    g.fill(new java.awt.geom.Ellipse2D.Float(13, 5.5f, 4, 4));
                    g.fill(new java.awt.geom.Ellipse2D.Float(7.5f, 19.5f, 4, 4));
                    g.fill(new java.awt.geom.Ellipse2D.Float(18.5f, 19.5f, 4, 4));
                    g.setStroke(new BasicStroke(1.5f));
                    g.draw(new Line2D.Float(15, 9.5f, 15, 13));
                    g.draw(new Line2D.Float(15, 13, 9.5f, 19.5f));
                    g.draw(new Line2D.Float(15, 13, 20.5f, 19.5f));
                    break;
                case "record": {
                    g.draw(new java.awt.geom.RoundRectangle2D.Float(4.5f, 9, 14, 12, 3.5f, 3.5f));
                    Path2D.Float lens = new Path2D.Float();
                    lens.moveTo(19.5f, 12.5f);
                    lens.lineTo(25.5f, 8.5f);
                    lens.lineTo(25.5f, 21.5f);
                    lens.lineTo(19.5f, 17.5f);
                    lens.closePath();
                    g.draw(lens);
                    break;
                }
                case "sun":
                case "dim": {
                    if ("dim".equals(kind)) {
                        g.setColor(dim(fg));
                        g.fillOval(10, 10, 10, 10);
                        g.setColor(fg);
                        g.fill(new Arc2D.Float(10, 10, 10, 10, 90, 180, Arc2D.PIE));
                    } else {
                        g.fillOval(11, 11, 8, 8);
                    }
                    for (int i = 0; i < 8; i++) {
                        double a = Math.toRadians(i * 45);
                        line(g, (float) (15 + 7.8 * Math.cos(a)), (float) (15 + 7.8 * Math.sin(a)),
                                (float) (15 + 10.5 * Math.cos(a)), (float) (15 + 10.5 * Math.sin(a)));
                    }
                    break;
                }
                case "volUp":
                case "volDown":
                    Path2D.Float horn = new Path2D.Float();
                    horn.moveTo(5, 11.5f);
                    horn.lineTo(9.5f, 11.5f);
                    horn.lineTo(15, 6.5f);
                    horn.lineTo(15, 23.5f);
                    horn.lineTo(9.5f, 18.5f);
                    horn.lineTo(5, 18.5f);
                    horn.closePath();
                    g.draw(horn);
                    line(g, 18.5f, 15, 24.5f, 15);
                    if ("volUp".equals(kind)) {
                        line(g, 21.5f, 12, 21.5f, 18);
                    }
                    break;
                case "back":
                    Path2D.Float tri = new Path2D.Float();
                    tri.moveTo(19, 7);
                    tri.lineTo(19, 23);
                    tri.lineTo(7.5f, 15);
                    tri.closePath();
                    g.draw(tri);
                    break;
                case "home":
                    g.draw(new java.awt.geom.Ellipse2D.Float(7.5f, 7.5f, 15, 15));
                    break;
                case "recent":
                    g.drawRoundRect(8, 8, 14, 14, 5, 5);
                    break;
                case "power":
                    g.draw(new Arc2D.Float(6, 7, 18, 18, 135, 270, Arc2D.OPEN));
                    g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    line(g, 15, 4, 15, 13);
                    break;
                default:
                    break;
            }
        }

        /** 实心 V 形箭头：dir=1 朝右，dir=-1 朝左 */
        private static void chevron(Graphics2D g, float x, float y, int dir) {
            Path2D.Float p = new Path2D.Float();
            p.moveTo(x, y - 6);
            p.lineTo(x + dir * 5.5f, y);
            p.lineTo(x, y + 6);
            p.lineTo(x + dir * 1.8f, y + 6);
            p.lineTo(x + dir * 7.3f, y);
            p.lineTo(x + dir * 1.8f, y - 6);
            p.closePath();
            g.fill(p);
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
    }
}
