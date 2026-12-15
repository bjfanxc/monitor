package com.ruoyi.system.device.scrcpy.video.ws;

import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoClientMetrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 单个浏览器客户端对应的推送连接。
 *
 * <p>每个客户端持有独立的有界队列与独立发送线程：
 * 视频生产线程(每个 serial 一个发布器)只做非阻塞入队，真正的网络写在发送线程中完成，
 * 因此单个慢客户端不会阻塞其他客户端，也不会反压视频生产线程。</p>
 *
 * <p>队列满时丢弃最旧消息；一旦丢弃了视频帧，就进入等待关键帧的重同步状态，
 * 避免把无法解码的 P 帧继续发给浏览器。</p>
 *
 * @author ruoyi
 */
public class ScrcpyVideoClientConnection
{
    private static final Logger log = LoggerFactory.getLogger(ScrcpyVideoClientConnection.class);

    /** 队列中允许的最小容量 */
    private static final int MIN_QUEUE_CAPACITY = 8;

    /** 发送线程等待队列消息的时间(毫秒) */
    private static final long SEND_POLL_MILLIS = 500L;

    /** 队列中的一条待发送消息，binary 与 text 二选一 */
    private static final class OutboundMessage
    {
        private final byte[] binary;

        private final String text;

        private final boolean keyFrame;

        /** 消息入队时间，用于统计排队到实际发送的延迟 */
        private final long enqueuedAtNanos;

        private OutboundMessage(byte[] binary, String text, boolean keyFrame)
        {
            this.binary = binary;
            this.text = text;
            this.keyFrame = keyFrame;
            this.enqueuedAtNanos = System.nanoTime();
        }

        private static OutboundMessage video(byte[] binary, boolean keyFrame)
        {
            return new OutboundMessage(binary, null, keyFrame);
        }

        private static OutboundMessage text(String text)
        {
            return new OutboundMessage(null, text, false);
        }
    }

    private final String clientId;

    private final ScrcpyVideoSink sink;

    private final LinkedBlockingQueue<OutboundMessage> queue;

    private final int queueCapacity;

    private final Set<String> subscriptions = ConcurrentHashMap.newKeySet();

    private final AtomicBoolean closed = new AtomicBoolean(false);

    private final AtomicLong droppedFrames = new AtomicLong();

    private final AtomicLong skippedFrames = new AtomicLong();

    private final AtomicLong droppedTextMessages = new AtomicLong();

    private final AtomicLong sentVideoFrames = new AtomicLong();

    private final AtomicLong sentVideoBytes = new AtomicLong();

    private final AtomicLong sentTextMessages = new AtomicLong();

    private final Object enqueueLock = new Object();

    private final long heartbeatIntervalMillis;

    private final Runnable onDisconnected;

    private volatile boolean resyncRequired = true;

    private volatile long lastPushAt = System.currentTimeMillis();

    private volatile Thread senderThread;

    private volatile long sendWindowStartNanos = System.nanoTime();

    private volatile long sendWindowBytes;

    private volatile long sendWindowFrames;

    private volatile long lastSendBytesPerSecond;

    private volatile double lastSendFramesPerSecond;

    private volatile long latencyWindowStartNanos = System.nanoTime();

    private volatile long latencySumNanos;

    private volatile int latencyCount;

    private volatile long latencyMaxNanos;

    private volatile double lastAvgQueueLatencyMillis;

    private volatile double lastMaxQueueLatencyMillis;

    public ScrcpyVideoClientConnection(String clientId, ScrcpyVideoSink sink, int queueCapacity,
            long heartbeatIntervalMillis, Runnable onDisconnected)
    {
        this.clientId = clientId;
        this.sink = sink;
        this.queueCapacity = Math.max(MIN_QUEUE_CAPACITY, queueCapacity);
        this.queue = new LinkedBlockingQueue<>(this.queueCapacity);
        this.heartbeatIntervalMillis = Math.max(1000L, heartbeatIntervalMillis);
        this.onDisconnected = onDisconnected;
    }

    public String getClientId()
    {
        return clientId;
    }

    public boolean isClosed()
    {
        return closed.get();
    }

    /**
     * 启动独立发送线程。
     */
    public void start()
    {
        Thread thread = new Thread(this::runSender, "scrcpy-ws-send-" + clientId + "-" + UUID.randomUUID());
        thread.setDaemon(true);
        senderThread = thread;
        thread.start();
    }

    /**
     * 非阻塞入队一个视频帧。调用方为对应 serial 的发布器线程。
     */
    public void offerVideo(byte[] frame, boolean keyFrame, boolean config)
    {
        if (closed.get())
        {
            return;
        }
        synchronized (enqueueLock)
        {
            if (!config && resyncRequired && !keyFrame)
            {
                skippedFrames.incrementAndGet();
                return;
            }
            if (config || keyFrame)
            {
                resyncRequired = false;
            }
            boolean gap = false;
            while (!queue.offer(OutboundMessage.video(frame, keyFrame)))
            {
                if (queue.poll() != null)
                {
                    gap = true;
                }
            }
            if (gap)
            {
                droppedFrames.incrementAndGet();
                if (!config && !keyFrame)
                {
                    resyncRequired = true;
                }
            }
        }
    }

    /**
     * 非阻塞入队一条文本消息。队列满时丢弃最旧消息，绝不阻塞视频发布线程。
     */
    public void offerText(String payload)
    {
        if (closed.get() || payload == null)
        {
            return;
        }
        synchronized (enqueueLock)
        {
            while (!queue.offer(OutboundMessage.text(payload)))
            {
                if (queue.poll() != null)
                {
                    droppedTextMessages.incrementAndGet();
                }
            }
        }
    }

