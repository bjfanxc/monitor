package com.xinrun.system.device.scrcpy.video.model;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.util.Date;

/**
 * scrcpy 视频流运行统计。
 *
 */
public class ScrcpyVideoStreamStats {
    /**
     * 已收到的非 config 视频 packet 数
     */
    private long frameCount;

    /**
     * 已收到的 SPS/PPS 等 config packet 数
     */
    private long configPacketCount;

    /**
     * 因消费者处理不及时而丢弃的最旧 packet 数
     */
    private long droppedPacketCount;

    /**
     * 已收到的 payload 总字节数
     */
    private long totalBytes;

    /**
     * 当前滚动窗口估算码率(bit/s)
     */
    private long bitRate;

    /**
     * 当前滚动窗口估算编码帧率(fps)
     */
    private double fps;

    /**
     * 最近一个视频帧的接收时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private Date lastFrameAt;

    /**
     * 最近一个视频帧距今毫秒数
     */
    private long lastFrameAgeMillis;

    /**
     * 当前有界队列中的 packet 数
     */
    private int queueSize;

    /**
     * 有界队列容量
     */
    private int queueCapacity;

    public long getFrameCount() {
        return frameCount;
    }

    public void setFrameCount(long frameCount) {
        this.frameCount = frameCount;
    }

    public long getConfigPacketCount() {
        return configPacketCount;
    }

    public void setConfigPacketCount(long configPacketCount) {
        this.configPacketCount = configPacketCount;
    }

    public long getDroppedPacketCount() {
        return droppedPacketCount;
    }

    public void setDroppedPacketCount(long droppedPacketCount) {
        this.droppedPacketCount = droppedPacketCount;
    }

    public long getTotalBytes() {
        return totalBytes;
    }

    public void setTotalBytes(long totalBytes) {
        this.totalBytes = totalBytes;
    }

    public long getBitRate() {
        return bitRate;
    }

    public void setBitRate(long bitRate) {
        this.bitRate = bitRate;
    }

    public double getFps() {
        return fps;
    }

    public void setFps(double fps) {
        this.fps = fps;
    }

    public Date getLastFrameAt() {
        return lastFrameAt;
    }

    public void setLastFrameAt(Date lastFrameAt) {
        this.lastFrameAt = lastFrameAt;
    }

    public long getLastFrameAgeMillis() {
        return lastFrameAgeMillis;
    }

    public void setLastFrameAgeMillis(long lastFrameAgeMillis) {
        this.lastFrameAgeMillis = lastFrameAgeMillis;
    }

    public int getQueueSize() {
        return queueSize;
    }

    public void setQueueSize(int queueSize) {
        this.queueSize = queueSize;
    }

    public int getQueueCapacity() {
        return queueCapacity;
    }

    public void setQueueCapacity(int queueCapacity) {
        this.queueCapacity = queueCapacity;
    }
}