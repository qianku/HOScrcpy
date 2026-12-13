import org.bytedeco.ffmpeg.avcodec.AVCodec;
import org.bytedeco.ffmpeg.avcodec.AVCodecContext;
import org.bytedeco.ffmpeg.avcodec.AVPacket;
import org.bytedeco.ffmpeg.avformat.AVFormatContext;
import org.bytedeco.ffmpeg.avformat.AVStream;
import org.bytedeco.ffmpeg.avutil.AVDictionary;
import org.bytedeco.ffmpeg.avutil.AVFrame;
import org.bytedeco.javacpp.PointerPointer;
import org.bytedeco.javacv.FFmpegFrameRecorder;
import org.bytedeco.javacv.Frame;
import org.bytedeco.javacv.Java2DFrameConverter;
import utils.ScreenRecorder;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.util.Arrays;

import static org.bytedeco.ffmpeg.global.avcodec.*;
import static org.bytedeco.ffmpeg.global.avformat.*;
import static org.bytedeco.ffmpeg.global.avutil.*;

/**
 * ScreenRecorder 回归测试（无框架，真实代码）。
 * 用 JavaCV 现场编码 H.264 Annex-B 测试流，喂给录制器，验证产出 MP4 可完整解码。
 * 运行: java -cp "target\test-classes;target\classes;<ffmpeg类路径>" ScreenRecorderTest
 */
public class ScreenRecorderTest {
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        happyPath();
        noKeyframeNoFile();
        keyframePresentProducesFile();
        stopRightAfterIdrChunk();
        feedBeforeStartNoop();
        doubleStopIdempotent();
        writeErrorSurfaced();
        resolutionChangeAutoStop();

