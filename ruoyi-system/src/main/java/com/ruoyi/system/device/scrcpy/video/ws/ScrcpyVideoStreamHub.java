package com.ruoyi.system.device.scrcpy.video.ws;

import com.ruoyi.system.device.scrcpy.config.ScrcpyProperties;
import com.ruoyi.system.device.scrcpy.video.ScrcpyVideoStreamManager;
import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoClientMetrics;
import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoPacket;
import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoStreamInfo;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.TimeUnit;

/**
 * scrcpy 视频 WebSocket 推送中枢。
 *
 * <p>职责划分：</p>
 * <ul>
 *   <li>每个 serial 一个发布器线程，从 {@link ScrcpyVideoStreamManager} 的有界队列读取 packet，
 *       编码后非阻塞分发给所有订阅该设备的客户端；</li>
 *   <li>每个浏览器客户端一个独立有界队列与独立发送线程，网络写在发送线程完成；</li>
 *   <li>多设备、多客户端之间完全隔离，单个慢客户端不会阻塞其他客户端或视频读取线程。</li>
 * </ul>
 *
 * @author ruoyi
 */
@Component
public class ScrcpyVideoStreamHub
{
    private static final Logger log = LoggerFactory.getLogger(ScrcpyVideoStreamHub.class);

    /** 发布器读取 packet 的阻塞等待时间(毫秒) */
    private static final long POLL_TIMEOUT_MILLIS = 500L;

    /** 会话不存在时的重试间隔(毫秒) */
    private static final long RETRY_DELAY_MILLIS = 500L;

    private final ConcurrentHashMap<String, ScrcpyVideoClientConnection> clients = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, SerialPublisher> publishers = new ConcurrentHashMap<>();

    private final Object publisherLock = new Object();

    @Autowired
    private ScrcpyVideoStreamManager videoStreamManager;

    @Autowired
    private ScrcpyProperties scrcpyProperties;

    /**
     * 注册一个浏览器客户端并启动其独立发送线程。
     */
    public ScrcpyVideoClientConnection registerClient(ScrcpyVideoSink sink)
    {
        String clientId = sink.getClientId();
        ScrcpyVideoClientConnection client = new ScrcpyVideoClientConnection(clientId, sink,
                scrcpyProperties.getWsQueueCapacity(), scrcpyProperties.getWsHeartbeatInterval(),
                () -> removeClient(clientId));
        ScrcpyVideoClientConnection previous = clients.put(clientId, client);
        if (previous != null)
        {
            previous.close();
        }
        client.start();
        log.info("scrcpy 视频推送客户端已注册, client={}, 当前客户端数={}", clientId, clients.size());
        return client;
    }

    /**
     * 移除客户端并解除其全部订阅，方法幂等。
     */
    public void removeClient(String clientId)
    {
        ScrcpyVideoClientConnection client = clients.remove(clientId);
        if (client == null)
        {
            return;
        }
        for (String serial : client.getSubscriptions())
        {
            detachClient(client, serial);
        }
        client.close();
        log.info("scrcpy 视频推送客户端已移除, client={}, 丢弃帧={}, 跳帧={}", clientId,
                client.getDroppedFrames(), client.getSkippedFrames());
    }

    /**
     * 订阅指定设备的视频流。重复订阅同一设备只会补发一次状态快照。
     */
    public void subscribe(ScrcpyVideoClientConnection client, String serial)
    {
        if (client == null || client.isClosed() || serial == null || serial.isBlank())
        {
            return;
        }
        if (!client.addSubscription(serial))
        {
            sendSnapshot(client, serial);
            return;
        }
        try
        {
            synchronized (publisherLock)
            {
                SerialPublisher publisher = publishers.computeIfAbsent(serial, SerialPublisher::new);
                publisher.addClient(client);
                publisher.start();
            }
        }
        catch (RuntimeException e)
        {
            client.removeSubscription(serial);
            throw e;
        }
        log.info("scrcpy 视频订阅成功, client={}, serial={}", client.getClientId(), serial);
        sendSnapshot(client, serial);
    }

    /**
     * 取消订阅指定设备。
     */
    public void unsubscribe(ScrcpyVideoClientConnection client, String serial)
    {
        if (client == null || serial == null)
        {
            return;
        }
        detachClient(client, serial);
        log.info("scrcpy 视频取消订阅, client={}, serial={}", client.getClientId(), serial);
    }

    /**
     * 当前已注册的 WebSocket 客户端数。
     */
    public int getClientCount()
    {
        return clients.size();
    }

    /**
     * 当前活跃的视频发布器数量，通常等于有订阅者的设备数。
     */
    public int getPublisherCount()
    {
        return publishers.size();
    }

    /**
     * 采集全部 WebSocket 客户端的发送指标。
     */
    public List<ScrcpyVideoClientMetrics> getClientMetrics()
    {
        List<ScrcpyVideoClientMetrics> result = new ArrayList<>();
        for (ScrcpyVideoClientConnection client : clients.values())
        {
            result.add(client.snapshotMetrics());
        }
        return result;
    }

    @PreDestroy
    public void shutdown()
    {
        for (SerialPublisher publisher : publishers.values())
        {
            publisher.stop();
        }
        publishers.clear();
        for (ScrcpyVideoClientConnection client : clients.values())
        {
            client.close();
        }
        clients.clear();
        log.info("scrcpy 视频推送中枢已停止");
    }

