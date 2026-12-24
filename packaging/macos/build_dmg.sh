#!/bin/bash
# 构建 macOS 全内置零安装 DMG（按目标芯片裁剪 jar、编译原生输入 shim）
# 用法示例：
#   ./packaging/macos/build_dmg.sh --arch x86_64 --jar target/HOScrcpy-1.0-SNAPSHOT.jar \
#     --sdk-jar target/lib/hosScrcpy-1.0.20-beta.jar --jre /path/to/jre --hdc /path/to/hdc_dir \
#     --out HOScrcpy-1.0.3-macOS-Intel.dmg
set -euo pipefail

ARCH=""
JAR=""
SDK_JAR=""
JRE_HOME=""
HDC_DIR=""
OUT_DMG=""
WORK_DIR=""

while [ $# -gt 0 ]; do
  case "$1" in
    --arch) ARCH="$2"; shift 2 ;;
    --jar) JAR="$2"; shift 2 ;;
    --sdk-jar) SDK_JAR="$2"; shift 2 ;;
    --jre) JRE_HOME="$2"; shift 2 ;;
    --hdc) HDC_DIR="$2"; shift 2 ;;
    --out) OUT_DMG="$2"; shift 2 ;;
    --work-dir) WORK_DIR="$2"; shift 2 ;;
    *) echo "unknown option: $1" >&2; exit 1 ;;
  esac
done

case "$ARCH" in
  x86_64) ARCH_LABEL="Intel (x86_64)"; ARCH_HINT="x86_64"; MINOS="10.13"; OTHER_MACOS="macosx-arm64" ;;
  arm64)  ARCH_LABEL="Apple Silicon (arm64)"; ARCH_HINT="arm64"; MINOS="11.0"; OTHER_MACOS="macosx-x86_64" ;;
  *) echo "--arch must be x86_64 or arm64" >&2; exit 1 ;;
esac

for f in "$JAR" "$SDK_JAR" "$JRE_HOME/bin/java" "$HDC_DIR/hdc"; do
  if [ ! -f "$f" ]; then echo "missing required input: $f" >&2; exit 1; fi
done

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
if [ -z "$WORK_DIR" ]; then
  WORK_DIR="$(mktemp -d /tmp/hoscrcpy_pkg_${ARCH}_XXXXXX)"
  trap 'rm -rf "$WORK_DIR"' EXIT
fi
STAGE="$WORK_DIR/stage"
APP="$STAGE/HOScrcpy.app"
RES="$APP/Contents/Resources"
rm -rf "$STAGE"
mkdir -p "$APP/Contents/MacOS" "$RES/app/lib" "$RES/tools/hdc" "$RES/shim" "$STAGE/../out"
OUT_DMG="$(mkdir -p "$(dirname "$OUT_DMG")" && cd "$(dirname "$OUT_DMG")" && pwd)/$(basename "$OUT_DMG")"

# 1) 按目标架构裁剪 FFmpeg 原生库
cp "$JAR" "$WORK_DIR/app.jar"
zip -q -d "$WORK_DIR/app.jar" "org/bytedeco/ffmpeg/${OTHER_MACOS}/*"
cp "$WORK_DIR/app.jar" "$RES/app/HOScrcpy.jar"
cp "$SDK_JAR" "$RES/app/lib/hosScrcpy-1.0.20-beta.jar"

# 2) 内置 JRE 与官方 hdc
ditto "$JRE_HOME" "$RES/jre"
rm -rf "$RES/jre/man"
cp -R "$HDC_DIR/." "$RES/tools/hdc/"
chmod 755 "$RES/tools/hdc/hdc"
find "$RES/tools/hdc" -name "*.dylib" -exec chmod 755 {} \;
find "$APP" -name ".DS_Store" -delete

# 3) 按目标芯片现场编译原生输入 shim（避免把别的架构二进制塞进包里）
clang -arch "$ARCH" -mmacosx-version-min="$MINOS" -O2 -Wall \
  -o "$RES/shim/hdc" "$SCRIPT_DIR/hdc.c"
codesign --force --sign - "$RES/shim/hdc" >/dev/null 2>&1 || true
cp "$SCRIPT_DIR/hdc-worker" "$RES/shim/hdc-worker"
chmod 755 "$RES/shim/hdc" "$RES/shim/hdc-worker"
cp "$SCRIPT_DIR/AppIcon.icns" "$RES/AppIcon.icns"

