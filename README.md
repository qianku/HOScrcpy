# HOScrcpy 增强版 — 鸿蒙 NEXT 远程真机与投屏工具

> 声明：本项目部分代码修改与构建、打包脚本由 AI 辅助完成。

基于开源项目 [HOScrcpy](https://gitcode.com/OpenHarmonyToolkitsPlaza/HOScrcpy)（MIT License）二次开发，主要提供 HarmonyOS NEXT 设备在电脑端的高帧率视频流投屏、反向控制与 UI 控件查看能力。本分支重点重构了桌面端交互界面，并补齐了亮度/防锁屏控制与 macOS 全内置免安装分发支持。

## 功能特性

- **高帧率视频流投屏**：基于 hoscrcpy SDK 的 H.264 视频流解码渲染，同时兼容图片流模式。
- **全新扁平化工具栏界面**：顶部操作栏 + 右侧可折叠工具栏 + 实时帧率（FPS）徽标，支持窗口置顶、全屏（F11）与窗口大小一键适配。
- **屏幕状态控制**：投屏时保持亮屏（防锁屏）、亮度调至最暗；菜单项与工具栏图标双向同步，正常关闭窗口自动恢复设备原来的息屏超时与屏幕亮度。
- **反向控制与按键模拟**：鼠标点击/滑动注入、键盘输入、中文输入法文本上屏、音量加减、返回、Home、多任务、电源键与重启设备。
- **顺手的外设交互**：右键点击即手机返回键；鼠标滚轮或触控板双指滚动自动转换为页面触摸滑动（合并高频滚动事件并分步下发）。
- **低延迟输入队列**：原生 `shim/hdc` 拦截鼠标/触控/按键 `uinput` 指令写入本地队列，由后台 `hdc-worker` 合并连发指令并顺序下发，避免阻塞 Swing 界面线程；按目标芯片现场编译 shim，不会触发跨架构 `Bad CPU type in executable` 错误。
- **投屏通道自愈**：macOS 启动器自动清理上次异常退出残留的设备端投屏守护进程与失效端口转发（若检测到其它活跃会话占用则提示而不强杀）。
- **原生 Dock 图标**：应用内设置窗口与 Dock 图标，无需额外复制运行时。
- **截图与录屏**：全屏 JPEG 截图、鼠标拖拽框选区域截图、MP4 视频录制（切换设备、切图片流或分辨率变化时自动停止保存）。
- **控件树查看与 Layout 导入导出**：查看控件 XPath、点击坐标与范围，支持模糊匹配定位与 JSON 文件导入分析（也可直接拖入图片/JSON 到窗口）。
- **中英文双语切换**：菜单 →「语言 / Language」即时切换界面语言。
- **远程 IP 管理**：支持添加/移除无线调试设备的 `IP:端口` 并刷新连接。

## 成品下载与安装（macOS 零安装版）

在 GitHub 的 [Releases](../../releases) 页面下载对应芯片的安装镜像（已内置 Zulu JRE 17、`hdc` 与 FFmpeg 原生解码库，无需预装 JDK 或 DevEco Studio；JRE 17 同时保证 Retina 高清屏下界面清晰渲染）：

| 文件名 | 适用机型 |
| --- | --- |
| `HOScrcpy-1.0.3-macOS-Intel.dmg` | Intel 处理器（x86_64）Mac |
| `HOScrcpy-1.0.3-macOS-ARM64.dmg` | Apple Silicon（M1/M2/M3/M4 等，arm64）Mac |

首次打开方法（应用未做 Apple 付费开发者签名，属正常现象）：

1. 双击挂载 DMG，推荐直接右键 `安装并首次打开.command` →「打开」：脚本会自动把 `HOScrcpy.app` 拷入 `/Applications`、清除下载隔离属性并启动。
2. 或手动把 `HOScrcpy.app` 拖进 `Applications` 文件夹，首次右键「打开」；若提示无法验证开发者，可在终端执行 `xattr -cr /Applications/HOScrcpy.app`。

应用配置与临时文件保存在 `~/.hoscrcpy/` 目录下。

## 从源码编译运行

### 环境要求

- JDK 8 或更高（需配置 `JAVA_HOME`；macOS 建议 JDK 9+ 运行以获得 Retina 高清渲染）与 Maven 3.6+
- 本机 `PATH` 中可执行 `hdc`（可从 DevEco Studio 内置 SDK 的 `default/openharmony/toolchains` 目录或 OpenHarmony SDK 的 `toolchains` 目录获取；使用上面的零安装 DMG 则无需配置）

### 编译步骤

工程已默认同时引入 `windows-x86_64`、`macosx-x86_64` 和 `macosx-arm64` 的 FFmpeg 原生依赖，无需手动修改 `pom.xml`：

```bash
mvn clean package
```

打包后 `maven-resources-plugin` 会自动把 SDK 依赖拷到 `target/lib/` 目录：

```
target/
├── HOScrcpy-1.0-SNAPSHOT.jar          # 主程序（shade 打包，manifest 已指定 Main-Class 与 Class-Path）
└── lib/
    └── hosScrcpy-1.0.20-beta.jar      # hoscrcpy SDK（含大小写敏感类名，单独外置加载）
```

运行：

```bash
java -jar target/HOScrcpy-1.0-SNAPSHOT.jar
```

> 注意：`hosScrcpy` jar 内部存在仅大小写不同的类名（如 `G.class` / `g.class`），因此保持外置 `lib/` 加载，不要强行合入同一个 uber-jar。

## 构建 macOS 全内置 DMG

`packaging/macos/` 提供了完整的零安装打包脚本（JRE 与官方 `hdc` 二进制体积较大且分架构，作为构建输入不纳入 git 仓库）：

- `build_dmg.sh`：按 `--arch` 裁剪主 jar 中另一架构的 FFmpeg 原生库，现场用 `clang -arch` 编译对应架构的输入 shim，内置 JRE 与 `hdc` 并生成启动器（含输入队列、通道自愈、去隔离安装脚本）。
- `hdc.c` / `hdc-worker`：输入指令异步队列的原生代理与后台合并下发器。
- `AppIcon.icns`：应用图标。

准备对应架构的 Zulu JRE 8 目录（含 `bin/java`）与官方 `hdc` 目录（含 `hdc` 及 `libusb_shared.dylib`）后执行：

```bash
./packaging/macos/build_dmg.sh \
  --arch x86_64 \
  --jar target/HOScrcpy-1.0-SNAPSHOT.jar \
  --sdk-jar target/lib/hosScrcpy-1.0.20-beta.jar \
  --jre /path/to/x64-jre \
  --hdc /path/to/x64-hdc-dir \
  --out HOScrcpy-1.0.3-macOS-Intel.dmg
```

Apple Silicon 版本将 `--arch` 改为 `arm64`、`--jre`/`--hdc` 指向 arm64 版本即可。

## 手机端准备

1. HarmonyOS NEXT 手机开启「开发者模式」与「USB 调试」，数据线连接电脑并在手机上确认调试授权。
2. 用 `hdc list targets` 确认能识别设备（macOS 零安装包内置命令为 `HOScrcpy.app/Contents/Resources/tools/hdc/hdc -s 127.0.0.1:8710 list targets`）。
3. 打开应用左上角下拉框选择设备，点击「进入投屏」。无线调试可在「菜单 → 管理远程IP」添加 `IP:端口` 后刷新。

## 工程目录说明

```
.
|-- src/main/java
|   |-- forms/                 # 主窗口、设置、远程IP管理、控件导入与录屏面板
|   |-- utils/                 # 配置读写、按键映射、国际化与回调
|   |-- utils/swing/           # MultiFunctionLabel 画面渲染、HoStyle 扁平图标与样式
|   `-- Main.java              # 程序入口
|-- src/main/resources
|   |-- i18n/                  # 中英文文案 properties
|   `-- libs/                  # hosScrcpy-1.0.20-beta.jar（SDK 依赖，已被 git 跟踪）
|-- web_demo/                  # 基于 WebSocket + jmuxer 的浏览器投屏示例（旧版 SDK 示例）
|-- packaging/macos/           # macOS 零安装 DMG 打包脚本、原生输入代理与图标
`-- pom.xml                    # Maven 与 shade 打包配置
```

hoscrcpy API 文档可参考上游：[hoscrcpy API 介绍](https://gitcode.com/OpenHarmonyToolkitsPlaza/HOScrcpy/blob/main/hoscrcpy%20API%E4%BB%8B%E7%BB%8D.md)。

## 上游来源与致谢

本仓库是基于以下上游开源项目派生的二次开发作品。为尊重每一位贡献者的署名权，本仓库**完整保留了上游的 git 提交历史**，未改写、删除或冒充任何他人提交的署名，可通过 `git log` / `git shortlog -sne` 查看全链路贡献记录。

| 阶段 | 仓库 | 时间与贡献 |
| --- | --- | --- |
| 原始项目 | [OpenHarmonyToolkitsPlaza/HOScrcpy](https://gitcode.com/OpenHarmonyToolkitsPlaza/HOScrcpy)(GitCode) | 2024-09 起，OpenHarmony 鸿蒙开发工具广场发布的鸿蒙远程真机工具原始项目，MIT License |
| 社区延续 | [jie357059570/HOScrcpy](https://gitcode.com/jie357059570/HOScrcpy)(GitCode) | 2024-11 至 2026-03，社区开发者基于原始项目的延续维护版本 |
| 功能增强版 | [qq_19388883/HOScrcpy](https://gitcode.com/qq_19388883/HOScrcpy)(GitCode，"鸿蒙远程真机工具") | 2026-12，新增屏幕录制、中英文国际化、截图按钮等功能 |
| 本仓库 | [qianku/HOScrcpy](https://github.com/qianku/HOScrcpy)(GitHub) | 2026-12 起，重构 HoKit 风格桌面交互、低延迟输入异步队列、投屏通道自愈、投屏参数设置界面与 macOS 零安装分发打包 |

需要说明的是：上述社区阶段的功能（屏幕录制、中英文国际化、远程 IP 管理、设置面板等）其后亦被合并收录进官方仓库 main 分支——截至官方 `v1.0.18-beta` 发布时，官方仓库提交历史中包含 jie357059570 的 22 个提交与 qq_19388883 的 19 个提交，这些贡献同时属于官方项目的组成部分。本仓库代码经由上述衍生链路获取并保留了各阶段的完整署名信息；无论以官方仓库还是社区衍生仓库为获取来源，MIT 许可证要求的贡献者版权声明与许可文本均同等适用，故本仓库一并保留全部上游归属。

对上游各阶段的作者与贡献者表示感谢。

### 许可合规说明

- 上游原始项目采用 **MIT License**，本仓库同样采用 [MIT License](./LICENSE) 发布，符合其"衍生副本必须附带原版权声明与许可文本"的要求。
- 依据 MIT 条款分发本软件的任何副本(含二进制打包版)时，请保留 `LICENSE` 文件中的原始版权声明 `Copyright (c) OpenHarmonyToolkitsPlaza and HOScrcpy contributors` 以及本节的上游归属信息。
- 本仓库的"增强版"仅指在上述 MIT 授权范围内进行的修改与再分发，不代表上游项目对本仓库改动背书。

## 第三方组件与开源许可

本项目代码遵循 [MIT License](./LICENSE)，原项目版权归 OpenHarmonyToolkitsPlaza 及原贡献者所有。打包分发的二进制中涉及以下第三方组件，各自遵循其原始许可证：

- **hosScrcpy SDK**：来自上游 HOScrcpy 发行版。
- **OpenHarmony hdc / libusb**：来自 OpenHarmony 官方 SDK 工具链（hdc 遵循 Apache-2.0，libusb 遵循 LGPL-2.1）。
- **Azul Zulu JRE 17**：遵循 GPLv2 with Classpath Exception。
- **FFmpeg / JavaCV（Bytedeco）**：FFmpeg 遵循 LGPL/GPL，本项目仅原样打包未修改的官方预编译库。

## 问题与反馈

使用过程中如遇到设备识别、分辨率适配或按键注入问题，欢迎在 Issues 中反馈（请注明设备系统版本、Mac 芯片架构与复现步骤）。
