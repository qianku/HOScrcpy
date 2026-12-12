# 屏幕录制（视频流→MP4）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 视频流投屏进行中可录制屏幕，原始 H.264 流直接封装为可独立播放的 MP4（无损、零重编码）。

**Architecture:** 新类 `utils.ScreenRecorder` 在 `MainForm.decodeH264()` 的 NAL 解析点旁路接流，用 JavaCPP 的 avformat API 封装 MP4；MainForm 动态添加录制按钮（不改 .form），管理可用性门控、计时显示与四类自动停止钩子。

**Tech Stack:** Java 8、JavaCV/JavaCPP/FFmpeg 1.5.9（已有依赖）、Swing。测试为无框架 plain-main 脚本。

**Spec:** `docs/superpowers/specs/2026-12-13-screen-recording-design.md`

## Global Constraints

- Java 8 语法；**不新增任何依赖**；UI 文案中文，与现有风格一致
- **不修改任何 `.form` 文件**；录制按钮代码动态添加
- **禁止将 MainForm javac 产物写入 `target\classes`**（会覆盖 IDEA 织入的 `$$$setupUI$$$`）；MainForm 编译验证输出到临时目录；最终运行构建由用户在 IDEA 执行 Rebuild Project
- `ScreenRecorder` 所有 public 方法 `synchronized`（feed 在 SDK 回调线程，start/stop 在 EDT）
- 测试放 `src/test/java/`，plain main + `check(boolean, String)` 断言风格（参照 `HdcFixTest`），失败 exit(1) 并打印 `RESULT: FAIL`
- 提交信息沿用仓库风格（中文、"1." 前缀）；每次提交只 add 本任务文件（仓库中已有未提交的 pom/hdc 修复，不属于本计划）
- 环境：JDK `D:\02.env\jdk\corretto21\bin`；M2 `C:\Users\Administrator\.m2\repository`；工作目录 `D:\01.code\HOScrcpy`
- FFmpeg 类路径（下称 `$ffcp`，PowerShell）：
```powershell
$jdk='D:\02.env\jdk\corretto21\bin'; $m2="$env:USERPROFILE\.m2\repository"
$ffcp="$m2\org\bytedeco\javacpp\1.5.9\javacpp-1.5.9.jar;$m2\org\bytedeco\javacv\1.5.9\javacv-1.5.9.jar;$m2\org\bytedeco\ffmpeg\6.0-1.5.9\ffmpeg-6.0-1.5.9.jar;$m2\org\bytedeco\ffmpeg\6.0-1.5.9\ffmpeg-6.0-1.5.9-windows-x86_64.jar"
```

## Review Focus

1. **任意 chunk 边界**：SDK onData 的分块可能含多个 NAL 或半个 NAL → feed 必须跨调用缓冲、按起始码切分（Task 1 用原始 4KB 块喂入覆盖）
2. **sn 含冒号**（模拟器 `127.0.0.1:5555`）→ 默认文件名必须把 `:` 替换为 `_`，否则 Windows 保存失败（Task 3）
3. **关键帧永不到达**（静止屏幕）→ stop 返回 null、不产生文件、UI 明确提示（Task 2）
4. **写入失败**（非法路径/磁盘错误）→ takeError  surfaced、自动收尾、UI 复位（Task 2）
5. **生命周期误用**（未 start 先 feed、重复 stop、stop 后 feed）→ 无异常无副作用（Task 2）

---

### Task 1: ScreenRecorder 核心封装（happy path）

**Files:**
- Create: `src/main/java/utils/ScreenRecorder.java`
- Test: `src/test/java/ScreenRecorderTest.java`

**Interfaces:**
- Produces（Task 2/3 依赖的精确签名）:
```java
package utils;
public class ScreenRecorder {
    public ScreenRecorder();
    public synchronized void start(File outputFile);   // 置 recording；文件头延迟到 SPS/PPS+IDR 齐备才写
    public synchronized void feed(byte[] annexBChunk, int width, int height);
    public synchronized File stop();                   // 收尾；返回已保存文件；从未写头则返回 null
    public synchronized boolean isRecording();
}
```

- [ ] **Step 1: 写失败测试**

`ScreenRecorderTest.java`：main + check 骨架；helper `generateH264(File out, int w, int h, int frames)` 用 `FFmpegFrameRecorder(out, w, h)`，`setVideoCodec(AV_CODEC_ID_H264)`、`setFormat("h264")`、`setFrameRate(30)`、`setGopSize(10)`，用 `Java2DFrameConverter` 把每帧变化的 BufferedImage（渐变色块）转 Frame 录制 frames 帧后 stop。