    /**
     * 记录订阅的设备 serial，已存在时返回 false。
     */
    public boolean addSubscription(String serial)
    {
        return subscriptions.add(serial);
    }

    public void removeSubscription(String serial)
    {
        subscriptions.remove(serial);
    }

    public boolean hasSubscription(String serial)
    {
        return subscriptions.contains(serial);
    }

    public int subscriptionCount()
    {
        return subscriptions.size();
    }

    public List<String> getSubscriptions()
    {
        return new ArrayList<>(subscriptions);
    }

    public long getDroppedFrames()
    {
        return droppedFrames.get();
    }

    public long getSkippedFrames()
    {
        return skippedFrames.get();
    }

    /**
     * 采集当前客户端的发送队列、吞吐与排队延迟指标。
     */
    public ScrcpyVideoClientMetrics snapshotMetrics()
    {
        ScrcpyVideoClientMetrics metrics = new ScrcpyVideoClientMetrics();
        metrics.setClientId(clientId);
        metrics.setSubscriptions(getSubscriptions());
        metrics.setSubscriptionCount(metrics.getSubscriptions().size());
        metrics.setQueueSize(queue.size());
        metrics.setQueueCapacity(queueCapacity);
        metrics.setDroppedFrames(droppedFrames.get());
        metrics.setSkippedFrames(skippedFrames.get());
        metrics.setDroppedTextMessages(droppedTextMessages.get());
        metrics.setSentVideoFrames(sentVideoFrames.get());
        metrics.setSentVideoBytes(sentVideoBytes.get());
        metrics.setSentTextMessages(sentTextMessages.get());
        metrics.setSendBytesPerSecond(lastSendBytesPerSecond);
        metrics.setSendFramesPerSecond(lastSendFramesPerSecond);
        metrics.setAvgQueueLatencyMillis(lastAvgQueueLatencyMillis);
        metrics.setMaxQueueLatencyMillis(lastMaxQueueLatencyMillis);
        return metrics;
    }

    private void recordSend(OutboundMessage message, int bytes, boolean video)
    {
        long now = System.nanoTime();
        long waitNanos = Math.max(0L, now - message.enqueuedAtNanos);
        latencySumNanos += waitNanos;
        latencyCount += 1;
        if (waitNanos > latencyMaxNanos)
        {
            latencyMaxNanos = waitNanos;
        }
        long latencyElapsed = now - latencyWindowStartNanos;
        if (latencyElapsed >= TimeUnit.SECONDS.toNanos(1))
        {
            if (latencyCount > 0)
            {
                lastAvgQueueLatencyMillis = latencySumNanos / (double) latencyCount / 1_000_000D;
                lastMaxQueueLatencyMillis = latencyMaxNanos / 1_000_000D;
            }
            latencySumNanos = 0L;
            latencyCount = 0;
            latencyMaxNanos = 0L;
            latencyWindowStartNanos = now;
        }

        sendWindowBytes += bytes;
        if (video)
        {
            sendWindowFrames += 1;
        }
        long sendElapsed = now - sendWindowStartNanos;
        if (sendElapsed >= TimeUnit.SECONDS.toNanos(1))
        {
            lastSendBytesPerSecond = sendWindowBytes * TimeUnit.SECONDS.toNanos(1) / sendElapsed;
            lastSendFramesPerSecond = sendWindowFrames * (double) TimeUnit.SECONDS.toNanos(1) / sendElapsed;
            sendWindowBytes = 0L;
            sendWindowFrames = 0L;
            sendWindowStartNanos = now;
        }
    }

    /**
     * 关闭连接，幂等。
     */
    public void close()
    {
        if (!closed.compareAndSet(false, true))
        {
            return;
        }
        queue.clear();
        try
        {
            sink.close();
        }
        catch (RuntimeException e)
        {
            log.debug("关闭 scrcpy 视频推送连接异常, client={}, error={}", clientId, e.getMessage());
        }
        Thread thread = senderThread;
        if (thread != null && thread != Thread.currentThread())
        {
            thread.interrupt();
        }
    }

    private void runSender()
    {
        try
        {
            while (!closed.get())
            {
                OutboundMessage message = queue.poll(SEND_POLL_MILLIS, TimeUnit.MILLISECONDS);
                if (message == null)
                {
                    sendHeartbeatIfIdle();
                    continue;
                }
                if (message.binary != null)
                {
                    sink.sendBinary(message.binary);
                    sentVideoFrames.incrementAndGet();
                    sentVideoBytes.addAndGet(message.binary.length);
                    recordSend(message, message.binary.length, true);
                }
                else
                {
                    sink.sendText(message.text);
                    sentTextMessages.incrementAndGet();
                    recordSend(message, message.text.getBytes(StandardCharsets.UTF_8).length, false);
                }
                lastPushAt = System.currentTimeMillis();
                if (!sink.isOpen())
                {
                    break;
                }
            }
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
        }
        catch (Exception e)
        {
            log.info("scrcpy 视频推送客户端写失败, client={}, error={}", clientId, e.getMessage());
        }
        finally
        {
            closed.set(true);
            queue.clear();
            if (onDisconnected != null)
            {
                try
                {
                    onDisconnected.run();
                }
                catch (RuntimeException e)
                {
                    log.warn("scrcpy 视频推送客户端清理异常, client={}, error={}", clientId, e.getMessage());
                }
            }
        }
    }

    private void sendHeartbeatIfIdle() throws Exception
    {
        if (queue.isEmpty() && System.currentTimeMillis() - lastPushAt >= heartbeatIntervalMillis)
        {
            sink.sendText(ScrcpyVideoWebSocketProtocol.heartbeatMessage());
            lastPushAt = System.currentTimeMillis();
        }
    }
}
