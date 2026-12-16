package utils;

import org.bytedeco.ffmpeg.avcodec.AVPacket;
import org.bytedeco.ffmpeg.avformat.AVFormatContext;
import org.bytedeco.ffmpeg.avformat.AVIOContext;
import org.bytedeco.ffmpeg.avformat.AVStream;
import org.bytedeco.ffmpeg.avutil.AVRational;
import org.bytedeco.javacpp.BytePointer;
import org.bytedeco.javacpp.PointerPointer;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.bytedeco.ffmpeg.global.avcodec.*;
import static org.bytedeco.ffmpeg.global.avformat.*;
import static org.bytedeco.ffmpeg.global.avutil.*;

/**
 * 屏幕录制器：把原始 H.264 Annex-B 码流直接封装为 MP4（不重编码）。
 * 在 MainForm.decodeH264 的 NAL 解析点旁路喂入；从首个 SPS/PPS+IDR 起写文件头。
 * feed 运行于 SDK 回调线程，start/stop 运行于 EDT，故所有公开方法加锁。
 */
public class ScreenRecorder {
    private boolean recording = false;
    private boolean headerWritten = false;
    private final ByteArrayOutputStream pending = new ByteArrayOutputStream();
    private byte[] sps;
    private byte[] pps;
    private int headerW;
    private int headerH;
    private AVFormatContext oc;
    private AVStream st;
    private AVPacket pkt;
    private long t0Nanos;
    private long lastPts = -1;
    private File outputFile;
    private Throwable lastError;
    private int lastFeedW;
    private int lastFeedH;
    private File lastSavedFile;

    public synchronized void start(File outputFile) {
        this.outputFile = outputFile;
        this.recording = true;
        this.headerWritten = false;
        this.pending.reset();
        this.sps = null;
        this.pps = null;
        this.lastPts = -1;
        this.lastError = null;
        this.lastFeedW = 0;
        this.lastFeedH = 0;
        this.lastSavedFile = null;
    }

    /**
     * 喂入任意分块的 Annex-B 码流（可含多个 NAL 或半个 NAL，跨调用缓冲）。
     * width/height 为当前解码分辨率，写文件头时采用。
     */
    public synchronized void feed(byte[] annexBChunk, int width, int height) {
        if (!recording) {
            return;
        }
        try {
            if (headerWritten && (width != headerW || height != headerH)) {
                stop(); // 先正常收尾保存已录内容
                lastError = new java.io.IOException(I18n.get("record.resolutionChanged"));
                return;
            }
            lastFeedW = width;
            lastFeedH = height;
            pending.write(annexBChunk, 0, annexBChunk.length);
            byte[] buf = pending.toByteArray();
            List<Integer> sc = findStartCodes(buf);
            int keepFrom = 0;
            if (!sc.isEmpty()) {
                for (int k = 0; k + 1 < sc.size(); k++) {
                    int payloadStart = sc.get(k) + 3;
                    int end = sc.get(k + 1);
                    if (end > payloadStart && buf[end - 1] == 0) {
                        end--; // 4字节起始码的前导00
                    }
                    if (end > payloadStart) {
                        handleNal(Arrays.copyOfRange(buf, payloadStart, end), width, height);
                    }
                }
                // 最后一个起始码之后可能是不完整 NAL，保留续接
                keepFrom = sc.get(sc.size() - 1);
                if (keepFrom > 0 && buf[keepFrom - 1] == 0) {
                    keepFrom--;
                }
            }
            pending.reset();
            pending.write(buf, keepFrom, buf.length - keepFrom);
        } catch (Exception ex) {
            // 不向解码线程抛出：记录错误并内部收尾
            lastError = ex;
            cleanupAfterError();
        }
    }

    /** 收尾并返回已保存文件；从未写文件头或未在录制则返回 null */
    public synchronized File stop() {
        if (!recording) {
            return null;
        }
        File result = null;
        try {
            // flush 尾部残留的最后一个 NAL（IDR 可能是末包，分辨率取最近一次 feed 值）
            byte[] buf = pending.toByteArray();
            List<Integer> sc = findStartCodes(buf);
            if (!sc.isEmpty()) {
                int payloadStart = sc.get(0) + 3;
                if (payloadStart < buf.length) {
                    handleNal(Arrays.copyOfRange(buf, payloadStart, buf.length), lastFeedW, lastFeedH);
                }
            }
            pending.reset();
            if (headerWritten) {
                checkRet(av_write_trailer(oc), "write_trailer");
                avio_closep(oc.pb());
                avformat_free_context(oc);
                av_packet_free(pkt);
                oc = null;
                st = null;
                pkt = null;
                result = outputFile;
                lastSavedFile = result;
            }
        } catch (Exception ex) {
            // 不向 EDT 抛出：记录错误并内部收尾
            lastError = ex;
            cleanupAfterError();
        }
        recording = false;
        headerWritten = false;
        pending.reset();
        return result;
    }

    /** 最近一次成功收尾保存的文件（内部自动停止后仍可取回路径）；start 时清空 */
    public synchronized File getLastSavedFile() {
        return lastSavedFile;
    }

    public synchronized boolean isRecording() {
        return recording;
    }

    /** 取出并清空最近一次错误；无错误返回 null */
    public synchronized Throwable takeError() {
        Throwable t = lastError;
        lastError = null;
        return t;
    }