测试 `happyPath`：generateH264(临时文件, 320, 240, 60) → `ScreenRecorder r = new ScreenRecorder(); r.start(mp4File)` → 按 **4096 字节原始块**读 h264 文件逐块 `r.feed(chunk, 320, 240)` → `File f = r.stop()`。断言：
- `f != null && f.exists() && f.length() > 0`
- `avformat_open_input(new AVFormatContext(null), f.getPath(), null, (AVDictionary) null) >= 0` 且 `avformat_find_stream_info >= 0`
- 视频流 `codecpar().codec_id() == AV_CODEC_ID_H264`、`width()==320`、`height()==240`
- 用 avcodec H264 解码器遍历 `av_read_frame` 全部 packet 解码，**帧数 == 60**
- 收尾 `avformat_close_input`

- [ ] **Step 2: 运行确认 RED**

```powershell
& "$jdk\javac.exe" -encoding UTF-8 -cp "target\classes;$ffcp" -d target\test-classes src\test\java\ScreenRecorderTest.java
```
预期：编译失败 `cannot find symbol: class ScreenRecorder`（新类的预期红）。

- [ ] **Step 3: 最小实现 ScreenRecorder**

内部状态：`recording/headerWritten`、`ByteArrayOutputStream pending`、`byte[] sps/pps`、`headerW/headerH`、`oc/st/pkt`、`t0Nanos/lastPts`、`outputFile`。

**feed 算法**（签名与测试不能确定的部分）：chunk 追加进 pending；循环扫描起始码（`00 00 01` 或 `00 00 00 01`）切出**完整** NAL，尾部不完整片段留在 pending 跨调用续接。每个 NAL：`type = payload[0] & 0x1F`；type 7/8 缓存为 sps/pps；未写头时仅当 `type==5 且 sps/pps 齐备` 才 writeHeader（其余 NAL 丢弃）；已写头则 writeNal。

**AVCC extradata 字节布局**（sps/pps 为含 NAL 头、去起始码的负载）：
```
[0]=0x01 [1]=sps[1] [2]=sps[2] [3]=sps[3] [4]=0xFF [5]=0xE1
[6..7]=sps长度(BE) [8..]=sps | 0x01 | pps长度(BE,2字节) | pps
```

**avformat 调用序列**（JavaCPP 出参风格已用 javap 验证）：
```java
AVFormatContext oc = new AVFormatContext(null);
avformat_alloc_output_context2(oc, null, "mp4", file.getAbsolutePath());
AVStream st = avformat_new_stream(oc, null);
st.codecpar().codec_type(AVMEDIA_TYPE_VIDEO).codec_id(AV_CODEC_ID_H264)
  .format(AV_PIX_FMT_YUV420P).width(w).height(h);
BytePointer ex = new BytePointer(av_mallocz(avcc.length + AV_INPUT_BUFFER_PADDING_SIZE));
ex.put(avcc, 0, avcc.length);
st.codecpar().extradata(ex).extradata_size(avcc.length);   // extradata 由 avformat_free_context 释放，勿手动 free
st.time_base().num(1).den(1000000);
AVIOContext pb = new AVIOContext(null);
avio_open(pb, path, AVIO_FLAG_WRITE);  oc.pb(pb);
avformat_write_header(oc, (PointerPointer) null);          // 成功后 t0Nanos = System.nanoTime()
```
**writeNal**：去起始码 → `4字节大端长度 + 负载`；`av_new_packet(pkt, len)` → `pkt.data().put(bytes)` → `pts=dts=av_rescale_q(max(经过微秒, lastPts+1), 微秒time_base, st.time_base())`（保证严格单调，同帧多 NAL 各成样本）→ `stream_index(0)` → `av_interleaved_write_frame(oc, pkt)` → `av_packet_unref(pkt)`。

**stop**：flush pending 尾部 NAL → 若 headerWritten：`av_write_trailer(oc); avio_closep(oc.pb()); avformat_free_context(oc)` → recording=false → 返回 outputFile（未写头返回 null）。

本任务只做 happy path；错误捕获/分辨率检测/生命周期守卫留给 Task 2（先红后绿）。

- [ ] **Step 4: 运行确认 GREEN**

```powershell
& "$jdk\javac.exe" -encoding UTF-8 -cp $ffcp -d target\classes src\main\java\utils\ScreenRecorder.java
& "$jdk\javac.exe" -encoding UTF-8 -cp "target\classes;$ffcp" -d target\test-classes src\test\java\ScreenRecorderTest.java
& "$jdk\java.exe" -cp "target\test-classes;target\classes;$ffcp" ScreenRecorderTest
```
预期：`RESULT: PASS`（解码帧数 60）。

- [ ] **Step 5: Commit**

```powershell
git add src/main/java/utils/ScreenRecorder.java src/test/java/ScreenRecorderTest.java
git commit -m "1.新增屏幕录制核心ScreenRecorder:原始H.264流直接封装MP4"
```

