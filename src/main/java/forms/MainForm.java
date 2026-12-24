package forms;

import com.google.gson.GsonBuilder;
import com.huawei.hosscrcpy.api.HosRemoteConfig;
import com.huawei.hosscrcpy.api.HosRemoteDevice;
import com.huawei.hosscrcpy.api.ScreenCapCallback;
import com.huawei.hosscrcpy.api.Size;
import org.apache.commons.lang3.StringUtils;
import org.bytedeco.ffmpeg.avcodec.AVCodec;
import org.bytedeco.ffmpeg.avcodec.AVCodecContext;
import org.bytedeco.ffmpeg.avcodec.AVCodecParserContext;
import org.bytedeco.ffmpeg.avcodec.AVPacket;
import org.bytedeco.ffmpeg.avutil.AVFrame;
import org.bytedeco.ffmpeg.swscale.SwsContext;
import org.bytedeco.javacpp.*;
import utils.*;
import utils.callbacks.ActualTimeControlCallBack;
import utils.callbacks.DumpLayoutCallBack;
import utils.callbacks.KeyBoardCallBack;
import utils.callbacks.MouseWheelCallBack;
import utils.callbacks.RegionSelectCallBack;
import utils.entity.AutoDiscardQueue;
import utils.entity.Device;
import utils.entity.JsonStructure;
import utils.swing.HoStyle;
import utils.swing.MultiFunctionLabel;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import java.awt.*;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetAdapter;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.bytedeco.ffmpeg.global.avcodec.*;
import static org.bytedeco.ffmpeg.global.avutil.*;
import static org.bytedeco.ffmpeg.global.swscale.*;

public class MainForm extends JFrame {
    private static final String TAG = "MainForm";
    private static final int RIGHT_BAR_SIZE = 500;
    private MultiFunctionLabel multiFunctionLabel;
    private static final ProcessExecutor PROCESS_EXECUTOR = new ProcessExecutor();
    private static final LinkedHashMap<String, String> FIX_ATTRIBUTE_MAP = new LinkedHashMap<>(); // 存放固定展示属性的map
    private DefaultMutableTreeNode structureTreeRoot;
    private AutoDiscardQueue<BufferedImage> imageQueue = new AutoDiscardQueue<>(2);
    private boolean isFirstTimeEnterScreenCapture = true; // 是否第一次进入投屏模式,若是则将当前窗口大小进行自适应
    private final List<DefaultMutableTreeNode> treeSearchResult = new ArrayList<>(); // 存放搜索树符合条件的结果列表
    private int currentSelectedTreeSearchIndex = 0; // 当前选中的搜索树索引
    private String lastTreeSearchConent = null;
    private AVCodecContext codecCtx = null;
    private AVFrame frame;
    private AVFrame frameRGB;
    private AVCodecParserContext codecParserContext;
    private static SwsContext swsContext;
    private AVPacket packet = null;
    private BufferedImage img;
    private boolean hadSetSwsContext = false;
    private boolean hadBuffer = false;
    private volatile boolean hadScreenSizeChange = false; // 检测当前屏幕分辨率是否变化
    private final HashMap<String, BufferedImage> imgMap = new HashMap<>();
    private String layoutJson = null;
    private Point lastPressPoint = null; // 鼠标在屏幕上的最后一次点击位置
    private boolean isFirstTimeShowMouseTip = true; // 判断是否是第一次展示鼠标事件提示
    private boolean canUseCompleteMouse = false; // 判断当前设备能否使用完整鼠标事件
    private boolean injectMouseEvent = false;

