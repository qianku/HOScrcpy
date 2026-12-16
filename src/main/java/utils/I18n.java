package utils;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

/**
 * 中英文国际化支持:所有界面文案从 i18n/messages_*.properties(UTF-8)读取。
 * 语言选择持久化于 HOScrcpyConfig.json;切换后由界面调用 applyTo/刷新方法即时生效。
 * get(key) 对不存在的 key 原样返回,便于把已本地化的文本安全地再次传入。
 */
public class I18n {
    public static final String LANG_ZH = "zh";
    public static final String LANG_EN = "en";
    private static final String BUNDLE = "i18n.messages";
    private static String language = LANG_ZH;
    private static ResourceBundle bundle;
    /** 文案值 -> key 的反向映射(含两种语言),用于把界面上已有文案还原成 key 再翻译 */
    private static final Map<String, String> VALUE_TO_KEY = new HashMap<>();

    static {
        init(SettingUtil.getLanguage());
    }

    private static void init(String lang) {
        language = LANG_EN.equals(lang) ? LANG_EN : LANG_ZH;
        bundle = ResourceBundle.getBundle(BUNDLE, new Locale(language), new Utf8Control());
        VALUE_TO_KEY.clear();
        indexValues(bundle);
        // 收录另一种语言的反向映射,保证 zh<->en 任意方向切换都能识别界面上的旧文案
        indexValues(ResourceBundle.getBundle(BUNDLE,
                new Locale(LANG_EN.equals(language) ? LANG_ZH : LANG_EN), new Utf8Control()));
        applySwingDefaults();
    }

    private static void indexValues(ResourceBundle rb) {
        for (String key : rb.keySet()) {
            String value = rb.getString(key);
            if (!value.isEmpty()) {
                VALUE_TO_KEY.putIfAbsent(value, key);
            }
        }
    }

    public static String getLanguage() {
        return language;
    }

    /** 切换语言并持久化;界面刷新由调用方负责 */
    public static void setLanguage(String lang) {
        init(lang);
        SettingUtil.setLanguage(language);
        SettingUtil.saveConfig();
    }

    public static String get(String key) {
        return bundle.containsKey(key) ? bundle.getString(key) : key;
    }

    public static String format(String key, Object... args) {
        return String.format(get(key), args);
    }

    /** 把界面已有文案翻译为当前语言;非文案(用户输入/设备数据等)原样返回 */
    public static String translateValue(String text) {
        String key = VALUE_TO_KEY.get(text);
        return key == null ? text : get(key);
    }

    /**
     * 递归刷新组件树中的静态文案(JLabel/按钮/菜单等,覆盖 .form 中定义的文本)。
     * 不触碰 JTextField 等输入组件,避免误翻用户输入。
     */
    public static void applyTo(Component root) {
        if (root instanceof JLabel) {
            JLabel label = (JLabel) root;
            label.setText(translateValue(label.getText()));
        } else if (root instanceof AbstractButton) {
            AbstractButton button = (AbstractButton) root;
            button.setText(translateValue(button.getText()));
        }
        if (root instanceof JComponent) {
            JComponent component = (JComponent) root;
            String tooltip = component.getToolTipText();
            if (tooltip != null) {
                component.setToolTipText(translateValue(tooltip));
            }
        }
        if (root instanceof Container) {
            for (Component child : ((Container) root).getComponents()) {
                applyTo(child);
            }
        }
    }

    /** Swing 标准对话框(确认框/文件选择器)的按钮与标题同步当前语言 */
    private static void applySwingDefaults() {
        UIManager.put("OptionPane.yesButtonText", get("swing.yes"));
        UIManager.put("OptionPane.noButtonText", get("swing.no"));
        UIManager.put("OptionPane.okButtonText", get("swing.ok"));
        UIManager.put("OptionPane.cancelButtonText", get("swing.cancel"));
        UIManager.put("FileChooser.saveButtonText", get("swing.save"));
        UIManager.put("FileChooser.openButtonText", get("swing.open"));
        UIManager.put("FileChooser.cancelButtonText", get("swing.cancel"));
        UIManager.put("FileChooser.saveDialogTitle", get("swing.save.title"));
        UIManager.put("FileChooser.openDialogTitle", get("swing.open.title"));
    }

    /** Java8 的 PropertyResourceBundle 默认 ISO-8859-1,此处改为 UTF-8 读取 */
    private static class Utf8Control extends ResourceBundle.Control {
        @Override
        public ResourceBundle newBundle(String baseName, Locale locale, String format,
                                        ClassLoader loader, boolean reload) throws IOException {
            String resourceName = toResourceName(toBundleName(baseName, locale), "properties");
            try (InputStream is = loader.getResourceAsStream(resourceName)) {
                if (is == null) {
                    return null;
                }
                return new PropertyResourceBundle(new InputStreamReader(is, StandardCharsets.UTF_8));
            }
        }
    }
}