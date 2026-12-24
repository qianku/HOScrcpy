package forms;

import utils.I18n;
import utils.MessageUtil;
import utils.SettingUtil;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionListener;

public class SettingDialog extends JDialog {
    private JPanel contentPanel;
    private JRadioButton rbUseVideoStream;
    private JTextField tfBitRate;
    private JComboBox<String> cbFrameRate;
    private JComboBox<String> cbScale;
    private JTextField tfIFrameInterval;
    private JButton btnOK;
    private JButton btnCancel;
    private MainForm mainForm;

    private static JLabel rowLabel(String key) {
        JLabel label = new JLabel();
        label.setText(I18n.get(key));
        return label;
    }

    private static void addRow(JPanel panel, int row, JComponent label, JComponent field) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(4, 4, 4, 8);
        panel.add(label, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        panel.add(field, gbc);
    }

    private void initComponents() {
        contentPanel = new JPanel();
        contentPanel.setLayout(new BorderLayout());

        JPanel grid = new JPanel(new GridBagLayout());
        rbUseVideoStream = new JRadioButton();
        rbUseVideoStream.setText(I18n.get("setting.useVideoStream"));

        tfBitRate = new JTextField(6);
        tfBitRate.setHorizontalAlignment(JTextField.TRAILING);

        cbFrameRate = new JComboBox<>(new String[]{"30", "60", "90", "120"});

        cbScale = new JComboBox<>(new String[]{"1", "2", "3", "4", "5"});

        tfIFrameInterval = new JTextField(6);
        tfIFrameInterval.setHorizontalAlignment(JTextField.TRAILING);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(4, 4, 4, 4);
        JLabel title = rowLabel("setting.options");
        grid.add(title, gbc);
        gbc.gridy = 1;
        grid.add(rbUseVideoStream, gbc);

        addRow(grid, 2, rowLabel("setting.bitRate"), tfBitRate);
        addRow(grid, 3, rowLabel("setting.frameRate"), cbFrameRate);
        addRow(grid, 4, rowLabel("setting.scale"), cbScale);
        addRow(grid, 5, rowLabel("setting.iFrameInterval"), tfIFrameInterval);

        gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 6;
        gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(4, 4, 4, 4);
        JLabel tip = rowLabel("setting.effectTip");
        tip.setFont(tip.getFont().deriveFont(11f));
        tip.setForeground(Color.GRAY);
        grid.add(tip, gbc);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btnOK = new JButton();
        btnOK.setText(I18n.get("btn.ok"));
        btnCancel = new JButton();
        btnCancel.setText(I18n.get("btn.cancel"));
        buttons.add(Box.createHorizontalGlue());
        buttons.add(btnOK);
        buttons.add(btnCancel);

        contentPanel.add(grid, BorderLayout.CENTER);
        contentPanel.add(buttons, BorderLayout.SOUTH);
    }

    public SettingDialog(MainForm mainForm) {
        super(mainForm, I18n.get("setting.title"), true);
        initComponents();
        this.mainForm = mainForm;
        setContentPane(contentPanel);
        I18n.applyTo(contentPanel);
        btnOK.addActionListener(btnOKListener);
        btnCancel.addActionListener(btnCancelListener);
        rbUseVideoStream.setSelected(SettingUtil.useVideoStream());
        tfBitRate.setText(String.valueOf(SettingUtil.getCastBitRate()));
        cbFrameRate.setSelectedItem(String.valueOf(SettingUtil.getCastFrameRate()));
        cbScale.setSelectedItem(String.valueOf(SettingUtil.getCastScale()));
        tfIFrameInterval.setText(String.valueOf(SettingUtil.getCastIFrameInterval()));
        pack();
    }

    private Integer parseField(JComponent field, int min, int max) {
        try {
            int value = Integer.parseInt(((JTextField) field).getText().trim());
            if (value < min || value > max) {
                return null;
            }
            return value;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private final ActionListener btnOKListener = e -> {
        Integer bitRate = parseField(tfBitRate, 1, 100);
        Integer iFrame = parseField(tfIFrameInterval, 200, 10000);
        if (bitRate == null || iFrame == null) {
            MessageUtil.showInfoMessage(SettingDialog.this, I18n.get("setting.invalid"));
            return;
        }
        SettingUtil.setUseVideoStream(rbUseVideoStream.isSelected());
        SettingUtil.setCastBitRate(bitRate);
        SettingUtil.setCastFrameRate(Integer.parseInt(cbFrameRate.getSelectedItem().toString()));
        SettingUtil.setCastScale(Integer.parseInt(cbScale.getSelectedItem().toString()));
        SettingUtil.setCastIFrameInterval(iFrame);
        SettingUtil.saveConfig();
        SettingDialog.this.setVisible(false);
    };

    private final ActionListener btnCancelListener = e -> {
        SettingDialog.this.setVisible(false);
    };
}