# 4) Info.plist
cat > "$APP/Contents/Info.plist" <<'PLIST'
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>CFBundleName</key><string>HOScrcpy</string>
  <key>CFBundleDisplayName</key><string>鸿蒙投屏</string>
  <key>CFBundleExecutable</key><string>HOScrcpy</string>
  <key>CFBundleIdentifier</key><string>com.hoscrcpy.app</string>
  <key>CFBundleIconFile</key><string>AppIcon</string>
  <key>CFBundlePackageType</key><string>APPL</string>
  <key>CFBundleShortVersionString</key><string>1.0.3</string>
  <key>CFBundleVersion</key><string>1.0.3</string>
  <key>CFBundleInfoDictionaryVersion</key><string>6.0</string>
  <key>LSMinimumSystemVersion</key><string>10.13</string>
  <key>LSApplicationCategoryType</key><string>public.app-category.utilities</string>
  <key>NSHighResolutionCapable</key><true/>
  <key>NSSupportsAutomaticGraphicsSwitching</key><true/>
  <key>NSDocumentsFolderUsageDescription</key><string>保存投屏截图与录屏文件到文稿目录时需要访问。</string>
  <key>NSDesktopFolderUsageDescription</key><string>保存投屏截图与录屏文件到桌面时需要访问。</string>
  <key>NSDownloadsFolderUsageDescription</key><string>从下载目录读取图片或 Layout 文件时需要访问。</string>
</dict>
</plist>
PLIST

# 5) 启动器：内置 JRE/hdc + 输入异步队列 + 通道自愈 + Dock 图标
cat > "$APP/Contents/MacOS/HOScrcpy" <<'LAUNCH'
#!/bin/bash
DIR="$(cd "$(dirname "$0")" && pwd)"
RES="$(cd "$DIR/../Resources" && pwd)"
APP_ROOT="$(cd "$DIR/../.." && pwd)"
JAR="$RES/app/HOScrcpy.jar"
REAL_HDC="$RES/tools/hdc/hdc"
SHIM="$RES/shim"
DATA="$HOME/Library/Application Support/HOScrcpy"
LOG="$DATA/launch.log"
WORKDIR="$HOME/.hoscrcpy"

mkdir -p "$DATA" "$WORKDIR"
[ -f "$LOG" ] && [ "$(wc -c <"$LOG")" -gt 1048576 ] && mv -f "$LOG" "$LOG.old"
log() { printf '[%s] %s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$1" >>"$LOG"; }

/usr/bin/xattr -cr "$APP_ROOT" 2>/dev/null || true

export JAVA_HOME="$RES/jre"
export PATH="$RES/tools/hdc:/usr/local/bin:/opt/homebrew/bin:/usr/bin:/bin:/usr/sbin:/sbin"
"$REAL_HDC" list targets >/dev/null 2>&1 || true
"$REAL_HDC" -s 127.0.0.1:8710 list targets >/dev/null 2>&1 || true

# 输入指令异步代理：把 uinput 从 Swing 界面线程摘到后台队列。
# 先用 shim 跑一次真实 hdc version 做架构自检，不兼容则自动回退直连真实 hdc。
WORKER_PID=""
QDIR=""
cleanup() {
  if [ -n "$WORKER_PID" ]; then kill "$WORKER_PID" 2>/dev/null || true; fi
  if [ -n "$QDIR" ]; then rm -rf "$QDIR"; fi
}
trap cleanup EXIT INT TERM

if [ "${HOSCRCPY_NO_INPUT_SHIM:-}" != "1" ] && [ -x "$SHIM/hdc" ]; then
  export HOSCRCPY_REAL_HDC="$REAL_HDC"
  if HOSCRCPY_QUEUE_DIR="" "$SHIM/hdc" version >/dev/null 2>&1; then
    QDIR="$DATA/input-queue-$$"
    mkdir -p "$QDIR"
    export HOSCRCPY_QUEUE_DIR="$QDIR"
    export HOSCRCPY_WORKER="$SHIM/hdc-worker"
    export HOSCRCPY_ANCHOR="$$"
    export HOSCRCPY_ASYNC_UINPUT="-M -T -K"
    "$SHIM/hdc-worker" "$$" >/dev/null 2>&1 &
    WORKER_PID=$!
    for _ in 1 2 3 4 5 6 7 8 9 10; do [ -s "$QDIR/wpid" ] && break; sleep 0.01; done
    export PATH="$SHIM:$PATH"
    log "input shim enabled (hdc=$REAL_HDC worker=$WORKER_PID)"
  else
    log "warn: input shim self-check failed, falling back to real hdc directly"
  fi
fi

# 投屏通道自愈：清理上次强杀遗留的设备端 uitest 守护进程与失效 fport 转发；
# 若本地仍有其它活跃会话连着该端口，则不杀并弹窗提示先关闭占用方。
heal_cast_channel() {
  local waited=0
  while pgrep -f "java.*HOScrcpy.jar" >/dev/null 2>&1; do
    sleep 0.5; waited=$((waited + 1))
    [ "$waited" -ge 6 ] && break
  done
  [ "$waited" -gt 0 ] && log "heal: waited $((waited / 2))s for previous session to exit"

  local targets sn pids local remote dev port busy=0 idle_forwards=""
  targets="$("$REAL_HDC" list targets 2>/dev/null | tr -d '\r' | grep -E -v '^\[Empty\]$|^$')"
  [ -z "$targets" ] && { log "heal: no device online"; return; }

  while read -r dev local remote _; do
    case "$remote" in
      localabstract:scrcpy_grpc_socket|localabstract:uitest_socket) ;;
      *) continue ;;
    esac
    port="${local#tcp:}"
    if [ -n "$port" ] && lsof -nP -iTCP:"$port" -sTCP:ESTABLISHED 2>/dev/null \
         | awk 'NR>1 && $1 != "hdc"' | grep -q .; then
      log "keep[$dev]: $local -> $remote still in use"
      busy=1
    else
      idle_forwards="$idle_forwards$dev $local $remote
