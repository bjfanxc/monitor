package com.ruoyi.system.device.scrcpy.video;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.system.device.adb.AdbOutputParser;
import com.ruoyi.system.device.adb.AdbService;
import com.ruoyi.system.device.model.AdbDeviceInfo;
import com.ruoyi.system.device.model.AdbExecResult;
import com.ruoyi.system.device.scrcpy.config.ScrcpyProperties;
import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoPacket;
import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoStreamInfo;
import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoStreamState;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * scrcpy 视频流会话管理器。
 *
 * <p>通过 scrcpy v5.0.1 server 的 tunnel_forward 模式获取 MediaCodec 原始 H.264 packet，
 * 不启动 scrcpy 窗口，不使用 --record 生成的 MP4 文件。每个 serial 最多一个视频流会话。</p>
 *
 * @author ruoyi
 */
@Component
public class ScrcpyVideoStreamManager
{
    private static final Logger log = LoggerFactory.getLogger(ScrcpyVideoStreamManager.class);

    private static final String SERVER_MAIN_CLASS = "com.genymobile.scrcpy.Server";

    private static final Pattern SERVER_VERSION_PATTERN = Pattern.compile("^[0-9A-Za-z._-]+$");

    private static final Pattern DEVICE_PATH_PATTERN = Pattern.compile("^/[A-Za-z0-9._/-]+$");

    private static final String LOCAL_TUNNEL_HOST = "127.0.0.1";

    private final ConcurrentHashMap<String, ScrcpyVideoSession> sessions = new ConcurrentHashMap<>();

    private final Object lifecycleLock = new Object();

    private final AtomicLong connectionSequence = new AtomicLong();

    private volatile boolean shuttingDown;

    @Autowired
    private AdbService adbService;

    @Autowired
    private ScrcpyProperties scrcpyProperties;

    private ExecutorService lifecycleExecutor;

    private ScheduledExecutorService supervisor;

    @PostConstruct
    public void initialize()
    {
        int poolSize = Math.max(1, scrcpyProperties.getMaxSessions());
        lifecycleExecutor = Executors.newFixedThreadPool(poolSize, threadFactory("scrcpy-video-lifecycle"));
        supervisor = Executors.newSingleThreadScheduledExecutor(threadFactory("scrcpy-video-supervisor"));
        long checkInterval = Math.max(1000L, scrcpyProperties.getDeviceCheckInterval());
        supervisor.scheduleWithFixedDelay(this::checkActiveDevices, checkInterval, checkInterval, TimeUnit.MILLISECONDS);
        validateConfiguration();
    }

    /**
     * 创建视频流会话。ADB push、server 启动和 socket 握手均在后台线程完成，HTTP 请求线程不会等待长时间投屏任务。
     */
    public ScrcpyVideoStreamInfo start(String serial)
    {
        ensureAvailable();
        adbService.validateSerial(serial);
        ScrcpyVideoSession session;
        synchronized (lifecycleLock)
        {
            ScrcpyVideoSession existing = sessions.get(serial);
            if (existing != null && !isTerminal(existing.getState()))
            {
                throw new ServiceException("设备视频流会话已存在: " + serial);
            }
            if (existing != null)
            {
                existing.markManualStop();
                sessions.remove(serial, existing);
                lifecycleExecutor.execute(() -> cleanupSession(existing));
            }
            if (sessions.size() >= Math.max(1, scrcpyProperties.getMaxSessions()))
            {
                throw new ServiceException("视频流会话数已达到上限: " + scrcpyProperties.getMaxSessions());
            }
            session = new ScrcpyVideoSession(serial, scrcpyProperties.getVideoQueueCapacity());
            sessions.put(serial, session);
        }
        final ScrcpyVideoSession target = session;
        lifecycleExecutor.execute(() -> launchSession(target));
        log.info("设备[{}] scrcpy 视频流会话已创建, session={}", serial, session.getSessionId());
        return session.toInfo();
    }

