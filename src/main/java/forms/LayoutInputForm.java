package forms;

import org.apache.commons.lang3.StringUtils;
import utils.I18n;
import utils.MessageUtil;

import javax.swing.*;
import javax.swing.filechooser.FileFilter;
import java.awt.event.ActionListener;
import java.io.File;

public class LayoutInputForm extends JFrame {
    private JPanel contentPanel;
    private JButton btnOK;
    private JButton btnCancel;
    private JTextField txtPicPath;
    private JButton btnPicSearch;
    private JTextField txtJsonPath;
    private JButton btnJsonSearch;
    private JPanel testPanel;
    private String picPath = "";
    private String jsonPath = "";
    private boolean isCancel = false;


    public LayoutInputForm() {
        I18n.applyTo(contentPanel);
        btnJsonSearch.addActionListener(btnJsonSearchListener);
        btnOK.addActionListener(btnOKListener);
        btnCancel.addActionListener(btnCancelListener);
        btnPicSearch.addActionListener(btnPicSearchListener);
        testPanel.setVisible(false);
        setSize(200, 300);
        setResizable(false);
    }


    public JComponent getContentPanel() {
        return contentPanel;
    }


    private ActionListener btnJsonSearchListener = e -> {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        fileChooser.addChoosableFileFilter(new FileFilter() {
            @Override
            public boolean accept(File f) {
                return f.getName().endsWith(".json");
            }

            @Override
            public String getDescription() {
                return I18n.get("layout.selectJson");
            }
        });
        int dialog = fileChooser.showOpenDialog(contentPanel);
        if (dialog == JFileChooser.APPROVE_OPTION) {
            try {
                txtJsonPath.setText(fileChooser.getSelectedFile().getCanonicalPath());
            } catch (Exception ex) {
                MessageUtil.showInfoMessage(contentPanel, I18n.get("msg.jsonPathFailed"));
            }
        }
    };

    private ActionListener btnPicSearchListener = e -> {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        fileChooser.addChoosableFileFilter(new FileFilter() {
            @Override
            public boolean accept(File f) {
                return f.getName().endsWith(".png") || f.getName().endsWith(".jpeg") || f.getName().endsWith(".jpg");
            }

            @Override
            public String getDescription() {
                return I18n.get("layout.selectPic");
            }
        });
        int dialog = fileChooser.showOpenDialog(contentPanel);
        if (dialog == JFileChooser.APPROVE_OPTION) {
            try {
                txtPicPath.setText(fileChooser.getSelectedFile().getCanonicalPath());
            } catch (Exception ex) {
                MessageUtil.showInfoMessage(contentPanel, I18n.get("msg.picPathFailed"));
            }
        }
    };


    public boolean checkPicPath() {
        picPath = txtPicPath.getText().trim();
        File f = new File(picPath);
        if (StringUtils.isEmpty(picPath) || !f.exists()) {
            MessageUtil.showInfoMessage(contentPanel, I18n.get("msg.picNotExist"));
            return false;
        }
        if (!picPath.endsWith(".png") && !picPath.endsWith(".jpeg") && !picPath.endsWith(".jpg")) {
            MessageUtil.showInfoMessage(contentPanel, I18n.get("msg.picFormat"));
            return false;
        }
        return true;
    }

    public boolean checkJsonPath() {
        jsonPath = txtJsonPath.getText().trim();
        File f = new File(jsonPath);
        if (StringUtils.isEmpty(jsonPath) || !f.exists()) {
            MessageUtil.showInfoMessage(contentPanel, I18n.get("msg.jsonNotExist"));
            return false;
        }
        if (!jsonPath.endsWith(".json")) {
            MessageUtil.showInfoMessage(contentPanel, I18n.get("msg.jsonFormat"));
            return false;
        }
        return true;
    }


    private final ActionListener btnOKListener = e -> {


    };

    private final ActionListener btnCancelListener = e -> {
        picPath = "";
        jsonPath = "";
        isCancel = true;
    };

    public File getJson() {
        return new File(txtJsonPath.getText().trim());
    }

    public File getPic() {
        return new File(txtPicPath.getText().trim());
    }
}