    /** 写入失败后的内部收尾：尽量保住已录内容，释放资源，复位状态 */
    private void cleanupAfterError() {
        try {
            if (headerWritten) {
                av_write_trailer(oc);
            }
        } catch (Throwable ignore) {
        }
        try {
            if (oc != null && oc.pb() != null && !oc.pb().isNull()) {
                avio_closep(oc.pb());
            }
        } catch (Throwable ignore) {
        }
        try {
            if (oc != null) {
                avformat_free_context(oc);
            }
        } catch (Throwable ignore) {
        }
        try {
            if (pkt != null) {
                av_packet_free(pkt);
            }
        } catch (Throwable ignore) {
        }
        oc = null;
        st = null;
        pkt = null;
        headerWritten = false;
        recording = false;
        pending.reset();
    }

    private void handleNal(byte[] nal, int width, int height) {
        int type = nal[0] & 0x1F;
        if (type == 7) {
            sps = nal;
        } else if (type == 8) {
            pps = nal;
        }
        if (!headerWritten) {
            if (type == 5 && sps != null && pps != null) {
                writeHeader(width, height);
                // 带内写入 SPS/PPS，保证仅含首个 IDR 的文件也能被解码器激活参数集（静止屏幕立即停止场景）
                writeNal(sps);
                writeNal(pps);
                writeNal(nal);
            }
            return;
        }
        writeNal(nal);
    }

    private void writeHeader(int width, int height) {
        byte[] avcc = buildAvccExtradata(sps, pps);
        oc = new AVFormatContext(null);
        checkRet(avformat_alloc_output_context2(oc, null, "mp4", outputFile.getAbsolutePath()), "alloc_output_context2");
        st = avformat_new_stream(oc, null);
        st.codecpar().codec_type(AVMEDIA_TYPE_VIDEO).codec_id(AV_CODEC_ID_H264)
                .format(AV_PIX_FMT_YUV420P).width(width).height(height);
        BytePointer ex = new BytePointer(av_mallocz(avcc.length + AV_INPUT_BUFFER_PADDING_SIZE));
        ex.put(avcc, 0, avcc.length);
        st.codecpar().extradata(ex).extradata_size(avcc.length); // 由 avformat_free_context 释放
        st.time_base().num(1).den(1000000);
        AVIOContext pb = new AVIOContext(null);
        checkRet(avio_open(pb, outputFile.getAbsolutePath(), AVIO_FLAG_WRITE), "avio_open");
        oc.pb(pb);
        checkRet(avformat_write_header(oc, (PointerPointer) null), "write_header");
        pkt = av_packet_alloc();
        headerW = width;
        headerH = height;
        t0Nanos = System.nanoTime();
        headerWritten = true;
    }

    private void writeNal(byte[] nal) {
        // JavaCPP 的 put 不推进 position，须在 Java 侧组装完整样本后单次批量写入
        byte[] sample = new byte[4 + nal.length];
        sample[0] = (byte) (nal.length >>> 24);
        sample[1] = (byte) (nal.length >>> 16);
        sample[2] = (byte) (nal.length >>> 8);
        sample[3] = (byte) nal.length;
        System.arraycopy(nal, 0, sample, 4, nal.length);
        av_new_packet(pkt, sample.length);
        pkt.data().put(sample, 0, sample.length);
        // 流无 PTS，用墙钟生成；严格单调递增（同帧多 NAL 各成样本，µs 级漂移可忽略）
        long elapsedMicros = (System.nanoTime() - t0Nanos) / 1000;
        long pts = Math.max(elapsedMicros, lastPts + 1);
        lastPts = pts;
        AVRational usTb = new AVRational();
        usTb.num(1).den(1000000);
        long ts = av_rescale_q(pts, usTb, st.time_base());
        pkt.pts(ts).dts(ts).stream_index(0);
        checkRet(av_interleaved_write_frame(oc, pkt), "interleaved_write_frame");
        av_packet_unref(pkt);
    }

    /** AVCC 格式 extradata（sps/pps 为含 NAL 头、去起始码的负载） */
    private static byte[] buildAvccExtradata(byte[] sps, byte[] pps) {
        byte[] avcc = new byte[11 + sps.length + pps.length];
        avcc[0] = 0x01;
        avcc[1] = sps[1];
        avcc[2] = sps[2];
        avcc[3] = sps[3];
        avcc[4] = (byte) 0xFF; // lengthSizeMinusOne = 3
        avcc[5] = (byte) 0xE1; // numSPS = 1
        avcc[6] = (byte) (sps.length >>> 8);
        avcc[7] = (byte) sps.length;
        System.arraycopy(sps, 0, avcc, 8, sps.length);
        int p = 8 + sps.length;
        avcc[p++] = 0x01; // numPPS = 1
        avcc[p++] = (byte) (pps.length >>> 8);
        avcc[p++] = (byte) pps.length;
        System.arraycopy(pps, 0, avcc, p, pps.length);
        return avcc;
    }

    /** 扫描 00 00 01 起始码位置（4字节起始码的前导00由调用方处理） */
    private static List<Integer> findStartCodes(byte[] buf) {
        List<Integer> sc = new ArrayList<>();
        for (int i = 0; i + 2 < buf.length; i++) {
            if (buf[i] == 0 && buf[i + 1] == 0 && buf[i + 2] == 1) {
                sc.add(i);
                i += 2;
            }
        }
        return sc;
    }

    private static void checkRet(int ret, String what) {
        if (ret < 0) {
            throw new IllegalStateException("ScreenRecorder " + what + " failed: " + ret);
        }
    }
}