    /**
     * 主动停止会话并异步释放 socket、ADB forward 和 server 进程。
     */
    public ScrcpyVideoStreamInfo stop(String serial)
    {
        adbService.validateSerial(serial);
        ScrcpyVideoSession session;
        synchronized (lifecycleLock)
        {
            session = sessions.remove(serial);
        }
        if (session == null)
        {
            throw new ServiceException("设备无视频流会话: " + serial);
        }
        session.markManualStop();
        session.setState(ScrcpyVideoStreamState.STOPPING);
        ScrcpyVideoStreamInfo info = session.toInfo();
        lifecycleExecutor.execute(() -> cleanupSession(session));
        log.info("设备[{}] scrcpy 视频流会话正在停止, session={}", serial, session.getSessionId());
        return info;
    }

    /**
     * 重启指定设备的视频流会话。
     */
    public ScrcpyVideoStreamInfo restart(String serial)
    {
        ensureAvailable();
        adbService.validateSerial(serial);
        ScrcpyVideoSession oldSession;
        ScrcpyVideoSession newSession;
        synchronized (lifecycleLock)
        {
            oldSession = sessions.remove(serial);
            if (oldSession == null && sessions.size() >= Math.max(1, scrcpyProperties.getMaxSessions()))
            {
                throw new ServiceException("视频流会话数已达到上限: " + scrcpyProperties.getMaxSessions());
            }
            if (oldSession != null)
            {
                oldSession.markManualStop();
                oldSession.setState(ScrcpyVideoStreamState.STOPPING);
            }
            newSession = new ScrcpyVideoSession(serial, scrcpyProperties.getVideoQueueCapacity());
            sessions.put(serial, newSession);
        }
        final ScrcpyVideoSession oldTarget = oldSession;
        final ScrcpyVideoSession newTarget = newSession;
        lifecycleExecutor.execute(() ->
        {
            if (oldTarget != null)
            {
                cleanupSession(oldTarget);
            }
            launchSession(newTarget);
        });
        log.info("设备[{}] scrcpy 视频流会话重启中, session={}", serial, newSession.getSessionId());
        return newSession.toInfo();
    }

    public boolean isRunning(String serial)
    {
        adbService.validateSerial(serial);
        ScrcpyVideoSession session = sessions.get(serial);
        if (session == null || session.getState() != ScrcpyVideoStreamState.RUNNING)
        {
            return false;
        }
        ScrcpyVideoConnection connection = session.getActiveConnection();
        return connection != null && connection.getSocket().isConnected() && !connection.getSocket().isClosed();
    }

    public ScrcpyVideoStreamInfo getSessionInfo(String serial)
    {
        adbService.validateSerial(serial);
        ScrcpyVideoSession session = sessions.get(serial);
        return session == null ? null : session.toInfo();
    }

    public List<ScrcpyVideoStreamInfo> getSessions()
    {
        List<ScrcpyVideoStreamInfo> result = new ArrayList<>();
        for (ScrcpyVideoSession session : sessions.values())
        {
            result.add(session.toInfo());
        }
        return result;
    }

    /**
     * 从有界队列获取一个 packet，供后续 WebSocket/HTTP 流消费者使用。
     */
    public ScrcpyVideoPacket pollPacket(String serial, long timeout, TimeUnit unit) throws InterruptedException
    {
        adbService.validateSerial(serial);
        ScrcpyVideoSession session = sessions.get(serial);
        if (session == null)
        {
            throw new ServiceException("设备无视频流会话: " + serial);
        }
        return session.pollPacket(timeout, unit);
    }

    public byte[] getLatestCodecConfig(String serial)
    {
        adbService.validateSerial(serial);
        ScrcpyVideoSession session = sessions.get(serial);
        if (session == null)
        {
            throw new ServiceException("设备无视频流会话: " + serial);
        }
        return session.getLatestCodecConfig();
    }

