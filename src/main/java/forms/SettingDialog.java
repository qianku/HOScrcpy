package forms;

import utils.I18n;
import utils.SettingUtil;

import javax.swing.*;
import java.awt.event.ActionListener;
import java.awt.*;

public class SettingDialog extends JDialog {
    private JPanel contentPanel;
    private JRadioButton rbUseVideoStream;
    private JButton btnOK;
    private JButton btnCancel;
    private MainForm mainForm;

    private void initComponents() {
        contentPanel = new JPanel();
        contentPanel.setLayout(new GridBagLayout());
        JPanel grid1 = new JPanel();
        grid1.setLayout(new GridBagLayout());
        JLabel comp2 = new JLabel();
        comp2.setText("投屏选项:");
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
        JPanel grid4 = new JPanel();
        grid4.setLayout(new GridBagLayout());
        rbUseVideoStream = new JRadioButton();
        rbUseVideoStream.setText("是否使用视频流投屏模式");
        GridBagConstraints gbc5 = new GridBagConstraints();
        gbc5.gridx = 0;
        gbc5.gridy = 0;
        gbc5.gridwidth = 1;
        gbc5.gridheight = 1;
        gbc5.fill = GridBagConstraints.NONE;
        gbc5.anchor = GridBagConstraints.NORTHWEST;
        gbc5.insets = new Insets(0, 0, 0, 0);
        gbc5.weightx = 0.0;
        gbc5.weighty = 0.0;
        grid4.add(rbUseVideoStream, gbc5);
        GridBagConstraints gbc6 = new GridBagConstraints();
        gbc6.gridx = 1;
        gbc6.gridy = 0;
        gbc6.gridwidth = 1;
        gbc6.gridheight = 1;
        gbc6.fill = GridBagConstraints.BOTH;
        gbc6.anchor = GridBagConstraints.CENTER;
        gbc6.insets = new Insets(0, 0, 0, 0);
        gbc6.weightx = 1.0;
        gbc6.weighty = 1.0;
        grid1.add(grid4, gbc6);
        GridBagConstraints gbc7 = new GridBagConstraints();
        gbc7.gridx = 0;
        gbc7.gridy = 0;
        gbc7.gridwidth = 1;
        gbc7.gridheight = 1;
        gbc7.fill = GridBagConstraints.BOTH;
        gbc7.anchor = GridBagConstraints.CENTER;
        gbc7.insets = new Insets(0, 0, 0, 0);
        gbc7.weightx = 1.0;
        gbc7.weighty = 1.0;
        contentPanel.add(grid1, gbc7);
        JPanel grid8 = new JPanel();
        grid8.setLayout(new GridBagLayout());
        btnOK = new JButton();
        btnOK.setText("保存");
        GridBagConstraints gbc9 = new GridBagConstraints();
        gbc9.gridx = 1;
        gbc9.gridy = 0;
        gbc9.gridwidth = 1;
        gbc9.gridheight = 1;
        gbc9.fill = GridBagConstraints.HORIZONTAL;
        gbc9.anchor = GridBagConstraints.CENTER;
        gbc9.insets = new Insets(0, 0, 0, 0);
        gbc9.weightx = 0.0;
        gbc9.weighty = 0.0;
        grid8.add(btnOK, gbc9);
        btnCancel = new JButton();
        btnCancel.setText("取消");
        GridBagConstraints gbc10 = new GridBagConstraints();
        gbc10.gridx = 2;
        gbc10.gridy = 0;
        gbc10.gridwidth = 1;
        gbc10.gridheight = 1;
        gbc10.fill = GridBagConstraints.HORIZONTAL;
        gbc10.anchor = GridBagConstraints.CENTER;
        gbc10.insets = new Insets(0, 0, 0, 0);
        gbc10.weightx = 0.0;
        gbc10.weighty = 0.0;
        grid8.add(btnCancel, gbc10);
        JPanel hspacer11 = new JPanel();
        GridBagConstraints gbc12 = new GridBagConstraints();
        gbc12.gridx = 0;
        gbc12.gridy = 0;
        gbc12.gridwidth = 1;
        gbc12.gridheight = 1;
        gbc12.fill = GridBagConstraints.HORIZONTAL;
        gbc12.anchor = GridBagConstraints.CENTER;
        gbc12.insets = new Insets(0, 0, 0, 0);
        gbc12.weightx = 1.0;
        gbc12.weighty = 0.0;
        grid8.add(hspacer11, gbc12);
        GridBagConstraints gbc13 = new GridBagConstraints();
        gbc13.gridx = 0;
        gbc13.gridy = 1;
        gbc13.gridwidth = 1;
        gbc13.gridheight = 1;
        gbc13.fill = GridBagConstraints.BOTH;
        gbc13.anchor = GridBagConstraints.CENTER;
        gbc13.insets = new Insets(0, 0, 0, 0);
        gbc13.weightx = 0.0;
        gbc13.weighty = 0.0;
        contentPanel.add(grid8, gbc13);
    }

    public SettingDialog(MainForm mainForm) {
                super(mainForm, I18n.get("setting.title"), true);
        initComponents();
        this.mainForm = mainForm;
        setContentPane(contentPanel);
        I18n.applyTo(contentPanel);
        btnOK.addActionListener(btnOKListener);
        btnCancel.addActionListener(btnCancelListener);
        boolean useVideoStream = SettingUtil.useVideoStream();
        rbUseVideoStream.setSelected(useVideoStream);
    }


    private final ActionListener btnOKListener = e -> {
        SettingUtil.setUseVideoStream(rbUseVideoStream.isSelected());
        SettingUtil.saveConfig();
        SettingDialog.this.setVisible(false);
    };

    private final ActionListener btnCancelListener = e -> {
        SettingDialog.this.setVisible(false);
    };

    private boolean checkSettingChange(){
        boolean useVideoStream = SettingUtil.useVideoStream();
        if(useVideoStream != rbUseVideoStream.isSelected()){
            return true;
        }
        return false;
    }
}