---

### Task 2: ScreenRecorder 边界行为

**Files:**
- Modify: `src/main/java/utils/ScreenRecorder.java`
- Test: `src/test/java/ScreenRecorderTest.java`（追加测试）

**Interfaces:**
- Consumes: Task 1 的 4 个方法
- Produces（Task 3 依赖）: `public synchronized Throwable takeError();` // 取出并清空最近错误；无错误返回 null

- [ ] **Step 1: 追加 5 个失败测试**

- `noKeyframeNoFile`：从测试流中过滤掉 type==5 的 NAL 后喂入 → `stop()==null`、mp4 文件不存在
- `feedBeforeStartNoop`：不 start 直接 feed → 无异常、无文件产生
- `doubleStopIdempotent`：happy path stop 后再次 stop → 返回 null、无异常
- `writeErrorSurfaced`：`start(new File(不存在的目录, "x.mp4"))` → 喂完整流 → `takeError()!=null`、`isRecording()==false`
- `resolutionChangeAutoStop`：喂完整 320x240 流后，再 feed 任一 NAL 但传 `640,480` → `isRecording()==false`、`stop()` 返回非 null 且文件可解码、`takeError().getMessage()` 含 "分辨率"

- [ ] **Step 2: 运行确认 RED**（命令同 Task 1 Step 4 后两条）预期：新增 5 项 FAIL。

- [ ] **Step 3: 最小实现**

- 生命周期守卫：feed/stop 在未 recording 时直接 return（stop 返回 null）
- 新增 `Throwable lastError` + `takeError()`（取出即清空）
- writeHeader 的 avio_open/write_header 返回 <0、writeNal 的 write 返回 <0：捕获为 lastError（IOException，含 av_err2str 或 ret 码）并内部收尾
- feed 已写头且 `(width,height) != (headerW,headerH)`：先正常 stop 保存，再置 `lastError = new IOException("设备分辨率变化，录制已自动停止")`
- feed 整体 try/catch：任何异常 → lastError + 内部收尾，不向解码线程抛出

- [ ] **Step 4: 运行确认 GREEN**：全部测试（含 Task 1）`RESULT: PASS`。

- [ ] **Step 5: Commit**

```powershell
git add src/main/java/utils/ScreenRecorder.java src/test/java/ScreenRecorderTest.java
git commit -m "1.屏幕录制边界处理:关键帧等待/生命周期守卫/写入错误/分辨率变化自动停止"
```

---

### Task 3: MainForm 接线（按钮/门控/计时/自动停止）

**Files:**
- Modify: `src/main/java/forms/MainForm.java`（唯一改动的产品文件；**不改 .form**）

**Interfaces:**
- Consumes: `ScreenRecorder` 全部 6 方法（Task 1/2）；SDK `hosRemoteDevice.requestIDRFrame()`（1.0.20 已验证存在）

- [ ] **Step 1: 字段与按钮**

新增字段：
```java
private final ScreenRecorder screenRecorder = new ScreenRecorder();
private boolean usingImageStream = false;
private JToggleButton btnRecord;
private javax.swing.Timer recordTimer;
private long recordStartMillis;
```
`initButtons()` 末尾创建 `btnRecord = new JToggleButton("录制")`，tooltip "录制屏幕为MP4"，`setMargin(new Insets(2,4,2,4))`，初始 `setEnabled(false)`；以 `GridBagConstraints(gridx=0, gridy=7, fill=HORIZONTAL, weightx=0, weighty=0)` 加入 controlPanel（现有按钮占 row0-5、vspacer 占 row6，录制按钮位于竖条最底部）。

新增 `updateRecordButton()`：`btnRecord.setEnabled(hosRemoteDevice != null && multiFunctionLabel.isScreenCapturingMode() && !usingImageStream)`；在以下位置调用：`startScreenCapture` 末尾、`startScreenCaptureByImageMode` 入口、`btnScreenCaptureListener` 停止分支、`newSoScreenCallBack.onException` 末尾、`onReady`。

- [ ] **Step 2: 录制监听与 stopRecording**

btnRecord ActionListener：
- 录制中 → `stopRecording(false, null)`
- 否则：`JFileChooser` 保存对话框；默认目录 `new File(System.getProperty("user.dir"), "recordings")`（mkdirs）；默认文件名 `"HOScrcpy_" + device.getSn().replace(':', '_') + "_" + new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date()) + ".mp4"`（**冒号必须替换**，模拟器 sn 为 127.0.0.1:5555）；确认后 `screenRecorder.start(file)` → `hosRemoteDevice.requestIDRFrame()` → `recordStartMillis = System.currentTimeMillis()` → 按钮前景红、文本"停止录制 00:00" → `recordTimer = new javax.swing.Timer(1000, ...)` 每秒刷新 `停止录制 mm:ss` 并 start

