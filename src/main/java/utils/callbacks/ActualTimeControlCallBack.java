package utils.callbacks;

import utils.swing.MultiFunctionLabel;

import java.awt.*;

public interface ActualTimeControlCallBack {
    void onMouseMove(Point point, MultiFunctionLabel multiFunctionLabel);
    void onMouseUp(Point point, MultiFunctionLabel multiFunctionLabel);
    void onMouseDown(Point point, MultiFunctionLabel multiFunctionLabel);
}
