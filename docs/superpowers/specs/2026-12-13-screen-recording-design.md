# 屏幕录制功能设计（视频流 → MP4）

日期：2026-12-13 · 状态：待审批 · 方案：A（原始流直接封装，用户已选定）

## 1. 意图与背景

HOScrcpy 目前只能实时观看投屏画面，无法留存。用户需要在**视频流投屏进行中**录制屏幕，保存为 **MP4** 文件，用于缺陷留证、演示回放等场景。工具卖点是"帧率持平真机"，录制必须无损保留原始画质与帧率，因此选择**直接封装原始 H.264 流**（scrcpy 官方同款做法），不做重编码。

## 2. 目标 / 非目标 / 反目标

**目标**
- 视频流投屏状态下可开始/停止录制，产出可独立播放的 H.264 MP4（无声）
- 画质零损失、帧率与设备流一致、CPU 占用可忽略
- 异常路径（停止投屏/断连/降级图片流/分辨率变化）自动收尾，已录内容不丢

**非目标**
- 音频（SDK 流为纯视频，能力边界）
- 图片流模式录制、未投屏录制
- 暂停/恢复、多文件分段、录制回放编辑
- `RecordPanel`（操作步骤录制空壳）不在本次范围
- UI 美化（用户已明确搁置）

**反目标（即使技术成功也算失败）**
- 录制导致投屏卡顿/掉帧（写入必须轻量，阻塞不得影响解码渲染链路）
- 产出的 MP4 无法被常见播放器（VLC/Windows 媒体播放器/ffplay）播放
- 异常退出产生 0 字节或损坏文件且无提示

## 3. 约束

- Java 8 语法；仅用现有依赖（JavaCV/FFmpeg 1.5.9 的 `avformat/avcodec/avutil` 绑定），**不新增依赖**
- 不引入测试框架（沿用一次性测试脚本做法）
- 码流 tapped 点：`MainForm.decodeH264()` 中 `av_parser_parse2` 产出的完整 Annex-B NAL 包（SDK 回调线程）
- SDK 1.0.20 提供 `requestIDRFrame()`（已用 javap 验证存在），可强制立即出关键帧
- MP4 容器不支持中途变更分辨率；设备默认 I 帧间隔 2000ms

## 4. 方案对比（已决策）

| 方案 | 结论 |
|------|------|
| **A. avformat 直接封装原始 H.264**（选定） | 零损画质/帧率，CPU≈0；复杂度集中在独立录制器类 |
| B. FFmpegFrameRecorder 重编码已解码帧 | 实现最简但 CPU 高、画质一代损失、帧率受限——与工具定位冲突，弃 |

## 5. 设计

### 5.1 新类 `utils/ScreenRecorder.java`（核心，~200 行）

职责：接收 Annex-B NAL → 封装 MP4。生命周期 `start(File) → feed(nal, width, height) → stop()`，方法加锁（feed 在 SDK 回调线程，start/stop 在 EDT）。

- **起录条件**：缓存收到的 SPS(7)/PPS(8)，遇到第一个 IDR(5) 才写文件头；此前 feed 只缓存不写。start 时由 MainForm 调 `requestIDRFrame()` 促使立即出关键帧
- **extradata**：用 SPS/PPS 自行构建 AVCC 格式（不依赖 movenc 的 Annex-B 兼容行为）
- **NAL 转换**：剥离开头码 → 4 字节大端长度前缀 + NAL 负载（MP4 要求）
- **时间戳**：流无 PTS，用墙钟生成；`time_base=1/1000000`，`pts=dts=max(当前微秒, 上一包+1)` 保证严格单调（同帧多 NAL 各成一样本，µs 级漂移可忽略；设备流为低延迟 IPPP，无 B 帧，pts=dts 安全）
- **分辨率**：由 MainForm 传入 `codecCtx.width()/height()`（首个 IDR 解码后即已知），写入 codecpar
- **收尾**：`av_write_trailer → avio_closep → avformat_free_context`，释放 extradata/packet；stop 幂等
- **错误**：avio_open 失败抛异常给 UI 弹窗；写入失败自动 stop 并上报

### 5.2 MainForm 接线

- 新增字段 `ScreenRecorder recorder`、`boolean usingImageStream`（进入图片流模式置 true，视频流启动置 false；现有代码仅靠 lblTip 区分，改为显式状态）
- `decodeH264` 解析出 NAL 后（解码成功分支）旁路 `recorder.feed(...)`；`hadScreenSizeChange` 分支先自动 stop 再走原逻辑
- 自动 stop 触发点：停止投屏按钮、`onException`（含降级图片流）、设备断连、分辨率变化——统一走 `stopRecording(boolean auto)`，auto 时弹提示"录制已自动停止并保存"
- 图片流降级回调 `startScreenCaptureByImageMode` 内置 usingImageStream=true 并停录制

### 5.3 UI（不改 .form，代码动态添加，避免 GUI Designer XML 手术）

- `initButtons()` 中创建 `JToggleButton btnRecord`（文本"录制"，tooltip"录制屏幕为MP4"），按现有 GridBagConstraints 风格追加到 controlPanel 末尾行
- **可用性**：仅 `投屏中 && !usingImageStream` 时 enabled；其余状态禁用（含图片流模式）
- 录制中：文本变"停止录制 HH:mm:ss"（Swing Timer 每秒刷新）、前景红色
- 点击流程：`JFileChooser` 保存对话框（默认目录 `<user.dir>/recordings` 自动创建，默认名 `HOScrcpy_<sn>_<yyyyMMdd_HHmmss>.mp4`）→ `recorder.start` + `requestIDRFrame()` → 计时；再点 → stop → 提示保存路径
- 图标暂用文字（resources/pic 无录制图标，不新增资源）

## 6. 测试策略（TDD，先红后绿）

无设备依赖的端到端测试（一次性脚本，真实代码）：
1. 用 JavaCV FFmpegFrameRecorder 现场编码一段测试 H.264 Annex-B 流（含 SPS/PPS/IDR/P 帧）作为输入源
2. **RED→GREEN**：喂给 ScreenRecorder → 断言 MP4 生成、avformat 可打开、流编码=H264、分辨率正确、可解码出全部帧
3. 关键帧等待：先喂 P 帧 NAL 不产生文件头，SPS/PPS+IDR 到达后才落盘
4. stop 幂等、未 start 时 feed 无副作用
5. 手工验收（模拟器 127.0.0.1:5555 在线）：真实投屏录制 10s → VLC 播放；录制中停止投屏/旋转屏幕 → 自动保存且有提示；图片流模式按钮禁用

## 7. 留给实现者的自由度

- avformat API 的具体 JavaCPP 调用形态（PointerPointer 重载等）
- NAL 缓存数据结构、计时器实现细节
- 按钮在 controlPanel 的具体 grid 位置（与现有按钮风格一致即可）

## 8. 风险与对策

| 风险 | 对策 |
|------|------|
| 同帧多 NAL 时间戳单调性 | max(now, last+1) 策略，测试用多 slice 流验证 |
| 首个 IDR 前长时间无画面（静止屏幕） | requestIDRFrame() 强制关键帧 |
| 录制中旋转屏幕 | 自动 stop 保存 + 提示（明确非目标：不做分段续录） |
| feed 阻塞拖慢解码 | 仅内存拷贝+写盘，锁粒度小；写入失败立即停 |
| MP4 兼容性 | 自构建 AVCC extradata；测试断言可解码 |