    private HosRemoteDevice hosRemoteDevice = null;
    private JPanel contentPanel;
    private JComboBox<Device> cmbSn;
    private JButton btnEnterScreenCapture;
    private JButton btnRefreshDevice;
    private JButton btnPower;
    private JButton btnVolumeDown;
    private JButton btnVolumeUp;
    private JButton btnBack;
    private JPanel controlPanel;
    private JToggleButton btnSeeWidget;
    private JPanel rightBarPanel;
    private JTree structureTree;
    private JTextField txtTreeSearch;
    private JButton btnExpandAll;
    private JCheckBox cmbFuzzyMatch;
    private JButton btnPrevious;
    private JButton btnNext;
    private JLabel lblCount;
    private JScrollPane widgetContentScrollPanel;
    private JPanel attributePanel;
    private int attributeLabelWidth = 105;
    private JButton btnRefreshLayout;
    private JSplitPane splitPanel;
    private JSplitPane layoutSplitPanel;
    private JMenuBar menuBar;
    private JPanel layoutToolBar;
    private JToggleButton btnMouseEvent;
    private JButton btnReboot;
    private JLabel lblTip;
    private final JMenu menu = new JMenu(I18n.get("menu"));
    private JMenuItem menuItemSetting = new JMenuItem(I18n.get("menu.setting"));
    private JMenuItem menuItemRemoteIpManager = new JMenuItem(I18n.get("menu.remote"));
    private JMenuItem menuItemInputLayout = new JMenuItem(I18n.get("menu.importLayout"));
    private JMenuItem menuItemExportLayout = new JMenuItem(I18n.get("menu.exportLayout"));
    private final JMenu menuLanguage = new JMenu(I18n.get("menu.language"));
    private final JRadioButtonMenuItem menuItemZh = new JRadioButtonMenuItem("中文");
    private final JRadioButtonMenuItem menuItemEn = new JRadioButtonMenuItem("English");
    private final JCheckBoxMenuItem menuItemKeepScreenOn = new JCheckBoxMenuItem(I18n.get("menu.keepScreenOn"));
    private final JCheckBoxMenuItem menuItemDimScreenOn = new JCheckBoxMenuItem(I18n.get("menu.dimScreenOn"));
    private volatile HosRemoteDevice dimmedDevice;
    private final Object brightnessLock = new Object();
    private double savedSliderValue = -1;
    private boolean savedAutoBrightnessOn;
    private final ExecutorService keepScreenOnExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "keep-screen-on");
        t.setDaemon(true);
        return t;
    });
    private volatile HosRemoteDevice overriddenDevice;
    private final ExecutorService inputTextThreadPool = Executors.newFixedThreadPool(10);
    private final ScreenRecorder screenRecorder = new ScreenRecorder();
    private volatile boolean usingImageStream = false;
    private JToggleButton btnRecord;
    private javax.swing.Timer recordTimer;
    private long recordStartMillis;
    private JButton btnFullScreenshot;
    private JToggleButton btnRegionScreenshot;
    private ImageIcon recordIconIdle;
    private BufferedImage recordIconRed;
    private JPanel topBar;
    private JPanel videoArea;
    private JPanel topLeftStack;
    private JPanel deviceSelectPanel;
    private JLabel lblHeaderDevice;
    private JButton btnMenu;
    private JToggleButton btnPin;
    private JButton btnFullScreen;
    private JButton btnToggleRail;
    private HoStyle.FpsBadge fpsBadge;
    private JButton btnHomeRail;
    private JButton btnRecentRail;
    private JButton btnFitRail;
    private JToggleButton btnKeepAwakeRail;
    private JToggleButton btnDimRail;
    private final JMenuItem menuItemReboot = new JMenuItem(I18n.get("menu.reboot"));
    private volatile long frameCounter;
    private long lastFpsFrameCount;
    private GraphicsDevice fullScreenDevice;
    private javax.swing.Timer uiSyncTimer;


    static {
        FIX_ATTRIBUTE_MAP.put("xpath", "attr.xpath");
        FIX_ATTRIBUTE_MAP.put("text", "text: ");
        FIX_ATTRIBUTE_MAP.put("key", "key: ");
        FIX_ATTRIBUTE_MAP.put("type", "type: ");
        FIX_ATTRIBUTE_MAP.put("position", "attr.position");
        FIX_ATTRIBUTE_MAP.put("range", "attr.range");
        FIX_ATTRIBUTE_MAP.put("centerPosition", "attr.center");
        FIX_ATTRIBUTE_MAP.put("relativePath", "attr.relativePath");
        FIX_ATTRIBUTE_MAP.put("refRange", "attr.refRange");

    }

    private void initComponents() {
        createUIComponents();
        contentPanel = new JPanel(new BorderLayout(0, 0));

        topBar = new JPanel(new BorderLayout(0, 0));
        topBar.setBackground(HoStyle.BAR_BG);
        topBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, HoStyle.BAR_BORDER),
                BorderFactory.createEmptyBorder(4, 4, 4, 6)));
        topBar.setPreferredSize(new Dimension(0, 38));

        btnMenu = new HoStyle.ActionButton(I18n.get("menu"), HoStyle.ActionButton.PLAIN);
        btnMenu.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 8));

        deviceSelectPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        deviceSelectPanel.setOpaque(false);
        cmbSn = new JComboBox();
        cmbSn.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        cmbSn.setPreferredSize(new Dimension(190, 26));
        btnRefreshDevice = new JButton();
        HoStyle.styleLabeledIconButton(btnRefreshDevice, "refresh", I18n.get("lbl.refresh"), 64, 28);
        btnRefreshDevice.setToolTipText(I18n.get("btn.refreshDevice"));
        deviceSelectPanel.add(cmbSn);
        deviceSelectPanel.add(btnRefreshDevice);

        lblHeaderDevice = new JLabel("");
        lblHeaderDevice.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        lblHeaderDevice.setForeground(HoStyle.TEXT_DARK);
        lblHeaderDevice.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));

        topLeftStack = new JPanel(new CardLayout(0, 0));
        topLeftStack.setOpaque(false);
        topLeftStack.add(deviceSelectPanel, "idle");
        topLeftStack.add(lblHeaderDevice, "casting");

        JPanel topLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        topLeft.setOpaque(false);
        topLeft.add(btnMenu);
        topLeft.add(topLeftStack);
        topBar.add(topLeft, BorderLayout.WEST);

        btnPin = new JToggleButton();
        HoStyle.styleLabeledIconButton(btnPin, "pin", I18n.get("lbl.pin"), 64, 28);
        btnPin.setToolTipText(I18n.get("tip.pinTop"));

        btnFullScreen = new JButton();
        HoStyle.styleLabeledIconButton(btnFullScreen, "fullscreen", I18n.get("lbl.full"), 64, 28);
        btnFullScreen.setToolTipText(I18n.get("tip.fullscreen"));

        btnEnterScreenCapture = new HoStyle.ActionButton(I18n.get("btn.enterCapture"), HoStyle.ActionButton.ADAPTIVE_CAPTURE);
        btnEnterScreenCapture.setFocusable(true);

        btnToggleRail = new JButton();
        HoStyle.styleLabeledIconButton(btnToggleRail, "collapse", I18n.get("lbl.rail"), 64, 28);
        btnToggleRail.putClientProperty("collapsed", Boolean.FALSE);
        btnToggleRail.setToolTipText(I18n.get("tip.collapseRail"));

        // 组内 6px 紧凑相邻，组间 8px 显式留白：[置顶 全屏] [进入投屏] [折叠]
        JPanel topRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        topRight.setOpaque(false);
        topRight.add(btnPin);
        topRight.add(btnFullScreen);
        topRight.add(HoStyle.hstrut(8));
        topRight.add(btnEnterScreenCapture);
        topRight.add(HoStyle.hstrut(8));
        topRight.add(btnToggleRail);
        topBar.add(topRight, BorderLayout.EAST);

        contentPanel.add(topBar, BorderLayout.NORTH);

        splitPanel = new JSplitPane();
        splitPanel.setContinuousLayout(true);
        splitPanel.setResizeWeight(1.0);
        splitPanel.setBorder(BorderFactory.createEmptyBorder());
        splitPanel.setDividerSize(3);

        videoArea = new JPanel(new BorderLayout(0, 0));
        videoArea.setBackground(Color.BLACK);
        controlPanel = new JPanel();
        controlPanel.setLayout(new BoxLayout(controlPanel, BoxLayout.Y_AXIS));
        controlPanel.setBackground(HoStyle.BAR_BG);
        controlPanel.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        controlPanel.setPreferredSize(new Dimension(92, 100));

        multiFunctionLabel.setOpaque(true);
        multiFunctionLabel.setBackground(Color.BLACK);
        multiFunctionLabel.setForeground(new Color(0x99, 0x99, 0x99));
        multiFunctionLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));

        lblTip = new JLabel();
        lblTip.setText("");
        lblTip.setHorizontalAlignment(SwingConstants.CENTER);
        lblTip.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        lblTip.setForeground(new Color(0x99, 0x99, 0x99));
        lblTip.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        lblTip.setOpaque(false);

        JPanel videoBox = new JPanel(new BorderLayout(0, 0));
        videoBox.setBackground(Color.BLACK);
        videoBox.add(lblTip, BorderLayout.NORTH);
        videoBox.add(multiFunctionLabel, BorderLayout.CENTER);
        videoArea.add(videoBox, BorderLayout.CENTER);
        videoArea.add(controlPanel, BorderLayout.EAST);
        splitPanel.setLeftComponent(videoArea);

        btnPower = new JButton();
        btnVolumeDown = new JButton();
        btnVolumeUp = new JButton();
        btnBack = new JButton();
        btnMouseEvent = new JToggleButton();
        btnReboot = new JButton();
        btnSeeWidget = new JToggleButton();
        btnRefreshLayout = new JButton();
        layoutToolBar = new JPanel();
        rightBarPanel = new JPanel();
        rightBarPanel.setLayout(new CardLayout(0, 0));
        layoutSplitPanel = new JSplitPane();
        layoutSplitPanel.setContinuousLayout(true);
        JPanel grid22 = new JPanel();
        grid22.setLayout(new GridLayout(1, 1, -1, -1));
        JPanel grid23 = new JPanel();
        grid23.setLayout(new GridLayout(2, 1, -1, -1));
        JPanel grid24 = new JPanel();
        grid24.setLayout(new GridLayout(2, 1, -1, -1));
        JPanel grid25 = new JPanel();
        grid25.setLayout(new GridLayout(1, 1, -1, -1));
        txtTreeSearch = new JTextField();
        GridBagConstraints gbc26 = new GridBagConstraints();
        gbc26.gridx = 0;
        gbc26.gridy = 0;
        gbc26.gridwidth = 1;
        gbc26.gridheight = 1;
        gbc26.fill = GridBagConstraints.HORIZONTAL;
        gbc26.anchor = GridBagConstraints.NORTHWEST;
        gbc26.insets = new Insets(0, 0, 0, 0);
        gbc26.weightx = 0.0;
        gbc26.weighty = 0.0;
        grid25.add(txtTreeSearch, gbc26);
        GridBagConstraints gbc27 = new GridBagConstraints();
        gbc27.gridx = 0;
        gbc27.gridy = 0;
        gbc27.gridwidth = 1;
        gbc27.gridheight = 1;
        gbc27.fill = GridBagConstraints.BOTH;
        gbc27.anchor = GridBagConstraints.CENTER;
        gbc27.insets = new Insets(0, 0, 0, 0);
        gbc27.weightx = 0.0;
        gbc27.weighty = 0.0;
        grid24.add(grid25, gbc27);
        JPanel grid28 = new JPanel();
        grid28.setLayout(new FlowLayout(FlowLayout.LEFT, 4, 2));
        btnExpandAll = new JButton();
        btnExpandAll.setFocusPainted(false);
        btnExpandAll.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        btnExpandAll.setMargin(new Insets(2, 6, 2, 6));
        btnExpandAll.setText("展开全部");
        GridBagConstraints gbc29 = new GridBagConstraints();
        gbc29.gridx = 0;
        gbc29.gridy = 0;
        gbc29.gridwidth = 1;
        gbc29.gridheight = 1;
        gbc29.fill = GridBagConstraints.HORIZONTAL;
        gbc29.anchor = GridBagConstraints.CENTER;
        gbc29.insets = new Insets(0, 0, 0, 0);
        gbc29.weightx = 0.0;
        gbc29.weighty = 0.0;
        grid28.add(btnExpandAll, gbc29);
        cmbFuzzyMatch = new JCheckBox();
        cmbFuzzyMatch.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        cmbFuzzyMatch.setText("模糊匹配");
        GridBagConstraints gbc32 = new GridBagConstraints();
        gbc32.gridx = 2;
        gbc32.gridy = 0;
        gbc32.gridwidth = 1;
        gbc32.gridheight = 1;
        gbc32.fill = GridBagConstraints.NONE;
        gbc32.anchor = GridBagConstraints.NORTHWEST;
        gbc32.insets = new Insets(0, 0, 0, 0);
        gbc32.weightx = 0.0;
        gbc32.weighty = 0.0;
        grid28.add(cmbFuzzyMatch, gbc32);
        btnPrevious = new JButton();
        btnPrevious.setFocusPainted(false);
        btnPrevious.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        btnPrevious.setMargin(new Insets(2, 6, 2, 6));
        btnPrevious.setText("上一个");
        GridBagConstraints gbc33 = new GridBagConstraints();
        gbc33.gridx = 3;
        gbc33.gridy = 0;
        gbc33.gridwidth = 1;
        gbc33.gridheight = 1;
        gbc33.fill = GridBagConstraints.HORIZONTAL;
        gbc33.anchor = GridBagConstraints.CENTER;
        gbc33.insets = new Insets(0, 0, 0, 0);
        gbc33.weightx = 0.0;
        gbc33.weighty = 0.0;
        grid28.add(btnPrevious, gbc33);
        btnNext = new JButton();
        btnNext.setFocusPainted(false);
        btnNext.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        btnNext.setMargin(new Insets(2, 6, 2, 6));
        btnNext.setText("下一个");
        GridBagConstraints gbc34 = new GridBagConstraints();
        gbc34.gridx = 4;
        gbc34.gridy = 0;
        gbc34.gridwidth = 1;
        gbc34.gridheight = 1;
        gbc34.fill = GridBagConstraints.HORIZONTAL;
        gbc34.anchor = GridBagConstraints.CENTER;
        gbc34.insets = new Insets(0, 0, 0, 0);
        gbc34.weightx = 0.0;
        gbc34.weighty = 0.0;
        grid28.add(btnNext, gbc34);
        lblCount = new JLabel();
        lblCount.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        lblCount.setText("0/0");
        GridBagConstraints gbc35 = new GridBagConstraints();
        gbc35.gridx = 5;
        gbc35.gridy = 0;
        gbc35.gridwidth = 1;
        gbc35.gridheight = 1;
        gbc35.fill = GridBagConstraints.NONE;
        gbc35.anchor = GridBagConstraints.NORTHWEST;
        gbc35.insets = new Insets(0, 0, 0, 0);
        gbc35.weightx = 0.0;
        gbc35.weighty = 0.0;
        grid28.add(lblCount, gbc35);
        GridBagConstraints gbc36 = new GridBagConstraints();
        gbc36.gridx = 0;
        gbc36.gridy = 1;
        gbc36.gridwidth = 1;
        gbc36.gridheight = 1;
        gbc36.fill = GridBagConstraints.BOTH;
        gbc36.anchor = GridBagConstraints.CENTER;
        gbc36.insets = new Insets(0, 0, 0, 0);
        gbc36.weightx = 0.0;
        gbc36.weighty = 0.0;
        grid24.add(grid28, gbc36);
        GridBagConstraints gbc37 = new GridBagConstraints();
        gbc37.gridx = 0;
        gbc37.gridy = 0;
        gbc37.gridwidth = 1;
        gbc37.gridheight = 1;
        gbc37.fill = GridBagConstraints.BOTH;
        gbc37.anchor = GridBagConstraints.CENTER;
        gbc37.insets = new Insets(0, 0, 0, 0);
        gbc37.weightx = 0.0;
        gbc37.weighty = 0.0;
        grid23.add(grid24, gbc37);
        JScrollPane scroll38 = new JScrollPane();
        GridBagConstraints gbc39 = new GridBagConstraints();
        gbc39.gridx = 0;
        gbc39.gridy = 1;
        gbc39.gridwidth = 1;
        gbc39.gridheight = 1;
        gbc39.fill = GridBagConstraints.BOTH;
        gbc39.anchor = GridBagConstraints.CENTER;
        gbc39.insets = new Insets(0, 0, 0, 0);
        gbc39.weightx = 1.0;
        gbc39.weighty = 1.0;
        scroll38.setViewportView(structureTree);
        grid23.add(scroll38, gbc39);
        GridBagConstraints gbc40 = new GridBagConstraints();
        gbc40.gridx = 0;
        gbc40.gridy = 0;
        gbc40.gridwidth = 1;
        gbc40.gridheight = 1;
        gbc40.fill = GridBagConstraints.BOTH;
        gbc40.anchor = GridBagConstraints.CENTER;
        gbc40.insets = new Insets(0, 0, 0, 0);
        gbc40.weightx = 0.0;
        gbc40.weighty = 0.0;
        grid22.add(grid23, gbc40);
        layoutSplitPanel.setLeftComponent(grid22);
        widgetContentScrollPanel = new JScrollPane();
        attributePanel = new JPanel();
        attributePanel.setLayout(new GridBagLayout());
        widgetContentScrollPanel.setViewportView(attributePanel);
        layoutSplitPanel.setRightComponent(widgetContentScrollPanel);
        rightBarPanel.add(layoutSplitPanel, "Card2");
        splitPanel.setRightComponent(rightBarPanel);
        contentPanel.add(splitPanel, BorderLayout.CENTER);
    }

    public MainForm() {
        initComponents();
        add(contentPanel);
        setTitle("HOScrcpy");
        initH265Decoder();
        addDragFileListener();
        initButtons();
        lblTip.setVisible(false);
        multiFunctionLabel.setTipMessage(MultiFunctionLabel.DEFAULT_TIP_MESSAGE);
        controlPanel.setVisible(true);
        rightBarPanel.setVisible(false);
        btnRefreshLayout.setEnabled(false);
        widgetContentScrollPanel.getVerticalScrollBar().setUnitIncrement(30);
        multiFunctionLabel.setActualTimeControlCallBack(actualTimeControlCallBack);
        multiFunctionLabel.setDumpLayoutCallBack(dumpLayoutCallBack);
        multiFunctionLabel.setKeyBoardCallBack(keyBoardCallBack);
        multiFunctionLabel.setRegionSelectCallBack(regionSelectCallBack);
        structureTree.addMouseListener(structureTreeMouseListener);
        btnRefreshDevice.addActionListener(btnRefreshDeviceListener);
        btnEnterScreenCapture.addActionListener(btnScreenCaptureListener);
        btnSeeWidget.addActionListener(btnSeeWidgetListener);
        btnRefreshLayout.addActionListener(btnRefreshLayoutListener);
        btnExpandAll.addActionListener(btnExpandAllListener);
        btnMouseEvent.addActionListener(btnMouseEventListener);
        btnReboot.addActionListener(btnRebootListener);
        btnNext.addActionListener(btnNextListener);
        btnPrevious.addActionListener(btnPreviousListener);
        menuItemInputLayout.addActionListener(menuItemInputLayoutListener);
        menuItemExportLayout.addActionListener(menuItemExportLayoutListener);
        menuItemSetting.addActionListener(menuItemSettingListener);
        menuItemRemoteIpManager.addActionListener(btnRemoteIpManagerListener);
        menu.add(menuItemSetting);
        menu.add(menuItemRemoteIpManager);
        menu.add(menuItemInputLayout);
        menu.add(menuItemExportLayout);
        menuItemReboot.addActionListener(e -> btnReboot.doClick());
        menu.add(menuItemReboot);
        menuItemKeepScreenOn.setSelected(SettingUtil.keepScreenOn());
        btnKeepAwakeRail.setSelected(SettingUtil.keepScreenOn());
        menuItemKeepScreenOn.addActionListener(e -> setKeepScreenOnEnabled(menuItemKeepScreenOn.isSelected()));
        menu.add(menuItemKeepScreenOn);
        menuItemDimScreenOn.setSelected(SettingUtil.dimScreenOn());
        btnDimRail.setSelected(SettingUtil.dimScreenOn());
        menuItemDimScreenOn.addActionListener(e -> setDimScreenOnEnabled(menuItemDimScreenOn.isSelected()));
        menu.add(menuItemDimScreenOn);
        ButtonGroup languageGroup = new ButtonGroup();
        languageGroup.add(menuItemZh);
        languageGroup.add(menuItemEn);
        menuItemZh.setSelected(I18n.LANG_ZH.equals(I18n.getLanguage()));
        menuItemEn.setSelected(I18n.LANG_EN.equals(I18n.getLanguage()));
        menuItemZh.addActionListener(e -> switchLanguage(I18n.LANG_ZH));
        menuItemEn.addActionListener(e -> switchLanguage(I18n.LANG_EN));
        menuLanguage.add(menuItemZh);
        menuLanguage.add(menuItemEn);
        menu.addSeparator();
        menu.add(menuLanguage);
        menuBar.add(menu);
        // 按已保存的语言刷新界面(覆盖.form中的默认中文文案)
        refreshLanguage();
        txtTreeSearch.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyChar() == KeyEvent.VK_ENTER) {
                    treeSearchAction();
                }
            }
        });

        btnPower.addActionListener(e -> {
            if (hosRemoteDevice != null) {
                hosRemoteDevice.executeShellCommand("uinput -K -d 18 -u 18", 3);
            }
        });
        btnBack.addActionListener(e -> {
            if (hosRemoteDevice != null) {
                hosRemoteDevice.executeShellCommand("uinput -K -d 2 -u 2", 3);
            }
        });
        btnVolumeDown.addActionListener(e -> {
            if (hosRemoteDevice != null) {
                hosRemoteDevice.executeShellCommand("uinput -K -d 17 -u 17", 3);
            }
        });
        btnVolumeUp.addActionListener(e -> {
            if (hosRemoteDevice != null) {
                hosRemoteDevice.executeShellCommand("uinput -K -d 16 -u 16", 3);
            }
        });
        btnMenu.addActionListener(e -> {
            JPopupMenu popup = menu.getPopupMenu();
            popup.setInvoker(btnMenu);
            popup.show(btnMenu, 0, btnMenu.getHeight() + 2);
        });
        btnPin.addActionListener(e -> setAlwaysOnTop(btnPin.isSelected()));
        btnFullScreen.addActionListener(e -> toggleFullScreen());
        btnToggleRail.addActionListener(e -> {
            boolean show = !controlPanel.isVisible();
            controlPanel.setVisible(show);
            btnToggleRail.putClientProperty("collapsed", !show);
            contentPanel.revalidate();
            contentPanel.repaint();
        });
        contentPanel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0), "toggleFullScreen");
        contentPanel.getActionMap().put("toggleFullScreen", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                toggleFullScreen();
            }
        });
        uiSyncTimer = new javax.swing.Timer(1000, e -> syncTopBarAndFps());
        uiSyncTimer.start();
        // 进入后就自动刷新一次设备
        btnRefreshDevice.doClick();
        // 关闭主窗口前收尾录制，避免 MP4 缺 trailer 损坏
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (uiSyncTimer != null) {
                    uiSyncTimer.stop();
                }
                stopRecording(false, null);
                restoreScreenTimeoutSync();
                restoreBrightnessSync();
                keepScreenOnExecutor.shutdownNow();
            }
        });
    }

    private void applyKeepScreenOnAsync() {
        HosRemoteDevice target = hosRemoteDevice;
        if (target == null || !SettingUtil.keepScreenOn()) {
            return;
        }
        keepScreenOnExecutor.execute(() -> {
            if (target != hosRemoteDevice || !SettingUtil.keepScreenOn()) {
                return;
            }
            try {
                target.executeShellCommand("power-shell wakeup", 5);
                String out = target.executeShellCommand("power-shell timeout -o 86400000", 5);
                Log.info(TAG, "keep screen on: " + out);
                if (target == hosRemoteDevice && SettingUtil.keepScreenOn()) {
                    overriddenDevice = target;
                } else {
                    target.executeShellCommand("power-shell timeout -r", 5);
                }
            } catch (Exception ex) {
                Log.error(TAG, "keep screen on failed", ex);
            }
        });
    }

    private void restoreScreenTimeoutAsync() {
        try {
            keepScreenOnExecutor.execute(this::restoreScreenTimeoutSync);
        } catch (Exception ex) {
            restoreScreenTimeoutSync();
        }
    }

    private void restoreScreenTimeoutSync() {
        HosRemoteDevice target = overriddenDevice;
        overriddenDevice = null;
        if (target == null) {
            return;
        }
        try {
            String out = target.executeShellCommand("power-shell timeout -r", 5);
            Log.info(TAG, "restore screen timeout: " + out);
        } catch (Exception ex) {
            Log.error(TAG, "restore screen timeout failed", ex);
        }
    }

    private void applyDimScreenOnAsync() {
        HosRemoteDevice target = hosRemoteDevice;
        if (target == null || !SettingUtil.dimScreenOn()) {
            return;
        }
        try {
            keepScreenOnExecutor.execute(() -> {
                synchronized (brightnessLock) {
                    if (target != hosRemoteDevice || !SettingUtil.dimScreenOn() || dimmedDevice == target) {
                        return;
                    }
                    try {
                        int curBrightness = getDeviceBrightness(target);
                        if (curBrightness >= 0 && curBrightness <= 1) {
                            Log.info(TAG, "dim screen on skipped: device brightness already minimum");
                            return;
                        }
                        applyMinBrightness(target);
                        dimmedDevice = target;
                        if (target != hosRemoteDevice || !SettingUtil.dimScreenOn()) {
                            restoreBrightnessSync();
                        }
                    } catch (Exception ex) {
                        Log.error(TAG, "dim screen brightness failed", ex);
                        dimmedDevice = null;
                        closeSettingsPage(target);
                    }
                }
            });
        } catch (Exception ex) {
            Log.error(TAG, "submit dim task failed", ex);
        }
    }

    private void restoreDimScreenOnAsync() {
        try {
            keepScreenOnExecutor.execute(this::restoreBrightnessSync);
        } catch (Exception ex) {
            restoreBrightnessSync();
        }
    }

    private void applyMinBrightness(HosRemoteDevice target) throws Exception {
        target.executeShellCommand("power-shell wakeup", 5);
        JsonStructure slider = null;
        JsonStructure autoToggle = null;
        try {
            target.executeShellCommand("aa start -b com.huawei.hmos.settings -a com.huawei.hmos.settings.MainAbility -U display_settings", 5);
            for (int i = 0; i < 10 && slider == null; i++) {
                Thread.sleep(500);
                JsonStructure root = dumpLayoutTree(target);
                if (hasNodeType(root, "Dialog")) {
                    target.executeShellCommand("uinput -K -d 2 -u 2", 3);
                    continue;
                }
                slider = findNodeById(root, "brightness_slider");
                autoToggle = findNodeById(root, "automatic_adjust_toggle");
            }
            if (slider == null) {
                throw new IllegalStateException("brightness_slider not found");
            }
            savedAutoBrightnessOn = autoToggle != null && "true".equals(String.valueOf(autoToggle.getAttributes().get("checked")));
            try {
                savedSliderValue = Double.parseDouble(slider.getText());
            } catch (Exception e) {
                savedSliderValue = 60;
            }
            int[] sb = parseBounds(slider.getBounds());
            if (sb == null) {
                throw new IllegalStateException("invalid brightness slider bounds");
            }
            int y = (sb[1] + sb[3]) / 2;
            target.executeShellCommand("uinput -T -m " + (sb[2] - 10) + " " + y + " " + (sb[0] + 10) + " " + y + " 300", 8);
            Thread.sleep(800);
            Log.info(TAG, "dim screen on applied: currentBrightness=" + getCurrentBrightness(target)
                    + ", savedSliderValue=" + savedSliderValue + ", savedAutoBrightnessOn=" + savedAutoBrightnessOn);
        } finally {
            closeSettingsPage(target);
        }
    }

    private void restoreBrightnessSync() {
        synchronized (brightnessLock) {
            HosRemoteDevice target = dimmedDevice;
            dimmedDevice = null;
            if (target == null) {
                return;
            }
            try {
                JsonStructure slider = null;
                JsonStructure autoToggle = null;
                target.executeShellCommand("aa start -b com.huawei.hmos.settings -a com.huawei.hmos.settings.MainAbility -U display_settings", 5);
                for (int i = 0; i < 10 && slider == null; i++) {
                    Thread.sleep(500);
                    JsonStructure root = dumpLayoutTree(target);
                    if (hasNodeType(root, "Dialog")) {
                        target.executeShellCommand("uinput -K -d 2 -u 2", 3);
                        continue;
                    }
                    slider = findNodeById(root, "brightness_slider");
                    autoToggle = findNodeById(root, "automatic_adjust_toggle");
                }
                if (slider != null && autoToggle != null) {
                    int[] sb = parseBounds(slider.getBounds());
                    int[] tb = parseBounds(autoToggle.getBounds());
                    if (sb != null && tb != null) {
                        boolean currentAutoOn = "true".equals(String.valueOf(autoToggle.getAttributes().get("checked")));
                        int tx = (tb[0] + tb[2]) / 2;
                        int ty = (tb[1] + tb[3]) / 2;
                        if (savedAutoBrightnessOn) {
                            if (currentAutoOn) {
                                target.executeShellCommand("uinput -T -c " + tx + " " + ty, 5);
                                Thread.sleep(500);
                            }
                            target.executeShellCommand("uinput -T -c " + tx + " " + ty, 5);
                            Thread.sleep(1200);
                        } else {
                            if (currentAutoOn) {
                                target.executeShellCommand("uinput -T -c " + tx + " " + ty, 5);
                                Thread.sleep(500);
                            }
                            double val = savedSliderValue > 0 ? savedSliderValue : 60;
                            int x = (int) (sb[0] + (val / 255.0) * (sb[2] - sb[0] - 12)) + 6;
                            int y = (sb[1] + sb[3]) / 2;
                            int curB = getDeviceBrightness(target);
                            int startX = curB > 0
                                    ? (int) (sb[0] + (curB / 255.0) * (sb[2] - sb[0] - 12)) + 6
                                    : sb[0] + 20;
                            target.executeShellCommand("uinput -T -m " + startX + " " + y + " " + x + " " + y + " 300", 8);
                            Thread.sleep(800);
                        }
                        Log.info(TAG, "restore brightness applied: currentBrightness=" + getCurrentBrightness(target));
                    }
                } else {
                    Log.info(TAG, "restore brightness: slider not found, skip");
                }
            } catch (Exception ex) {
                Log.error(TAG, "restore screen brightness failed", ex);
            } finally {
                closeSettingsPage(target);
            }
        }
    }

    private void closeSettingsPage(HosRemoteDevice target) {
        try {
            target.executeShellCommand("aa force-stop com.huawei.hmos.settings", 5);
        } catch (Exception ex) {
            Log.error(TAG, "force-stop settings failed", ex);
        }
        try {
            target.executeShellCommand("rm -f /data/local/tmp/hos_dim_layout.json", 3);
        } catch (Exception ignored) {
        }
    }

    private boolean hasNodeType(JsonStructure node, String type) {
        if (node == null) {
            return false;
        }
        if (type.equals(node.getType())) {
            return true;
        }
        for (JsonStructure child : node.getChildren()) {
            if (hasNodeType(child, type)) {
                return true;
            }
        }
        return false;
    }

    private JsonStructure dumpLayoutTree(HosRemoteDevice target) {
        try {
            target.executeShellCommand("uitest dumpLayout -p /data/local/tmp/hos_dim_layout.json", 10);
            String json = target.executeShellCommand("cat /data/local/tmp/hos_dim_layout.json", 10);
            if (json == null) {
                return null;
            }
            int start = json.indexOf('{');
            int end = json.lastIndexOf('}');
            if (start < 0 || end <= start) {
                return null;
            }
            return new GsonBuilder().excludeFieldsWithoutExposeAnnotation().create()
                    .fromJson(json.substring(start, end + 1), JsonStructure.class);
        } catch (Exception ex) {
            Log.error(TAG, "dump layout failed", ex);
            return null;
        }
    }

    private JsonStructure findNodeById(JsonStructure node, String id) {
        if (node == null) {
            return null;
        }
        if (id.equals(node.getAttributes().get("id"))) {
            return node;
        }
        for (JsonStructure child : node.getChildren()) {
            JsonStructure found = findNodeById(child, id);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private int[] parseBounds(String bounds) {
        if (bounds == null) {
            return null;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("\\[(\\d+),(\\d+)\\]\\[(\\d+),(\\d+)\\]").matcher(bounds);
        if (m.find()) {
            return new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                    Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4))};
        }
        return null;
    }

    private int getDeviceBrightness(HosRemoteDevice target) {
        try {
            String dump = target.executeShellCommand("hidumper -s DisplayPowerManagerService", 5);
            if (dump != null) {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("DeviceBrightness=(\\d+)").matcher(dump);
                if (m.find()) {
                    return Integer.parseInt(m.group(1));
                }
            }
        } catch (Exception ex) {
            Log.error(TAG, "get device brightness failed", ex);
        }
        return -1;
    }

    private String getCurrentBrightness(HosRemoteDevice target) {
        String dump = target.executeShellCommand("hidumper -s DisplayPowerManagerService", 5);
        if (dump != null) {
            for (String line : dump.split("\\n")) {
                if (line.contains("Display Id=")) {
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("Brightness=([0-9.]+)").matcher(line);
                    if (m.find()) {
                        return m.group(1);
                    }
                }
            }
        }
        return "unknown";
    }

    private void startScreenCapture(Device device) {
        stopRegionSelect();
        stopRecording(true, I18n.get("record.reason.switchDevice"));
        // 先按设置同步判定流模式,保证录制按钮门控立即正确(图片流模式始终置灰)
        usingImageStream = !SettingUtil.useVideoStream();
        isFirstTimeShowMouseTip = true;
        canUseCompleteMouse = false;
        btnMouseEvent.setSelected(false);
        HosRemoteConfig config = new HosRemoteConfig(device.getSn());
        config.setIp(device.getIp());
        config.setBitRate(SettingUtil.getCastBitRate());
        config.setFrameRate(SettingUtil.getCastFrameRate());
        config.setScale(SettingUtil.getCastScale());
        config.setIFrameInterval(SettingUtil.getCastIFrameInterval());
        hosRemoteDevice = new HosRemoteDevice(config);
        hosRemoteDevice.stopCaptureScreen();
        isFirstTimeEnterScreenCapture = true;
        multiFunctionLabel.setMouseWheelCallBack(mouseWheelCallBack);
        multiFunctionLabel.setRectangles(Collections.emptyList());
        multiFunctionLabel.setScreenCapturingMode(true);
        multiFunctionLabel.setTipMessage(MultiFunctionLabel.STREAM_INIT_TIP_MESSAGE);
        Executors.newSingleThreadExecutor().submit(() -> {
            if (SettingUtil.useVideoStream()) {
                usingImageStream = false;
                lblTip.setVisible(false);
                hosRemoteDevice.startCaptureScreen(newSoScreenCallBack);
            } else {
                startScreenCaptureByImageMode();
            }
        });
        updateRecordButton();
    }


    private void initH265Decoder() {
        Log.info(TAG, "start init decoder");
        int codec_id = AV_CODEC_ID_H264;
        AVCodec codec = avcodec_find_decoder(codec_id);
        if (codec == null) {
            Log.info(TAG, "codec not found");
        }
        codecCtx = avcodec_alloc_context3(codec);
        if (codecCtx == null) {
            Log.info(TAG, "could not allow codec context");
        }
        codecParserContext = av_parser_init(codec_id);
        avcodec_open2(codecCtx, codec, (PointerPointer<Pointer>) null);
        frame = av_frame_alloc();
        frameRGB = av_frame_alloc();
        packet = av_packet_alloc();
        av_new_packet(packet, 3000);
        Log.info(TAG, "finish init decoder");
    }


    private void decodeH264(byte[] h264) {
        ByteBuffer data = ByteBuffer.allocate(h264.length);
        data.put(h264);
        int curSize = h264.length;
        IntPointer pktSize = new IntPointer(packet.size());
        BytePointer tempBp = new BytePointer();
        while (curSize > 0) {
            data.flip();
            BytePointer dataPointer = new BytePointer(data);
            int len = av_parser_parse2(codecParserContext, codecCtx, tempBp, pktSize, dataPointer, curSize, AV_NOPTS_VALUE, AV_NOPTS_VALUE, AV_NOPTS_VALUE);
            packet = packet.size(pktSize.get());
            data.position(len);
            data = data.compact();
            curSize -= len;
            if (pktSize.get() == 0) {
                continue;
            }
            packet = packet.data(tempBp);
            avcodec_send_packet(codecCtx, packet);

            if (screenRecorder.isRecording()) {
                byte[] nal = new byte[pktSize.get()];
                tempBp.get(nal);
                screenRecorder.feed(nal, codecCtx.width(), codecCtx.height());
                Throwable err = screenRecorder.takeError();
                if (err != null) {
                    SwingUtilities.invokeLater(() -> stopRecording(true, err.getMessage()));
                }
            }

            if (avcodec_receive_frame(codecCtx, frame) == 0) {
                if (frameRGB.width() != codecCtx.width() || frameRGB.height() != codecCtx.height()) {
                    hadScreenSizeChange = true;
                }
                if (!hadBuffer || hadScreenSizeChange) {
                    av_freep(frameRGB.data());
                    frameRGB.format(AV_PIX_FMT_BGR24);
                    frameRGB.width(codecCtx.width());
                    frameRGB.height(codecCtx.height());
                    av_image_alloc(frameRGB.data(), frameRGB.linesize(), frameRGB.width(), frameRGB.height(), frameRGB.format(), 1);
                    hadBuffer = true;
                }
                setSwf();
                sws_scale(swsContext, frame.data(), frame.linesize(), 0, frame.height(), frameRGB.data(), frameRGB.linesize());
                try {
                    setImg();
                    DataBufferByte buffer = (DataBufferByte) img.getRaster().getDataBuffer();
                    frameRGB.data(0).get(buffer.getData());
                    imageQueue.offer(img);
                    frameCounter++;
                    if (hadScreenSizeChange || isFirstTimeEnterScreenCapture) {
                        changeFrameByImgSize(img.getWidth(), img.getHeight());
                        isFirstTimeEnterScreenCapture = false;
                        // 将当前窗口重新居中显示
                        try {
                            Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
                            int x = (screenSize.width - getWidth()) / 2;
                            int y = (screenSize.height - getHeight()) / 2;
                            setLocation(x, y);
                        } catch (Exception ex) {
                            Log.info(TAG, "change location failed: " + ex);
                        }
                    }
                    if (multiFunctionLabel.isScreenCapturingMode()) {
                        multiFunctionLabel.setImage(img);
                    }
                } catch (Exception ex) {
                    Log.info(TAG, "change location fail:" + ex);
                }
                hadScreenSizeChange = false;
            }

        }
    }

    private void changeFrameByImgSize(int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }
        double aspectRatio = (double) width / height;
        Rectangle maxBounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int maxVideoH = (int) ((maxBounds.height - 110) * 0.85);
        int videoH = Math.max(380, Math.min(700, maxVideoH));
        int videoW = (int) Math.round(videoH * aspectRatio);
        int maxVideoW = (int) (maxBounds.width * 0.6);
        if (videoW > maxVideoW) {
            videoW = maxVideoW;
            videoH = (int) Math.round(videoW / aspectRatio);
        }
        resizeWindowToVideo(videoW, videoH);
    }

    private int getWindowChromeHeight() {
        Insets ins = getInsets();
        int topBarH = topBar != null && topBar.getHeight() > 0 ? topBar.getHeight() : 38;
        int tipH = lblTip != null && lblTip.isVisible() ? lblTip.getPreferredSize().height : 0;
        int insetsV = ins.top > 0 ? ins.top + ins.bottom : 28;
        return topBarH + tipH + insetsV;
    }

    private void resizeWindowToVideo(int videoW, int videoH) {
        if (videoW <= 0 || videoH <= 0) {
            return;
        }
        if (isFullScreen()) {
            fullScreenDevice.setFullScreenWindow(null);
            fullScreenDevice = null;
        }
        if (isFrameMaximized()) {
            setExtendedState(Frame.NORMAL);
        }
        Insets ins = getInsets();
        int railW = controlPanel.isVisible() ? controlPanel.getPreferredSize().width : 0;
        int rightW = rightBarPanel.isVisible() ? RIGHT_BAR_SIZE + 4 : 0;
        int extraW = ins.left + ins.right + railW + rightW + splitPanel.getDividerSize();
        setSize(videoW + extraW, videoH + getWindowChromeHeight());
        revalidate();
        if (rightW > 0) {
            splitPanel.setDividerLocation(Math.max(100, splitPanel.getWidth() - RIGHT_BAR_SIZE - splitPanel.getDividerSize()));
        }
    }

    private void fitWindowToVideo() {
        BufferedImage current = multiFunctionLabel.getImage();
        if (current == null) {
            changeFrameByImgSize(1320, 2232);
            return;
        }
        double aspectRatio = (double) current.getWidth() / current.getHeight();
        Rectangle maxBounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int videoH = Math.min(700, maxBounds.height - 140);
        int videoW = (int) Math.round(videoH * aspectRatio);
        resizeWindowToVideo(videoW, videoH);
    }

    private boolean isFullScreen() {
        return fullScreenDevice != null && fullScreenDevice.getFullScreenWindow() == this;
    }

    private void toggleFullScreen() {
        try {
            GraphicsDevice gd = getGraphicsConfiguration() != null ? getGraphicsConfiguration().getDevice()
                    : GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
            if (isFullScreen()) {
                gd.setFullScreenWindow(null);
                fullScreenDevice = null;
            } else {
                if (isFrameMaximized()) {
                    setExtendedState(Frame.NORMAL);
                }
                fullScreenDevice = gd;
                gd.setFullScreenWindow(this);
                if (gd.getFullScreenWindow() != this) {
                    fullScreenDevice = null;
                    setExtendedState(Frame.MAXIMIZED_BOTH);
                }
            }
        } catch (Exception ex) {
            fullScreenDevice = null;
            setExtendedState(isFrameMaximized() ? Frame.NORMAL : Frame.MAXIMIZED_BOTH);
        }
    }

    private void syncTopBarAndFps() {
        long now = frameCounter;
        int fps = (int) (now - lastFpsFrameCount);
        lastFpsFrameCount = now;
        String fpsText = String.valueOf(Math.max(0, fps));
        if (!fpsText.equals(fpsBadge.getText())) {
            fpsBadge.setText(fpsText);
        }
        boolean connected = hosRemoteDevice != null;
        CardLayout cardLayout = (CardLayout) topLeftStack.getLayout();
        cardLayout.show(topLeftStack, connected ? "casting" : "idle");
        if (connected) {
            String label = null;
            Device sel = (Device) cmbSn.getSelectedItem();
            if (sel != null && sel.getSn().equals(hosRemoteDevice.getSn())) {
                label = sel.toString();
            }
            if (label == null) {
                label = hosRemoteDevice.getSn();
            }
            if (!label.equals(lblHeaderDevice.getText())) {
                lblHeaderDevice.setText(label);
            }
        }
        btnToggleRail.putClientProperty("collapsed", !controlPanel.isVisible());
    }

    private void setKeepScreenOnEnabled(boolean selected) {
        menuItemKeepScreenOn.setSelected(selected);
        btnKeepAwakeRail.setSelected(selected);
        SettingUtil.setKeepScreenOn(selected);
        if (selected) {
            applyKeepScreenOnAsync();
        } else {
            restoreScreenTimeoutAsync();
        }
    }

    private void setDimScreenOnEnabled(boolean selected) {
        menuItemDimScreenOn.setSelected(selected);
        btnDimRail.setSelected(selected);
        SettingUtil.setDimScreenOn(selected);
        if (selected) {
            applyDimScreenOnAsync();
        } else {
            restoreDimScreenOnAsync();
        }
    }

    private void setSwf() {
        if (hadSetSwsContext && !hadScreenSizeChange) {
            return;
        }
        if (hadScreenSizeChange) {
            sws_freeContext(swsContext);
        }
        swsContext = sws_getCachedContext(null, codecCtx.width(), codecCtx.height(), codecCtx.pix_fmt(), frameRGB.width(), frameRGB.height(), frameRGB.format(), SWS_FAST_BILINEAR, null, null, (DoublePointer) null);
        hadSetSwsContext = true;
    }


    private void setImg() {
        if (img == null || hadScreenSizeChange) {
            String screenSize = String.format("%s;%s", frameRGB.width(), frameRGB.height());
            if (!imgMap.containsKey(screenSize)) {
                imgMap.put(screenSize, new BufferedImage(frameRGB.width(), frameRGB.height(), BufferedImage.TYPE_3BYTE_BGR));
            }
            img = imgMap.get(screenSize);
        }
    }

    private void createUIComponents() {
        menuBar = new JMenuBar();
        multiFunctionLabel = new MultiFunctionLabel();
        structureTreeRoot = new DefaultMutableTreeNode("root");
        structureTree = new JTree(structureTreeRoot);
        structureTree.setRootVisible(false);
    }

    private ActualTimeControlCallBack actualTimeControlCallBack = new ActualTimeControlCallBack() {
        private static final String BACK_KEY = "uinput -K -d 2 -u 2";
        private boolean pointerDown;

        @Override
        public void onMouseDown(MouseEvent mouseEvent, MultiFunctionLabel label) {
            Point actualClickPoint = getActualClickPoint(mouseEvent.getPoint(), true);
            if (actualClickPoint == null) {
                return;
            }
            lastPressPoint = actualClickPoint;
            String mouseButton = getMouseButton(mouseEvent);
            if (HosRemoteDevice.MOUSE_RIGHT.equals(mouseButton)) {
                return;
            }
            if (hosRemoteDevice == null) {
                return;
            }
            pointerDown = true;
            if (!injectMouseEvent) {
                hosRemoteDevice.onTouchDown(actualClickPoint.x, actualClickPoint.y);
                return;
            }
            if (canUseCompleteMouse) {
                hosRemoteDevice.onMouseDown(mouseButton, actualClickPoint.x, actualClickPoint.y);
            }
        }

        @Override
        public void onMouseUp(MouseEvent mouseEvent, MultiFunctionLabel label) {
            Point actualClickPoint = getActualClickPoint(mouseEvent.getPoint(), true);
            if (actualClickPoint == null) {
                return;
            }
            if (hosRemoteDevice == null) {
                return;
            }
            String mouseButton = getMouseButton(mouseEvent);
            boolean wasDown = pointerDown;
            pointerDown = false;
            if (HosRemoteDevice.MOUSE_RIGHT.equals(mouseButton)) {
                hosRemoteDevice.executeShellCommand(BACK_KEY, 3);
                return;
            }
            if (!injectMouseEvent) {
                if (wasDown) {
                    hosRemoteDevice.onTouchUp(actualClickPoint.x, actualClickPoint.y);
                }
                return;
            }
            if (canUseCompleteMouse) {
                hosRemoteDevice.onMouseUp(mouseButton, actualClickPoint.x, actualClickPoint.y);
            } else if (wasDown && HosRemoteDevice.MOUSE_LEFT.equals(mouseButton)) {
                hosRemoteDevice.executeShellCommand(String.format("uinput -M -m %s %s -c 0", actualClickPoint.x, actualClickPoint.y), 5);
            }
        }

        @Override
        public void onMouseMove(MouseEvent mouseEvent, MultiFunctionLabel label, boolean dragging) {
            Point actualClickPoint = getActualClickPoint(mouseEvent.getPoint(), true);
            if (actualClickPoint == null) {
                return;
            }
            if (hosRemoteDevice == null) {
                return;
            }
            if (!injectMouseEvent) {
                if (pointerDown) {
                    hosRemoteDevice.onTouchMove(actualClickPoint.x, actualClickPoint.y);
                }
                return;
            }
            if (!canUseCompleteMouse || !dragging) {
                return;
            }
            int mods = mouseEvent.getModifiersEx();
            if ((mods & InputEvent.BUTTON1_DOWN_MASK) != 0) {
                hosRemoteDevice.onMouseMove(HosRemoteDevice.MOUSE_LEFT, actualClickPoint.x, actualClickPoint.y);
            } else if ((mods & InputEvent.BUTTON2_DOWN_MASK) != 0) {
                hosRemoteDevice.onMouseMove(HosRemoteDevice.MOUSE_MIDDLE, actualClickPoint.x, actualClickPoint.y);
            }
        }
    };

    private Point getActualClickPoint(Point point, boolean allowOverStep) {
        if (multiFunctionLabel.getImage() == null) {
            return null;
        }
        int iconWidth = multiFunctionLabel.getCurrentSize().width;
        int iconHeight = multiFunctionLabel.getCurrentSize().height;
        int offsetX = (multiFunctionLabel.getWidth() - iconWidth) / 2;
        int offsetY = (multiFunctionLabel.getHeight() - iconHeight) / 2;
        if (point.x < offsetX || point.x > offsetX + iconWidth || point.y < offsetY || point.y > offsetY + iconHeight) {
            if (!allowOverStep) {
                return null;
            }
            if (point.x < offsetX) {
                point.x = offsetX + 2;
                point.y = offsetY + iconHeight / 2;
            } else if (point.x > offsetX + iconWidth) {
                point.x = offsetX + iconWidth / 2;
                point.y = offsetY + iconHeight / 2;
            } else if (point.y < offsetY) {
                point.x = offsetX + iconWidth / 2;
                point.y = offsetY + 2;
            } else {
                point.x = offsetX + iconWidth / 2;
                point.y = offsetY + iconHeight - 2;
            }
        }
        double widthScaleRate = 1.0 * iconWidth / multiFunctionLabel.getImage().getWidth();
        double heightScaleRate = 1.0 * iconHeight / multiFunctionLabel.getImage().getHeight();
        int actualClickX = (int) ((point.x - offsetX) / widthScaleRate / 1f);
        int actualClickY = (int) ((point.y - offsetY) / heightScaleRate / 1f);
        return new Point(actualClickX, actualClickY);
    }

    private final ActionListener btnScreenCaptureListener = e -> {
        if (btnEnterScreenCapture.getText().equals(I18n.get("btn.stopCapture"))) {
            stopRegionSelect();
            stopRecording(true, null);
            if (hosRemoteDevice != null) {
                lblTip.setVisible(false);
                hosRemoteDevice.stopCaptureScreen();
            }
            multiFunctionLabel.setScreenCapturingMode(false);
            multiFunctionLabel.setImage(null);
            multiFunctionLabel.setTipMessage(MultiFunctionLabel.DEFAULT_TIP_MESSAGE);
            multiFunctionLabel.setRectangles(Collections.emptyList());
            btnEnterScreenCapture.setText(I18n.get("btn.enterCapture"));
            rightBarPanel.setVisible(false);
            controlPanel.setVisible(false);
            restoreScreenTimeoutAsync();
            restoreDimScreenOnAsync();
            hosRemoteDevice = null;
            updateRecordButton();
            return;
        }
        Device device = (Device) cmbSn.getSelectedItem();
        if (device == null || !device.isOnline()) {
            MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.deviceNotExist"));
            return;
        }
        setTitle("HOScrcpy-" + device);
        btnEnterScreenCapture.setText(I18n.get("btn.stopCapture"));
        // 如果之前已经投屏过,则进行恢复
        if (hosRemoteDevice != null && hosRemoteDevice.getSn().equals(device.getSn())) {
            multiFunctionLabel.setScreenCapturingMode(true);
            multiFunctionLabel.setRectangles(Collections.emptyList());
            if (img != null) {
                changeFrameByImgSize(img.getWidth(), img.getHeight());
            }
        } else {
            if (hosRemoteDevice != null) {
                hosRemoteDevice.stopCaptureScreen();
            }
            startScreenCapture(device);
        }
        rightBarPanel.setVisible(false);
        controlPanel.setVisible(true);
        btnSeeWidget.setSelected(false);
    };

    private final ActionListener btnRefreshDeviceListener = e -> {
        btnRefreshDevice.setEnabled(false);
        cmbSn.removeAllItems();
        CompletableFuture.runAsync(() -> {
            try {
                List<Device> devices = HdcUtil.getLocalDevices();
                devices.addAll(HdcUtil.getRemoteDevice());
                SwingUtilities.invokeLater(() -> {
                    for (Device device : devices) {
                        cmbSn.addItem(device);
                    }
                    if (!devices.isEmpty()) {
                        cmbSn.setSelectedItem(devices.get(0));
                    }
                });
            } finally {
                SwingUtilities.invokeLater(() -> {
                    btnRefreshDevice.setEnabled(true);
                });
            }
        });
    };

    private final ActionListener btnSeeWidgetListener = e -> {
        if (btnSeeWidget.isSelected()) {
            Device device = (Device) cmbSn.getSelectedItem();
            if (device == null || !device.isOnline()) {
                btnSeeWidget.setSelected(false);
                MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.deviceNotExist"));
                return;
            }
            if (!device.isOnline()) {
                MessageUtil.showInfoMessage(MainForm.this, I18n.format("msg.deviceDisconnected", device.toString()));
                return;
            }
            btnEnterScreenCapture.setText(I18n.get("btn.enterCapture"));
            btnSeeWidget.setEnabled(false);
            btnRefreshLayout.setEnabled(false);
            btnEnterScreenCapture.setEnabled(false);

            if (!hadInitScreenCapture()) {
                try {
                    CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                        dumpLayoutByCmd(device);
                    });
                    future.get(8, TimeUnit.SECONDS);
                } catch (Exception ex) {
                    MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.layoutFailed"));
                    return;
                } finally {
                    btnSeeWidget.setEnabled(true);
                    btnEnterScreenCapture.setEnabled(true);
                    btnRefreshLayout.setEnabled(true);
                }

            } else if (!dumpLayoutByStream()) {
                btnEnterScreenCapture.setEnabled(true);
                btnRefreshLayout.setEnabled(false);
                btnSeeWidget.setEnabled(true);
                btnSeeWidget.setSelected(false);
                MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.layoutFailedRetry"));
                return;
            }
            // 切换面板
            CardLayout layout = (CardLayout) rightBarPanel.getLayout();
            layout.show(rightBarPanel, "Card2");
            controlPanel.setVisible(true);
            btnRefreshLayout.setEnabled(true);
            btnEnterScreenCapture.setEnabled(true);
            multiFunctionLabel.setScreenCapturingMode(false);
            btnSeeWidget.setEnabled(true);
            showRightBarPanel();
        } else {
            // 如果没开启过投屏就不显示
            if (!hadInitScreenCapture()) {
                multiFunctionLabel.setScreenCapturingMode(false);
                multiFunctionLabel.setImage(null);
                controlPanel.setVisible(false);
                rightBarPanel.setVisible(false);
                // 将当前宽度减小一半
                setSize(getWidth() / 2, getHeight());
                return;
            }
            controlPanel.setVisible(true);
            btnRefreshLayout.setEnabled(false);
            btnSeeWidget.setEnabled(true);
            multiFunctionLabel.setScreenCapturingMode(true);
            multiFunctionLabel.setRectangles(Collections.emptyList());
            isFirstTimeEnterScreenCapture = true;
            rightBarPanel.setVisible(false);
            btnEnterScreenCapture.setText(I18n.get("btn.stopCapture"));
            // 将左半边进行收窄贴边
            if (multiFunctionLabel.getImage() != null) {
                int height = multiFunctionLabel.getImage().getHeight();
                int width = multiFunctionLabel.getImage().getWidth();
                double aspectRatio = (double) width / height;
                int videoH = Math.max(200, getHeight() - getWindowChromeHeight());
                resizeWindowToVideo((int) Math.round(videoH * aspectRatio), videoH);
            }
            if (!hosRemoteDevice.isOnline()) {
                MessageUtil.showInfoMessage(MainForm.this, I18n.format("msg.deviceDisconnected", hosRemoteDevice.getSn()));
            }
        }
    };


    private final ActionListener btnRefreshLayoutListener = e -> {
        Device device = (Device) cmbSn.getSelectedItem();
        if (device == null || !device.isOnline()) {
            btnSeeWidget.setSelected(false);
            MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.deviceNotExist"));
            return;
        }
        if (!device.isOnline()) {
            MessageUtil.showInfoMessage(MainForm.this, I18n.format("msg.deviceDisconnected", device.toString()));
            return;
        }
        btnEnterScreenCapture.setText(I18n.get("btn.enterCapture"));
        btnSeeWidget.setSelected(true);
        // 如果之前没有进行过初始化
        if (!hadInitScreenCapture()) {
            try {
                CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                    dumpLayoutByCmd(device);
                });
                future.get(8, TimeUnit.SECONDS);
            } catch (Exception ex) {
                MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.layoutFailed"));
                return;
            } finally {
                btnSeeWidget.setEnabled(true);
                btnEnterScreenCapture.setEnabled(true);
                btnRefreshLayout.setEnabled(true);
            }

        } else if (!dumpLayoutByStream()) {
            btnEnterScreenCapture.setEnabled(true);
            btnRefreshLayout.setEnabled(false);
            btnSeeWidget.setEnabled(true);
            btnSeeWidget.setSelected(false);
            MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.layoutFailedRetry"));
            return;
        }


        // 切换面板
        CardLayout layout = (CardLayout) rightBarPanel.getLayout();
        layout.show(rightBarPanel, "Card2");
        controlPanel.setVisible(true);
        btnRefreshLayout.setEnabled(true);
        btnEnterScreenCapture.setEnabled(true);
        multiFunctionLabel.setScreenCapturingMode(false);
        btnSeeWidget.setEnabled(true);
        showRightBarPanel();

    };


    private ActionListener btnExpandAllListener = new ActionListener() {
        @Override
        public void actionPerformed(ActionEvent e) {
            if (btnExpandAll.getText().equals(I18n.get("btn.expandAll"))) {
                btnExpandAll.setText(I18n.get("btn.collapseAll"));
                TreeUtil.expandTree(structureTree, new TreePath(structureTreeRoot));
            } else {
                btnExpandAll.setText(I18n.get("btn.expandAll"));
                TreeUtil.collapseTree(structureTree);
            }
            structureTree.updateUI();
        }
    };

    /**
     * 展示右侧面板
     */
    private void showRightBarPanel() {
        if (rightBarPanel.isVisible()) {
            return;
        }
        rightBarPanel.setVisible(true);
        if (isFrameMaximized()) {
            splitPanel.setDividerLocation(0.7);
        } else {
            Dimension frameSize = getSize();
            setSize(frameSize.width + RIGHT_BAR_SIZE, frameSize.height);
            repaint();
            revalidate();
            splitPanel.setEnabled(false);
            splitPanel.setDividerLocation(splitPanel.getWidth() - RIGHT_BAR_SIZE);
            splitPanel.setEnabled(true);
            layoutSplitPanel.setDividerLocation((int) ((RIGHT_BAR_SIZE - layoutSplitPanel.getDividerSize()) * 0.5));
        }

    }

    /**
     * 判断当前窗口是否已经处于最大化状态
     *
     * @return 是否已经处于最大化状态
     */
    private boolean isFrameMaximized() {
        int state = getExtendedState();
        return (state & Frame.MAXIMIZED_BOTH) == Frame.MAXIMIZED_BOTH;
    }

    private boolean hadInitScreenCapture() {
        Device device = (Device) cmbSn.getSelectedItem();
        return hosRemoteDevice != null && device != null && hosRemoteDevice.getSn().equals(device.getSn());
    }


    private void setAttributeContent(Object data) {
        JsonStructure jsonStructure = data == null ? null : (JsonStructure) data;
        Point position = null;
        if (jsonStructure != null && jsonStructure.getPosition() == null) {
            String bounds = jsonStructure.getBounds();
            if (StringUtils.isNotBlank(bounds)) {
                Rectangle rectangle = TreeUtil.convertBoundsToRectangle(bounds);
                int avgX = rectangle.x + (rectangle.width / 2);
                int avgY = rectangle.y + (rectangle.height / 2);
                position = new Point(avgX, avgY);
            }
        } else if (jsonStructure != null && jsonStructure.getPosition() != null) {
            position = jsonStructure.getPosition();
        }

        if (jsonStructure != null) {
            jsonStructure.getAttributes().put("centerPosition", jsonStructure.getCenterPosition());
            jsonStructure.getAttributes().put("xpath", jsonStructure.getTreeNodePath());
            jsonStructure.getAttributes().put("range", jsonStructure.getBounds());
            jsonStructure.getAttributes().put("refRange", jsonStructure.getScale());
            jsonStructure.getAttributes().put("position", String.format("[%s,%s]", position == null ? "" : position.x, position == null ? "" : position.y));
        }
        int i = 0;
        java.util.List<String> allNames = new java.util.ArrayList<>();
        for (Map.Entry<String, String> entry : FIX_ATTRIBUTE_MAP.entrySet()) {
            allNames.add(I18n.get(entry.getValue()));
        }
        if (jsonStructure != null) {
            for (Map.Entry<String, Object> entry : jsonStructure.getAttributes().entrySet()) {
                if (!FIX_ATTRIBUTE_MAP.containsKey(entry.getKey())) {
                    allNames.add(entry.getKey());
                }
            }
        }
        attributeLabelWidth = 105;
        JLabel probe = new JLabel();
        FontMetrics labelFm = probe.getFontMetrics(probe.getFont());
        for (String n : allNames) {
            attributeLabelWidth = Math.max(attributeLabelWidth, labelFm.stringWidth(n) + 14);
        }
        attributePanel.removeAll();
        for (Map.Entry<String, String> entry : FIX_ATTRIBUTE_MAP.entrySet()) {
            addChildrenWidgetPanel(I18n.get(entry.getValue()), jsonStructure == null ? "" : (String) jsonStructure.getAttributes().get(entry.getKey()), i);
            i += 2;
        }

        if (jsonStructure != null) {
            for (Map.Entry<String, Object> entry : jsonStructure.getAttributes().entrySet()) {
                if (FIX_ATTRIBUTE_MAP.containsKey(entry.getKey())) {
                    continue;
                }
                if (entry.getValue() instanceof String) {
                    addChildrenWidgetPanel(entry.getKey(), (String) entry.getValue(), i);
                } else {
                    addChildrenWidgetPanel(entry.getKey(), "", i);
                }
                i += 2;
            }
        }
        attributePanel.updateUI();
    }


    private void dumpLayoutByCmd(Device device) {
        String layout = device.getLayout(null);
        if (layout == null) {
            throw new RuntimeException("get layout failed");
        }
        BufferedImage screenshot = device.getScreenshot(null);
        if (screenshot == null) {
            throw new RuntimeException("get screenshout failed");
        }
        layoutJson = layout;
        JsonStructure jsonStructure = new GsonBuilder().excludeFieldsWithoutExposeAnnotation().create().fromJson(layout, JsonStructure.class);
        multiFunctionLabel.setImage(screenshot);
        multiFunctionLabel.setTipMessage("");
        multiFunctionLabel.setRectangles(Collections.emptyList());
        if (StringUtils.isBlank((String) jsonStructure.getAttributes().getOrDefault("type", ""))) {
            jsonStructure.getAttributes().put("type", "Root");
        }
        structureTreeRoot.setUserObject(jsonStructure);
        structureTreeRoot.add(TreeUtil.convertJsonStructureToJTreeNode(jsonStructure));
        DefaultTreeModel mode = (DefaultTreeModel) structureTree.getModel();
        mode.nodeChanged(structureTreeRoot);
        structureTree.setRootVisible(true);
        structureTree.expandRow(0);
        structureTree.setRootVisible(false);
        structureTree.updateUI();
    }


    MouseAdapter structureTreeMouseListener = new MouseAdapter() {
        @Override
        public void mouseClicked(MouseEvent e) {
            DefaultMutableTreeNode treeNode = (DefaultMutableTreeNode) structureTree.getLastSelectedPathComponent();
            if (treeNode == null) {
                setAttributeContent(null);
                return;
            }
            Object object = treeNode.getUserObject();
            if (object instanceof JsonStructure) {
                JsonStructure jsonStructure = (JsonStructure) treeNode.getUserObject();
                jsonStructure.setTreeNodePath(TreeUtil.getTreeNodePath(treeNode));
                setAttributeContent(jsonStructure);
                multiFunctionLabel.setRectangles(Collections.singletonList(jsonStructure.getRectangle()));
            } else {
                setAttributeContent(null);
            }
        }
    };


    private void addChildrenWidgetPanel(String name, String value, int index) {
        GridBagConstraints gridBagConstraints = new GridBagConstraints();
        GridBagConstraints innerGridBagConstraints = new GridBagConstraints();
        innerGridBagConstraints.anchor = GridBagConstraints.WEST;
        innerGridBagConstraints.fill = GridBagConstraints.BOTH;
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = (index);
        gridBagConstraints.weightx = 0.2;
        gridBagConstraints.weighty = 1;
        gridBagConstraints.fill = GridBagConstraints.BOTH;
        GridBagLayout layout = new GridBagLayout();
        JPanel jPanel = new JPanel(layout);
        JLabel attributeName = new JLabel(name);
        attributeName.setPreferredSize(new Dimension(attributeLabelWidth, 17));
        attributeName.setToolTipText(name);
        JTextField attributeValue = new JTextField();
        attributeValue.setEditable(false);
        attributeValue.setText(value);
        attributeValue.setHorizontalAlignment(JTextField.LEFT);
        attributeValue.setToolTipText(value);
        attributeValue.setPreferredSize(new Dimension(120, 28));
        innerGridBagConstraints.weightx = 0.2;
        innerGridBagConstraints.weighty = 1;
        innerGridBagConstraints.gridx = 0;
        innerGridBagConstraints.gridy = 0;
        jPanel.add(attributeName, innerGridBagConstraints);
        innerGridBagConstraints.weightx = 0.8;
        innerGridBagConstraints.weighty = 1;
        innerGridBagConstraints.gridx = 1;
        innerGridBagConstraints.gridy = 0;
        jPanel.add(attributeValue, innerGridBagConstraints);
        jPanel.setBorder(BorderFactory.createEtchedBorder());
        jPanel.setPreferredSize(new Dimension(attributeLabelWidth + 130, 40));
        gridBagConstraints.weightx = 1;
        jPanel.setBorder(BorderFactory.createEmptyBorder());
        attributePanel.add(jPanel, gridBagConstraints);
        gridBagConstraints.gridy = (index + 1);
        attributePanel.add(new JSeparator(), gridBagConstraints);
    }


    private void updateWidgetInfoByClickPoint(Point point) {
        Point actualClickPoint = getActualClickPoint(point, false);
        if (actualClickPoint == null) {
            return;
        }
        if (multiFunctionLabel.getImage() == null || structureTreeRoot == null) {
            return;
        }
        DefaultMutableTreeNode treeNode = TreeUtil.findMinRangeTreeNode(structureTreeRoot, actualClickPoint);
        if (treeNode == null || treeNode.getUserObject() == null) {
            return;
        }
        int imageWidth = multiFunctionLabel.getImage().getWidth();
        int imageHeight = multiFunctionLabel.getImage().getHeight();
        JsonStructure jsonStructure = (JsonStructure) treeNode.getUserObject();
        jsonStructure.setPosition(new Point(actualClickPoint.x, actualClickPoint.y));
        jsonStructure.setScale(String.format("%.2f, %.2f", 1.0f * actualClickPoint.x / imageWidth, 1.0f * actualClickPoint.y / imageHeight));
        jsonStructure.setTreeNodePath(TreeUtil.getTreeNodePath(treeNode));
        setAttributeContent(jsonStructure);
        multiFunctionLabel.setRectangles(Collections.singletonList(jsonStructure.getRectangle()));
        structureTree.setSelectionPath(new TreePath(treeNode.getPath()));
        structureTree.expandPath(new TreePath(treeNode.getPath()));
        structureTree.scrollPathToVisible(new TreePath(treeNode.getPath()));
    }

    private boolean dumpLayoutByStream() {
        if (!hosRemoteDevice.isOnline()) {
            MessageUtil.showInfoMessage(MainForm.this, I18n.format("msg.deviceDisconnected", hosRemoteDevice.getSn()));
            return false;
        }
        try {
            structureTreeRoot.removeAllChildren();
            structureTreeRoot.setUserObject(null);
            structureTree.updateUI();
            setAttributeContent(null);
            contentPanel.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            SwingWorker<JsonStructure, Void> swingWorker = new SwingWorker<JsonStructure, Void>() {
                @Override
                protected JsonStructure doInBackground() throws Exception {
                    if (imageQueue.isEmpty()) {
                        Device device = (Device) cmbSn.getSelectedItem();
                        BufferedImage screenshot = device.getScreenshot(null);
                        if (screenshot == null) {
                            throw new IOException("could not get screenshot");
                        }
                        multiFunctionLabel.setImage(screenshot);
                    } else {
                        int type = imageQueue.getLast().getType();
                        BufferedImage origImage = imageQueue.getLast();
                        BufferedImage newImage = new BufferedImage(origImage.getWidth(), origImage.getHeight(), type);
                        Graphics2D graphics = newImage.createGraphics();
                        graphics.drawImage(origImage, 0, 0, null);
                        graphics.dispose();
                        multiFunctionLabel.setImage(newImage);
                    }
                    String layout = hosRemoteDevice.getLayout();
                    layoutJson = layout;
                    return new GsonBuilder().excludeFieldsWithoutExposeAnnotation().create().fromJson(layout, JsonStructure.class);
                }

                @Override
                protected void done() {
                    try {
                        JsonStructure jsonStructure = get();
                        if (jsonStructure == null) {
                            MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.pageLayoutFailed"));
                            return;
                        }
                        multiFunctionLabel.setRectangles(Collections.emptyList());
                        if (StringUtils.isBlank((String) jsonStructure.getAttributes().getOrDefault("type", ""))) {
                            jsonStructure.getAttributes().put("type", "Root");
                        }
                        structureTreeRoot.setUserObject(jsonStructure);
                        structureTreeRoot.add(TreeUtil.convertJsonStructureToJTreeNode(jsonStructure));
                        DefaultTreeModel mode = (DefaultTreeModel) structureTree.getModel();
                        mode.nodeChanged(structureTreeRoot);
                        structureTree.setRootVisible(true);
                        structureTree.expandRow(0);
                        structureTree.setRootVisible(false);
                        structureTree.updateUI();

                    } catch (Exception ex) {
                        Log.error(TAG, "can not dump layout", ex);
                        MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.layoutFileFailedRetry"));
                    } finally {
                        contentPanel.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                    }
                }
            };
            swingWorker.execute();

            return true;
        } catch (Exception ex) {
            Log.error(TAG, "can not dump layout2", ex);
            return false;
        }
    }

    private void treeSearchAction() {
        lastTreeSearchConent = txtTreeSearch.getText().trim();
        treeSearchResult.clear();
        if (StringUtils.isBlank(lastTreeSearchConent)) {
            return;
        }
        TreeUtil.findTreeNodeByCondition(treeSearchResult, structureTreeRoot, lastTreeSearchConent, cmbFuzzyMatch.isSelected());
        if (treeSearchResult.isEmpty()) {
            lblCount.setText("0/0");
            MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.noNode"));
            return;
        }
        Object userObject = treeSearchResult.get(0).getUserObject();
        // 同步控件详情显示
        setAttributeContent(userObject);
        JsonStructure jsonStructure = (JsonStructure) userObject;
        multiFunctionLabel.setRectangles(Collections.singletonList(TreeUtil.convertBoundsToRectangle(jsonStructure.getBounds())));
        lblCount.setText(String.format("1/%s", treeSearchResult.size()));
        structureTree.setSelectionPath(new TreePath(treeSearchResult.get(0)));
        structureTree.expandPath(new TreePath(treeSearchResult.get(0).getPath()));
        structureTree.scrollPathToVisible(new TreePath(treeSearchResult.get(0).getPath()));
    }


    private final ActionListener btnPreviousListener = e -> {
        treeSearchAction();
        if (treeSearchResult.isEmpty()) {
            return;
        }
        currentSelectedTreeSearchIndex = currentSelectedTreeSearchIndex - 1 < 0 ? treeSearchResult.size() - 1 : currentSelectedTreeSearchIndex - 1;
        Object userObject = treeSearchResult.get(currentSelectedTreeSearchIndex).getUserObject();
        setAttributeContent(userObject);
        JsonStructure jsonStructure = (JsonStructure) userObject;
        multiFunctionLabel.setRectangles(Collections.singletonList(TreeUtil.convertBoundsToRectangle(jsonStructure.getBounds())));
        lblCount.setText(String.format("%s/%s", currentSelectedTreeSearchIndex + 1, treeSearchResult.size()));
        structureTree.setSelectionPath(new TreePath(treeSearchResult.get(currentSelectedTreeSearchIndex)));
        structureTree.expandPath(new TreePath(treeSearchResult.get(currentSelectedTreeSearchIndex).getPath()));
        structureTree.scrollPathToVisible(new TreePath(treeSearchResult.get(currentSelectedTreeSearchIndex).getPath()));
    };

    private final ActionListener btnNextListener = e -> {
        treeSearchAction();
        if (treeSearchResult.isEmpty()) {
            return;
        }
        currentSelectedTreeSearchIndex = currentSelectedTreeSearchIndex + 1 >= treeSearchResult.size() ? 0 : currentSelectedTreeSearchIndex + 1;
        Object userObject = treeSearchResult.get(currentSelectedTreeSearchIndex).getUserObject();
        setAttributeContent(userObject);
        JsonStructure jsonStructure = (JsonStructure) userObject;
        multiFunctionLabel.setRectangles(Collections.singletonList(TreeUtil.convertBoundsToRectangle(jsonStructure.getBounds())));
        lblCount.setText(String.format("%s/%s", currentSelectedTreeSearchIndex + 1, treeSearchResult.size()));
        structureTree.setSelectionPath(new TreePath(treeSearchResult.get(currentSelectedTreeSearchIndex)));
        structureTree.expandPath(new TreePath(treeSearchResult.get(currentSelectedTreeSearchIndex).getPath()));
        structureTree.scrollPathToVisible(new TreePath(treeSearchResult.get(currentSelectedTreeSearchIndex).getPath()));
    };

    private final ActionListener menuItemSettingListener = e -> {
        SettingDialog settingDialog = new SettingDialog(MainForm.this);
        settingDialog.setSize(new Dimension(420, 340));
        settingDialog.setLocationRelativeTo(MainForm.this);
        settingDialog.setMinimumSize(new Dimension(420, 340));
        settingDialog.setVisible(true);
    };

    private final ActionListener menuItemInputLayoutListener = e -> {
        LayoutInputForm layoutInputForm = new LayoutInputForm();
        Object[] options = {I18n.get("btn.ok"), I18n.get("btn.cancel")};
        int result = JOptionPane.showOptionDialog(MainForm.this, layoutInputForm.getContentPanel(), I18n.get("layout.inputTitle"), JOptionPane.YES_NO_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, null);
        if (result != JOptionPane.YES_OPTION) {
            return;
        }
        if (!layoutInputForm.checkJsonPath() || !layoutInputForm.checkPicPath()) {
            return;
        }
        File json = layoutInputForm.getJson();
        File pic = layoutInputForm.getPic();
        try {
            JsonStructure jsonStructure;
            try {
                jsonStructure = new GsonBuilder().excludeFieldsWithoutExposeAnnotation().create().fromJson(FileUtil.readFileContent(json), JsonStructure.class);
            } catch (Exception ex) {
                MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.jsonInvalid"));
                return;
            }
            if (jsonStructure == null) {
                MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.jsonEmpty"));
                return;
            }
            if (StringUtils.isBlank((String) jsonStructure.getAttributes().getOrDefault("type", ""))) {
                jsonStructure.getAttributes().put("type", "Root");
            }
            layoutJson = FileUtil.readFileContent(json);
            structureTreeRoot.removeAllChildren();
            structureTreeRoot.setUserObject(jsonStructure);
            structureTreeRoot.add(TreeUtil.convertJsonStructureToJTreeNode(jsonStructure));
            DefaultTreeModel model = (DefaultTreeModel) structureTree.getModel();
            model.nodeChanged(structureTreeRoot);
            structureTree.setRootVisible(true);
            structureTree.expandRow(0);

            structureTree.updateUI();

            // 非控件查看模式进入
            if (multiFunctionLabel.isScreenCapturingMode() || !rightBarPanel.isVisible()) {
                controlPanel.setVisible(false);
                multiFunctionLabel.setScreenCapturingMode(false);
                multiFunctionLabel.setImage(ImageIO.read(pic));
                showRightBarPanel();
                btnSeeWidget.setSelected(false);
            }
        } catch (Exception ex) {
            Log.error(TAG, "input custom file failed", ex);
            MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.customInputFailed"));
        }
    };

    private final ActionListener menuItemExportLayoutListener = e -> {
        Device device = (Device) cmbSn.getSelectedItem();
        if (device == null) {
            MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.deviceNotExist"));
            return;
        }
        JFileChooser jFileChooser = new JFileChooser();
        jFileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        int result = jFileChooser.showSaveDialog(MainForm.this);
        if (result != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            File file = jFileChooser.getSelectedFile();
            String filePath = file.getCanonicalPath();
            // 获取分隔符最后以一个字段作为文件名
            String[] split = filePath.split("\\\\");
            String fileName = split[split.length - 1].split("\\\\")[0];
            String savePath = file.getParent();
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                String layout;
                BufferedImage image;
                if (rightBarPanel.isVisible() && multiFunctionLabel.getImage() != null && StringUtils.isNotBlank(layoutJson)) {
                    image = multiFunctionLabel.getImage();
                    layout = layoutJson;
                    try {
                        FileUtil.createFileByString(new File(savePath + "/" + fileName + ".json"), layout);
                        ImageIO.write(image, "jpeg", new File(savePath + "/" + fileName + ".jpeg"));
                    } catch (Exception ex) {
                        throw new RuntimeException(ex);
                    }
                } else {
                    if (!device.isOnline()) {
                        MessageUtil.showInfoMessage(MainForm.this, I18n.format("msg.deviceDisconnectedExport", device.getSn()));
                        return;
                    }
                    // 判断当前设备是否进行过初始化
                    if (hosRemoteDevice != null && hosRemoteDevice.getSn().equals(device.getSn())) {
                        layout = hosRemoteDevice.getLayout();
                        if (layout != null) {
                            FileUtil.createFileByString(new File(savePath + "/" + fileName + ".json"), layout);
                        }
                    } else {
                        layout = device.getLayout(null);
                        FileUtil.createFileByString(new File(savePath + "/" + fileName + ".json"), layout);
                    }
                    image = device.getScreenshot(null);
                    if (image == null) {
                        MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.screenshotFailed"));
                        return;
                    }
                    try {
                        ImageIO.write(image, "jpeg", new File(savePath + "/" + fileName + ".jpeg"));
                    } catch (IOException ex) {
                        throw new RuntimeException(ex);
                    }
                }
            });
            future.get(8, TimeUnit.SECONDS);
            MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.exportSuccess"));
        } catch (Exception ex) {
            Log.error(TAG, "export layout fail", ex);
            MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.exportFailed"));
        }
    };

    private final ActionListener btnMouseEventListener = e -> {
        if (hosRemoteDevice == null) {
            MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.enterCaptureFirst"));
            return;
        }
        if (!btnMouseEvent.isSelected()) {
            injectMouseEvent = false;
            return;
        }
        // 判断当前设备uitest版本
        String uitestVersionResult = hosRemoteDevice.executeShellCommand("uitest --version", 7);
        if (StringUtils.isBlank(uitestVersionResult) || compareUitestVersion("5.1.1.3", uitestVersionResult) > 0) {
            canUseCompleteMouse = false;
            if (isFirstTimeShowMouseTip) {
                MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.mouseLimited"));
                isFirstTimeShowMouseTip = false;
            }
        } else {
            canUseCompleteMouse = true;
        }
        injectMouseEvent = btnMouseEvent.isSelected();
    };

    private final ActionListener btnRebootListener = e -> {
        int option = JOptionPane.showConfirmDialog(MainForm.this, I18n.get("msg.rebootConfirm"), I18n.get("msg.rebootTitle"), JOptionPane.YES_NO_OPTION);
        if (option == JOptionPane.YES_OPTION) {
            if (hosRemoteDevice != null) {
                hosRemoteDevice.executeShellCommand("reboot", 3);
            }
        }
    };


    DumpLayoutCallBack dumpLayoutCallBack = new DumpLayoutCallBack() {
        @Override
        public void normalDumpLayoutMode(Point point) {
            if (multiFunctionLabel.getImage() == null || structureTreeRoot == null) {
                return;
            }
            updateWidgetInfoByClickPoint(point);
        }
    };

    private final ScreenCapCallback newSoScreenCallBack = new ScreenCapCallback() {
        @Override
        public void onData(ByteBuffer byteBuffer) {
            try {
                if (byteBuffer.hasArray()) {
                    decodeH264(byteBuffer.array());
                } else {
                    byte[] h264 = new byte[byteBuffer.remaining()];
                    byteBuffer.get(h264);
                    decodeH264(h264);
                }
            } catch (Exception ex) {
                Log.info(TAG, "decodeH264 error: " + ex);
            }
        }

        @Override
        public void onException(Throwable throwable) {
            Log.error(TAG, "get h264 error", throwable);
            stopRegionSelect();
            stopRecording(true, null);
            if (!new Device(hosRemoteDevice.getSn()).isOnline()) {
                MessageUtil.showInfoMessage(MainForm.this, I18n.format("msg.deviceDisconnected", hosRemoteDevice.getSn()));
            } else if (throwable.getMessage().contains("can not find scrcpy pid")) {
                // 尝试使用图片流进入
                CompletableFuture.runAsync(() -> {
                    startScreenCaptureByImageMode();
                });
                return;
            } else {
                MessageUtil.showInfoMessage(MainForm.this, I18n.format("msg.captureFailed", throwable));
            }
            lblTip.setVisible(false);
            restoreScreenTimeoutAsync();
            restoreDimScreenOnAsync();
            hosRemoteDevice = null;
            multiFunctionLabel.setScreenCapturingMode(false);
            controlPanel.setVisible(false);
            updateRecordButton();
        }

        @Override
        public void onReady() {
            Log.info(TAG, "get h264 ready");
            applyKeepScreenOnAsync();
            applyDimScreenOnAsync();
            multiFunctionLabel.setScreenCapturingMode(true);
            multiFunctionLabel.setTipMessage(MultiFunctionLabel.STREAM_READY_TIP_MESSAGE);
            hosRemoteDevice.executeShellCommand("uinput -M -m 100 100 200 200 --trace", 2);
            updateRecordButton();
        }
    };

    /**
     * 为显示页面和控件树添加文件拖入事件
     */
    private void addDragFileListener() {
        DropTargetAdapter structureTreeDragAdapter = new DropTargetAdapter() {
            @Override
            public void drop(DropTargetDropEvent dtde) {
                if (multiFunctionLabel.isScreenCapturingMode()) {
                    return;
                }
                try {
                    Transferable tf = dtde.getTransferable();
                    if (!tf.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                        dtde.rejectDrop();
                        return;
                    }
                    dtde.acceptDrop(DnDConstants.ACTION_COPY_OR_MOVE);
                    List transferData = (List) tf.getTransferData(DataFlavor.javaFileListFlavor);
                    if (transferData.size() != 1) {
                        MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.multiFileDrop"));
                        dtde.dropComplete(true);
                        return;
                    }
                    File f = (File) transferData.get(0);
                    if (!f.exists()) {
                        MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.filePathNotExist"));
                        dtde.dropComplete(true);
                        return;
                    }
                    if (!f.getName().endsWith(".jpeg") && !f.getName().endsWith(".png") && !f.getName().endsWith("jpg") && !f.getName().endsWith(".json")) {
                        MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.dropTypeLimited"));
                        dtde.dropComplete(true);
                        return;
                    }
                    File parentFolder = new File(f.getParent());
                    String fileName = f.getName().substring(0, f.getName().lastIndexOf("."));
                    if (f.getName().endsWith("json")) {
                        loadJsonFile(f);
                        // 尝试在json同目录下寻找同名图片自动进行加载
                        List<File> imgs = new ArrayList<>();
                        imgs.add(new File(parentFolder, fileName + ".jpeg"));
                        imgs.add(new File(parentFolder, fileName + ".png"));
                        imgs.add(new File(parentFolder, fileName + ".jpg"));
                        for (File file : imgs) {
                            if (file.exists()) {
                                loadImageFile(file);
                                break;
                            }
                        }
                    } else {
                        loadImageFile(f);
                        // 尝试查找同名的json进行加载
                        File jsonFile = new File(parentFolder, fileName + ".json");
                        if (jsonFile.exists()) {
                            loadJsonFile(jsonFile);
                        }
                    }
                    dtde.dropComplete(true);
                } catch (Exception ex) {
                    Log.error(TAG, "structureTree add dragListener failed", ex);
                }
            }
        };
        new DropTarget(structureTree, DnDConstants.ACTION_COPY_OR_MOVE, structureTreeDragAdapter);
        new DropTarget(multiFunctionLabel, DnDConstants.ACTION_COPY_OR_MOVE, structureTreeDragAdapter);
    }

    private void loadImageFile(File f) throws IOException {
        if (multiFunctionLabel.isScreenCapturingMode()) {
            return;
        }
        multiFunctionLabel.setRectangles(Collections.emptyList());
        multiFunctionLabel.setImage(ImageIO.read(f));
        multiFunctionLabel.updateUI();
    }

    /**
     * 加载json文件并展开控件树面板进行展示
     *
     * @param f json文件
     */
    private void loadJsonFile(File f) {
        JsonStructure jsonStructure = null;
        try {
            String layout = FileUtil.readFileContent(f);
            jsonStructure = new GsonBuilder().excludeFieldsWithoutExposeAnnotation().create().fromJson(layout, JsonStructure.class);
            layoutJson = layout;
        } catch (Exception ex) {
            MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.jsonInvalid"));
            return;
        }
        if (jsonStructure == null) {
            MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.jsonStructureEmpty"));
            return;
        }
        if (StringUtils.isBlank(jsonStructure.getAttributes().getOrDefault("type", "").toString())) {
            jsonStructure.getAttributes().put("type", "Root");
        }
        structureTreeRoot.removeAllChildren();
        structureTreeRoot.setUserObject(jsonStructure);
        structureTreeRoot.add(TreeUtil.convertJsonStructureToJTreeNode(jsonStructure));
        DefaultTreeModel model = (DefaultTreeModel) structureTree.getModel();
        model.nodeChanged(structureTreeRoot);
        structureTree.setRootVisible(true);
        structureTree.expandRow(0);
        structureTree.setRootVisible(false);
        structureTree.updateUI();
        showRightBarPanel();
    }

    /**
     * 投屏失败时的恢复动作
     */
    private void doActionWhenScreenCaptureError() {
        stopRegionSelect();
        hosRemoteDevice = null;
        multiFunctionLabel.setScreenCapturingMode(false);
        btnEnterScreenCapture.setText(I18n.get("btn.enterCapture"));
        controlPanel.setVisible(false);
        btnRefreshLayout.setEnabled(false);
        btnSeeWidget.setSelected(false);
        btnSeeWidget.setEnabled(true);
        multiFunctionLabel.setImage(null);
        multiFunctionLabel.setTipMessage(MultiFunctionLabel.DEFAULT_TIP_MESSAGE);
        multiFunctionLabel.setRectangles(Collections.emptyList());
    }

    private final KeyBoardCallBack keyBoardCallBack = new KeyBoardCallBack() {
        @Override
        public void onKeyBoardDown(KeyEvent keyEvent, int keyCode, boolean isPressingShift) {
            if (!multiFunctionLabel.isScreenCapturingMode() || hosRemoteDevice == null) {
                return;
            }
            String cmd = String.format("uinput -K -d %d -u %d", keyCode, keyCode);
            if (keyEvent == null) {
                // 事件为空就直接粘贴keyCode
            } else if (keyEvent.getKeyChar() == '<' || keyEvent.getKeyChar() == '>'
                    || keyEvent.getKeyChar() == '?' || keyEvent.getKeyChar() == '.') {
                // 对这4个没有键值码的字符进行特殊处理
                cmd = String.format("uitest uiInput text '%s'", keyEvent.getKeyChar());
            } else if (Character.isLetter(keyEvent.getKeyChar())) {
                // 原始输入是大写的情况
                if (KeyCodeUtil.isUpperLetter(keyEvent.getKeyChar())) {
                    cmd = String.format("uinput -K -d 2047 -d %d -u %d -u 2047", keyCode, keyCode);
                }
            } else {
                // 如果同时按下了shift
                if (isPressingShift) {
                    cmd = String.format("uinput -K -d 2047 -d %d -u %d -u 2047", keyCode, keyCode);
                }
            }
            String finalCmd = cmd;
            inputTextThreadPool.submit(() -> {
                hosRemoteDevice.executeShellCommand(finalCmd, 5);
            });
        }

        @Override
        public void onPressPaste() {
            if (!multiFunctionLabel.isScreenCapturingMode() || hosRemoteDevice == null) {
                return;
            }
            multiFunctionLabel.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            SwingWorker<Void, Void> swingWorker = new SwingWorker<Void, Void>() {
                @Override
                protected Void doInBackground() throws Exception {
                    Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
                    // 检查粘贴板是否有内容
                    if (!clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
                        return null;
                    }
                    try {
                        String content = (String) clipboard.getData(DataFlavor.stringFlavor);
                        if (StringUtils.isBlank(content)) {
                            return null;
                        }
                        inputTextThreadPool.submit(() -> {
                            String cmd = String.format("uitest uiInput text '%s'", content);
                            hosRemoteDevice.executeShellCommand(cmd, 5);
                        });
                    } catch (Exception ex) {
                        Log.info(TAG, "get clipboard content fail : " + ex);
                    }
                    return null;
                }

                @Override
                protected void done() {
                    multiFunctionLabel.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                }
            };

            swingWorker.execute();
        }

        @Override
        public void onChineseCharInput(String content) {
            if (!multiFunctionLabel.isScreenCapturingMode()) {
                return;
            }
            inputTextThreadPool.submit(() -> {
                hosRemoteDevice.executeShellCommand(String.format("uitest uiInput text '%s'", content), 10);
            });
        }
    };

    private int compareUitestVersion(String targetVersion, String deviceUitestVersionResult) {
        try {
            String[] lines = deviceUitestVersionResult.split(System.lineSeparator());
            String deviceUitestVersion = lines[lines.length - 1];
            String[] targetLinkSplit = targetVersion.split("\\.");
            String[] deviceLinkSplit = deviceUitestVersion.split("\\.");
            int min = Math.min(targetLinkSplit.length, deviceLinkSplit.length);
            for (int i = 0; i < min; i++) {
                if (Integer.parseInt(targetLinkSplit[i]) > Integer.parseInt(deviceLinkSplit[i])) {
                    return 1;
                } else if (Integer.parseInt(targetLinkSplit[i]) < Integer.parseInt(deviceLinkSplit[i])) {
                    return -1;
                }
            }
            return 0;
        } catch (Exception ex) {
            Log.info(TAG, "parse uitest version fail: " + ex);
            return -1;
        }
    }

    private void initButtons() {
        btnReboot.setToolTipText(I18n.get("tip.reboot"));
        btnRecord = new JToggleButton();
        try {
            BufferedImage recordBase = ImageIO.read(new ByteArrayInputStream(FileUtil.readResourceFileByteArray("pic/Record.png")));
            recordIconIdle = new ImageIcon(recordBase);
            recordIconRed = recolorRed(recordBase);
        } catch (IOException ex) {
            Log.error(TAG, "load record icon fail", ex);
        }
        btnRecord.setIcon(recordIconIdle);
        btnRecord.setToolTipText(I18n.get("tip.record"));
        btnRecord.setEnabled(false);
        btnRecord.addActionListener(btnRecordListener);
        updateRecordButton();
        initScreenshotButtons();
        buildSideRail();
    }

    private void buildSideRail() {
        controlPanel.removeAll();

        HoStyle.styleLabeledIconButton(btnMouseEvent, "mouse", I18n.get("lbl.mouse"), 84, 30);
        btnMouseEvent.setToolTipText(I18n.get("tip.mouse"));
        HoStyle.styleLabeledIconButton(btnFullScreenshot, "camera", I18n.get("lbl.screenshot"), 84, 30);
        btnFullScreenshot.setToolTipText(I18n.get("tip.fullScreenshot"));
        HoStyle.styleLabeledIconButton(btnRegionScreenshot, "crop", I18n.get("lbl.region"), 84, 30);
        btnRegionScreenshot.setToolTipText(I18n.get("tip.regionScreenshot"));
        HoStyle.styleLabeledButton(btnRecord, I18n.get("lbl.record"), 84, 30);
        btnRecord.setToolTipText(I18n.get("tip.record"));

        HoStyle.styleLabeledIconButton(btnSeeWidget, "layers", I18n.get("lbl.widget"), 84, 30);
        btnSeeWidget.setToolTipText(I18n.get("btn.seeWidget"));
        HoStyle.styleLabeledIconButton(btnRefreshLayout, "refresh", I18n.get("lbl.layoutRefresh"), 84, 30);
        btnRefreshLayout.setToolTipText(I18n.get("btn.refreshLayout"));

        btnFitRail = new JButton();
        HoStyle.styleLabeledIconButton(btnFitRail, "fit", I18n.get("lbl.fit"), 84, 30);
        btnFitRail.setToolTipText(I18n.get("tip.fitWindow"));
        btnFitRail.addActionListener(e -> fitWindowToVideo());

        btnKeepAwakeRail = new JToggleButton();
        HoStyle.styleLabeledIconButton(btnKeepAwakeRail, "sun", I18n.get("lbl.awake"), 84, 30);
        btnKeepAwakeRail.setToolTipText(I18n.get("tip.screenAwake"));
        btnKeepAwakeRail.setSelected(SettingUtil.keepScreenOn());
        btnKeepAwakeRail.addActionListener(e -> setKeepScreenOnEnabled(btnKeepAwakeRail.isSelected()));

        btnDimRail = new JToggleButton();
        HoStyle.styleLabeledIconButton(btnDimRail, "dim", I18n.get("lbl.dim"), 84, 30);
        btnDimRail.setToolTipText(I18n.get("tip.dimBrightness"));
        btnDimRail.setSelected(SettingUtil.dimScreenOn());
        btnDimRail.addActionListener(e -> setDimScreenOnEnabled(btnDimRail.isSelected()));

        HoStyle.styleLabeledIconButton(btnVolumeUp, "volUp", I18n.get("lbl.volUp"), 84, 30);
        btnVolumeUp.setToolTipText(I18n.get("tip.volumeUp"));
        HoStyle.styleLabeledIconButton(btnVolumeDown, "volDown", I18n.get("lbl.volDown"), 84, 30);
        btnVolumeDown.setToolTipText(I18n.get("tip.volumeDown"));
        HoStyle.styleLabeledIconButton(btnBack, "back", I18n.get("lbl.back"), 84, 30);
        btnBack.setToolTipText(I18n.get("tip.back"));

        btnHomeRail = new JButton();
        HoStyle.styleLabeledIconButton(btnHomeRail, "home", I18n.get("lbl.home"), 84, 30);
        btnHomeRail.setToolTipText(I18n.get("tip.home"));
        btnHomeRail.addActionListener(e -> {
            if (hosRemoteDevice != null) {
                hosRemoteDevice.executeShellCommand("uinput -K -d 1 -u 1", 3);
            }
        });

        btnRecentRail = new JButton();
        HoStyle.styleLabeledIconButton(btnRecentRail, "recent", I18n.get("lbl.recent"), 84, 30);
        btnRecentRail.setToolTipText(I18n.get("tip.recent"));
        btnRecentRail.addActionListener(e -> {
            if (hosRemoteDevice != null) {
                hosRemoteDevice.executeShellCommand("uinput -K -d 2076 -i 50 -d 2049 -i 100 -u 2049 -i 50 -u 2076", 5);
            }
        });

        HoStyle.styleLabeledIconButton(btnPower, "power", I18n.get("lbl.power"), 84, 30);
        btnPower.setToolTipText(I18n.get("tip.power"));

        fpsBadge = new HoStyle.FpsBadge();
        fpsBadge.setToolTipText(I18n.get("tip.fps"));

        // 统一节奏：组内 4px，组间 8px + 分隔线 + 8px，按功能分组
        controlPanel.add(fpsBadge);
        controlPanel.add(HoStyle.vstrut(8));
        controlPanel.add(HoStyle.divider());
        controlPanel.add(HoStyle.vstrut(8));
        controlPanel.add(btnMouseEvent);
        controlPanel.add(HoStyle.vstrut(4));
        controlPanel.add(btnFullScreenshot);
        controlPanel.add(HoStyle.vstrut(4));
        controlPanel.add(btnRegionScreenshot);
        controlPanel.add(HoStyle.vstrut(4));
        controlPanel.add(btnRecord);
        controlPanel.add(HoStyle.vstrut(8));
        controlPanel.add(HoStyle.divider());
        controlPanel.add(HoStyle.vstrut(8));
        controlPanel.add(btnSeeWidget);
        controlPanel.add(HoStyle.vstrut(4));
        controlPanel.add(btnRefreshLayout);
        controlPanel.add(HoStyle.vstrut(4));
        controlPanel.add(btnFitRail);
        controlPanel.add(HoStyle.vstrut(8));
        controlPanel.add(HoStyle.divider());
        controlPanel.add(HoStyle.vstrut(8));
        controlPanel.add(btnKeepAwakeRail);
        controlPanel.add(HoStyle.vstrut(4));
        controlPanel.add(btnDimRail);
        controlPanel.add(HoStyle.vstrut(8));
        controlPanel.add(HoStyle.divider());
        controlPanel.add(HoStyle.vstrut(8));
        controlPanel.add(btnVolumeUp);
        controlPanel.add(HoStyle.vstrut(4));
        controlPanel.add(btnVolumeDown);
        controlPanel.add(HoStyle.vstrut(8));
        controlPanel.add(HoStyle.divider());
        controlPanel.add(HoStyle.vstrut(8));
        controlPanel.add(btnBack);
        controlPanel.add(HoStyle.vstrut(4));
        controlPanel.add(btnHomeRail);
        controlPanel.add(HoStyle.vstrut(4));
        controlPanel.add(btnRecentRail);
        controlPanel.add(HoStyle.vstrut(8));
        controlPanel.add(HoStyle.divider());
        controlPanel.add(HoStyle.vstrut(8));
        controlPanel.add(btnPower);
        controlPanel.add(Box.createVerticalGlue());
    }

    /** 录制中图标:红色摄像机+下方叠加mm:ss计时,保持30x30按钮尺寸 */
    private ImageIcon buildRecordingIcon(long sec) {
        BufferedImage img = new BufferedImage(30, 30, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.drawImage(recordIconRed, 6, 1, null);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 9));
        g.setColor(Color.RED);
        String time = String.format("%02d:%02d", sec / 60, sec % 60);
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(time, (30 - metrics.stringWidth(time)) / 2, 28);
        g.dispose();
        return new ImageIcon(img);
    }

    private BufferedImage recolorRed(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        int redRgb = Color.RED.getRGB() & 0x00FFFFFF;
        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                int alpha = (src.getRGB(x, y) >>> 24) & 0xFF;
                if (alpha > 0) {
                    out.setRGB(x, y, (alpha << 24) | redRgb);
                }
            }
        }
        return out;
    }

    private void initScreenshotButtons() {
        btnFullScreenshot = new JButton();
        btnFullScreenshot.setToolTipText(I18n.get("tip.fullScreenshot"));
        btnRegionScreenshot = new JToggleButton();
        btnRegionScreenshot.setToolTipText(I18n.get("tip.regionScreenshot"));
        btnFullScreenshot.addActionListener(btnFullScreenshotListener);
        btnRegionScreenshot.addActionListener(btnRegionScreenshotListener);
    }

    private void stopRegionSelect() {
        if (btnRegionScreenshot != null) {
            btnRegionScreenshot.setSelected(false);
        }
        multiFunctionLabel.setRegionSelectMode(false);
    }

    private File chooseScreenshotSaveFile(String defaultName) {
        File dir = new File(System.getProperty("user.dir"), "screenshots");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        JFileChooser chooser = new JFileChooser(dir);
        chooser.setSelectedFile(new File(dir, defaultName));
        if (chooser.showSaveDialog(MainForm.this) != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        File file = chooser.getSelectedFile();
        String lowerName = file.getName().toLowerCase();
        if (!lowerName.endsWith(".jpeg") && !lowerName.endsWith(".jpg")) {
            file = new File(file.getParentFile(), file.getName() + ".jpeg");
        }
        return file;
    }

    private final ActionListener btnFullScreenshotListener = e -> {
        Device device = (Device) cmbSn.getSelectedItem();
        if (device == null || !device.isOnline()) {
            MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.deviceNotExist"));
            return;
        }
        // 前置:先弹窗选择保存位置
        String defaultName = "HOScrcpy_" + device.getSn().replace(':', '_') + "_"
                + new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date()) + ".jpeg";
        File saveFile = chooseScreenshotSaveFile(defaultName);
        if (saveFile == null) {
            return;
        }
        btnFullScreenshot.setEnabled(false);
        CompletableFuture.runAsync(() -> {
            // Device.getScreenshot内部:rm旧图 -> snapshot_display -> hdc file recv -> ImageIO.read
            BufferedImage image = device.getScreenshot(saveFile);
            SwingUtilities.invokeLater(() -> {
                btnFullScreenshot.setEnabled(true);
                if (image == null) {
                    MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.screenshotFailed"));
                } else {
                    MessageUtil.showInfoMessage(MainForm.this, I18n.format("msg.screenshotSaved", saveFile.getAbsolutePath()));
                }
            });
        });
    };

    private final ActionListener btnRegionScreenshotListener = e -> {
        if (btnRegionScreenshot.isSelected()) {
            // 前置:已有投屏/加载的图像,不向设备重新抓图
            if (multiFunctionLabel.getImage() == null) {
                btnRegionScreenshot.setSelected(false);
                MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.noImageForRegion"));
                return;
            }
            multiFunctionLabel.setRegionSelectMode(true);
        } else {
            multiFunctionLabel.setRegionSelectMode(false);
        }
    };

    private final RegionSelectCallBack regionSelectCallBack = region -> {
        stopRegionSelect();
        BufferedImage image = multiFunctionLabel.getImage();
        if (image == null) {
            return;
        }
        String defaultName = "HOScrcpy_region_" + new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date()) + ".jpeg";
        File saveFile = chooseScreenshotSaveFile(defaultName);
        if (saveFile == null) {
            return;
        }
        try {
            // region已是原图坐标,直接裁剪保存
            BufferedImage cropped = image.getSubimage(region.x, region.y, region.width, region.height);
            ImageIO.write(cropped, "jpeg", saveFile);
            MessageUtil.showInfoMessage(MainForm.this, I18n.format("msg.screenshotSaved", saveFile.getAbsolutePath()));
        } catch (Exception ex) {
            Log.error(TAG, "save region screenshot fail", ex);
            MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.screenshotFailed"));
        }
    };

    private void updateRecordButton() {
        btnRecord.setEnabled(hosRemoteDevice != null && multiFunctionLabel.isScreenCapturingMode() && !usingImageStream);
    }

    private void switchLanguage(String lang) {
        if (lang.equals(I18n.getLanguage())) {
            return;
        }
        I18n.setLanguage(lang);
        refreshLanguage();
    }

    /** 语言切换后即时刷新界面文案(不改.form,运行时覆盖) */
    private void refreshLanguage() {
        I18n.applyTo(contentPanel);
        menu.setText(I18n.get("menu"));
        menuItemSetting.setText(I18n.get("menu.setting"));
        menuItemRemoteIpManager.setText(I18n.get("menu.remote"));
        menuItemInputLayout.setText(I18n.get("menu.importLayout"));
        menuItemExportLayout.setText(I18n.get("menu.exportLayout"));
        menuItemKeepScreenOn.setText(I18n.get("menu.keepScreenOn"));
        menuItemDimScreenOn.setText(I18n.get("menu.dimScreenOn"));
        menuItemReboot.setText(I18n.get("menu.reboot"));
        btnMenu.setText(I18n.get("menu"));
        btnPin.setToolTipText(I18n.get("tip.pinTop"));
        btnFullScreen.setToolTipText(I18n.get("tip.fullscreen"));
        btnToggleRail.setToolTipText(I18n.get("tip.collapseRail"));
        btnHomeRail.setToolTipText(I18n.get("tip.home"));
        btnRecentRail.setToolTipText(I18n.get("tip.recent"));
        btnFitRail.setToolTipText(I18n.get("tip.fitWindow"));
        btnKeepAwakeRail.setToolTipText(I18n.get("tip.screenAwake"));
        btnDimRail.setToolTipText(I18n.get("tip.dimBrightness"));
        fpsBadge.setToolTipText(I18n.get("tip.fps"));
        // 录制计时显示在图标与tooltip上,tooltip按当前语言重新格式化
        if (recordTimer != null) {
            long sec = (System.currentTimeMillis() - recordStartMillis) / 1000;
            btnRecord.setToolTipText(I18n.format("record.stop.time", sec / 60, sec % 60));
        } else {
            btnRecord.setToolTipText(I18n.get("tip.record"));
        }
        multiFunctionLabel.refreshTipMessage();
        contentPanel.revalidate();
        contentPanel.repaint();
    }

    private final ActionListener btnRecordListener = e -> {
        if (screenRecorder.isRecording() || recordTimer != null) {
            stopRecording(false, null);
            return;
        }
        Device device = (Device) cmbSn.getSelectedItem();
        if (device == null || hosRemoteDevice == null) {
            MessageUtil.showInfoMessage(MainForm.this, I18n.get("msg.recordVideoFirst"));
            return;
        }
        File dir = new File(System.getProperty("user.dir"), "recordings");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        String defaultName = "HOScrcpy_" + device.getSn().replace(':', '_') + "_"
                + new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date()) + ".mp4";
        JFileChooser chooser = new JFileChooser(dir);
        chooser.setSelectedFile(new File(dir, defaultName));
        if (chooser.showSaveDialog(MainForm.this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith(".mp4")) {
            file = new File(file.getParentFile(), file.getName() + ".mp4");
        }
        screenRecorder.start(file);
        hosRemoteDevice.requestIDRFrame();
        recordStartMillis = System.currentTimeMillis();
        if (recordTimer != null) {
            recordTimer.stop();
        }
        btnRecord.setIcon(buildRecordingIcon(0));
        btnRecord.setToolTipText(I18n.format("record.stop.time", 0, 0));
        recordTimer = new javax.swing.Timer(1000, ev -> {
            long sec = (System.currentTimeMillis() - recordStartMillis) / 1000;
            btnRecord.setIcon(buildRecordingIcon(sec));
            btnRecord.setToolTipText(I18n.format("record.stop.time", sec / 60, sec % 60));
        });
        recordTimer.start();
    };

    private void stopRecording(boolean auto, String reason) {
        // 以 UI 会话状态驱动（内部自动停止后 recorder 已复位，仍需收尾 UI 并取回保存路径）
        if (recordTimer == null && !screenRecorder.isRecording()) {
            return;
        }
        File f = screenRecorder.stop();
        if (f == null) {
            f = screenRecorder.getLastSavedFile();
        }
        if (recordTimer != null) {
            recordTimer.stop();
            recordTimer = null;
        }
        btnRecord.setIcon(recordIconIdle);
        btnRecord.setToolTipText(I18n.get("tip.record"));
        btnRecord.setSelected(false);
        String msg;
        if (f != null) {
            msg = I18n.get(auto ? "record.saved.auto" : "record.saved") + f.getAbsolutePath();
        } else {
            msg = I18n.get("record.stopped.noFile") + (reason == null ? I18n.get("record.noKeyframe") : "");
        }
        if (StringUtils.isNotBlank(reason)) {
            msg += I18n.format("record.reason", reason);
        }
        MessageUtil.showInfoMessage(MainForm.this, msg);
    }

    private String getMouseButton(MouseEvent mouseEvent) {
        if (mouseEvent.getButton() == MouseEvent.BUTTON1) {
            return HosRemoteDevice.MOUSE_LEFT;
        } else if (mouseEvent.getButton() == MouseEvent.BUTTON2) {
            return HosRemoteDevice.MOUSE_MIDDLE;
        } else {
            return HosRemoteDevice.MOUSE_RIGHT;
        }
    }

    private final MouseWheelCallBack mouseWheelCallBack = new MouseWheelCallBack() {
        private static final double PX_PER_UNIT = 150.0D;
        private static final double TRIGGER = 320.0D;
        private static final long SETTLE_MS = 70L;
        private static final int MARGIN = 130;
        private static final int MAX_SWIPE = 900;
        private static final int MIN_SWIPE = 40;
        private static final int STEPS = 12;
        private static final int PACE_MS = 22;

        private final Object lock = new Object();
        private int seq;
        private int seen;
        private MultiFunctionLabel watched;
        private Thread worker;
        private double pending;
        private long lastAt;
        private int cx;
        private int cy;
        private int screenW = 1320;
        private int screenH = 2232;
        private boolean sizeKnown;

        @Override
        public void onMouseWheelChange(Point wheelPoint, boolean isMoueUp) {
            seq++;
            if (multiFunctionLabel == null || multiFunctionLabel == watched) {
                return;
            }
            watched = multiFunctionLabel;
            seen = seq;
            multiFunctionLabel.addMouseWheelListener(new Wheel());
        }

        final class Wheel implements MouseWheelListener {
            @Override
            public void mouseWheelMoved(MouseWheelEvent event) {
                if (seq == seen) {
                    return;
                }
                seen = seq;
                double units = event.getPreciseWheelRotation();
                if (units == 0.0D) {
                    units = event.getWheelRotation();
                }
                if (units == 0.0D) {
                    return;
                }
                Point p = getActualClickPoint(event.getPoint(), true);
                if (p == null) {
                    return;
                }
                synchronized (lock) {
                    cx = p.x;
                    cy = p.y;
                    double delta = units * PX_PER_UNIT;
                    if (pending != 0.0D && (pending > 0.0D) != (delta > 0.0D)) {
                        pending = 0.0D;
                    }
                    pending += delta;
                    lastAt = System.currentTimeMillis();
                    if (worker == null) {
                        worker = new Thread(new Pump(), "hos-wheel-swipe");
                        worker.setDaemon(true);
                        worker.start();
                    }
                    lock.notifyAll();
                }
            }
        }

        final class Pump implements Runnable {
            @Override
            public void run() {
                while (true) {
                    double amount;
                    int x;
                    int y;
                    synchronized (lock) {
                        while (pending == 0.0D) {
                            try {
                                lock.wait();
                            } catch (InterruptedException e) {
                                return;
                            }
                        }
                        long quiet = System.currentTimeMillis() - lastAt;
                        if (quiet < SETTLE_MS && Math.abs(pending) < TRIGGER) {
                            try {
                                lock.wait(SETTLE_MS - quiet);
                            } catch (InterruptedException e) {
                                return;
                            }
                            continue;
                        }
                        amount = pending;
                        pending = 0.0D;
                        x = cx;
                        y = cy;
                    }
                    swipe(x, y, amount);
                }
            }
        }

        private void swipe(int x, int y, double amount) {
            HosRemoteDevice dev = hosRemoteDevice;
            if (dev == null) {
                return;
            }
            ensureSize(dev);
            int top = MARGIN;
            int bottom = Math.max(top + MIN_SWIPE, screenH - MARGIN);
            int sx = clamp(x, MARGIN, Math.max(MARGIN, screenW - MARGIN));
            int sy = clamp(y, top, bottom);
            int ey = clamp((int) Math.round(sy - amount), top, bottom);
            int dist = ey - sy;
            if (Math.abs(dist) < MIN_SWIPE) {
                return;
            }
            if (Math.abs(dist) > MAX_SWIPE) {
                ey = sy + (dist > 0 ? MAX_SWIPE : -MAX_SWIPE);
            }
            try {
                dev.onTouchDown(sx, sy);
                for (int i = 1; i < STEPS; i++) {
                    sleepStep();
                    dev.onTouchMove(sx, sy + (ey - sy) * i / STEPS);
                }
                sleepStep();
                dev.onTouchUp(sx, ey);
            } catch (Throwable ignored) {
            }
        }

        private void ensureSize(HosRemoteDevice dev) {
            if (sizeKnown) {
                return;
            }
            try {
                Size s = dev.getScreenSize(false);
                if (s != null && s.width > 0 && s.height > 0) {
                    screenW = s.width;
                    screenH = s.height;
                    sizeKnown = true;
                }
            } catch (Throwable ignored) {
                sizeKnown = true;
            }
        }

        private void sleepStep() {
            try {
                Thread.sleep(PACE_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        private int clamp(int v, int lo, int hi) {
            return v < lo ? lo : (v > hi ? hi : v);
        }
    };

    private final ActionListener btnRemoteIpManagerListener = e -> {
        RemoteManager remoteManager = new RemoteManager(MainForm.this, I18n.get("remote.title"));
        remoteManager.setSize(400, 600);
        remoteManager.setLocationRelativeTo(MainForm.this);
        remoteManager.setVisible(true);
    };

    private void startScreenCaptureByImageMode() {
        usingImageStream = true;
        stopRecording(true, I18n.get("record.reason.imageMode"));
        updateRecordButton();
        lblTip.setVisible(true);
        lblTip.setText(I18n.get("tip.imageMode"));
        hosRemoteDevice.stopImageScreenCapture();
        hosRemoteDevice.startImageScreenCapture(new ScreenCapCallback() {
            @Override
            public void onData(ByteBuffer byteBuffer) {
                try {
                    BufferedImage bufferedImage = ImageIO.read(new ByteArrayInputStream(byteBuffer.array()));
                    if (bufferedImage == null) {
                        return;
                    }
                    if (multiFunctionLabel.isScreenCapturingMode()) {
                        multiFunctionLabel.setImage(bufferedImage);
                        frameCounter++;
                    }
                } catch (IOException e) {
                    Log.info(TAG, "process image error: " + e);
                }
            }

            @Override
            public void onException(Throwable throwable) {
                Log.error(TAG, "get image error", throwable);
                stopRegionSelect();
                MessageUtil.showInfoMessage(MainForm.this, I18n.format("msg.imageStreamFailed", throwable));
                restoreScreenTimeoutAsync();
                restoreDimScreenOnAsync();
                hosRemoteDevice = null;
                multiFunctionLabel.setScreenCapturingMode(false);
                controlPanel.setVisible(false);
                updateRecordButton();
            }

            @Override
            public void onReady() {
                Log.info(TAG, "get image ready");
                applyKeepScreenOnAsync();
                applyDimScreenOnAsync();
            }
        });
    }
}