"
    fi
  done < <("$REAL_HDC" fport ls 2>/dev/null | tr -d '\r' | grep 'localabstract:')

  if [ "$busy" = 0 ]; then
    for sn in $targets; do
      pids="$("$REAL_HDC" -t "$sn" shell "ps -ef | grep 'uitest start-daemon' | grep -v grep" 2>/dev/null \
              | tr -d '\r' | awk '{print $2}' | grep -E '^[0-9]+$' | tr '\n' ' ')"
      [ -n "$pids" ] || continue
      "$REAL_HDC" -t "$sn" shell "kill -9 $pids" >/dev/null 2>&1
      log "heal[$sn]: cleared stale casting daemon(s) $pids"
    done
  else
    log "skip daemon kill: active casting session elsewhere"
    ( /usr/bin/osascript -e 'display dialog "投屏通道正被其它程序占用，设备端投屏服务同一时刻只能有一个。若本应用没有画面，请先关闭其它投屏程序的投屏窗口或退出该程序，再重新进入投屏。" with title "鸿蒙投屏 · 通道被占用" buttons {"知道了"} default button 1 giving up after 10' >/dev/null 2>&1 ) &
  fi

  while read -r dev local remote; do
    [ -n "$local" ] || continue
    "$REAL_HDC" -t "$dev" fport rm "$local" "$remote" >/dev/null 2>&1 \
      && log "heal[$dev]: removed stale forward $local -> $remote"
  done <<EOF
$idle_forwards
EOF
}

JAVA_BIN="$RES/jre/bin/java"
# 运行时需 JDK 9+（打包用 Zulu 17）：JDK 8 的 AWT 在 macOS 上不做 Retina 缩放，
# 即使 Info.plist 声明 NSHighResolutionCapable 也会整窗 1x 渲染被系统放大而发虚。

heal_cast_channel

cd "$WORKDIR" || exit 1
log "exec: $JAVA_BIN -jar $JAR (cwd=$WORKDIR)"
"$JAVA_BIN" -Xdock:name="HOScrcpy" -Xdock:icon="$RES/AppIcon.icns" -Dawt.useSystemAAFontSettings=on -Dswing.aatext=true -jar "$JAR" >>"$LOG" 2>&1
RC=$?
log "exit: code=$RC"
exit $RC
LAUNCH
chmod 755 "$APP/Contents/MacOS/HOScrcpy"

# 6) 外层备用入口：清除隔离属性并直接执行 .app 启动器
cat > "$STAGE/启动投屏.command" <<'SH'
#!/bin/bash
DIR="$(cd "$(dirname "$0")" && pwd)"
APP_ROOT="$DIR/HOScrcpy.app"
/usr/bin/xattr -cr "$APP_ROOT" 2>/dev/null || true
exec "$APP_ROOT/Contents/MacOS/HOScrcpy"
SH
chmod 755 "$STAGE/启动投屏.command"

ln -s /Applications "$STAGE/Applications"

