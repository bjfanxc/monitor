package com.ruoyi.system.device.scrcpy.video;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * scrcpy 5.0.1 server 视频 socket 协议常量与二进制读取工具。
 *
 * <p>协议依据 scrcpy v5.0.1 官方 server 源码确认。scrcpy 内部协议会随版本变化，
 * server-version 与实际 scrcpy-server 必须严格匹配。</p>
 *
 * @author ruoyi
 */
public final class ScrcpyVideoProtocol
{
    /** H.264 codec id: ASCII "h264" */
    public static final int CODEC_ID_H264 = 0x68323634;

    /** 视频和音频 packet 固定头部长度 */
    public static final int PACKET_HEADER_SIZE = 12;

    /** session packet 标志位 */
    public static final long PACKET_FLAG_SESSION = 1L << 63;

    /** MediaCodec codec config packet 标志位 */
    public static final long PACKET_FLAG_CONFIG = 1L << 62;

    /** 关键帧标志位 */
    public static final long PACKET_FLAG_KEY_FRAME = 1L << 61;

    /** PTS 有效位掩码 */
    public static final long PACKET_PTS_MASK = PACKET_FLAG_KEY_FRAME - 1;

    /** server 发送的设备名称字段长度 */
    public static final int DEVICE_NAME_FIELD_LENGTH = 64;

    private ScrcpyVideoProtocol()
    {
    }

    /**
     * 读取固定长度数据，遇到 EOF 时抛出明确异常。
     */
    public static byte[] readFully(InputStream input, int length, String field) throws IOException
    {
        byte[] data = new byte[length];
        int offset = 0;
        while (offset < length)
        {
            int read = input.read(data, offset, length - offset);
            if (read < 0)
            {
                throw new EOFException("视频流在读取" + field + "时结束，已读取 " + offset + "/" + length + " 字节");
            }
            offset += read;
        }
        return data;
    }

    /**
     * 按协议大端序读取 32 位无符号整数。
     */
    public static int readInt32BE(byte[] data, int offset)
    {
        return (data[offset] & 0xFF) << 24
                | (data[offset + 1] & 0xFF) << 16
                | (data[offset + 2] & 0xFF) << 8
                | (data[offset + 3] & 0xFF);
    }

    /**
     * 按协议大端序读取 64 位 packet pts/flags。
     */
    public static long readInt64BE(byte[] data, int offset)
    {
        return ((long) (data[offset] & 0xFF) << 56)
                | ((long) (data[offset + 1] & 0xFF) << 48)
                | ((long) (data[offset + 2] & 0xFF) << 40)
                | ((long) (data[offset + 3] & 0xFF) << 32)
                | ((long) (data[offset + 4] & 0xFF) << 24)
                | ((long) (data[offset + 5] & 0xFF) << 16)
                | ((long) (data[offset + 6] & 0xFF) << 8)
                | ((long) (data[offset + 7] & 0xFF));
    }

    public static boolean isSessionPacket(byte[] header)
    {
        return header.length > 0 && (header[0] & 0x80) != 0;
    }

    public static boolean isConfigPacket(long ptsAndFlags)
    {
        return (ptsAndFlags & PACKET_FLAG_CONFIG) != 0;
    }

    public static boolean isKeyFrame(long ptsAndFlags)
    {
        return (ptsAndFlags & PACKET_FLAG_KEY_FRAME) != 0;
    }

    public static long extractPts(long ptsAndFlags)
    {
        return ptsAndFlags & PACKET_PTS_MASK;
    }

    /**
     * 解析 64 字节设备名称字段，截断到第一个 NUL。
     */
    public static String parseDeviceName(byte[] field)
    {
        int length = field.length;
        for (int i = 0; i < field.length; i++)
        {
            if (field[i] == 0)
            {
                length = i;
                break;
            }
        }
        return new String(field, 0, length, StandardCharsets.UTF_8).trim();
    }

    public static String codecName(int codecId)
    {
        return codecId == CODEC_ID_H264 ? "h264" : "unknown";
    }
}