package forms;

import org.apache.commons.lang3.StringUtils;
import utils.I18n;
import utils.MessageUtil;
import utils.SettingUtil;
import utils.TreeUtil;

import javax.swing.*;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import java.awt.*;
import java.awt.event.ActionListener;
import java.util.HashSet;

public class RemoteManager extends JDialog {
    private JButton btnAddRemoteIp;
    private JButton btnRemoveIp;
    private JTree tree;
    private JButton btnSave;
    private JButton btnCancel;
    private JPanel contentPanel;
    private DefaultMutableTreeNode ROOT;
    private JDialog dialog;
    private Frame owner;

    private void initComponents() {
        createUIComponents();
        contentPanel = new JPanel();
        contentPanel.setLayout(new GridBagLayout());
        JPanel grid1 = new JPanel();
        grid1.setLayout(new GridBagLayout());
        btnAddRemoteIp = new JButton();
        btnAddRemoteIp.setText("添加IP");
        GridBagConstraints gbc2 = new GridBagConstraints();
        gbc2.gridx = 0;
        gbc2.gridy = 0;
        gbc2.gridwidth = 1;
        gbc2.gridheight = 1;
        gbc2.fill = GridBagConstraints.HORIZONTAL;
        gbc2.anchor = GridBagConstraints.CENTER;
        gbc2.insets = new Insets(0, 0, 0, 0);
        gbc2.weightx = 0.0;
        gbc2.weighty = 0.0;
        grid1.add(btnAddRemoteIp, gbc2);
        btnRemoveIp = new JButton();
        btnRemoveIp.setText("删除IP");
        GridBagConstraints gbc3 = new GridBagConstraints();
        gbc3.gridx = 1;
        gbc3.gridy = 0;
        gbc3.gridwidth = 1;
        gbc3.gridheight = 1;
        gbc3.fill = GridBagConstraints.HORIZONTAL;
        gbc3.anchor = GridBagConstraints.CENTER;
        gbc3.insets = new Insets(0, 0, 0, 0);
        gbc3.weightx = 0.0;
        gbc3.weighty = 0.0;
        grid1.add(btnRemoveIp, gbc3);
        JPanel hspacer4 = new JPanel();
        GridBagConstraints gbc5 = new GridBagConstraints();
        gbc5.gridx = 2;
        gbc5.gridy = 0;
        gbc5.gridwidth = 1;
        gbc5.gridheight = 1;
        gbc5.fill = GridBagConstraints.HORIZONTAL;
        gbc5.anchor = GridBagConstraints.CENTER;
        gbc5.insets = new Insets(0, 0, 0, 0);
        gbc5.weightx = 1.0;
        gbc5.weighty = 0.0;
        grid1.add(hspacer4, gbc5);
        GridBagConstraints gbc6 = new GridBagConstraints();
        gbc6.gridx = 0;
        gbc6.gridy = 0;
        gbc6.gridwidth = 1;
        gbc6.gridheight = 1;
        gbc6.fill = GridBagConstraints.BOTH;
        gbc6.anchor = GridBagConstraints.CENTER;
        gbc6.insets = new Insets(0, 0, 0, 0);
        gbc6.weightx = 1.0;
        gbc6.weighty = 0.0;
        contentPanel.add(grid1, gbc6);
        GridBagConstraints gbcTree = new GridBagConstraints();
        gbcTree.gridx = 0;
        gbcTree.gridy = 1;
        gbcTree.gridwidth = 1;
        gbcTree.gridheight = 1;
        gbcTree.fill = GridBagConstraints.BOTH;
        gbcTree.anchor = GridBagConstraints.CENTER;
        gbcTree.insets = new Insets(0, 0, 0, 0);
        gbcTree.weightx = 1.0;
        gbcTree.weighty = 1.0;
        contentPanel.add(tree, gbcTree);
        JPanel grid7 = new JPanel();
        grid7.setLayout(new GridBagLayout());
        btnSave = new JButton();
        btnSave.setText("保存");
        GridBagConstraints gbc8 = new GridBagConstraints();
        gbc8.gridx = 1;
        gbc8.gridy = 0;
        gbc8.gridwidth = 1;
        gbc8.gridheight = 1;
        gbc8.fill = GridBagConstraints.HORIZONTAL;
        gbc8.anchor = GridBagConstraints.CENTER;
        gbc8.insets = new Insets(0, 0, 0, 0);
        gbc8.weightx = 0.0;
        gbc8.weighty = 0.0;
        grid7.add(btnSave, gbc8);
        btnCancel = new JButton();
        btnCancel.setText("取消");
        GridBagConstraints gbc9 = new GridBagConstraints();
        gbc9.gridx = 2;
        gbc9.gridy = 0;
        gbc9.gridwidth = 1;
        gbc9.gridheight = 1;
        gbc9.fill = GridBagConstraints.HORIZONTAL;
        gbc9.anchor = GridBagConstraints.CENTER;
        gbc9.insets = new Insets(0, 0, 0, 0);
        gbc9.weightx = 0.0;
        gbc9.weighty = 0.0;
        grid7.add(btnCancel, gbc9);
        JPanel hspacer10 = new JPanel();
        GridBagConstraints gbc11 = new GridBagConstraints();
        gbc11.gridx = 0;
        gbc11.gridy = 0;
        gbc11.gridwidth = 1;
        gbc11.gridheight = 1;
        gbc11.fill = GridBagConstraints.HORIZONTAL;
        gbc11.anchor = GridBagConstraints.CENTER;
        gbc11.insets = new Insets(0, 0, 0, 0);
        gbc11.weightx = 1.0;
        gbc11.weighty = 0.0;
        grid7.add(hspacer10, gbc11);
        GridBagConstraints gbc12 = new GridBagConstraints();
        gbc12.gridx = 0;
        gbc12.gridy = 2;
        gbc12.gridwidth = 1;
        gbc12.gridheight = 1;
        gbc12.fill = GridBagConstraints.BOTH;
        gbc12.anchor = GridBagConstraints.CENTER;
        gbc12.insets = new Insets(0, 0, 0, 0);
        gbc12.weightx = 0.0;
        gbc12.weighty = 0.0;
        contentPanel.add(grid7, gbc12);
    }

