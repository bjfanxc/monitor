package com.xinrun.system.device.scrcpy.video.model;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.util.Date;

/**
 * scrcpy 视频流会话对外状态。
 *
 */
public class ScrcpyVideoStreamInfo {
    /**
     * 设备 ADB serial
     */
    private String serial;

    /**
     * 视频流会话唯一标识
     */
    private String sessionId;

    /**
     * 会话状态
     */
    private String state;

    /**
     * 是否正在持续读取视频流
     */
    private boolean running;

    /**
     * 视频 codec，当前仅支持 h264
     */
    private String codec;

    /**
     * 当前编码画面宽度
     */
    private Integer width;

    /**
     * 当前编码画面高度
     */
    private Integer height;

    /**
     * scrcpy server 发送的设备名称
     */
    private String deviceName;

    /**
     * 本地 adb shell 进程 PID
     */
    private Long pid;

    /**
     * ADB forward 使用的本机 TCP 端口
     */
    private Integer localPort;

    /**
     * scrcpy server 进程是否仍在运行
     */
    private boolean processAlive;

    /**
     * 会话创建时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date startedAt;

    /**
     * 视频握手成功时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date connectedAt;

    /**
     * 最近错误
     */
    private String lastError;

    /**
     * 当前连续重连次数
     */
    private int reconnectAttempts;

    /**
     * 视频流统计
     */
    private ScrcpyVideoStreamStats stats = new ScrcpyVideoStreamStats();

    public static ScrcpyVideoStreamInfo notStarted(String serial) {
        ScrcpyVideoStreamInfo info = new ScrcpyVideoStreamInfo();
        info.setSerial(serial);
        info.setState(ScrcpyVideoStreamState.STOPPED.name());
        return info;
    }

    public String getSerial() {
        return serial;
    }

    public void setSerial(String serial) {
        this.serial = serial;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public boolean isRunning() {
        return running;
    }

    public void setRunning(boolean running) {
        this.running = running;
    }

    public String getCodec() {
        return codec;
    }

    public void setCodec(String codec) {
        this.codec = codec;
    }

    public Integer getWidth() {
        return width;
    }

    public void setWidth(Integer width) {
        this.width = width;
    }

    public Integer getHeight() {
        return height;
    }

    public void setHeight(Integer height) {
        this.height = height;
    }

    public String getDeviceName() {
        return deviceName;
    }

    public void setDeviceName(String deviceName) {
        this.deviceName = deviceName;
    }

    public Long getPid() {
        return pid;
    }

    public void setPid(Long pid) {
        this.pid = pid;
    }

    public Integer getLocalPort() {
        return localPort;
    }

    public void setLocalPort(Integer localPort) {
        this.localPort = localPort;
    }

    public boolean isProcessAlive() {
        return processAlive;
    }

    public void setProcessAlive(boolean processAlive) {
        this.processAlive = processAlive;
    }

    public Date getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Date startedAt) {
        this.startedAt = startedAt;
    }

    public Date getConnectedAt() {
        return connectedAt;
    }

    public void setConnectedAt(Date connectedAt) {
        this.connectedAt = connectedAt;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }

    public int getReconnectAttempts() {
        return reconnectAttempts;
    }

    public void setReconnectAttempts(int reconnectAttempts) {
        this.reconnectAttempts = reconnectAttempts;
    }

    public ScrcpyVideoStreamStats getStats() {
        return stats;
    }

    public void setStats(ScrcpyVideoStreamStats stats) {
        this.stats = stats;
    }
}