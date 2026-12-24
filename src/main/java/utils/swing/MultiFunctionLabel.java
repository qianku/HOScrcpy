package utils.swing;

import org.apache.commons.lang3.StringUtils;
import utils.I18n;
import utils.KeyCodeUtil;
import utils.callbacks.ActualTimeControlCallBack;
import utils.callbacks.DumpLayoutCallBack;
import utils.callbacks.KeyBoardCallBack;
import utils.callbacks.MouseWheelCallBack;
import utils.callbacks.RegionSelectCallBack;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.text.AttributedCharacterIterator;
import java.util.ArrayList;
import java.util.List;

public class MultiFunctionLabel extends JTextField {
    public static final String DEFAULT_TIP_MESSAGE = "tip.default";
    public static final String STREAM_INIT_TIP_MESSAGE = "tip.streamInit";
    public static final String STREAM_READY_TIP_MESSAGE = "tip.streamReady";
    private BufferedImage image;
    private ActualTimeControlCallBack actualTimeControlCallBack;
    private MouseWheelCallBack mouseWheelCallBack;
    private DumpLayoutCallBack dumpLayoutCallBack;
    private KeyBoardCallBack keyBoardCallBack;
    private RegionSelectCallBack regionSelectCallBack;
    private boolean regionSelectMode = false;
    private Point regionStart;
    private Rectangle regionSelection;
    private boolean screenCapturingMode = false;
    private Dimension currentSize = new Dimension();
    private List<Rectangle> rectangles = new ArrayList<>();
    private Rectangle scaleRectangle;
    private String tipMessage = "";

    public void setTipMessage(String tipMessageKey) {
        this.tipMessage = I18n.get(tipMessageKey);
        repaint();
    }

    /** 语言切换后按当前语言重绘提示文案 */
    public void refreshTipMessage() {
        this.tipMessage = I18n.translateValue(tipMessage);
        repaint();
    }

    public void setMouseWheelCallBack(MouseWheelCallBack mouseWheelCallBack) {
        this.mouseWheelCallBack = mouseWheelCallBack;
    }

    public void setKeyBoardCallBack(KeyBoardCallBack keyBoardCallBack) {
        this.keyBoardCallBack = keyBoardCallBack;
    }

    public void setRegionSelectCallBack(RegionSelectCallBack regionSelectCallBack) {
        this.regionSelectCallBack = regionSelectCallBack;
    }

    /** 区域截图框选模式:开启后鼠标拖拽只画选择框,不向设备注入事件 */
    public void setRegionSelectMode(boolean regionSelectMode) {
        this.regionSelectMode = regionSelectMode;
        this.regionStart = null;
        this.regionSelection = null;
        setCursor(Cursor.getPredefinedCursor(regionSelectMode ? Cursor.CROSSHAIR_CURSOR : Cursor.DEFAULT_CURSOR));
        repaint();
    }

    public boolean isRegionSelectMode() {
        return regionSelectMode;
    }

    public boolean isScreenCapturingMode() {
        return screenCapturingMode;
    }

    public void setScreenCapturingMode(boolean screenCapturingMode) {
        this.screenCapturingMode = screenCapturingMode;
    }

    public void setDumpLayoutCallBack(DumpLayoutCallBack dumpLayoutCallBack) {
        this.dumpLayoutCallBack = dumpLayoutCallBack;
    }

    public void setImage(BufferedImage image) {
        tipMessage = image == null ? I18n.get(DEFAULT_TIP_MESSAGE) : "";
        this.image = image;
        if (image == null && regionSelectMode) {
            setRegionSelectMode(false);
        }
        repaint();
    }

    public BufferedImage getImage() {
        return image;
    }

    public void setRectangles(List<Rectangle> rectangles) {
        this.rectangles = rectangles;
        repaint();
    }

    public Dimension getCurrentSize() {
        if (image == null) {
            return null;
        }
        double aspectRatio = 1.0 * image.getWidth() / image.getHeight();
        int imgSizeWidth = (int) Math.min(getWidth(), aspectRatio * getHeight());
        int imgSizeHeight = (int) (imgSizeWidth / aspectRatio);
        currentSize.setSize(imgSizeWidth, imgSizeHeight);
        return currentSize;
    }

    public void setActualTimeControlCallBack(ActualTimeControlCallBack actualTimeControlCallBack) {
        this.actualTimeControlCallBack = actualTimeControlCallBack;
    }

