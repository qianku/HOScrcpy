package utils.swing;

import utils.callbacks.ActualTimeControlCallBack;
import utils.callbacks.DumpLayoutCallBack;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;

public class MultiFunctionLabel extends JLabel {

    private BufferedImage image;
    private ActualTimeControlCallBack actualTimeControlCallBack;
    private DumpLayoutCallBack dumpLayoutCallBack;
    private boolean screenCapturingMode = false;
    private Dimension currentSize = new Dimension();
    private List<Rectangle> rectangles = new ArrayList<>();
    private Rectangle scaleRectangle;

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
        this.image = image;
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
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (isScreenCapturingMode()) {
                    if (actualTimeControlCallBack != null) {
                        actualTimeControlCallBack.onMouseDown(e.getPoint(), MultiFunctionLabel.this);
                    }
                } else {
                    if (dumpLayoutCallBack != null) {
                        dumpLayoutCallBack.normalDumpLayoutMode(e.getPoint());
                    }
                }

            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (screenCapturingMode && actualTimeControlCallBack != null) {
                    actualTimeControlCallBack.onMouseUp(e.getPoint(), MultiFunctionLabel.this);
                }
            }
        });

        addMouseMotionListener(new MouseAdapter() {

            @Override
            public void mouseDragged(MouseEvent e) {
                if (screenCapturingMode && actualTimeControlCallBack != null) {
                    actualTimeControlCallBack.onMouseMove(e.getPoint(), MultiFunctionLabel.this);
                }
            }
        });
    }


    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g;
        if (image != null) {
            double aspectRatio = 1.0 * image.getWidth() / image.getHeight();
            int imgSizeWidth = (int) Math.min(getWidth(), aspectRatio * getHeight());
            int imgSizeHeight = (int) (imgSizeWidth / aspectRatio);
            int startX = (int) (0.5 * (getWidth() - imgSizeWidth));
            int startY = (int) (0.5 * (getHeight() - imgSizeHeight));
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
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
        }
    }
}
