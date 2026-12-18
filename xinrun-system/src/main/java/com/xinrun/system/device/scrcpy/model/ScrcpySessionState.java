package com.xinrun.system.device.scrcpy.model;

/**
 * scrcpy 投屏会话状态
 *
 */
public enum ScrcpySessionState {
    /**
     * 进程已创建，等待启动确认
     */
    STARTING,

    /**
     * 进程运行中
     */
    RUNNING,

    /**
     * 正在停止
     */
    STOPPING,

    /**
     * 已正常停止(主动停止)
     */
    STOPPED,

    /**
     * 进程自行退出(exitCode=0)
     */
    EXITED,

    /**
     * 进程异常退出或启动失败
     */
    FAILED
}