    public MultiFunctionLabel() {
        setBorder(BorderFactory.createEmptyBorder());
        setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
        addMouseWheelListener(new MouseWheelListener() {
            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                if (mouseWheelCallBack != null && isScreenCapturingMode() && !regionSelectMode) {
                    mouseWheelCallBack.onMouseWheelChange(e.getPoint(), e.getWheelRotation() != 1);
                }
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocus();
                if (regionSelectMode) {
                    if (image != null) {
                        regionStart = clampToImage(e.getPoint());
                        regionSelection = new Rectangle(regionStart);
                        repaint();
                    }
                    return;
                }
                if (isScreenCapturingMode()) {
                    if (actualTimeControlCallBack != null) {
                        actualTimeControlCallBack.onMouseDown(e, MultiFunctionLabel.this);
                    }
                } else {
                    if (dumpLayoutCallBack != null) {
                        dumpLayoutCallBack.normalDumpLayoutMode(e.getPoint());
                    }
                }

            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (regionSelectMode) {
                    if (regionSelection != null && regionSelectCallBack != null) {
                        Rectangle region = toImageCoordinates(regionSelection);
                        if (region != null && region.width > 0 && region.height > 0) {
                            regionSelectCallBack.onRegionSelected(region);
                        }
                    }
                    regionStart = null;
                    regionSelection = null;
                    repaint();
                    return;
                }
                if (screenCapturingMode && actualTimeControlCallBack != null) {
                    actualTimeControlCallBack.onMouseUp(e, MultiFunctionLabel.this);
                }
            }
        });

        addMouseMotionListener(new MouseAdapter() {

            @Override
            public void mouseDragged(MouseEvent e) {
                if (regionSelectMode) {
                    if (regionStart != null) {
                        Point current = clampToImage(e.getPoint());
                        int x = Math.min(regionStart.x, current.x);
                        int y = Math.min(regionStart.y, current.y);
                        regionSelection = new Rectangle(x, y,
                                Math.abs(current.x - regionStart.x), Math.abs(current.y - regionStart.y));
                        repaint();
                    }
                    return;
                }
                if (screenCapturingMode && actualTimeControlCallBack != null) {
                    actualTimeControlCallBack.onMouseMove(e, MultiFunctionLabel.this, true);
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                if (getImage() == null || regionSelectMode) {
                    return;
                }
                if (screenCapturingMode && actualTimeControlCallBack != null) {
                    actualTimeControlCallBack.onMouseMove(e, MultiFunctionLabel.this, false);
                }
            }
        });

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SHIFT || !screenCapturingMode || regionSelectMode
                        || !KeyCodeUtil.isSupport(e) || keyBoardCallBack == null) {
                    return;
                }
                if (KeyCodeUtil.isPasteAction(e)) {
                    keyBoardCallBack.onPressPaste();
                    return;
                }

