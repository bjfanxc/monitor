package com.ruoyi.system.device.scrcpy.video.ws;

import java.io.IOException;

/**
 * 视频推送的底层发送通道抽象。
 *
 * <p>实现类负责真正的网络写出(当前为 WebSocket)，必须由
 * {@link ScrcpyVideoClientConnection} 的独立发送线程调用，不允许多线程并发写出。</p>
 *
 * @author ruoyi
 */
public interface ScrcpyVideoSink
{
    /**
     * 客户端唯一标识
     */
    String getClientId();

    /**
     * 连接是否仍然可用
     */
    boolean isOpen();

    /**
     * 发送二进制视频帧
     */
    void sendBinary(byte[] payload) throws IOException;

    /**
     * 发送文本(JSON)消息
     */
    void sendText(String payload) throws IOException;

    /**
     * 关闭底层连接，方法需幂等
     */
    void close();
}
