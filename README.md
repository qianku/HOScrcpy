# 鸿蒙远程真机工具

## 工具介绍
该工具主要提供鸿蒙系统下基于视频流的投屏功能，帧率基本持平真机帧率，达到远程真机的效果。

![alt text](./imgs/hoscrcpy.png)

## 使用指南
hoscrcpy API介绍：https://gitcode.com/OpenHarmonyToolkitsPlaza/HOScrcpy/blob/main/hoscrcpy-1.0.4-beta%20API%E4%BB%8B%E7%BB%8D.md

## Demo示例说明

本工程提供为一个以maven构建的demo工程实例

其中需要在发行版中下载对应的v1.0.4-beta的jar包并放置在src/resources/libs文件夹下，目录结构如下：
```
.
|-- main
|   |-- java
|   |   `-- MyWebSocket.java
|   `-- resources
|       |-- html
|       |   |-- h264.html
|       |   `-- jmuxer.min.js
|       |-- libs
|       |   `-- hosscrcpy-1.0.4-beta.jar
|       `-- readme.md

```

demo原理：通过在本地创建一个WebSocket服务端启动投屏服务，然后在网页端进行投屏的查看以及控制

使用方法：

1.执行MyWebSocket下的main方法，以此启动WebScoket服务

2.修改resources/html下的h264.html的第31行，填写自己本地设备的sn号

3.用浏览器打开h264.html，稍等片刻即可看到投屏画面
PS：静止画面下不会自动刷新，可以滑动下手机看看

## 获取途径
如需获取最新版请联系 liguangjie1@huawei.com, litiance@huawei.com, guoxuanda@huawei.com