                int keyCode = KeyCodeUtil.getKeyCode(e);
                if (keyCode == -1) {
                    return;
                }
                keyBoardCallBack.onKeyBoardDown(e, keyCode,
                        e.getModifiers() == Event.SHIFT_MASK);
            }
        });

        addInputMethodListener(new InputMethodListener() {
            @Override
            public void inputMethodTextChanged(InputMethodEvent event) {
                int committedCount = event.getCommittedCharacterCount();
                AttributedCharacterIterator text = event.getText();
                if (committedCount > 0 && text != null) {
                    StringBuilder committedText = new StringBuilder();
                    text.first();
                    for (int i = 0; i < committedCount; i++) {
                        committedText.append(text.current());
                        text.next();
                    }
                    String chineseInput = committedText.toString();
                    keyBoardCallBack.onChineseCharInput(chineseInput);
                }
            }

            @Override
            public void caretPositionChanged(InputMethodEvent event) {

            }
        });
    }


    /** 图像在组件内的实际显示区域(与paintComponent的缩放居中逻辑一致) */
    private Rectangle getImageDisplayBounds() {
        if (image == null) {
            return null;
        }
        double aspectRatio = 1.0 * image.getWidth() / image.getHeight();
        int imgSizeWidth = (int) Math.min(getWidth(), aspectRatio * getHeight());
        int imgSizeHeight = (int) (imgSizeWidth / aspectRatio);
        int startX = (getWidth() - imgSizeWidth) / 2;
        int startY = (getHeight() - imgSizeHeight) / 2;
        return new Rectangle(startX, startY, imgSizeWidth, imgSizeHeight);
    }

    private Point clampToImage(Point point) {
        Rectangle bounds = getImageDisplayBounds();
        if (bounds == null) {
            return point;
        }
        int x = Math.max(bounds.x, Math.min(point.x, bounds.x + bounds.width));
        int y = Math.max(bounds.y, Math.min(point.y, bounds.y + bounds.height));
        return new Point(x, y);
    }

    /** 显示坐标的选择框按缩放比换算回原图坐标,并裁剪到原图边界内 */
    private Rectangle toImageCoordinates(Rectangle display) {
        Rectangle bounds = getImageDisplayBounds();
        if (bounds == null || bounds.width <= 0 || bounds.height <= 0) {
            return null;
        }
        double scaleX = 1.0 * image.getWidth() / bounds.width;
        double scaleY = 1.0 * image.getHeight() / bounds.height;
        int x = Math.max(0, Math.min((int) Math.round((display.x - bounds.x) * scaleX), image.getWidth() - 1));
        int y = Math.max(0, Math.min((int) Math.round((display.y - bounds.y) * scaleY), image.getHeight() - 1));
        int width = Math.min((int) Math.round(display.width * scaleX), image.getWidth() - x);
        int height = Math.min((int) Math.round(display.height * scaleY), image.getHeight() - y);
        return new Rectangle(x, y, width, height);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g;
        g2.setColor(getBackground());
        g2.fillRect(0, 0, getWidth(), getHeight());
        if (image != null) {
            double aspectRatio = 1.0 * image.getWidth() / image.getHeight();
            int imgSizeWidth = (int) Math.min(getWidth(), aspectRatio * getHeight());
            int imgSizeHeight = (int) (imgSizeWidth / aspectRatio);
            int startX = (int) (0.5 * (getWidth() - imgSizeWidth));
            int startY = (int) (0.5 * (getHeight() - imgSizeHeight));
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.drawImage(image, startX, startY, imgSizeWidth, imgSizeHeight, null);

            if (!rectangles.isEmpty()) {
                for (Rectangle rectangle : rectangles) {
                    double scaleWidthRatio = 1.0 * imgSizeWidth / image.getWidth();
                    double scaleHeightRatio = 1.0 * imgSizeHeight / image.getHeight();
                    BasicStroke stroke = new BasicStroke(3.0f);
                    g2.setStroke(stroke);
                    g2.setColor(Color.RED);
                    scaleRectangle = new Rectangle((int) (rectangle.x * scaleWidthRatio * 1f) + startX,
                            (int) (rectangle.y * scaleHeightRatio * 1f) + startY,
                            (int) (rectangle.getWidth() * scaleWidthRatio * 1f),
                            (int) (rectangle.getHeight() * scaleHeightRatio * 1f));
                    g2.drawRoundRect(scaleRectangle.x, scaleRectangle.y, scaleRectangle.width, scaleRectangle.height, 5, 5);
                }
            }
            if (regionSelection != null) {
                g2.setColor(new Color(0, 120, 215, 50));
                g2.fillRect(regionSelection.x, regionSelection.y, regionSelection.width, regionSelection.height);
                g2.setColor(new Color(0, 120, 215));
                g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                        10f, new float[]{6f, 4f}, 0f));
                g2.drawRect(regionSelection.x, regionSelection.y, regionSelection.width, regionSelection.height);
            }
        }
        if (StringUtils.isNotEmpty(tipMessage)) {
            Graphics2D gt = (Graphics2D) g.create();
            Font font = new Font("PingFang SC", Font.PLAIN, 15);
            java.awt.font.FontRenderContext frc = new java.awt.font.FontRenderContext(null, true, true);
            java.awt.font.TextLayout layout = new java.awt.font.TextLayout(tipMessage, font, frc);
            gt.setColor(new Color(0xa0, 0xa0, 0xa0));
            float x = Math.max(8, (getWidth() - layout.getAdvance()) / 2);
            float y = (getHeight() - (float) layout.getBounds().getHeight()) / 2f - (float) layout.getBounds().getY();
            layout.draw(gt, x, y);
            gt.dispose();
        }
    }
}
