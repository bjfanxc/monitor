package com.ruoyi.system.device.scrcpy.video.ws;

import com.alibaba.fastjson2.JSONObject;
import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoPacket;
import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoStreamInfo;
import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoStreamState;
import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoStreamStats;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * scrcpy 视频 WebSocket 推送协议。
 *
 * <p>视频数据使用 Binary Frame，避免 Base64 带来的额外开销。二进制帧结构(大端序)：</p>
 * <pre>
 * offset 0   : 1 字节  帧类型，固定 0x01 表示视频帧
 * offset 1   : 1 字节  标志位，bit0=codec config(SPS/PPS)，bit1=关键帧
 * offset 2   : 1 字节  serial 长度 N(UTF-8 字节数，0-255)
 * offset 3   : N 字节  设备 serial
 * 之后       : 8 字节  pts 时间戳(微秒)
 * 之后       : 4 字节  H.264 payload 长度
 * 之后       : H.264 Annex-B payload
 * </pre>
 *
 * <p>状态、异常、心跳、订阅应答等控制信息使用 Text Frame 承载 JSON，type 字段区分消息类型。</p>
 *
 * @author ruoyi
 */
public final class ScrcpyVideoWebSocketProtocol
{
    /** 二进制帧类型：视频数据 */
    public static final byte FRAME_TYPE_VIDEO = 0x01;

    /** 标志位：codec config(SPS/PPS) */
    public static final int FLAG_CODEC_CONFIG = 0x01;

    /** 标志位：关键帧 */
    public static final int FLAG_KEY_FRAME = 0x02;

    /** serial 最大字节数，受帧头单字节长度限制 */
    public static final int MAX_SERIAL_BYTES = 255;

    /** 文本消息类型 */
    public static final String TYPE_READY = "ready";
    public static final String TYPE_STATUS = "status";
    public static final String TYPE_ERROR = "error";
    public static final String TYPE_HEARTBEAT = "heartbeat";
    public static final String TYPE_SUBSCRIBED = "subscribed";
    public static final String TYPE_UNSUBSCRIBED = "unsubscribed";
    public static final String TYPE_PONG = "pong";

    private ScrcpyVideoWebSocketProtocol()
    {
    }

    /**
     * 将 scrcpy packet 编码为带帧头的二进制视频帧。
     */
    public static byte[] encodeVideoFrame(String serial, ScrcpyVideoPacket packet)
    {
        return encodeVideoFrame(serial, packet.getData(), packet.getPts(), packet.isConfig(), packet.isKeyFrame());
    }

    /**
     * 编码缓存中的 codec config，供新订阅客户端在首个关键帧之前完成解码器初始化。
     */
    public static byte[] encodeCodecConfigFrame(String serial, byte[] payload)
    {
        return encodeVideoFrame(serial, payload, 0L, true, true);
    }

    /**
     * 按协议编码单个视频帧。
     *
     * @param serial  设备序列号
     * @param payload H.264 Annex-B 数据
     * @param pts     微秒时间戳
     * @param config  是否为 codec config
     * @param keyFrame 是否为关键帧
     */
    public static byte[] encodeVideoFrame(String serial, byte[] payload, long pts, boolean config, boolean keyFrame)
    {
        byte[] serialBytes = serial.getBytes(StandardCharsets.UTF_8);
        if (serialBytes.length > MAX_SERIAL_BYTES)
        {
            throw new IllegalArgumentException("serial 超出帧头长度限制: " + serial);
        }
        int flags = 0;
        if (config)
        {
            flags |= FLAG_CODEC_CONFIG;
        }
        if (keyFrame)
        {
            flags |= FLAG_KEY_FRAME;
        }
        int total = 3 + serialBytes.length + 8 + 4 + payload.length;
        ByteBuffer buffer = ByteBuffer.allocate(total);
        buffer.put(FRAME_TYPE_VIDEO);
        buffer.put((byte) flags);
        buffer.put((byte) serialBytes.length);
        buffer.put(serialBytes);
        buffer.putLong(pts);
        buffer.putInt(payload.length);
        buffer.put(payload);
        return buffer.array();
    }

    /**
     * 连接建立后的欢迎消息，告知心跳间隔与订阅上限。
     */
    public static String readyMessage(String clientId, long heartbeatInterval, int maxSubscriptions)
    {
        JSONObject json = base(TYPE_READY);
        json.put("clientId", clientId);
        json.put("heartbeatInterval", heartbeatInterval);
        json.put("maxSubscriptions", maxSubscriptions);
        json.put("protocolVersion", 1);
        return json.toJSONString();
    }

    /**
     * 投屏状态消息，包含会话状态与关键统计信息。
     */
    public static String statusMessage(ScrcpyVideoStreamInfo info)
    {
        JSONObject json = base(TYPE_STATUS);
        json.put("serial", info.getSerial());
        json.put("state", info.getState());
        json.put("running", info.isRunning());
        json.put("codec", info.getCodec());
        json.put("width", info.getWidth());
        json.put("height", info.getHeight());
        json.put("deviceName", info.getDeviceName());
        json.put("lastError", info.getLastError());
        json.put("reconnectAttempts", info.getReconnectAttempts());
        ScrcpyVideoStreamStats stats = info.getStats();
        if (stats != null)
        {
            JSONObject statJson = new JSONObject();
            statJson.put("frameCount", stats.getFrameCount());
            statJson.put("droppedPacketCount", stats.getDroppedPacketCount());
            statJson.put("bitRate", stats.getBitRate());
            statJson.put("lastFrameAgeMillis", stats.getLastFrameAgeMillis());
            json.put("stats", statJson);
        }
        return json.toJSONString();
    }

    /**
     * 投屏异常消息
     */
    public static String errorMessage(String serial, String code, String message)
    {
        JSONObject json = base(TYPE_ERROR);
        json.put("serial", serial);
        json.put("code", code);
        json.put("message", message);
        return json.toJSONString();
    }

    /**
     * 心跳消息，由服务端在空闲时主动发送
     */
    public static String heartbeatMessage()
    {
        JSONObject json = base(TYPE_HEARTBEAT);
        json.put("timestamp", System.currentTimeMillis());
        return json.toJSONString();
    }

    /**
     * 订阅成功应答
     */
    public static String subscribedMessage(String serial)
    {
        JSONObject json = base(TYPE_SUBSCRIBED);
        json.put("serial", serial);
        return json.toJSONString();
    }

    /**
     * 取消订阅应答
     */
    public static String unsubscribedMessage(String serial)
    {
        JSONObject json = base(TYPE_UNSUBSCRIBED);
        json.put("serial", serial);
        return json.toJSONString();
    }

    /**
     * 客户端 ping 的服务端应答
     */
    public static String pongMessage()
    {
        JSONObject json = base(TYPE_PONG);
        json.put("timestamp", System.currentTimeMillis());
        return json.toJSONString();
    }

    private static JSONObject base(String type)
    {
        JSONObject json = new JSONObject();
        json.put("type", type);
        json.put("timestamp", System.currentTimeMillis());
        return json;
    }

    /**
     * 会话状态名是否为失败态
     */
    public static boolean isFailedState(String state)
    {
        return state != null && ScrcpyVideoStreamState.FAILED.name().equals(state);
    }
}
