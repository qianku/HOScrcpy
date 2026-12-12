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

        if (failed > 0) {
            System.out.println("RESULT: FAIL (" + failed + ")");
            System.exit(1);
        }
        System.out.println("RESULT: PASS");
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
        File h264 = File.createTempFile("hosrec-test", ".h264");
        h264.deleteOnExit();
        generateH264(h264, 320, 240, 60);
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

    private static void check(boolean ok, String name) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) failed++;
    }
}