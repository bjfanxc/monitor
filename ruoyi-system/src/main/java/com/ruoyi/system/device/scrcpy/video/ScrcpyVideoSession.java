package com.ruoyi.system.device.scrcpy.video;

import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoPacket;
import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoStreamInfo;
import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoStreamState;
import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoStreamStats;

import java.io.Closeable;
import java.io.IOException;
import java.net.Socket;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 单台设备独立持有的 scrcpy 视频流会话。
 *
 * <p>视频 packet 使用容量固定的队列，队列满时丢弃最旧 packet，避免慢消费者导致堆内存持续增长。
 * 最近一次 config packet(SPS/PPS)另外保存，队列拥塞时仍可供新的消费者获取。</p>
 *
 * @author ruoyi
 */
public class ScrcpyVideoSession
{
    private static final int MAX_OUTPUT_LINES = 200;

    private static final long BIT_RATE_WINDOW_NANOS = TimeUnit.SECONDS.toNanos(1);

    private static final long STALE_RATE_NANOS = TimeUnit.SECONDS.toNanos(3);

    /** 计算瞬时码率所需的最小统计窗口，避免突发流量放大结果 */
    private static final long MIN_RATE_WINDOW_NANOS = TimeUnit.MILLISECONDS.toNanos(250);

    private final String serial;

    private final String sessionId;

    private final Date startedAt;

    private final LinkedBlockingQueue<ScrcpyVideoPacket> packetQueue;

    private final AtomicReference<ScrcpyVideoConnection> activeConnection = new AtomicReference<>();

    private final AtomicBoolean manualStop = new AtomicBoolean(false);

    private final AtomicLong frameCount = new AtomicLong();

    private final AtomicLong configPacketCount = new AtomicLong();

    private final AtomicLong droppedPacketCount = new AtomicLong();

    private final AtomicLong totalBytes = new AtomicLong();

    private final Object statsLock = new Object();

    private final Object configLock = new Object();

    private final Object outputLock = new Object();

    private final Deque<String> recentOutput = new ArrayDeque<>(MAX_OUTPUT_LINES);

    private volatile ScrcpyVideoStreamState state = ScrcpyVideoStreamState.STARTING;

    private volatile String codec;

    private volatile Integer width;

    private volatile Integer height;

    private volatile String deviceName;

    private volatile Date connectedAt;

    private volatile String lastError;

    private volatile int reconnectAttempts;

    private volatile long lastFrameAtMillis;

    private volatile long lastFrameNanos;

    private volatile long windowStartNanos = System.nanoTime();

    private volatile long windowBytes;

    private volatile long lastBitRate;

    private volatile long fpsWindowStartNanos = System.nanoTime();

    private volatile int fpsWindowFrames;

    private volatile double lastFps;

    private volatile byte[] latestCodecConfig;

    public ScrcpyVideoSession(String serial, int queueCapacity)
    {
        this.serial = serial;
        this.sessionId = UUID.randomUUID().toString();
        this.startedAt = new Date();
        this.packetQueue = new LinkedBlockingQueue<>(Math.max(1, queueCapacity));
    }

    public String getSerial()
    {
        return serial;
    }

    public String getSessionId()
    {
        return sessionId;
    }

    public ScrcpyVideoStreamState getState()
    {
        return state;
    }

    public void setState(ScrcpyVideoStreamState state)
    {
        this.state = state;
    }

    public boolean isManualStop()
    {
        return manualStop.get();
    }

    public void markManualStop()
    {
        manualStop.set(true);
    }

    public String getLastError()
    {
        return lastError;
    }

    public void setLastError(String lastError)
    {
        this.lastError = lastError;
    }

    public int getReconnectAttempts()
    {
        return reconnectAttempts;
    }

    public int incrementReconnectAttempts()
    {
        return ++reconnectAttempts;
    }

    public void resetReconnectAttempts()
    {
        reconnectAttempts = 0;
    }

    public void setCodec(String codec)
    {
        this.codec = codec;
    }

    public void setDeviceName(String deviceName)
    {
        this.deviceName = deviceName;
    }

    public String getDeviceName()
    {
        return deviceName;
    }

    public void updateSessionSize(int width, int height)
    {
        this.width = width;
        this.height = height;
    }

    public void markConnected()
    {
        this.connectedAt = new Date();
    }

    public ScrcpyVideoConnection getActiveConnection()
    {
        return activeConnection.get();
    }

