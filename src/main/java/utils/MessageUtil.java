package utils;

import javax.swing.*;

public class MessageUtil {
    public static void showInfoMessage(String message){
        JOptionPane.showMessageDialog(null, message, "提示", JOptionPane.INFORMATION_MESSAGE);
    }
}
