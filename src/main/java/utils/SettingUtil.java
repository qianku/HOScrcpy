package utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import forms.MainForm;

import java.io.File;
import java.util.HashMap;
import java.util.HashSet;

public class SettingUtil {
    private static final String TAG = "SettingUtil";
    public static final String USE_VIDEO_STREAM = "useVideoStream"; // 是否使用视频流投屏模式
    public static final String LANGUAGE = "language"; // 界面语言 zh/en
    public static final String KEEP_SCREEN_ON = "keepScreenOn"; // 投屏时保持亮屏
    public static final String DIM_SCREEN_ON = "dimScreenOn"; // 投屏时屏幕亮度调至最暗
    public static final String CAST_BIT_RATE = "castBitRate"; // 视频流码率 Mbps
    public static final String CAST_FRAME_RATE = "castFrameRate"; // 视频流帧率 FPS
    public static final String CAST_SCALE = "castScale"; // 分辨率缩放倍率 1-5
    public static final String CAST_IFRAME_INTERVAL = "castIFrameInterval"; // I帧间隔 ms
    private static final File configFile = new File(System.getProperty("user.dir"), "HOScrcpyConfig.json");
    private static MainForm mainForm;
    private static HashMap<String, String> SCREEN_CAPTURE_PARAM_MAPPER = new HashMap<>();
    private static ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final HashSet<String> REMOTE_IP_MAP = new HashSet<>();


    // 初始值取自配置文件,避免其他入口调用saveConfig时把已保存的设置重置为默认值
    private static boolean useVideoStream = !"false".equals(getSaveSettingByKey(USE_VIDEO_STREAM));
    private static boolean keepScreenOn = !"false".equals(getSaveSettingByKey(KEEP_SCREEN_ON));
    private static boolean dimScreenOn = "true".equals(getSaveSettingByKey(DIM_SCREEN_ON));
    private static String language = "zh";

    public static final int DEFAULT_BIT_RATE = 30;
    public static final int DEFAULT_FRAME_RATE = 120;
    public static final int DEFAULT_SCALE = 1;
    public static final int DEFAULT_IFRAME_INTERVAL = 2000;
    private static int castBitRate = intSetting(CAST_BIT_RATE, DEFAULT_BIT_RATE, 1, 100);
    private static int castFrameRate = intSetting(CAST_FRAME_RATE, DEFAULT_FRAME_RATE, 1, 120);
    private static int castScale = intSetting(CAST_SCALE, DEFAULT_SCALE, 1, 5);
    private static int castIFrameInterval = intSetting(CAST_IFRAME_INTERVAL, DEFAULT_IFRAME_INTERVAL, 200, 10000);

    private static int intSetting(String key, int def, int min, int max) {
        String value = getSaveSettingByKey(key);
        if (value == null) {
            return def;
        }
        try {
            int n = Integer.parseInt(value);
            return n < min || n > max ? def : n;
        } catch (NumberFormatException ex) {
            return def;
        }
    }

    public static void saveConfig() {
        try {
            ObjectNode objectNode = OBJECT_MAPPER.createObjectNode();
            saveIp(objectNode);
            objectNode.put(USE_VIDEO_STREAM, useVideoStream);
            objectNode.put(KEEP_SCREEN_ON, keepScreenOn);
            objectNode.put(DIM_SCREEN_ON, dimScreenOn);
            objectNode.put(LANGUAGE, language);
            objectNode.put(CAST_BIT_RATE, castBitRate);
            objectNode.put(CAST_FRAME_RATE, castFrameRate);
            objectNode.put(CAST_SCALE, castScale);
            objectNode.put(CAST_IFRAME_INTERVAL, castIFrameInterval);
            FileUtil.createFileByString(configFile, objectNode.toString());
        } catch (Exception ex) {
            Log.info(TAG, "save config file error: " + ex.getMessage());
        }
    }

    public static void setUseVideoStream(boolean useVideoStream) {
        SettingUtil.useVideoStream = useVideoStream;
    }

    public static boolean useVideoStream() {
        String value = getSaveSettingByKey(USE_VIDEO_STREAM);
        if (value == null) {
            return true;
        }
        return value.equals("true");
    }

    public static void setKeepScreenOn(boolean keepScreenOn) {
        SettingUtil.keepScreenOn = keepScreenOn;
        saveConfig();
    }

    public static boolean keepScreenOn() {
        return keepScreenOn;
    }

    public static void setDimScreenOn(boolean dimScreenOn) {
        SettingUtil.dimScreenOn = dimScreenOn;
        saveConfig();
    }

    public static boolean dimScreenOn() {
        return dimScreenOn;
    }

    public static void setLanguage(String language) {
        SettingUtil.language = language;
    }

    public static String getLanguage() {
        String value = getSaveSettingByKey(LANGUAGE);
        return value == null ? language : value;
    }

    public static void setCastBitRate(int castBitRate) {
        SettingUtil.castBitRate = castBitRate;
    }

    public static int getCastBitRate() {
        return castBitRate;
    }

    public static void setCastFrameRate(int castFrameRate) {
        SettingUtil.castFrameRate = castFrameRate;
    }

    public static int getCastFrameRate() {
        return castFrameRate;
    }

    public static void setCastScale(int castScale) {
        SettingUtil.castScale = castScale;
    }

    public static int getCastScale() {
        return castScale;
    }

    public static void setCastIFrameInterval(int castIFrameInterval) {
        SettingUtil.castIFrameInterval = castIFrameInterval;
    }

    public static int getCastIFrameInterval() {
        return castIFrameInterval;
    }

    public static String getSaveSettingByKey(String key) {
        if (configFile.exists()) {
            try {
                JsonNode jsonNode = OBJECT_MAPPER.readTree(configFile);
                if (jsonNode.get(key) != null) {
                    return jsonNode.get(key).asText().trim();
                }
            } catch (Exception ex) {
                Log.info(TAG, "parse config file error:" + ex);
            }
        }
        return null;
    }

    public static HashSet<String> getRemoteIp() {
        if (configFile.exists()) {
            try {
                String s = FileUtil.readFileContent(configFile);
                JsonNode jsonNode = OBJECT_MAPPER.readTree(s);
                if (jsonNode.get("remoteIp") != null) {
                    JsonNode remoteIp = jsonNode.get("remoteIp");
                    for (int i = 0; i < remoteIp.size(); i++) {
                        String ip = remoteIp.get(i).asText();
                        REMOTE_IP_MAP.add(ip);
                    }
                }
            } catch (Exception ex) {
                Log.info(TAG, "parse config file error: " + ex.getMessage());
            }
        }
        return REMOTE_IP_MAP;
    }

    public static HashSet<String> getRemoteIpMap() {
        return REMOTE_IP_MAP;
    }

    private static void saveIp(ObjectNode objectNode) {
        ArrayNode arrayNode = OBJECT_MAPPER.createArrayNode();
        for (String s : REMOTE_IP_MAP) {
            arrayNode.add(s);
        }
        objectNode.putIfAbsent("remoteIp", arrayNode);
    }
}
