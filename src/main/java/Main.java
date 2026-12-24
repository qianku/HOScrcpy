import com.formdev.flatlaf.FlatIntelliJLaf;
import forms.MainForm;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.lang.reflect.Method;

public class Main {
    public static void main(String[] args) {
        FlatIntelliJLaf.install();
        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        int x = (screenSize.width - 640) / 2;
        int y = (screenSize.height - 720) / 2;
        MainForm mainForm = new MainForm();
        applyIcon(mainForm);
        mainForm.setLocation(x, y);
        mainForm.setSize(new Dimension(640, 720));
        mainForm.setMinimumSize(new Dimension(520, 700));
        mainForm.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        mainForm.getContentPane().setFocusCycleRoot(true);
        mainForm.setVisible(true);
    }

    private static void applyIcon(JFrame frame) {
        try {
            java.io.InputStream in = Main.class.getResourceAsStream("/app-icon.png");
            if (in == null) {
                return;
            }
            Image image = ImageIO.read(in);
            in.close();
            if (image == null) {
                return;
            }
            frame.setIconImage(image);
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("mac")) {
                Class<?> appClass = Class.forName("com.apple.eawt.Application");
                Object app = appClass.getMethod("getApplication").invoke(null);
                Method setDock = appClass.getMethod("setDockIconImage", Image.class);
                setDock.invoke(app, image);
            }
        } catch (Throwable ignored) {
        }
    }
}
