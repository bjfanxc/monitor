package com.xinrun.system.device.scrcpy.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * scrcpy 投屏进程管理配置，对应 application.yml 中 monitor.scrcpy 配置段
 *
 */
@Component
@ConfigurationProperties(prefix = "monitor.scrcpy")
public class ScrcpyProperties {
    /**
     * scrcpy 可执行文件，可配置为 PATH 中的命令名或绝对路径
     */
    private String executable = "scrcpy";

    /**
     * adb 可执行文件，可配置为 PATH 中的命令名或绝对路径
     */
    private String adbPath = "adb";

    /**
     * 最大并发投屏会话数
     */
    private int maxSessions = 6;

    /**
     * 启动健康检查等待时间(毫秒)
     */
    private long startupTimeout = 10000L;

    /**
     * 停止进程等待时间(毫秒)
     */
    private long stopTimeout = 5000L;

    /**
     * adb 状态检查超时时间(毫秒)
     */
    private long adbTimeout = 10000L;

    /**
     * 追加给 scrcpy 的固定参数，不允许包含 --serial/-s
     */
    private List<String> args = new ArrayList<>();

    /**
     * 本机 scrcpy-server 文件路径，必须与 scrcpy 版本严格对应
     */
    private String serverPath = "scrcpy-server";

    /**
     * scrcpy-server 推送到设备后的绝对路径
     */
    private String deviceServerPath = "/data/local/tmp/scrcpy-server.jar";

    /**
     * scrcpy server 版本号，需与 serverPath 对应的 scrcpy 版本一致
     */
    private String serverVersion = "5.0.1";

    /**
     * 单设备视频 packet 有界队列容量，写满后丢弃最旧 packet
     */
    private int videoQueueCapacity = 60;

    /**
     * 视频编码最大帧率，0 表示不限制
     */
    private int maxFps = 60;

    /**
     * 视频编码码率(bit/s)
     */
    private int videoBitRate = 8000000;

    /**
     * 等待 scrcpy server 就绪并连接视频 socket 的总超时时间(毫秒)
     */
    private long connectTimeout = 15000L;

    /**
     * 视频 socket 读取超时时间(毫秒)，0 表示不设置读取超时
     */
    private long readTimeout = 0L;

    /**
     * 单个视频 packet 允许的最大字节数
     */
    private int maxPacketBytes = 16 * 1024 * 1024;

    /**
     * 视频流异常中断后的最大重连次数
     */
    private int reconnectAttempts = 3;

    /**
     * 视频流重连间隔(毫秒)
     */
    private long reconnectDelay = 3000L;

    /**
     * 视频流会话的设备在线巡检间隔(毫秒)
     */
    private long deviceCheckInterval = 10000L;

    /**
     * 单个浏览器客户端视频推送队列容量，写满后丢弃最旧消息
     */
    private int wsQueueCapacity = 60;

    /**
     * 单个浏览器客户端允许同时订阅的最大设备数
     */
    private int wsMaxSubscriptionsPerClient = 4;

    /**
     * 服务端心跳消息发送间隔(毫秒)，仅在发送队列空闲时发送
     */
    private long wsHeartbeatInterval = 15000L;

    /**
     * 推送器检查投屏会话状态并在变化时推送的间隔(毫秒)
     */
    private long wsStatusInterval = 1000L;

    /**
     * WebSocket 连接最大空闲时间(毫秒)，用于回收僵死连接
     */
    private long wsMaxIdleTimeout = 120000L;

    public String getExecutable() {
        return executable;
    }

    public void setExecutable(String executable) {
        this.executable = executable;
    }

    public String getAdbPath() {
        return adbPath;
    }

    public void setAdbPath(String adbPath) {
        this.adbPath = adbPath;
    }

    public int getMaxSessions() {
        return maxSessions;
    }

    public void setMaxSessions(int maxSessions) {
        this.maxSessions = maxSessions;
    }

    public long getStartupTimeout() {
        return startupTimeout;
    }

