package com.xinrun.system.device.scrcpy.video.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 单个 WebSocket 视频推送客户端的运行指标。
 *
 */
public class ScrcpyVideoClientMetrics {
    /**
     * WebSocket 会话 ID
     */
    private String clientId;

    /**
     * 当前订阅的设备数
     */
    private int subscriptionCount;

    /**
     * 当前订阅的设备 serial 列表
     */
    private List<String> subscriptions = new ArrayList<>();

    /**
     * 发送队列当前长度
     */
    private int queueSize;

    /**
     * 发送队列容量
     */
    private int queueCapacity;

    /**
     * 队列满时丢弃的视频帧数
     */
    private long droppedFrames;

    /**
     * 等待关键帧期间跳过的非关键帧数
     */
    private long skippedFrames;

    /**
     * 队列满时丢弃的文本消息数
     */
    private long droppedTextMessages;

    /**
     * 已发送视频帧数
     */
    private long sentVideoFrames;

    /**
     * 已发送视频 payload 字节数
     */
    private long sentVideoBytes;

    /**
     * 已发送文本消息数
     */
    private long sentTextMessages;

    /**
     * 最近滚动窗口 WebSocket 发送速度(字节/秒)
     */
    private long sendBytesPerSecond;

    /**
     * 最近滚动窗口发送帧率(帧/秒)
     */
    private double sendFramesPerSecond;

    /**
     * 视频帧从入队到实际写出的平均等待时间(毫秒)
     */
    private double avgQueueLatencyMillis;

    /**
     * 视频帧从入队到实际写出的最大等待时间(毫秒)
     */
    private double maxQueueLatencyMillis;

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public int getSubscriptionCount() {
        return subscriptionCount;
    }

    public void setSubscriptionCount(int subscriptionCount) {
        this.subscriptionCount = subscriptionCount;
    }

    public List<String> getSubscriptions() {
        return subscriptions;
    }

    public void setSubscriptions(List<String> subscriptions) {
        this.subscriptions = subscriptions == null ? new ArrayList<>() : subscriptions;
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

    public long getDroppedFrames() {
        return droppedFrames;
    }

    public void setDroppedFrames(long droppedFrames) {
        this.droppedFrames = droppedFrames;
    }

    public long getSkippedFrames() {
        return skippedFrames;
    }

    public void setSkippedFrames(long skippedFrames) {
        this.skippedFrames = skippedFrames;
    }

    public long getDroppedTextMessages() {
        return droppedTextMessages;
    }

    public void setDroppedTextMessages(long droppedTextMessages) {
        this.droppedTextMessages = droppedTextMessages;
    }

    public long getSentVideoFrames() {
        return sentVideoFrames;
    }

    public void setSentVideoFrames(long sentVideoFrames) {
        this.sentVideoFrames = sentVideoFrames;
    }

    public long getSentVideoBytes() {
        return sentVideoBytes;
    }

    public void setSentVideoBytes(long sentVideoBytes) {
        this.sentVideoBytes = sentVideoBytes;
    }

    public long getSentTextMessages() {
        return sentTextMessages;
    }

    public void setSentTextMessages(long sentTextMessages) {
        this.sentTextMessages = sentTextMessages;
    }

    public long getSendBytesPerSecond() {
        return sendBytesPerSecond;
    }

    public void setSendBytesPerSecond(long sendBytesPerSecond) {
        this.sendBytesPerSecond = sendBytesPerSecond;
    }

    public double getSendFramesPerSecond() {
        return sendFramesPerSecond;
    }

    public void setSendFramesPerSecond(double sendFramesPerSecond) {
        this.sendFramesPerSecond = sendFramesPerSecond;
    }

    public double getAvgQueueLatencyMillis() {
        return avgQueueLatencyMillis;
    }

    public void setAvgQueueLatencyMillis(double avgQueueLatencyMillis) {
        this.avgQueueLatencyMillis = avgQueueLatencyMillis;
    }

    public double getMaxQueueLatencyMillis() {
        return maxQueueLatencyMillis;
    }

    public void setMaxQueueLatencyMillis(double maxQueueLatencyMillis) {
        this.maxQueueLatencyMillis = maxQueueLatencyMillis;
    }
}
