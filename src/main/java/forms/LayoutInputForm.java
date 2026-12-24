package forms;

import org.apache.commons.lang3.StringUtils;
import utils.I18n;
import utils.MessageUtil;

import javax.swing.*;
import javax.swing.filechooser.FileFilter;
import java.awt.event.ActionListener;
import java.awt.*;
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


    private void initComponents() {
        contentPanel = new JPanel();
        contentPanel.setLayout(new GridBagLayout());
        JPanel grid1 = new JPanel();
        grid1.setLayout(new GridBagLayout());
        JLabel comp2 = new JLabel();
        comp2.setText("图片路径");
        GridBagConstraints gbc3 = new GridBagConstraints();
        gbc3.gridx = 0;
        gbc3.gridy = 0;
        gbc3.gridwidth = 1;
        gbc3.gridheight = 1;
        gbc3.fill = GridBagConstraints.NONE;
        gbc3.anchor = GridBagConstraints.NORTHWEST;
        gbc3.insets = new Insets(0, 0, 0, 0);
        gbc3.weightx = 0.0;
        gbc3.weighty = 0.0;
        grid1.add(comp2, gbc3);
        txtPicPath = new JTextField();
        GridBagConstraints gbc4 = new GridBagConstraints();
        gbc4.gridx = 1;
        gbc4.gridy = 0;
        gbc4.gridwidth = 1;
        gbc4.gridheight = 1;
        gbc4.fill = GridBagConstraints.HORIZONTAL;
        gbc4.anchor = GridBagConstraints.NORTHWEST;
        gbc4.insets = new Insets(0, 0, 0, 0);
        gbc4.weightx = 1.0;
        gbc4.weighty = 1.0;
        grid1.add(txtPicPath, gbc4);
        btnPicSearch = new JButton();
        btnPicSearch.setText("浏览");
        GridBagConstraints gbc5 = new GridBagConstraints();
        gbc5.gridx = 2;
        gbc5.gridy = 0;
        gbc5.gridwidth = 1;
        gbc5.gridheight = 1;
        gbc5.fill = GridBagConstraints.HORIZONTAL;
        gbc5.anchor = GridBagConstraints.CENTER;
        gbc5.insets = new Insets(0, 0, 0, 0);
        gbc5.weightx = 0.0;
        gbc5.weighty = 0.0;
        grid1.add(btnPicSearch, gbc5);
        GridBagConstraints gbc6 = new GridBagConstraints();
        gbc6.gridx = 0;
        gbc6.gridy = 0;
        gbc6.gridwidth = 1;
        gbc6.gridheight = 1;
        gbc6.fill = GridBagConstraints.BOTH;
        gbc6.anchor = GridBagConstraints.CENTER;
        gbc6.insets = new Insets(0, 0, 0, 0);
        gbc6.weightx = 1.0;
        gbc6.weighty = 1.0;
        contentPanel.add(grid1, gbc6);
        JPanel grid7 = new JPanel();
        grid7.setLayout(new GridBagLayout());
        JLabel comp8 = new JLabel();
        comp8.setText("Json路径");
        GridBagConstraints gbc9 = new GridBagConstraints();
        gbc9.gridx = 0;
        gbc9.gridy = 0;
        gbc9.gridwidth = 1;
        gbc9.gridheight = 1;
        gbc9.fill = GridBagConstraints.NONE;
        gbc9.anchor = GridBagConstraints.NORTHWEST;
        gbc9.insets = new Insets(0, 0, 0, 0);
        gbc9.weightx = 0.0;
        gbc9.weighty = 0.0;
        grid7.add(comp8, gbc9);
        txtJsonPath = new JTextField();
        GridBagConstraints gbc10 = new GridBagConstraints();
        gbc10.gridx = 1;
        gbc10.gridy = 0;
        gbc10.gridwidth = 1;
        gbc10.gridheight = 1;
        gbc10.fill = GridBagConstraints.HORIZONTAL;
        gbc10.anchor = GridBagConstraints.NORTHWEST;
        gbc10.insets = new Insets(0, 0, 0, 0);
        gbc10.weightx = 1.0;
        gbc10.weighty = 0.0;
        grid7.add(txtJsonPath, gbc10);
        btnJsonSearch = new JButton();
        btnJsonSearch.setText("浏览");
        GridBagConstraints gbc11 = new GridBagConstraints();
        gbc11.gridx = 2;
        gbc11.gridy = 0;
        gbc11.gridwidth = 1;
        gbc11.gridheight = 1;
        gbc11.fill = GridBagConstraints.HORIZONTAL;
        gbc11.anchor = GridBagConstraints.CENTER;
        gbc11.insets = new Insets(0, 0, 0, 0);
        gbc11.weightx = 0.0;
        gbc11.weighty = 0.0;
        grid7.add(btnJsonSearch, gbc11);
        GridBagConstraints gbc12 = new GridBagConstraints();
        gbc12.gridx = 0;
        gbc12.gridy = 1;
        gbc12.gridwidth = 1;
        gbc12.gridheight = 1;
        gbc12.fill = GridBagConstraints.BOTH;
        gbc12.anchor = GridBagConstraints.CENTER;
        gbc12.insets = new Insets(0, 0, 0, 0);
        gbc12.weightx = 1.0;
        gbc12.weighty = 1.0;
        contentPanel.add(grid7, gbc12);
        testPanel = new JPanel();
        testPanel.setLayout(new GridBagLayout());
        btnOK = new JButton();
        btnOK.setText("确定");
        GridBagConstraints gbc13 = new GridBagConstraints();
        gbc13.gridx = 0;
        gbc13.gridy = 0;
        gbc13.gridwidth = 1;
        gbc13.gridheight = 1;
        gbc13.fill = GridBagConstraints.HORIZONTAL;
        gbc13.anchor = GridBagConstraints.CENTER;
        gbc13.insets = new Insets(0, 0, 0, 0);
        gbc13.weightx = 0.0;
        gbc13.weighty = 0.0;
        testPanel.add(btnOK, gbc13);
        JPanel hspacer14 = new JPanel();
        GridBagConstraints gbc15 = new GridBagConstraints();
        gbc15.gridx = 1;
        gbc15.gridy = 0;
        gbc15.gridwidth = 1;
        gbc15.gridheight = 1;
        gbc15.fill = GridBagConstraints.HORIZONTAL;
        gbc15.anchor = GridBagConstraints.CENTER;
        gbc15.insets = new Insets(0, 0, 0, 0);
        gbc15.weightx = 0.0;
        gbc15.weighty = 0.0;
        testPanel.add(hspacer14, gbc15);
        btnCancel = new JButton();
        btnCancel.setText("取消");
        GridBagConstraints gbc16 = new GridBagConstraints();
        gbc16.gridx = 2;
        gbc16.gridy = 0;
        gbc16.gridwidth = 1;
        gbc16.gridheight = 1;
        gbc16.fill = GridBagConstraints.HORIZONTAL;
        gbc16.anchor = GridBagConstraints.CENTER;
        gbc16.insets = new Insets(0, 0, 0, 0);
        gbc16.weightx = 0.0;
        gbc16.weighty = 0.0;
        testPanel.add(btnCancel, gbc16);
        GridBagConstraints gbc17 = new GridBagConstraints();
        gbc17.gridx = 0;
        gbc17.gridy = 2;
        gbc17.gridwidth = 1;
        gbc17.gridheight = 1;
        gbc17.fill = GridBagConstraints.BOTH;
        gbc17.anchor = GridBagConstraints.CENTER;
        gbc17.insets = new Insets(0, 0, 0, 0);
        gbc17.weightx = 0.0;
        gbc17.weighty = 0.0;
        contentPanel.add(testPanel, gbc17);
    }

    public LayoutInputForm() {
        initComponents();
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
