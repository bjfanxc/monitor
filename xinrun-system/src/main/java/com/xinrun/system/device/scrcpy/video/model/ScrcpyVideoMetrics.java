package com.xinrun.system.device.scrcpy.video.model;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * scrcpy 实时投屏模块运行指标快照，用于性能观察与容量评估。
 *
 */
public class ScrcpyVideoMetrics {
    /**
     * 指标采集时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private Date timestamp;

    /**
     * 当前投屏会话数(含启动中/重连中)
     */
    private int sessionCount;

    /**
     * 正在持续读取视频的会话数
     */
    private int runningSessionCount;

    /**
     * scrcpy server 进程仍存活的会话数
     */
    private int scrcpyProcessAliveCount;

    /**
     * 当前 WebSocket 客户端数
     */
    private int wsClientCount;

    /**
     * 当前视频发布器线程数
     */
    private int publisherCount;

    /**
     * JVM 已用堆内存(字节)
     */
    private long heapUsedBytes;

    /**
     * JVM 最大堆内存(字节)
     */
    private long heapMaxBytes;

    /**
     * 当前 JVM 线程数
     */
    private int jvmThreadCount;

    /**
     * JVM 峰值线程数
     */
    private int jvmPeakThreadCount;

    /**
     * 可用 CPU 核数
     */
    private int availableProcessors;

    /**
     * 当前进程 CPU 使用率(%)，-1 表示不可用
     */
    private double processCpuLoadPercent;

    /**
     * 当前系统 CPU 使用率(%)，-1 表示不可用
     */
    private double systemCpuLoadPercent;

    /**
     * 各设备会话状态与视频统计
     */
    private List<ScrcpyVideoStreamInfo> sessions = new ArrayList<>();

    /**
     * 各 WebSocket 客户端发送指标
     */
    private List<ScrcpyVideoClientMetrics> clients = new ArrayList<>();

    public Date getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Date timestamp) {
        this.timestamp = timestamp;
    }

    public int getSessionCount() {
        return sessionCount;
    }

    public void setSessionCount(int sessionCount) {
        this.sessionCount = sessionCount;
    }

    public int getRunningSessionCount() {
        return runningSessionCount;
    }

    public void setRunningSessionCount(int runningSessionCount) {
        this.runningSessionCount = runningSessionCount;
    }

    public int getScrcpyProcessAliveCount() {
        return scrcpyProcessAliveCount;
    }

    public void setScrcpyProcessAliveCount(int scrcpyProcessAliveCount) {
        this.scrcpyProcessAliveCount = scrcpyProcessAliveCount;
    }

    public int getWsClientCount() {
        return wsClientCount;
    }

    public void setWsClientCount(int wsClientCount) {
        this.wsClientCount = wsClientCount;
    }

    public int getPublisherCount() {
        return publisherCount;
    }

    public void setPublisherCount(int publisherCount) {
        this.publisherCount = publisherCount;
    }

    public long getHeapUsedBytes() {
        return heapUsedBytes;
    }

    public void setHeapUsedBytes(long heapUsedBytes) {
        this.heapUsedBytes = heapUsedBytes;
    }

    public long getHeapMaxBytes() {
        return heapMaxBytes;
    }

    public void setHeapMaxBytes(long heapMaxBytes) {
        this.heapMaxBytes = heapMaxBytes;
    }

    public int getJvmThreadCount() {
        return jvmThreadCount;
    }

    public void setJvmThreadCount(int jvmThreadCount) {
        this.jvmThreadCount = jvmThreadCount;
    }

    public int getJvmPeakThreadCount() {
        return jvmPeakThreadCount;
    }

    public void setJvmPeakThreadCount(int jvmPeakThreadCount) {
        this.jvmPeakThreadCount = jvmPeakThreadCount;
    }

    public int getAvailableProcessors() {
        return availableProcessors;
    }

    public void setAvailableProcessors(int availableProcessors) {
        this.availableProcessors = availableProcessors;
    }

    public double getProcessCpuLoadPercent() {
        return processCpuLoadPercent;
    }

    public void setProcessCpuLoadPercent(double processCpuLoadPercent) {
        this.processCpuLoadPercent = processCpuLoadPercent;
    }

    public double getSystemCpuLoadPercent() {
        return systemCpuLoadPercent;
    }

    public void setSystemCpuLoadPercent(double systemCpuLoadPercent) {
        this.systemCpuLoadPercent = systemCpuLoadPercent;
    }

    public List<ScrcpyVideoStreamInfo> getSessions() {
        return sessions;
    }

    public void setSessions(List<ScrcpyVideoStreamInfo> sessions) {
        this.sessions = sessions == null ? new ArrayList<>() : sessions;
    }

    public List<ScrcpyVideoClientMetrics> getClients() {
        return clients;
    }

    public void setClients(List<ScrcpyVideoClientMetrics> clients) {
        this.clients = clients == null ? new ArrayList<>() : clients;
    }
}
