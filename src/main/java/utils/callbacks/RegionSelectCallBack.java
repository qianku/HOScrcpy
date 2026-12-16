package utils.callbacks;

import java.awt.*;

public interface RegionSelectCallBack {
    /** 框选结束,region为按原始分辨率换算后的原图坐标区域 */
    void onRegionSelected(Rectangle region);
}