    public void setStartupTimeout(long startupTimeout) {
        this.startupTimeout = startupTimeout;
    }

    public long getStopTimeout() {
        return stopTimeout;
    }

    public void setStopTimeout(long stopTimeout) {
        this.stopTimeout = stopTimeout;
    }

    public long getAdbTimeout() {
        return adbTimeout;
    }

    public void setAdbTimeout(long adbTimeout) {
        this.adbTimeout = adbTimeout;
    }

    public List<String> getArgs() {
        return args;
    }

    public void setArgs(List<String> args) {
        this.args = args == null ? new ArrayList<>() : args;
    }

    public String getServerPath() {
        return serverPath;
    }

    public void setServerPath(String serverPath) {
        this.serverPath = serverPath;
    }

    public String getDeviceServerPath() {
        return deviceServerPath;
    }

    public void setDeviceServerPath(String deviceServerPath) {
        this.deviceServerPath = deviceServerPath;
    }

    public String getServerVersion() {
        return serverVersion;
    }

    public void setServerVersion(String serverVersion) {
        this.serverVersion = serverVersion;
    }

    public int getVideoQueueCapacity() {
        return videoQueueCapacity;
    }

    public void setVideoQueueCapacity(int videoQueueCapacity) {
        this.videoQueueCapacity = videoQueueCapacity;
    }

    public int getMaxFps() {
        return maxFps;
    }

    public void setMaxFps(int maxFps) {
        this.maxFps = maxFps;
    }

    public int getVideoBitRate() {
        return videoBitRate;
    }

    public void setVideoBitRate(int videoBitRate) {
        this.videoBitRate = videoBitRate;
    }

    public long getConnectTimeout() {
        return connectTimeout;
    }

    public void setConnectTimeout(long connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    public long getReadTimeout() {
        return readTimeout;
    }

    public void setReadTimeout(long readTimeout) {
        this.readTimeout = readTimeout;
    }

    public int getMaxPacketBytes() {
        return maxPacketBytes;
    }

    public void setMaxPacketBytes(int maxPacketBytes) {
        this.maxPacketBytes = maxPacketBytes;
    }

    public int getReconnectAttempts() {
        return reconnectAttempts;
    }

    public void setReconnectAttempts(int reconnectAttempts) {
        this.reconnectAttempts = reconnectAttempts;
    }

    public long getReconnectDelay() {
        return reconnectDelay;
    }

    public void setReconnectDelay(long reconnectDelay) {
        this.reconnectDelay = reconnectDelay;
    }

    public long getDeviceCheckInterval() {
        return deviceCheckInterval;
    }

    public void setDeviceCheckInterval(long deviceCheckInterval) {
        this.deviceCheckInterval = deviceCheckInterval;
    }

    public int getWsQueueCapacity() {
        return wsQueueCapacity;
    }

    public void setWsQueueCapacity(int wsQueueCapacity) {
        this.wsQueueCapacity = wsQueueCapacity;
    }

    public int getWsMaxSubscriptionsPerClient() {
        return wsMaxSubscriptionsPerClient;
    }

    public void setWsMaxSubscriptionsPerClient(int wsMaxSubscriptionsPerClient) {
        this.wsMaxSubscriptionsPerClient = wsMaxSubscriptionsPerClient;
    }

    public long getWsHeartbeatInterval() {
        return wsHeartbeatInterval;
    }

    public void setWsHeartbeatInterval(long wsHeartbeatInterval) {
        this.wsHeartbeatInterval = wsHeartbeatInterval;
    }

    public long getWsStatusInterval() {
        return wsStatusInterval;
    }

    public void setWsStatusInterval(long wsStatusInterval) {
        this.wsStatusInterval = wsStatusInterval;
    }

    public long getWsMaxIdleTimeout() {
        return wsMaxIdleTimeout;
    }

    public void setWsMaxIdleTimeout(long wsMaxIdleTimeout) {
        this.wsMaxIdleTimeout = wsMaxIdleTimeout;
    }
}