    /**
     * 停止所有视频流会话，但保留管理线程池，后续仍可重新启动会话。
     */
    public void stopAll()
    {
        List<ScrcpyVideoSession> targets = new ArrayList<>();
        synchronized (lifecycleLock)
        {
            targets.addAll(sessions.values());
            sessions.clear();
        }
        for (ScrcpyVideoSession session : targets)
        {
            session.markManualStop();
            session.setState(ScrcpyVideoStreamState.STOPPING);
            cleanupSession(session);
        }
        log.info("已停止全部 scrcpy 视频流会话, count={}", targets.size());
    }

    @PreDestroy
    public void destroy()
    {
        shuttingDown = true;
        stopAll();
        if (supervisor != null)
        {
            supervisor.shutdownNow();
        }
        if (lifecycleExecutor != null)
        {
            lifecycleExecutor.shutdownNow();
            try
            {
                lifecycleExecutor.awaitTermination(5L, TimeUnit.SECONDS);
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
            }
        }
    }
    private void launchSession(ScrcpyVideoSession session)
    {
        if (!isCurrentSession(session))
        {
            return;
        }
        session.setState(ScrcpyVideoStreamState.STARTING);
        ScrcpyVideoConnection connection = null;
        Process process = null;
        Socket socket = null;
        int localPort = -1;
        String scid = null;
        try
        {
            validateConfiguration();
            requireOnlineDevice(session.getSerial());
            pushServer(session.getSerial());
            if (!isCurrentSession(session))
            {
                // 准备阶段被 stop/restart 取消，此时尚未创建任何需释放的资源
                return;
            }
            scid = generateScid();
            localPort = createForward(session.getSerial(), scid);
            if (!isCurrentSession(session))
            {
                // 会话已被取消，立即回收刚创建的 ADB forward，避免端口泄漏
                cleanupTransientResources(session.getSerial(), null, null, localPort);
                return;
            }
            process = startServerProcess(session.getSerial(), scid, localPort);
            if (!isCurrentSession(session))
            {
                cleanupTransientResources(session.getSerial(), process, null, localPort);
                return;
            }
            long generation = connectionSequence.incrementAndGet();
            Thread[] pumps = startOutputPumps(session, process, generation);

            // adb forward 会先接受本地 TCP 连接，设备端抽象 socket 尚未监听时立刻断开，
            // 因此必须在超时预算内重试连接并以 dummy byte 作为 server 就绪的判据。
            long readyDeadline = System.currentTimeMillis() + Math.max(1000L, scrcpyProperties.getConnectTimeout());
            socket = awaitVideoSocket(session.getSerial(), localPort, readyDeadline);
            if (!isCurrentSession(session))
            {
                cleanupTransientResources(session.getSerial(), process, socket, localPort);
                return;
            }
            applyReadTimeout(socket);

            connection = new ScrcpyVideoConnection(generation, process, socket, localPort, scid);
            connection.setStdoutThread(pumps[0]);
            connection.setStderrThread(pumps[1]);
            session.setActiveConnection(connection);
            ScrcpyVideoConnection currentConnection = connection;
            process.onExit().thenAccept(exited ->
                    handleProcessExit(session, currentConnection, exited.exitValue()));

            handshakeVideoSocket(session, connection, socket.getInputStream());
            if (!isCurrentSession(session))
            {
                closeConnection(session, connection);
                return;
            }
            session.markConnected();
            session.resetReconnectAttempts();
            session.setState(ScrcpyVideoStreamState.RUNNING);
            startVideoReader(session, connection);
            log.info("设备[{}] scrcpy 视频流已连接, session={}, codec={}, size={}x{}, pid={}, port={}",
                    session.getSerial(), session.getSessionId(), connection.getSocket().isConnected() ? "h264" : "unknown",
                    session.toInfo().getWidth(), session.toInfo().getHeight(), process.pid(), localPort);
        }
        catch (Exception e)
        {
            String message = describeStartupFailure(e);
            log.warn("设备[{}] scrcpy 视频流启动失败: {}", session.getSerial(), message);
            if (connection != null)
            {
                handleConnectionFailure(session, connection, message);
            }
            else
            {
                cleanupTransientResources(session.getSerial(), process, socket, localPort);
                scheduleReconnect(session, message);
            }
        }
    }