    /**
     * 为刚订阅的客户端补发当前状态与最近一次 SPS/PPS。
     */
    private void sendSnapshot(ScrcpyVideoClientConnection client, String serial)
    {
        ScrcpyVideoStreamInfo info = null;
        try
        {
            info = videoStreamManager.getSessionInfo(serial);
        }
        catch (RuntimeException e)
        {
            log.debug("获取视频会话状态失败, serial={}, error={}", serial, e.getMessage());
        }
        if (info == null)
        {
            info = ScrcpyVideoStreamInfo.notStarted(serial);
        }
        client.offerText(ScrcpyVideoWebSocketProtocol.statusMessage(info));
        if (!info.isRunning())
        {
            return;
        }
        try
        {
            byte[] codecConfig = videoStreamManager.getLatestCodecConfig(serial);
            if (codecConfig != null && codecConfig.length > 0)
            {
                client.offerVideo(ScrcpyVideoWebSocketProtocol.encodeCodecConfigFrame(serial, codecConfig), true, true);
            }
        }
        catch (RuntimeException e)
        {
            log.debug("获取 codec config 失败, serial={}, error={}", serial, e.getMessage());
        }
    }

    private void detachClient(ScrcpyVideoClientConnection client, String serial)
    {
        synchronized (publisherLock)
        {
            client.removeSubscription(serial);
            SerialPublisher publisher = publishers.get(serial);
            if (publisher == null)
            {
                return;
            }
            publisher.removeClient(client);
            if (publisher.isEmpty())
            {
                publishers.remove(serial, publisher);
                publisher.stop();
            }
        }
    }

    /**
     * 单台设备的视频分发器，一个 serial 对应一个线程。
     */
    private final class SerialPublisher implements Runnable
    {
        private final String serial;

        private final CopyOnWriteArraySet<ScrcpyVideoClientConnection> subscribers = new CopyOnWriteArraySet<>();

        private volatile boolean running;

        private volatile Thread thread;

        private volatile String lastStateName;

        private volatile String lastError;

        private volatile Integer lastWidth;

        private volatile Integer lastHeight;

        private SerialPublisher(String serial)
        {
            this.serial = serial;
        }

        private void addClient(ScrcpyVideoClientConnection client)
        {
            subscribers.add(client);
        }

        private void removeClient(ScrcpyVideoClientConnection client)
        {
            subscribers.remove(client);
        }

        private boolean isEmpty()
        {
            return subscribers.isEmpty();
        }

        /**
         * 启动发布器线程，调用方需持有 publisherLock。
         */
        private void start()
        {
            if (thread != null)
            {
                return;
            }
            running = true;
            Thread worker = new Thread(this, "scrcpy-video-push-" + serial);
            worker.setDaemon(true);
            thread = worker;
            worker.start();
            log.info("scrcpy 视频发布器已启动, serial={}", serial);
        }

        private void stop()
        {
            running = false;
            Thread worker = thread;
            if (worker != null)
            {
                worker.interrupt();
            }
        }

        @Override
        public void run()
        {
            long statusInterval = Math.max(200L, scrcpyProperties.getWsStatusInterval());
            long lastStatusAt = 0L;
            try
            {
                while (running)
                {
                    try
                    {
                        ScrcpyVideoPacket packet = videoStreamManager.pollPacket(serial, POLL_TIMEOUT_MILLIS,
                                TimeUnit.MILLISECONDS);
                        if (packet != null && !subscribers.isEmpty())
                        {
                            byte[] frame = ScrcpyVideoWebSocketProtocol.encodeVideoFrame(serial, packet);
                            for (ScrcpyVideoClientConnection client : subscribers)
                            {
                                client.offerVideo(frame, packet.isKeyFrame(), packet.isConfig());
                            }
                        }
                    }
                    catch (InterruptedException e)
                    {
                        Thread.currentThread().interrupt();
                        break;
                    }
                    catch (RuntimeException e)
                    {
                        // 会话已被移除或设备已离线，稍后重试，避免空转占用 CPU
                        sleepQuietly(RETRY_DELAY_MILLIS);
                    }
                    long now = System.currentTimeMillis();
                    if (now - lastStatusAt >= statusInterval)
                    {
                        lastStatusAt = now;
                        publishStatusIfChanged();
                    }
                }
            }
            finally
            {
                log.info("scrcpy 视频发布器已停止, serial={}", serial);
            }
        }

        /**
         * 状态变化时向所有订阅者推送状态；失败态额外推送异常消息。
         */
        private void publishStatusIfChanged()
        {
            ScrcpyVideoStreamInfo info = null;
            try
            {
                info = videoStreamManager.getSessionInfo(serial);
            }
            catch (RuntimeException e)
            {
                log.debug("获取视频会话状态失败, serial={}, error={}", serial, e.getMessage());
            }
            if (info == null)
            {
                info = ScrcpyVideoStreamInfo.notStarted(serial);
            }
            String state = info.getState();
            if (Objects.equals(state, lastStateName) && Objects.equals(info.getLastError(), lastError)
                    && Objects.equals(info.getWidth(), lastWidth) && Objects.equals(info.getHeight(), lastHeight))
            {
                return;
            }
            lastStateName = state;
            lastError = info.getLastError();
            lastWidth = info.getWidth();
            lastHeight = info.getHeight();
            String status = ScrcpyVideoWebSocketProtocol.statusMessage(info);
            String error = ScrcpyVideoWebSocketProtocol.isFailedState(state)
                    ? ScrcpyVideoWebSocketProtocol.errorMessage(serial, "VIDEO_SESSION_FAILED", info.getLastError())
                    : null;
            for (ScrcpyVideoClientConnection client : subscribers)
            {
                client.offerText(status);
                if (error != null)
                {
                    client.offerText(error);
                }
            }
        }
    }

    private static void sleepQuietly(long millis)
    {
        try
        {
            Thread.sleep(millis);
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
        }
    }
}
