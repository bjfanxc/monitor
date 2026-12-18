package com.xinrun.system.device.scrcpy.video.model;

/**
 * scrcpy 视频流会话状态。
 *
 */
public enum ScrcpyVideoStreamState {
    /**
     * 会话已创建，正在准备 server、端口和视频 socket
     */
    STARTING,

    /**
     * 已完成握手并持续读取 H.264 数据
     */
    RUNNING,

    /**
     * 视频流异常退出，等待重连
     */
    RECONNECTING,

    /**
     * 正在停止会话并释放资源
     */
    STOPPING,

    /**
     * 会话已主动停止
     */
    STOPPED,

    /**
     * 启动失败或重连次数耗尽
     */
    FAILED
}