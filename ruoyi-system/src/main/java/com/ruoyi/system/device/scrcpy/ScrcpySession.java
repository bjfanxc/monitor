package com.ruoyi.system.device.scrcpy;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ruoyi.system.device.scrcpy.model.ScrcpySessionInfo;
import com.ruoyi.system.device.scrcpy.model.ScrcpySessionState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * 单台设备的 scrcpy 投屏会话，持有进程、输出线程与最近日志。
 *
 * @author ruoyi
 */
public class ScrcpySession
{
    private static final int MAX_OUTPUT_LINES = 200;

    private final String serial;

    private final String sessionId;

    private final Date startedAt;

    private final Deque<String> recentOutput = new ArrayDeque<>(MAX_OUTPUT_LINES);

    private final Object outputLock = new Object();

    private volatile ScrcpySessionState state = ScrcpySessionState.STARTING;

    private volatile Process process;

    private volatile Integer exitCode;

    private volatile String lastError;

    private volatile boolean manualStop;

    private volatile List<String> commandLine = new ArrayList<>();

    private volatile Thread stdoutThread;

    private volatile Thread stderrThread;

    public ScrcpySession(String serial)
    {
        this.serial = serial;
        this.sessionId = UUID.randomUUID().toString();
        this.startedAt = new Date();
    }

    public String getSerial()
    {
        return serial;
    }

    public String getSessionId()
    {
        return sessionId;
    }

    public Date getStartedAt()
    {
        return startedAt;
    }

    public ScrcpySessionState getState()
    {
        return state;
    }

    public void setState(ScrcpySessionState state)
    {
        this.state = state;
    }

    @JsonIgnore
    public Process getProcess()
    {
        return process;
    }

    public void setProcess(Process process)
    {
        this.process = process;
    }

    public Integer getExitCode()
    {
        return exitCode;
    }

    public void setExitCode(Integer exitCode)
    {
        this.exitCode = exitCode;
    }

    public String getLastError()
    {
        return lastError;
    }

    public void setLastError(String lastError)
    {
        this.lastError = lastError;
    }

    public boolean isManualStop()
    {
        return manualStop;
    }

    public void setManualStop(boolean manualStop)
    {
        this.manualStop = manualStop;
    }

    public List<String> getCommandLine()
    {
        return commandLine;
    }

    public void setCommandLine(List<String> commandLine)
    {
        this.commandLine = commandLine;
    }

    @JsonIgnore
    public Thread getStdoutThread()
    {
        return stdoutThread;
    }

    public void setStdoutThread(Thread stdoutThread)
    {
        this.stdoutThread = stdoutThread;
    }

    @JsonIgnore
    public Thread getStderrThread()
    {
        return stderrThread;
    }

    public void setStderrThread(Thread stderrThread)
    {
        this.stderrThread = stderrThread;
    }

    /**
     * 进程是否存活且未处于停止流程中
     */
    public boolean isRunning()
    {
        Process current = process;
        return current != null && current.isAlive()
                && state != ScrcpySessionState.STOPPING
                && state != ScrcpySessionState.STOPPED;
    }

    public long getPid()
    {
        Process current = process;
        return current == null ? -1L : current.pid();
    }

    /**
     * 追加进程输出，保持最近 200 行，避免无限占用内存
     */
    public void appendOutput(String line)
    {
        if (line == null)
        {
            return;
        }
        String value = line.length() > 4000 ? line.substring(0, 4000) : line;
        synchronized (outputLock)
        {
            if (recentOutput.size() >= MAX_OUTPUT_LINES)
            {
                recentOutput.removeFirst();
            }
            recentOutput.addLast(value);
        }
    }

    @JsonIgnore
    public List<String> getRecentOutput()
    {
        synchronized (outputLock)
        {
            return new ArrayList<>(recentOutput);
        }
    }

    public ScrcpySessionInfo toInfo()
    {
        ScrcpySessionInfo info = new ScrcpySessionInfo();
        info.setSerial(serial);
        info.setSessionId(sessionId);
        info.setState(state.name());
        info.setRunning(isRunning());
        long pid = getPid();
        info.setPid(pid > 0 ? pid : null);
        info.setStartedAt(startedAt);
        info.setExitCode(exitCode);
        info.setLastError(lastError);
        info.setCommandLine(new ArrayList<>(commandLine));
        info.setRecentOutput(getRecentOutput());
        return info;
    }
}