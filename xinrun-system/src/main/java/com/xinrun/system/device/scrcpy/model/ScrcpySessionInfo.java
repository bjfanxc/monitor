package com.xinrun.system.device.scrcpy.model;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * scrcpy 投屏会话信息(对外返回对象)
 *
 */
public class ScrcpySessionInfo {
    /**
     * 设备 ADB serial
     */
    private String serial;

    /**
     * 会话唯一标识
     */
    private String sessionId;

    /**
     * 会话状态
     */
    private String state;

    /**
     * 进程是否运行
     */
    private boolean running;

    /**
     * 操作系统进程 PID
     */
    private Long pid;

    /**
     * 会话启动时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date startedAt;

    /**
     * 进程退出码
     */
    private Integer exitCode;

    /**
     * 最近一次错误信息
     */
    private String lastError;

    /**
     * 启动命令(参数已按实际下发顺序记录)
     */
    private List<String> commandLine = new ArrayList<>();

    /**
     * 最近输出的日志(最多 200 行)
     */
    private List<String> recentOutput = new ArrayList<>();

    public static ScrcpySessionInfo notStarted(String serial) {
        ScrcpySessionInfo info = new ScrcpySessionInfo();
        info.setSerial(serial);
        info.setState("NOT_STARTED");
        info.setRunning(false);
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

    public Long getPid() {
        return pid;
    }

    public void setPid(Long pid) {
        this.pid = pid;
    }

    public Date getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Date startedAt) {
        this.startedAt = startedAt;
    }

    public Integer getExitCode() {
        return exitCode;
    }

    public void setExitCode(Integer exitCode) {
        this.exitCode = exitCode;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }

    public List<String> getCommandLine() {
        return commandLine;
    }

    public void setCommandLine(List<String> commandLine) {
        this.commandLine = commandLine;
    }

    public List<String> getRecentOutput() {
        return recentOutput;
    }

    public void setRecentOutput(List<String> recentOutput) {
        this.recentOutput = recentOutput;
    }
}