新增 `private void stopRecording(boolean auto, String reason)`：未录制直接 return；`File f = screenRecorder.stop()`；timer 停止、按钮复位（文本"录制"、前景黑）；弹窗：f!=null → `(auto?"录制已自动停止并保存: ":"录制已保存: ") + f.getAbsolutePath()`，reason 非空附后；f==null → "录制已停止，未生成文件（未捕获到关键帧）"。

- [ ] **Step 3: 解码链路旁路与自动停止钩子**

`decodeH264` 中 `if (avcodec_receive_frame(...) == 0) {...}` 块之后、`hadScreenSizeChange` 判断之前插入：
```java
if (screenRecorder.isRecording()) {
    byte[] nal = new byte[pktSize.get()];
    tempBp.get(nal);
    screenRecorder.feed(nal, codecCtx.width(), codecCtx.height());
    Throwable err = screenRecorder.takeError();
    if (err != null) {
        SwingUtilities.invokeLater(() -> stopRecording(true, err.getMessage()));
    }
}
```
（分辨率变化由 ScreenRecorder 自检测并经 takeError 上报，**不依赖** `hadScreenSizeChange`——该标志现有代码从不复位，属已知缺陷，本次不修。）

自动停止钩子（均由 isRecording 守卫）：
- `startScreenCapture` 入口（切换设备）：`stopRecording(true, "切换设备")`；视频流分支置 `usingImageStream = false`
- `btnScreenCaptureListener` 停止分支（`hosRemoteDevice = null` 之前）：`stopRecording(true, null)`
- `newSoScreenCallBack.onException` 两个复位分支：`stopRecording(true, null)`
- `startScreenCaptureByImageMode` 入口：`usingImageStream = true; stopRecording(true, "已切换图片流模式")`

- [ ] **Step 4: 编译验证（输出到临时目录，严禁写入 target\classes）**

```powershell
$m2="$env:USERPROFILE\.m2\repository"; $jdk='D:\02.env\jdk\corretto21\bin'
$cp="target\classes;src\main\resources\libs\hosScrcpy-1.0.20-beta.jar;$ffcp;$m2\org\apache\commons\commons-lang3\3.12.0\commons-lang3-3.12.0.jar;$m2\com\fasterxml\jackson\core\jackson-core\2.15.2\jackson-core-2.15.2.jar;$m2\com\fasterxml\jackson\core\jackson-databind\2.15.2\jackson-databind-2.15.2.jar;$m2\com\fasterxml\jackson\core\jackson-annotations\2.15.2\jackson-annotations-2.15.2.jar;$m2\com\formdev\flatlaf\3.6\flatlaf-3.6.jar"
& "$jdk\javac.exe" -encoding UTF-8 -cp $cp -d "$env:TEMP\opencode\mfcheck" src\main\java\forms\MainForm.java
```
预期：编译通过（warning 可接受）。同时重跑 `ScreenRecorderTest` 确认仍 PASS。

- [ ] **Step 5: Commit**

```powershell
git add src/main/java/forms/MainForm.java
git commit -m "1.屏幕录制UI接线:录制按钮/视频流门控/计时显示/四类自动停止"
```

---

### Task 4: 真机验收与文档

**Files:**
- Modify: `docs/项目架构说明与使用指南.md`

- [ ] **Step 1: 用户侧构建运行**

提示用户在 IDEA 执行 **Build → Rebuild Project** 后运行 `Main`（Swing UI Designer 插件已装；确保 IDEA 重启过以继承含 hdc 的 PATH）。

- [ ] **Step 2: 验收清单（模拟器 127.0.0.1:5555，用户操作）**

1. 进入投屏 → 录制按钮可用；未投屏/图片流模式 → 禁用
2. 点录制 → 保存对话框默认文件名**无冒号** → 录 10 秒（期间滑动屏幕）→ 停止 → 提示保存路径
3. 播放器打开 `recordings/*.mp4`：画面正常、时长≈10s、分辨率=设备分辨率
4. 录制中点"停止投屏" → 自动停止提示，文件可播放
5. 录制中旋转设备屏幕 → 自动停止提示（分辨率变化），文件可播放
6. 设置切图片流 → 重新投屏 → 按钮禁用，左上角图片流提示

- [ ] **Step 3: 更新使用文档**

功能表加"屏幕录制"行；目录结构加 `ScreenRecorder.java`；8.3 操作速查加录制操作（开始/停止/自动停止条件/保存位置/无声说明）；第 5 节模块详解补 ScreenRecorder 小节。

- [ ] **Step 4: Commit**

```powershell
git add docs/项目架构说明与使用指南.md
git commit -m "1.文档:屏幕录制功能架构与使用说明"
```