        if (failed > 0) {
            System.out.println("RESULT: FAIL (" + failed + ")");
            System.exit(1);
        }
        System.out.println("RESULT: PASS");
    }

    private static File shared;

    /** 共享测试流（320x240, 60帧, 每10帧IDR），只生成一次 */
    static File sharedH264() throws Exception {
        if (shared == null) {
            shared = File.createTempFile("hosrec-shared", ".h264");
            shared.deleteOnExit();
            generateH264(shared, 320, 240, 60);
        }
        return shared;
    }

    /** 从 Annex-B 文件提取全部 NAL（去起始码） */
    static java.util.List<byte[]> extractNals(File h264) throws Exception {
        byte[] buf = java.nio.file.Files.readAllBytes(h264.toPath());
        java.util.List<Integer> sc = new java.util.ArrayList<>();
        for (int i = 0; i + 2 < buf.length; i++) {
            if (buf[i] == 0 && buf[i + 1] == 0 && buf[i + 2] == 1) {
                sc.add(i);
                i += 2;
            }
        }
        java.util.List<byte[]> nals = new java.util.ArrayList<>();
        for (int k = 0; k < sc.size(); k++) {
            int start = sc.get(k) + 3;
            int end = (k + 1 < sc.size()) ? sc.get(k + 1) : buf.length;
            if (k + 1 < sc.size() && end > start && buf[end - 1] == 0) end--;
            if (end > start) nals.add(Arrays.copyOfRange(buf, start, end));
        }
        return nals;
    }

    static byte[] withStartCode(byte[] nal) {
        byte[] b = new byte[4 + nal.length];
        b[3] = 1; // 00 00 00 01
        System.arraycopy(nal, 0, b, 4, nal.length);
        return b;
    }

    /** 生成含 SPS/PPS/IDR/P 帧的 Annex-B 测试流（每10帧一个IDR） */
    static File generateH264(File out, int w, int h, int frames) throws Exception {
        FFmpegFrameRecorder rec = new FFmpegFrameRecorder(out, w, h);
        rec.setVideoCodec(AV_CODEC_ID_H264);
        rec.setFormat("h264");
        rec.setFrameRate(30);
        rec.setGopSize(10);
        rec.setVideoOption("preset", "ultrafast");
        rec.start();
        Java2DFrameConverter conv = new Java2DFrameConverter();
        for (int i = 0; i < frames; i++) {
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_3BYTE_BGR);
            Graphics2D g = img.createGraphics();
            g.setColor(new Color((i * 4) % 256, 100, 200));
            g.fillRect(0, 0, w, h);
            g.setColor(Color.WHITE);
            g.fillRect((i * 5) % Math.max(1, w - 40), 50, 40, 40);
            g.dispose();
            Frame frame = conv.convert(img);
            rec.record(frame);
        }
        rec.stop();
        rec.release();
        return out;
    }

    /** 按原始 4096 字节块喂入（覆盖多NAL/跨块半NAL场景） */
    static void feedFile(ScreenRecorder r, File h264, int w, int h) throws Exception {
        try (FileInputStream fis = new FileInputStream(h264)) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) != -1) {
                r.feed(Arrays.copyOf(buf, n), w, h);
            }
        }
    }

    /** 打开 MP4 并解码全部帧，返回帧数；同时校验编码与分辨率 */
    static int probeAndDecode(File mp4, int expectW, int expectH) {
        AVFormatContext ic = new AVFormatContext(null);
        check(avformat_open_input(ic, mp4.getPath(), null, (AVDictionary) null) >= 0,
                "mp4Openable: avformat_open_input 失败");
        check(avformat_find_stream_info(ic, (PointerPointer) null) >= 0,
                "mp4StreamInfo: find_stream_info 失败");
        AVStream st = ic.streams(0);
        check(st.codecpar().codec_id() == AV_CODEC_ID_H264, "codecIsH264");
        check(st.codecpar().width() == expectW && st.codecpar().height() == expectH,
                "resolution: 期望 " + expectW + "x" + expectH + ", 实际 " + st.codecpar().width() + "x" + st.codecpar().height());

        AVCodec dec = avcodec_find_decoder(AV_CODEC_ID_H264);
        AVCodecContext dc = avcodec_alloc_context3(dec);
        avcodec_parameters_to_context(dc, st.codecpar());
        check(avcodec_open2(dc, dec, (PointerPointer) null) >= 0, "decoderOpen");
        AVPacket pkt = av_packet_alloc();
        AVFrame fr = av_frame_alloc();
        int frames = 0;
        while (av_read_frame(ic, pkt) >= 0) {
            avcodec_send_packet(dc, pkt);
            while (avcodec_receive_frame(dc, fr) == 0) frames++;
            av_packet_unref(pkt);
        }
        avcodec_send_packet(dc, (AVPacket) null);
        while (avcodec_receive_frame(dc, fr) == 0) frames++;
        av_frame_free(fr);
        av_packet_free(pkt);
        avcodec_free_context(dc);
        avformat_close_input(ic);
        return frames;
    }

    static void happyPath() throws Exception {
        File h264 = sharedH264();
        File mp4 = new File(h264.getParentFile(), h264.getName() + ".mp4");
        mp4.deleteOnExit();

        ScreenRecorder r = new ScreenRecorder();
        r.start(mp4);
        feedFile(r, h264, 320, 240);
        File f = r.stop();

        check(f != null && f.exists() && f.length() > 0, "happyPath.fileCreated");
        if (f == null || !f.exists()) return;
        int frames = probeAndDecode(f, 320, 240);
        check(frames == 60, "happyPath.decodableFrames: 期望60, 实际" + frames);
    }

    static void noKeyframeNoFile() throws Exception {
        File h264 = sharedH264();
        File mp4 = new File(h264.getParentFile(), h264.getName() + ".nk.mp4");
        mp4.deleteOnExit();
        ScreenRecorder r = new ScreenRecorder();
        r.start(mp4);
        for (byte[] nal : extractNals(h264)) {
            if ((nal[0] & 0x1F) == 5) continue; // 过滤 IDR
            r.feed(withStartCode(nal), 320, 240);
        }
        File f = r.stop();
        check(f == null && !mp4.exists(), "noKeyframeNoFile: 无IDR不应产生文件");
    }

    static void feedBeforeStartNoop() {
        ScreenRecorder r = new ScreenRecorder();
        try {
            r.feed(new byte[]{0, 0, 0, 1, 0x65, 1, 2, 3}, 320, 240);
            check(!r.isRecording(), "feedBeforeStartNoop");
        } catch (Exception e) {
            check(false, "feedBeforeStartNoop: 抛出异常 " + e);
        }
    }

    static void doubleStopIdempotent() throws Exception {
        File h264 = sharedH264();
        File mp4 = new File(h264.getParentFile(), h264.getName() + ".ds.mp4");
        mp4.deleteOnExit();
        ScreenRecorder r = new ScreenRecorder();
        r.start(mp4);
        feedFile(r, h264, 320, 240);
        File f1 = r.stop();
        File f2 = r.stop();
        check(f1 != null && f2 == null, "doubleStopIdempotent: 第二次stop应返回null");
        try {
            r.feed(new byte[]{0, 0, 0, 1, 0x65, 1, 2, 3}, 320, 240); // stop后feed应无操作
            check(true, "feedAfterStopNoop");
        } catch (Exception e) {
            check(false, "feedAfterStopNoop: 抛出异常 " + e);
        }
    }

    /** 正向对照：与 noKeyframe 相同包装但不过滤 IDR → 必须产生可播放文件（防 helper 错位假绿） */
    static void keyframePresentProducesFile() throws Exception {
        File h264 = sharedH264();
        File mp4 = new File(h264.getParentFile(), h264.getName() + ".kc.mp4");
        mp4.deleteOnExit();
        ScreenRecorder r = new ScreenRecorder();
        r.start(mp4);
        for (byte[] nal : extractNals(h264)) {
            r.feed(withStartCode(nal), 320, 240);
        }
        File f = r.stop();
        check(f != null && f.exists() && probeAndDecode(f, 320, 240) == 60,
                "keyframePresentProducesFile: 含IDR应产出可完整解码文件");
    }

    /** 静止屏幕场景：chunk 恰好结束于 IDR 负载（其后无新起始码），立即 stop 必须产出可播放文件 */
    static void stopRightAfterIdrChunk() throws Exception {
        File h264 = sharedH264();
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        for (byte[] nal : extractNals(h264)) {
            bos.write(withStartCode(nal));
            if ((nal[0] & 0x1F) == 5) break; // 到首个 IDR 为止
        }
        File mp4 = new File(h264.getParentFile(), h264.getName() + ".flush.mp4");
        mp4.deleteOnExit();
        ScreenRecorder r = new ScreenRecorder();
        r.start(mp4);
        try {
            r.feed(bos.toByteArray(), 320, 240);
            File f = r.stop();
            check(f != null && f.exists() && f.length() > 0, "stopRightAfterIdrChunk.fileCreated");
            if (f != null && f.exists() && f.length() > 0) {
                check(probeAndDecode(f, 320, 240) >= 1, "stopRightAfterIdrChunk.decodable");
            }
        } catch (Exception e) {
            check(false, "stopRightAfterIdrChunk: stop抛出异常 " + e);
        }
    }

    static void writeErrorSurfaced() throws Exception {
        File bad = new File(new File(System.getProperty("java.io.tmpdir"), "no_such_dir_xyz_987"), "x.mp4");
        ScreenRecorder r = new ScreenRecorder();
        r.start(bad);
        feedFile(r, sharedH264(), 320, 240);
        Throwable err = r.takeError();
        check(err != null, "writeErrorSurfaced.error: takeError应非null");
        check(!r.isRecording(), "writeErrorSurfaced.stopped: 出错后应自动停止");
    }

    static void resolutionChangeAutoStop() throws Exception {
        File h264 = sharedH264();
        File mp4 = new File(h264.getParentFile(), h264.getName() + ".rc.mp4");
        mp4.deleteOnExit();
        ScreenRecorder r = new ScreenRecorder();
        r.start(mp4);
        feedFile(r, h264, 320, 240);
        byte[] anyNal = extractNals(h264).get(0);
        r.feed(withStartCode(anyNal), 640, 480); // 分辨率变化
        check(!r.isRecording(), "resolutionChange.stopped");
        Throwable err = r.takeError();
        check(err != null && err.getMessage() != null && err.getMessage().contains("分辨率"),
                "resolutionChange.error: 错误信息应含'分辨率'");
        check(mp4.exists() && probeAndDecode(mp4, 320, 240) == 60,
                "resolutionChange.filePlayable: 已录内容应完整可播放");
        check(r.stop() == null, "resolutionChange.stopAfterAuto: 自动停止后stop返回null");
    }

    private static void check(boolean ok, String name) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) failed++;
    }
}