cat > "$STAGE/安装并首次打开.command" <<'SH'
#!/bin/bash
DIR="$(cd "$(dirname "$0")" && pwd)"
SRC="$DIR/HOScrcpy.app"
echo "正在安装 HOScrcpy 到「应用程序」..."
if [ -w "/Applications" ]; then
  DEST="/Applications/HOScrcpy.app"
else
  DEST="$HOME/Applications/HOScrcpy.app"
  mkdir -p "$HOME/Applications"
fi
rm -rf "$DEST"
ditto "$SRC" "$DEST"
/usr/bin/xattr -cr "$DEST" 2>/dev/null || true
echo "安装完成，正在启动：$DEST"
open "$DEST"
SH
chmod 755 "$STAGE/安装并首次打开.command"

cat > "$STAGE/使用说明.txt" <<DOC
HOScrcpy 鸿蒙投屏工具（全内置零安装 DMG 版）
适用平台：macOS $ARCH_LABEL（芯片不匹配请勿使用）
======================================================

一、安装与首次打开（本包未做 Apple 开发者签名，属正常现象）
方式 A（最省事，一键完成安装和去隔离）：
  1. 双击挂载本 DMG 后，右键「安装并首次打开.command」→「打开」。
  2. 脚本会自动把 HOScrcpy.app 拷入「应用程序」(/Applications)、清除下载隔离属性并直接启动。

方式 B（手动拖拽安装）：
  1. 把窗口里的 HOScrcpy.app 拖到旁边的 Applications 文件夹快捷方式。
  2. 打开「应用程序」文件夹，右键 HOScrcpy →「打开」→ 弹窗中再点「打开」。
     （若提示无法验证开发者，可在终端执行：xattr -cr /Applications/HOScrcpy.app）
  3. 安装完成后可推出（右键推出磁盘镜像）本 DMG。

二、全内置零外部依赖
- 内置 Zulu JRE 17：无需预装 JDK / Java，并原生支持 Retina 高清渲染。
- 内置官方 hdc 工具与 libusb 动态库：无需安装其它投屏软件或 DevEco Studio。
- 内置 FFmpeg 视频解码原生库（已按 $ARCH_HINT 架构裁剪）：无需安装 ffmpeg。

三、手机连接与投屏
- HarmonyOS NEXT 手机开启「开发者模式」与「USB 调试」，用数据线连接 Mac，并在手机上允许 USB 调试授权。
- 打开应用后在左上角下拉框选择设备，点击「进入投屏」。
- 无线调试可在「菜单 → 管理远程IP」中添加手机 IP:端口 后刷新设备。
- 若上次异常退出导致再次投屏黑屏，启动器会自动清理设备端残留投屏服务与失效端口转发。

四、交互与功能速览
- 鼠标操作：左键点击/滑动；右键点击 = 手机返回键；鼠标滚轮（或触控板双指滚动） = 页面上下滑动。
- 低延迟输入队列：uinput 鼠标/触控/按键指令进入异步队列后台下发，减少连续拖动和滚动时的界面卡顿。
- 顶部栏：菜单（设置、管理远程IP、导入/导出Layout、重启设备、保持亮屏、亮度调至最暗、语言切换）、
  设备刷新、窗口置顶、全屏(F11)、进入/停止投屏、折叠工具栏。
- 右侧工具栏：实时 FPS、鼠标注入、全屏截图、区域截图（在画面上拖拽框选）、录屏 MP4、
  控件树查看/刷新、适配窗口、保持亮屏、亮度调至最暗、音量加减、返回、Home、最近任务、电源。

五、配置与日志
- 配置文件：~/.hoscrcpy/HOScrcpyConfig.json
- 临时目录：~/.hoscrcpy/temp/
- 运行与自愈日志：~/Library/Application Support/HOScrcpy/launch.log
- 正常关闭窗口会自动恢复手机的息屏超时与亮度设置。
- 设备自检命令：/Applications/HOScrcpy.app/Contents/Resources/tools/hdc/hdc list targets
- 如需关闭输入异步代理排查问题，可先执行 export HOSCRCPY_NO_INPUT_SHIM=1 再从终端启动。
DOC

hdiutil create -volname "HOScrcpy ($ARCH_HINT)" -srcfolder "$STAGE" -ov -format UDZO "$OUT_DMG"
echo "DMG_CREATED: $OUT_DMG ($(du -h "$OUT_DMG" | cut -f1))"
echo "STAGED_APP: $APP"
