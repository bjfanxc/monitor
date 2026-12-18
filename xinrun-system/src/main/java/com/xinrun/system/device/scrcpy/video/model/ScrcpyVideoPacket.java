package com.xinrun.system.device.scrcpy.video.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.Date;

/**
 * scrcpy 视频流中的一个原始 H.264 packet。
 *
 * <p>data 为 Android MediaCodec 输出的 payload，不在本模块内转码或写入 MP4。
 * config=true 的 packet 通常包含 SPS/PPS，应作为解码初始化数据保留。</p>
 *
 */
public class ScrcpyVideoPacket {
    /**
     * 设备 ADB serial
     */
    private final String serial;

    /**
     * packet 时间戳(解码顺序)，单位微秒
     */
    private final long pts;

    /**
     * 是否为 codec config packet
     */
    private final boolean config;

    /**
     * 是否为关键帧
     */
    private final boolean keyFrame;

    /**
     * 原始 H.264 payload
     */
    private final byte[] data;

    /**
     * 服务端收到该 packet 的时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private final Date receivedAt;

    public ScrcpyVideoPacket(String serial, long pts, boolean config, boolean keyFrame, byte[] data, Date receivedAt) {
        this.serial = serial;
        this.pts = pts;
        this.config = config;
        this.keyFrame = keyFrame;
        this.data = data;
        this.receivedAt = receivedAt;
    }

    public String getSerial() {
        return serial;
    }

    public long getPts() {
        return pts;
    }

    public boolean isConfig() {
        return config;
    }

    public boolean isKeyFrame() {
        return keyFrame;
    }

    /**
     * 返回内部 payload，调用方只读，不应修改数组内容。
     */
    @JsonIgnore
    public byte[] getData() {
        return data;
    }

    public int getSize() {
        return data.length;
    }

    public Date getReceivedAt() {
        return receivedAt;
    }
}