    public void setActiveConnection(ScrcpyVideoConnection connection)
    {
        ScrcpyVideoConnection previous = activeConnection.getAndSet(connection);
        if (previous != null && previous != connection)
        {
            previous.close(1000L);
        }
    }

    public ScrcpyVideoConnection clearActiveConnection(ScrcpyVideoConnection connection)
    {
        if (connection == null)
        {
            return null;
        }
        return activeConnection.compareAndSet(connection, null) ? connection : null;
    }

    public boolean isCurrentConnection(ScrcpyVideoConnection connection)
    {
        return connection != null && activeConnection.get() == connection;
    }

    /**
     * 将原始 payload 放入固定容量队列。队列满时丢弃最旧 packet，保证生产者不会无限阻塞或占用内存。
     */
    public void offerPacket(ScrcpyVideoPacket packet)
    {
        if (packet.isConfig())
        {
            synchronized (configLock)
            {
                latestCodecConfig = packet.getData();
            }
            configPacketCount.incrementAndGet();
        }
        else
        {
            Date receivedAt = packet.getReceivedAt();
            lastFrameAtMillis = receivedAt.getTime();
            lastFrameNanos = System.nanoTime();
            frameCount.incrementAndGet();
            updateFpsWindow();
        }

        long size = packet.getSize();
        totalBytes.addAndGet(size);
        updateBitRateWindow(size);

        while (!packetQueue.offer(packet))
        {
            ScrcpyVideoPacket dropped = packetQueue.poll();
            if (dropped != null)
            {
                droppedPacketCount.incrementAndGet();
            }
        }
    }

    public ScrcpyVideoPacket pollPacket(long timeout, TimeUnit unit) throws InterruptedException
    {
        return packetQueue.poll(timeout, unit);
    }

    /**
     * 获取最近一次 codec config packet 的副本，通常包含 SPS/PPS。
     */
    public byte[] getLatestCodecConfig()
    {
        synchronized (configLock)
        {
            return latestCodecConfig == null ? null : latestCodecConfig.clone();
        }
    }

    private void updateBitRateWindow(long bytes)
    {
        long now = System.nanoTime();
        windowBytes += bytes;
        long elapsed = now - windowStartNanos;
        if (elapsed >= BIT_RATE_WINDOW_NANOS)
        {
            lastBitRate = elapsed <= 0 ? 0 : windowBytes * 8L * TimeUnit.SECONDS.toNanos(1) / elapsed;
            windowBytes = 0;
            windowStartNanos = now;
        }
    }

    private void updateFpsWindow()
    {
        long now = System.nanoTime();
        fpsWindowFrames++;
        long elapsed = now - fpsWindowStartNanos;
        if (elapsed >= BIT_RATE_WINDOW_NANOS)
        {
            lastFps = elapsed <= 0 ? 0D : fpsWindowFrames * (double) TimeUnit.SECONDS.toNanos(1) / elapsed;
            fpsWindowFrames = 0;
            fpsWindowStartNanos = now;
        }
    }

    public ScrcpyVideoStreamStats snapshotStats()
    {
        ScrcpyVideoStreamStats stats = new ScrcpyVideoStreamStats();
        stats.setFrameCount(frameCount.get());
        stats.setConfigPacketCount(configPacketCount.get());
        stats.setDroppedPacketCount(droppedPacketCount.get());
        stats.setTotalBytes(totalBytes.get());
        stats.setQueueSize(packetQueue.size());
        stats.setQueueCapacity(packetQueue.remainingCapacity() + packetQueue.size());

        long now = System.nanoTime();
        long rate = lastBitRate;
        if (lastFrameNanos == 0 || now - lastFrameNanos > STALE_RATE_NANOS)
        {
            rate = 0;
        }
        else if (windowBytes > 0)
        {
            long elapsed = now - windowStartNanos;
            // 窗口过短时瞬时码率会被本机 localhost 突发流量放大，沿用上一个完整窗口的统计值
            if (elapsed >= MIN_RATE_WINDOW_NANOS)
            {
                rate = windowBytes * 8L * TimeUnit.SECONDS.toNanos(1) / elapsed;
            }
        }
        stats.setBitRate(rate);
        double fps = lastFps;
        if (lastFrameNanos == 0 || now - lastFrameNanos > STALE_RATE_NANOS)
        {
            fps = 0D;
        }
        else if (fpsWindowFrames > 0)
        {
            long elapsed = now - fpsWindowStartNanos;
            if (elapsed >= MIN_RATE_WINDOW_NANOS)
            {
                fps = fpsWindowFrames * (double) TimeUnit.SECONDS.toNanos(1) / elapsed;
            }
        }
        stats.setFps(Math.round(fps * 10D) / 10D);
        if (lastFrameAtMillis > 0)
        {
            stats.setLastFrameAt(new Date(lastFrameAtMillis));
            stats.setLastFrameAgeMillis(Math.max(0L, System.currentTimeMillis() - lastFrameAtMillis));
        }
        return stats;
    }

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