    private void requireOnlineDevice(String serial)
    {
        long timeoutSeconds = safeAdbTimeoutSeconds();
        AdbExecResult result = adbService.execute(Arrays.asList("devices", "-l"), timeoutSeconds);
        if (result.isTimedOut())
        {
            throw new ServiceException("获取 ADB 设备列表超时");
        }
        if (!result.isSuccess())
        {
            throw new ServiceException("获取 ADB 设备列表失败: " + result.getStderr());
        }
        List<AdbDeviceInfo> devices = AdbOutputParser.parseDevices(result.getStdout());
        for (AdbDeviceInfo device : devices)
        {
            if (serial.equals(device.getSerial()) && device.isOnline())
            {
                return;
            }
        }
        throw new ServiceException("设备不在线: " + serial);
    }

    private void pushServer(String serial)
    {
        String serverPath = scrcpyProperties.getServerPath();
        File serverFile = new File(serverPath);
        if (!serverFile.isFile())
        {
            throw new ServiceException("scrcpy server 文件不存在: " + serverPath);
        }
        List<String> arguments = Arrays.asList("push", serverPath, scrcpyProperties.getDeviceServerPath());
        AdbExecResult result = adbService.executeOnDevice(serial, arguments, safeAdbTimeoutSeconds());
        if (result.isTimedOut())
        {
            throw new ServiceException("向设备推送 scrcpy server 超时: " + serial);
        }
        if (!result.isSuccess())
        {
            throw new ServiceException("向设备推送 scrcpy server 失败: " + result.getStderr());
        }
    }

    private int createForward(String serial, String scid) throws IOException
    {
        String local = "tcp:0";
        String remote = "localabstract:scrcpy_" + scid;
        List<String> arguments = Arrays.asList("forward", local, remote);
        AdbExecResult result = adbService.executeOnDevice(serial, arguments, safeAdbTimeoutSeconds());
        if (result.isTimedOut())
        {
            throw new IOException("创建 ADB forward 超时");
        }
        if (!result.isSuccess())
        {
            throw new IOException("创建 ADB forward 失败: " + result.getStderr());
        }
        String output = result.getStdout() == null ? "" : result.getStdout().trim();
        for (String line : output.split("\\r?\\n"))
        {
            String value = line.trim();
            if (value.matches("[0-9]+"))
            {
                int port = Integer.parseInt(value);
                if (port > 0 && port <= 65535)
                {
                    return port;
                }
            }
        }
        throw new IOException("ADB 未返回有效 forward 端口: " + output);
    }

    private Process startServerProcess(String serial, String scid, int localPort) throws IOException
    {
        List<String> command = new ArrayList<>();
        command.add(scrcpyProperties.getAdbPath());
        command.add("-s");
        command.add(serial);
        command.add("shell");
        command.add("CLASSPATH=" + scrcpyProperties.getDeviceServerPath());
        command.add("app_process");
        command.add("/");
        command.add(SERVER_MAIN_CLASS);
        command.add(scrcpyProperties.getServerVersion());
        command.add("scid=" + scid);
        command.add("log_level=info");
        command.add("video=true");
        command.add("audio=false");
        command.add("control=false");
        command.add("tunnel_forward=true");
        command.add("send_device_meta=true");
        command.add("send_frame_meta=true");
        command.add("send_dummy_byte=true");
        command.add("send_stream_meta=true");
        command.add("video_codec=h264");
        command.add("video_bit_rate=" + Math.max(100000, scrcpyProperties.getVideoBitRate()));
        if (scrcpyProperties.getMaxFps() > 0)
        {
            command.add("max_fps=" + scrcpyProperties.getMaxFps());
        }
        command.add("cleanup=false");

        ProcessBuilder builder = new ProcessBuilder(command);
        builder.redirectErrorStream(false);
        Process process = builder.start();
        log.info("设备[{}] 已启动 scrcpy server 进程, pid={}, scid={}, forwardPort={}", serial, process.pid(), scid, localPort);
        return process;
    }

