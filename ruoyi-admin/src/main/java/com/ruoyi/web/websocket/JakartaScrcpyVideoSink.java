package com.ruoyi.web.websocket;

import com.ruoyi.system.device.scrcpy.video.ws.ScrcpyVideoSink;
import jakarta.websocket.CloseReason;
import jakarta.websocket.Session;

import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * 基于 jakarta.websocket Session 的视频推送通道实现。
 *
 * <p>仅允许由客户端连接自己的发送线程调用，避免多个线程并发写同一个 Session。
 * 发送使用 BasicRemote 同步写出，慢连接的阻塞只影响该客户端自身的发送线程。</p>
 *
 * @author ruoyi
 */
class JakartaScrcpyVideoSink implements ScrcpyVideoSink
{
    private final Session session;

    JakartaScrcpyVideoSink(Session session)
    {
        this.session = session;
    }

    @Override
    public String getClientId()
    {
        return session.getId();
    }

    @Override
    public boolean isOpen()
    {
        return session.isOpen();
    }

    @Override
    public void sendBinary(byte[] payload) throws IOException
    {
        session.getBasicRemote().sendBinary(ByteBuffer.wrap(payload));
    }

    @Override
    public void sendText(String payload) throws IOException
    {
        session.getBasicRemote().sendText(payload);
    }

    @Override
    public void close()
    {
        try
        {
            if (session.isOpen())
            {
                session.close(new CloseReason(CloseReason.CloseCodes.NORMAL_CLOSURE, "server closed"));
            }
        }
        catch (IOException ignored)
        {
            // 连接已断开，无需处理
        }
    }
}
