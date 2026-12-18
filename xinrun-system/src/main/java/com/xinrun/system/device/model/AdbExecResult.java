package com.xinrun.system.device.model;

/**
 * ADB 命令执行结果
 *
 */
public class AdbExecResult {
    /**
     * 进程是否正常退出且退出码为 0
     */
    private boolean success;

    /**
     * 进程退出码，超时未结束时为 -1
     */
    private int exitCode;

    /**
     * 是否因为超时被强制结束
     */
    private boolean timedOut;

    /**
     * 实际执行的命令(空格拼接，仅用于日志展示)
     */
    private String command;

    /**
     * 标准输出
     */
    private String stdout;

    /**
     * 错误输出
     */
    private String stderr;

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public int getExitCode() {
        return exitCode;
    }

    public void setExitCode(int exitCode) {
        this.exitCode = exitCode;
    }

    public boolean isTimedOut() {
        return timedOut;
    }

    public void setTimedOut(boolean timedOut) {
        this.timedOut = timedOut;
    }

    public String getCommand() {
        return command;
    }

    public void setCommand(String command) {
        this.command = command;
    }

    public String getStdout() {
        return stdout;
    }

    public void setStdout(String stdout) {
        this.stdout = stdout;
    }

    public String getStderr() {
        return stderr;
    }

    public void setStderr(String stderr) {
        this.stderr = stderr;
    }
}