    /**
     * 在超时预算内反复尝试连接视频 socket，直到读到 server 发出的 dummy byte。
     *
     * <p>adb forward 在设备端抽象 socket 未监听时会先接受本地连接再立即断开，
     * 表现为 connect 成功但读取到 EOF，因此必须以 dummy byte 作为就绪判据。</p>
     */
    private Socket awaitVideoSocket(String serial, int localPort, long deadlineMillis) throws IOException
    {
        IOException lastError = null;
        while (System.currentTimeMillis() < deadlineMillis)
        {
            Socket candidate = new Socket();
            try
            {
                int connectTimeout = (int) Math.max(200L,
                        Math.min(1000L, deadlineMillis - System.currentTimeMillis()));
                candidate.connect(new InetSocketAddress(LOCAL_TUNNEL_HOST, localPort), connectTimeout);
                candidate.setTcpNoDelay(true);
                candidate.setSoTimeout((int) Math.max(500L, deadlineMillis - System.currentTimeMillis()));
                byte[] dummy = ScrcpyVideoProtocol.readFully(candidate.getInputStream(), 1, "dummy byte");
                if (dummy[0] != 0)
                {
                    throw new IOException("scrcpy server dummy byte 非 0");
                }
                return candidate;
            }
            catch (IOException e)
            {
                closeQuietly(candidate);
                lastError = e;
                log.debug("设备[{}] scrcpy server 尚未就绪，重试原因: {}", serial, e.getMessage());
                try
                {
                    Thread.sleep(150L);
                }
                catch (InterruptedException interrupted)
                {
                    Thread.currentThread().interrupt();
                    throw new IOException("等待视频 socket 就绪被中断", interrupted);
                }
            }
        }
        throw new IOException("等待 scrcpy server 就绪超时"
                + (lastError == null ? "" : ": " + lastError.getMessage()), lastError);
    }

    /**
     * 握手完成后切换为业务读取超时，0 表示不限时等待新帧。
     */
    private void applyReadTimeout(Socket socket) throws IOException
    {
        long readTimeout = scrcpyProperties.getReadTimeout();
        socket.setSoTimeout(readTimeout <= 0 ? 0 : Math.max(500, (int) readTimeout));
    }

    private void closeQuietly(Socket socket)
    {
        if (socket == null)
        {
            return;
        }
        try
        {
            socket.close();
        }
        catch (IOException ignored)
        {
        }
    }

    private void handshakeVideoSocket(ScrcpyVideoSession session, ScrcpyVideoConnection connection, InputStream input) throws IOException
    {
        byte[] deviceMeta = ScrcpyVideoProtocol.readFully(input, ScrcpyVideoProtocol.DEVICE_NAME_FIELD_LENGTH, "device meta");
        byte[] codecBytes = ScrcpyVideoProtocol.readFully(input, 4, "codec id");
        int codecId = ScrcpyVideoProtocol.readInt32BE(codecBytes, 0);
        if (codecId != ScrcpyVideoProtocol.CODEC_ID_H264)
        {
            throw new IOException("不支持的 scrcpy 视频 codec: 0x" + Integer.toHexString(codecId));
        }
        byte[] sessionHeader = ScrcpyVideoProtocol.readFully(input, ScrcpyVideoProtocol.PACKET_HEADER_SIZE, "session header");
        if (!ScrcpyVideoProtocol.isSessionPacket(sessionHeader))
        {
            throw new IOException("scrcpy 视频握手缺少 session packet");
        }
        int width = ScrcpyVideoProtocol.readInt32BE(sessionHeader, 4);
        int height = ScrcpyVideoProtocol.readInt32BE(sessionHeader, 8);
        if (width <= 0 || height <= 0)
        {
            throw new IOException("scrcpy session 尺寸无效: " + width + "x" + height);
        }
        session.setCodec("h264");
        session.setDeviceName(ScrcpyVideoProtocol.parseDeviceName(deviceMeta));
        session.updateSessionSize(width, height);
        log.info("设备[{}] 视频协议握手完成, device={}, codec=h264, size={}x{}, generation={}",
                session.getSerial(), session.getDeviceName(), width, height, connection.getGeneration());
    }