    public List<String> getRecentOutput()
    {
        synchronized (outputLock)
        {
            return new ArrayList<>(recentOutput);
        }
    }

    public ScrcpyVideoStreamInfo toInfo()
    {
        ScrcpyVideoStreamInfo info = new ScrcpyVideoStreamInfo();
        info.setSerial(serial);
        info.setSessionId(sessionId);
        info.setState(state.name());
        info.setRunning(state == ScrcpyVideoStreamState.RUNNING);
        info.setCodec(codec);
        info.setWidth(width);
        info.setHeight(height);
        info.setDeviceName(deviceName);
        ScrcpyVideoConnection connection = activeConnection.get();
        if (connection != null)
        {
            info.setPid(connection.getProcess().pid());
            info.setLocalPort(connection.getLocalPort());
            info.setProcessAlive(connection.getProcess().isAlive());
        }
        info.setStartedAt(startedAt);
        info.setConnectedAt(connectedAt);
        info.setLastError(lastError);
        info.setReconnectAttempts(reconnectAttempts);
        info.setStats(snapshotStats());
        return info;
    }
}

/**
 * 一次 server/socket/adb forward 连接所对应的资源集合，close 方法幂等且可从读取线程调用。
 */
final class ScrcpyVideoConnection implements Closeable
{
    private final long generation;

    private final Process process;

    private final Socket socket;

    private final int localPort;

    private final String scid;

    private final AtomicBoolean terminalHandled = new AtomicBoolean(false);

    private final AtomicBoolean closed = new AtomicBoolean(false);

    private volatile Thread readerThread;

    private volatile Thread stdoutThread;

    private volatile Thread stderrThread;

    ScrcpyVideoConnection(long generation, Process process, Socket socket, int localPort, String scid)
    {
        this.generation = generation;
        this.process = process;
        this.socket = socket;
        this.localPort = localPort;
        this.scid = scid;
    }

    public long getGeneration()
    {
        return generation;
    }

    public Process getProcess()
    {
        return process;
    }

    public Socket getSocket()
    {
        return socket;
    }

    public int getLocalPort()
    {
        return localPort;
    }

    public String getScid()
    {
        return scid;
    }

    public boolean markTerminalHandled()
    {
        return terminalHandled.compareAndSet(false, true);
    }

    public void setReaderThread(Thread readerThread)
    {
        this.readerThread = readerThread;
    }

    public void setStdoutThread(Thread stdoutThread)
    {
        this.stdoutThread = stdoutThread;
    }

    public void setStderrThread(Thread stderrThread)
    {
        this.stderrThread = stderrThread;
    }

    @Override
    public void close()
    {
        close(1000L);
    }

    public void close(long stopTimeoutMillis)
    {
        if (!closed.compareAndSet(false, true))
        {
            return;
        }
        closeQuietly(socket);
        try
        {
            process.getOutputStream().close();
        }
        catch (IOException ignored)
        {
        }

        if (process.isAlive())
        {
            process.destroy();
            try
            {
                if (!process.waitFor(Math.max(100L, stopTimeoutMillis), TimeUnit.MILLISECONDS))
                {
                    process.destroyForcibly();
                    process.waitFor(2L, TimeUnit.SECONDS);
                }
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
                process.destroyForcibly();
            }
        }

        joinThread(stdoutThread, 1000L);
        joinThread(stderrThread, 1000L);
        joinThread(readerThread, 1000L);
        closeQuietly(process.getInputStream());
        closeQuietly(process.getErrorStream());
    }

    private static void joinThread(Thread thread, long timeoutMillis)
    {
        if (thread == null || thread == Thread.currentThread())
        {
            return;
        }
        try
        {
            thread.join(timeoutMillis);
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
        }
    }

    private static void closeQuietly(Closeable closeable)
    {
        if (closeable == null)
        {
            return;
        }
        try
        {
            closeable.close();
        }
        catch (IOException ignored)
        {
        }
    }
}