    public RemoteManager(Frame owner, String title) {
                super(owner, title, true);
        initComponents();
        setContentPane(contentPanel);
        I18n.applyTo(contentPanel);
        setModal(true);
        dialog = this;
        this.owner = owner;
        setTitle(I18n.get("remote.title"));

        // 创建树节点
        for (String s : SettingUtil.getRemoteIp()) {
            if (StringUtils.isEmpty(s)) {
                continue;
            }
            DefaultMutableTreeNode node = new DefaultMutableTreeNode(s);
            ROOT.add(node);
        }


        tree.setRootVisible(false);
        tree.setDragEnabled(true);
        tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        TreeUtil.expandTree(tree, new TreePath(ROOT.getPath()));
        tree.updateUI();

        btnAddRemoteIp.addActionListener(btnAddIpListener);
        btnRemoveIp.addActionListener(btnRemoveIpListener);
        btnSave.addActionListener(btnSaveListener);
        btnCancel.addActionListener(btnCancelListener);
    }

    private final ActionListener btnCancelListener = e -> {
        dialog.setVisible(false);
    };

    private final ActionListener btnSaveListener = e -> {
        HashSet<String> hashSet = new HashSet<>();
        for (int i = 0; i < ROOT.getChildCount(); i++) {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) ROOT.getChildAt(i);
            if (node.getUserObject() instanceof String) {
                String ip = (String) node.getUserObject();
                hashSet.add(ip);
            }
        }
        SettingUtil.getRemoteIpMap().clear();
        SettingUtil.getRemoteIpMap().addAll(hashSet);
        SettingUtil.saveConfig();
        dialog.setVisible(false);
    };

    private final ActionListener btnAddIpListener = e -> {
        String userInput = getUserInput().trim();
        if (StringUtils.isBlank(userInput)) {
            return;
        }
        DefaultMutableTreeNode node = new DefaultMutableTreeNode(userInput);
        ROOT.add(node);
        TreeUtil.expandTree(tree, new TreePath(ROOT.getPath()));
        tree.updateUI();
    };

    private final ActionListener btnRemoveIpListener = e -> {
        // 获取当前选中的树节点
        DefaultMutableTreeNode treeNode = (DefaultMutableTreeNode) tree.getLastSelectedPathComponent();
        if (treeNode == null) {
            MessageUtil.showInfoMessage(owner, I18n.get("msg.selectIpFirst"));
            return;
        }
        DefaultTreeModel model = (DefaultTreeModel) tree.getModel();
        if (treeNode.getParent() != null) {
            model.removeNodeFromParent(treeNode);
        }
        tree.updateUI();
    };

    private String getUserInput() {
        JDialog dialog = new JDialog(this, I18n.get("remote.inputTitle"), true);
        dialog.setLocationRelativeTo(this);
        JPanel panel = new JPanel();
        panel.setLayout(new FlowLayout());
        dialog.setContentPane(panel);

        JTextField jTextField = new JTextField(20);
        JButton jButton = new JButton(I18n.get("btn.ok"));
        panel.add(jTextField);
        panel.add(jButton);

        jButton.addActionListener(e -> {
            dialog.setVisible(false);
        });

        dialog.setSize(300, 120);
        dialog.setMinimumSize(new Dimension(300, 120));
        dialog.setVisible(true);
        return jTextField.getText();
    }

    private void createUIComponents() {
        ROOT = new DefaultMutableTreeNode();
        tree = new JTree(ROOT);
    }
}