    private Thread[] startOutputPumps(ScrcpyVideoSession session, Process process, long generation)
    {
        Thread stdoutThread = outputPump(session, process.getInputStream(), "stdout", generation);
        Thread stderrThread = outputPump(session, process.getErrorStream(), "stderr", generation);
        stdoutThread.start();
        stderrThread.start();
        return new Thread[] { stdoutThread, stderrThread };
    }

    private Thread outputPump(ScrcpyVideoSession session, InputStream input, String name, long generation)
    {
        Thread thread = new Thread(() ->
        {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8)))
            {
                String line;
                while ((line = reader.readLine()) != null)
                {
                    session.appendOutput("[" + name + "][" + generation + "] " + line);
                }
            }
            catch (IOException e)
            {
                if (!session.isManualStop())
                {
                    log.debug("设备[{}] scrcpy {} 输出读取结束: {}", session.getSerial(), name, e.getMessage());
                }
            }
        }, "scrcpy-video-" + name + "-" + session.getSerial());
        thread.setDaemon(true);
        return thread;
    }

    private void startVideoReader(ScrcpyVideoSession session, ScrcpyVideoConnection connection)
    {
        Thread readerThread = new Thread(() -> readVideoPackets(session, connection),
                "scrcpy-video-reader-" + session.getSerial());
        readerThread.setDaemon(true);
        connection.setReaderThread(readerThread);
        readerThread.start();
    }
    private void readVideoPackets(ScrcpyVideoSession session, ScrcpyVideoConnection connection)
    {
        try
        {
            InputStream input = connection.getSocket().getInputStream();
            while (isCurrentSession(session) && !connection.getSocket().isClosed())
            {
                byte[] header = ScrcpyVideoProtocol.readFully(input, ScrcpyVideoProtocol.PACKET_HEADER_SIZE, "packet header");
                if (ScrcpyVideoProtocol.isSessionPacket(header))
                {
                    int width = ScrcpyVideoProtocol.readInt32BE(header, 4);
                    int height = ScrcpyVideoProtocol.readInt32BE(header, 8);
                    if (width > 0 && height > 0)
                    {
                        session.updateSessionSize(width, height);
                        log.info("设备[{}] scrcpy 视频 session 尺寸更新为 {}x{}", session.getSerial(), width, height);
                    }
                    continue;
                }

                long ptsAndFlags = ScrcpyVideoProtocol.readInt64BE(header, 0);
                int packetSize = ScrcpyVideoProtocol.readInt32BE(header, 8);
                if (packetSize <= 0)
                {
                    throw new IOException("scrcpy 返回非法 packet 长度: " + packetSize);
                }
                if (packetSize > scrcpyProperties.getMaxPacketBytes())
                {
                    throw new IOException("scrcpy packet 超过上限: " + packetSize + " bytes");
                }
                byte[] payload = ScrcpyVideoProtocol.readFully(input, packetSize, "video packet payload");
                ScrcpyVideoPacket packet = new ScrcpyVideoPacket(
                        session.getSerial(),
                        ScrcpyVideoProtocol.extractPts(ptsAndFlags),
                        ScrcpyVideoProtocol.isConfigPacket(ptsAndFlags),
                        ScrcpyVideoProtocol.isKeyFrame(ptsAndFlags),
                        payload,
                        new Date());
                session.offerPacket(packet);
            }
        }
        catch (SocketTimeoutException e)
        {
            handleConnectionFailure(session, connection, "读取 scrcpy 视频流超时");
        }
        catch (IOException e)
        {
            handleConnectionFailure(session, connection, "scrcpy 视频流连接结束: " + e.getMessage());
        }
        catch (RuntimeException e)
        {
            handleConnectionFailure(session, connection, "读取 scrcpy 视频流异常: " + e.getMessage());
        }
    }

    private void handleProcessExit(ScrcpyVideoSession session, ScrcpyVideoConnection connection, int exitCode)
    {
        if (session.isManualStop() || !isCurrentSession(session))
        {
            return;
        }
        handleConnectionFailure(session, connection, "scrcpy server 进程退出, exitCode=" + exitCode);
    }

    private void handleConnectionFailure(ScrcpyVideoSession session, ScrcpyVideoConnection connection, String message)
    {
        if (!connection.markTerminalHandled())
        {
            return;
        }
        closeConnection(session, connection);
        if (session.isManualStop() || !isCurrentSession(session))
        {
            session.setState(ScrcpyVideoStreamState.STOPPED);
            return;
        }
        scheduleReconnect(session, message);
    }

    private void scheduleReconnect(ScrcpyVideoSession session, String message)
    {
        if (session.isManualStop() || !isCurrentSession(session))
        {
            return;
        }
        session.setLastError(message);
        int attempt = session.incrementReconnectAttempts();
        int maxAttempts = Math.max(0, scrcpyProperties.getReconnectAttempts());
        if (attempt > maxAttempts)
        {
            session.setState(ScrcpyVideoStreamState.FAILED);
            log.error("设备[{}] scrcpy 视频流重连次数已耗尽, attempts={}, error={}",
                    session.getSerial(), maxAttempts, message);
            return;
        }

        session.setState(ScrcpyVideoStreamState.RECONNECTING);
        long delay = Math.max(100L, scrcpyProperties.getReconnectDelay());
        log.warn("设备[{}] scrcpy 视频流中断，{} ms 后进行第 {}/{} 次重连: {}",
                session.getSerial(), delay, attempt, maxAttempts, message);
        supervisor.schedule(() ->
        {
            if (isCurrentSession(session))
            {
                launchSession(session);
            }
        }, delay, TimeUnit.MILLISECONDS);
    }

    private void closeConnection(ScrcpyVideoSession session, ScrcpyVideoConnection connection)
    {
        session.clearActiveConnection(connection);
        connection.close(Math.max(100L, scrcpyProperties.getStopTimeout()));
        removeForward(session.getSerial(), connection.getLocalPort());
    }

    private void cleanupSession(ScrcpyVideoSession session)
    {
        ScrcpyVideoConnection connection = session.getActiveConnection();
        if (connection != null)
        {
            connection.markTerminalHandled();
            closeConnection(session, connection);
        }
        session.setState(ScrcpyVideoStreamState.STOPPED);
    }

    private void cleanupTransientResources(String serial, Process process, Socket socket, int localPort)
    {
        if (socket != null)
        {
            try
            {
                socket.close();
            }
            catch (IOException ignored)
            {
            }
        }
        if (process != null)
        {
            process.destroy();
            try
            {
                if (!process.waitFor(Math.max(100L, scrcpyProperties.getStopTimeout()), TimeUnit.MILLISECONDS))
                {
                    process.destroyForcibly();
                }
                process.getInputStream().close();
                process.getErrorStream().close();
                process.getOutputStream().close();
            }
            catch (IOException ignored)
            {
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
                process.destroyForcibly();
            }
        }
        if (localPort > 0)
        {
            removeForward(serial, localPort);
        }
    }

    private void removeForward(String serial, int localPort)
    {
        if (localPort <= 0)
        {
            return;
        }
        try
        {
            List<String> arguments = Arrays.asList("forward", "--remove", "tcp:" + localPort);
            AdbExecResult result = adbService.executeOnDevice(serial, arguments,
                    Math.min(safeAdbTimeoutSeconds(), 3L));
            if (!result.isSuccess())
            {
                log.warn("设备[{}] 移除 ADB forward {} 失败: {}", serial, localPort,
                        result.getStderr() == null ? result.getStdout() : result.getStderr());
            }
        }
        catch (RuntimeException e)
        {
            log.warn("设备[{}] 移除 ADB forward {} 异常: {}", serial, localPort, e.getMessage());
        }
    }

    private void checkActiveDevices()
    {
        if (shuttingDown || sessions.isEmpty())
        {
            return;
        }
        try
        {
            long timeoutSeconds = safeAdbTimeoutSeconds();
            AdbExecResult result = adbService.execute(Arrays.asList("devices", "-l"), timeoutSeconds);
            if (!result.isSuccess())
            {
                return;
            }
            List<AdbDeviceInfo> devices = AdbOutputParser.parseDevices(result.getStdout());
            for (ScrcpyVideoSession session : sessions.values())
            {
                if (!isOnline(devices, session.getSerial()))
                {
                    ScrcpyVideoConnection connection = session.getActiveConnection();
                    if (connection != null)
                    {
                        handleConnectionFailure(session, connection, "设备已离线: " + session.getSerial());
                    }
                }
            }
        }
        catch (RuntimeException e)
        {
            log.warn("检查 scrcpy 视频流设备在线状态失败: {}", e.getMessage());
        }
    }

    private boolean isOnline(List<AdbDeviceInfo> devices, String serial)
    {
        for (AdbDeviceInfo device : devices)
        {
            if (serial.equals(device.getSerial()))
            {
                return device.isOnline();
            }
        }
        return false;
    }

    private boolean isCurrentSession(ScrcpyVideoSession session)
    {
        return !shuttingDown && !session.isManualStop() && sessions.get(session.getSerial()) == session;
    }

    private boolean isTerminal(ScrcpyVideoStreamState state)
    {
        return state == ScrcpyVideoStreamState.FAILED || state == ScrcpyVideoStreamState.STOPPED;
    }

    private void ensureAvailable()
    {
        if (shuttingDown || lifecycleExecutor == null)
        {
            throw new ServiceException("scrcpy 视频流管理器不可用");
        }
    }

    private void validateConfiguration()
    {
        if (scrcpyProperties.getServerVersion() == null
                || !SERVER_VERSION_PATTERN.matcher(scrcpyProperties.getServerVersion()).matches())
        {
            throw new ServiceException("非法的 scrcpy server-version 配置: " + scrcpyProperties.getServerVersion());
        }
        if (scrcpyProperties.getDeviceServerPath() == null
                || !DEVICE_PATH_PATTERN.matcher(scrcpyProperties.getDeviceServerPath()).matches())
        {
            throw new ServiceException("非法的 scrcpy device-server-path 配置: "
                    + scrcpyProperties.getDeviceServerPath());
        }
        if (scrcpyProperties.getMaxPacketBytes() <= 0)
        {
            throw new ServiceException("scrcpy max-packet-bytes 必须大于 0");
        }
    }

    private String generateScid()
    {
        int scid = java.util.concurrent.ThreadLocalRandom.current().nextInt(Integer.MAX_VALUE);
        return String.format("%08x", scid);
    }

    private long safeAdbTimeoutSeconds()
    {
        return Math.max(1L, (scrcpyProperties.getAdbTimeout() + 999L) / 1000L);
    }

    private String describeStartupFailure(Exception e)
    {
        if (e instanceof ServiceException && e.getMessage() != null)
        {
            return e.getMessage();
        }
        if (e instanceof SocketTimeoutException)
        {
            return "连接 scrcpy 视频 socket 超时";
        }
        if (e.getMessage() == null || e.getMessage().isBlank())
        {
            return e.getClass().getSimpleName();
        }
        return e.getMessage();
    }

    private ThreadFactory threadFactory(String prefix)
    {
        return runnable ->
        {
            Thread thread = new Thread(runnable, prefix);
            thread.setDaemon(true);
            return thread;
        };
    }
}