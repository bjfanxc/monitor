package com.ruoyi.system.device.scrcpy;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.device.adb.AdbService;
import com.ruoyi.system.device.scrcpy.config.ScrcpyProperties;
import com.ruoyi.system.device.scrcpy.model.ScrcpySessionInfo;
import com.ruoyi.system.device.scrcpy.model.ScrcpySessionState;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

/**
 * scrcpy 投屏进程管理器。
 *
 * <p>每台设备只允许一个有效会话；所有命令通过 ProcessBuilder 参数数组执行，
 * serial 必须显式指定且复用设备模块的合法性校验。</p>
 *
 * @author ruoyi
 */
@Component
public class ScrcpyProcessManager
{
    private static final Logger log = LoggerFactory.getLogger(ScrcpyProcessManager.class);

    /** 停止时等待输出线程结束的时间 */
    private static final long THREAD_JOIN_TIMEOUT_MILLIS = 3000L;

    /** 强制结束进程后的二次等待时间(秒) */
    private static final long FORCE_STOP_WAIT_SECONDS = 2L;

    private final ConcurrentHashMap<String, ScrcpySession> sessions = new ConcurrentHashMap<>();

    private final Object lifecycleLock = new Object();

    private final ScheduledExecutorService supervisor = Executors.newSingleThreadScheduledExecutor(runnable ->
    {
        Thread thread = new Thread(runnable, "scrcpy-supervisor");
        thread.setDaemon(true);
        return thread;
    });

    @Autowired
    private ScrcpyProperties scrcpyProperties;

    @Autowired
    private AdbService adbService;

    /**
     * 启动指定设备的 scrcpy 投屏进程，同一设备已有活动会话时拒绝启动
     */
    public ScrcpySessionInfo start(String serial)
    {
        adbService.validateSerial(serial);
        requireOnlineDevice(serial);
        ScrcpySession session = prepareSession(serial);
        List<String> command = buildCommand(serial);
        Process process;
        try
        {
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.redirectErrorStream(false);
            configureAdbPath(builder);
            process = builder.start();
        }
        catch (IOException e)
        {
            releaseStaleSession(session);
            synchronized (lifecycleLock)
            {
                sessions.remove(serial, session);
            }
            session.setState(ScrcpySessionState.FAILED);
            session.setLastError(e.getMessage());
            throw new ServiceException("启动 scrcpy 进程失败: " + e.getMessage());
        }

        session.setProcess(process);
        session.setCommandLine(command);
        startOutputPumps(session, process);
        process.onExit().thenAccept(exited -> onProcessExit(session, exited.exitValue()));
        supervisor.schedule(() -> confirmStarted(session),
                Math.max(0L, scrcpyProperties.getStartupTimeout()), TimeUnit.MILLISECONDS);
        log.info("设备[{}] scrcpy 投屏进程已创建, pid={}", serial, process.pid());
        return session.toInfo();
    }

    /**
     * 停止指定设备的投屏进程
     */
    public ScrcpySessionInfo stop(String serial)
    {
        adbService.validateSerial(serial);
        ScrcpySession session = sessions.get(serial);
        if (session == null)
        {
            throw new ServiceException("设备无投屏会话: " + serial);
        }
        session.setManualStop(true);
        session.setState(ScrcpySessionState.STOPPING);
        terminateProcess(session);
        session.setState(ScrcpySessionState.STOPPED);
        synchronized (lifecycleLock)
        {
            sessions.remove(serial, session);
        }
        log.info("设备[{}] scrcpy 投屏进程已停止", serial);
        return session.toInfo();
    }

    /**
     * 重启指定设备的投屏进程
     */
    public ScrcpySessionInfo restart(String serial)
    {
        adbService.validateSerial(serial);
        if (sessions.containsKey(serial))
        {
            stop(serial);
        }
        return start(serial);
    }

    /**
     * 判断指定设备投屏进程是否在运行
     */
    public boolean isRunning(String serial)
    {
        adbService.validateSerial(serial);
        ScrcpySession session = sessions.get(serial);
        return session != null && session.isRunning();
    }

    /**
     * 获取指定设备的投屏会话
     */
    public ScrcpySession getSession(String serial)
    {
        adbService.validateSerial(serial);
        return sessions.get(serial);
    }

    /**
     * 获取指定设备的投屏会话信息，无会话时返回 null
     */
    public ScrcpySessionInfo getSessionInfo(String serial)
    {
        ScrcpySession session = getSession(serial);
        return session == null ? null : session.toInfo();
    }

    /**
     * 获取全部投屏会话(含异常退出但暂未清理的会话)
     */
    public List<ScrcpySessionInfo> getSessions()
    {
        return sessions.values().stream()
                .map(ScrcpySession::toInfo)
                .sorted(Comparator.comparing(ScrcpySessionInfo::getStartedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());
    }

    /**
     * 关闭全部投屏进程(单设备异常不影响其他设备)
     */
    public void stopAll()
    {
        List<String> serials = new ArrayList<>(sessions.keySet());
        for (String serial : serials)
        {
            try
            {
                stop(serial);
            }
            catch (Exception e)
            {
                log.warn("停止设备[{}]投屏进程失败: {}", serial, e.getMessage());
            }
        }
        sessions.clear();
        log.info("全部 scrcpy 投屏进程已清理");
    }

    /**
     * 应用关闭时清理全部投屏进程与监管线程
     */
    @PreDestroy
    public void shutdown()
    {
        log.info("应用关闭，开始清理 scrcpy 投屏进程");
        stopAll();
        supervisor.shutdownNow();
    }

    /**
     * 创建会话前的原子检查：同设备不重复、活动会话不超过上限
     */
    private ScrcpySession prepareSession(String serial)
    {
        synchronized (lifecycleLock)
        {
            ScrcpySession existing = sessions.get(serial);
            if (existing != null)
            {
                if (existing.isRunning() || existing.getState() == ScrcpySessionState.STOPPING
                        || existing.getState() == ScrcpySessionState.STARTING)
                {
                    throw new ServiceException("设备投屏会话已存在，请勿重复启动: " + serial);
                }
                sessions.remove(serial);
                releaseStaleSession(existing);
            }
            long activeSessions = sessions.values().stream().filter(ScrcpySession::isRunning).count();
            if (activeSessions >= scrcpyProperties.getMaxSessions())
            {
                throw new ServiceException("投屏会话数已达上限: " + scrcpyProperties.getMaxSessions());
            }
            ScrcpySession session = new ScrcpySession(serial);
            sessions.put(serial, session);
            return session;
        }
    }

    /**
     * 构建 scrcpy 命令，serial 必须由服务端显式拼接，配置参数不允许覆盖 serial
     */
    private List<String> buildCommand(String serial)
    {
        if (StringUtils.isEmpty(scrcpyProperties.getExecutable()))
        {
            throw new ServiceException("未配置 scrcpy 可执行文件路径");
        }
        List<String> command = new ArrayList<>();
        command.add(scrcpyProperties.getExecutable());
        command.add("--serial");
        command.add(serial);
        List<String> configuredArgs = scrcpyProperties.getArgs();
        for (String arg : configuredArgs)
        {
            if (StringUtils.isEmpty(arg))
            {
                continue;
            }
            if ("--serial".equals(arg) || "-s".equals(arg) || arg.startsWith("--serial="))
            {
                throw new ServiceException("scrcpy 固定参数不允许覆盖目标 serial");
            }
            command.add(arg);
        }
        return command;
    }

    /**
     * 当 adb 配置为绝对路径时，将 adb 所在目录追加到 scrcpy 子进程的 PATH，
     * 保证 scrcpy 内部调用的 adb 与配置一致（scrcpy 5.0.1 无 --adb 参数）
     */
    private void configureAdbPath(ProcessBuilder builder) throws IOException
    {
        String adbPath = scrcpyProperties.getAdbPath();
        if (StringUtils.isEmpty(adbPath))
        {
            return;
        }
        File adbFile = new File(adbPath);
        if (!adbFile.isAbsolute())
        {
            return;
        }
        if (!adbFile.isFile())
        {
            throw new IOException("配置的 ADB 可执行文件不存在: " + adbPath);
        }
        String parent = adbFile.getParent();
        String pathKey = builder.environment().keySet().stream()
                .filter(key -> key.equalsIgnoreCase("PATH"))
                .findFirst()
                .orElse("PATH");
        String currentPath = builder.environment().getOrDefault(pathKey, "");
        builder.environment().put(pathKey, parent + File.pathSeparator + currentPath);
    }

    /**
     * 启动前使用配置的 adb 检查设备状态，仅 state=device 视为在线
     */
    private void requireOnlineDevice(String serial)
    {
        Process process = null;
        try
        {
            process = new ProcessBuilder(scrcpyProperties.getAdbPath(), "-s", serial, "get-state").start();
            Process current = process;
            CompletableFuture<String> stdoutFuture = CompletableFuture
                    .supplyAsync(() -> readStreamQuietly(current.getInputStream()));
            CompletableFuture<String> stderrFuture = CompletableFuture
                    .supplyAsync(() -> readStreamQuietly(current.getErrorStream()));
            if (!process.waitFor(scrcpyProperties.getAdbTimeout(), TimeUnit.MILLISECONDS))
            {
                throw new ServiceException("检查设备状态超时: " + serial);
            }
            String stdout = stdoutFuture.get(2, TimeUnit.SECONDS).trim();
            String stderr = stderrFuture.get(2, TimeUnit.SECONDS).trim();
            if (process.exitValue() != 0 || !"device".equals(stdout))
            {
                throw new ServiceException("设备未连接或离线: " + serial
                        + (StringUtils.isEmpty(stderr) ? "" : "，" + stderr));
            }
        }
        catch (IOException e)
        {
            throw new ServiceException("ADB 命令执行失败: " + e.getMessage());
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            throw new ServiceException("检查设备状态被中断: " + serial);
        }
        catch (ExecutionException | TimeoutException e)
        {
            throw new ServiceException("读取 ADB 输出失败: " + e.getMessage());
        }
        finally
        {
            if (process != null && process.isAlive())
            {
                process.destroyForcibly();
            }
        }
    }

    private String readStreamQuietly(InputStream inputStream)
    {
        try (InputStream in = inputStream)
        {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (IOException e)
        {
            return "";
        }
    }

    /**
     * 独立守护线程读取 stdout/stderr，避免缓冲区阻塞；仅保留最近日志
     */
    private void startOutputPumps(ScrcpySession session, Process process)
    {
        String threadSuffix = sanitize(session.getSerial());
        Thread stdoutThread = new Thread(
                () -> pumpStream(session, process.getInputStream(), false), "scrcpy-stdout-" + threadSuffix);
        Thread stderrThread = new Thread(
                () -> pumpStream(session, process.getErrorStream(), true), "scrcpy-stderr-" + threadSuffix);
        stdoutThread.setDaemon(true);
        stderrThread.setDaemon(true);
        session.setStdoutThread(stdoutThread);
        session.setStderrThread(stderrThread);
        stdoutThread.start();
        stderrThread.start();
    }

    private void pumpStream(ScrcpySession session, InputStream inputStream, boolean errorStream)
    {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8)))
        {
            String line;
            while ((line = reader.readLine()) != null)
            {
                session.appendOutput(line);
                if (errorStream || line.contains("ERROR") || line.contains("Exception"))
                {
                    session.setLastError(line);
                }
                if (errorStream)
                {
                    log.warn("设备[{}] scrcpy: {}", session.getSerial(), line);
                }
                else
                {
                    log.debug("设备[{}] scrcpy: {}", session.getSerial(), line);
                }
            }
        }
        catch (IOException e)
        {
            if (!session.isManualStop())
            {
                log.warn("读取设备[{}] scrcpy {}失败: {}", session.getSerial(),
                        errorStream ? "stderr" : "stdout", e.getMessage());
            }
        }
    }

    private void confirmStarted(ScrcpySession session)
    {
        if (session.getState() == ScrcpySessionState.STARTING && session.isRunning())
        {
            session.setState(ScrcpySessionState.RUNNING);
            log.info("设备[{}] scrcpy 投屏会话进入运行状态, pid={}", session.getSerial(), session.getPid());
        }
    }

    private void onProcessExit(ScrcpySession session, int exitCode)
    {
        session.setExitCode(exitCode);
        if (session.isManualStop() || session.getState() == ScrcpySessionState.STOPPING
                || session.getState() == ScrcpySessionState.STOPPED)
        {
            session.setState(ScrcpySessionState.STOPPED);
            return;
        }
        if (exitCode == 0)
        {
            session.setState(ScrcpySessionState.EXITED);
            log.info("设备[{}] scrcpy 进程已退出, exitCode=0", session.getSerial());
        }
        else
        {
            session.setState(ScrcpySessionState.FAILED);
            log.error("设备[{}] scrcpy 进程异常退出, exitCode={}", session.getSerial(), exitCode);
        }
        if (StringUtils.isEmpty(session.getLastError()))
        {
            session.setLastError("scrcpy 进程已退出, exitCode=" + exitCode);
        }
    }

    /**
     * 终止进程：优先优雅结束，超时后强制结束子孙进程并等待输出线程退出
     */
    private void terminateProcess(ScrcpySession session)
    {
        Process process = session.getProcess();
        try
        {
            if (process != null && process.isAlive())
            {
                process.destroy();
                if (!process.waitFor(scrcpyProperties.getStopTimeout(), TimeUnit.MILLISECONDS))
                {
                    process.descendants().forEach(ProcessHandle::destroyForcibly);
                    process.destroyForcibly();
                    if (!process.waitFor(FORCE_STOP_WAIT_SECONDS, TimeUnit.SECONDS))
                    {
                        log.warn("设备[{}] scrcpy 进程强制结束超时", session.getSerial());
                    }
                }
            }
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            if (process != null)
            {
                process.destroyForcibly();
            }
        }
        finally
        {
            joinThread(session.getStdoutThread());
            joinThread(session.getStderrThread());
            closeQuietly(process == null ? null : process.getInputStream());
            closeQuietly(process == null ? null : process.getErrorStream());
            closeQuietly(process == null ? null : process.getOutputStream());
        }
    }

    /**
     * 清理已退出会话的线程与流资源
     */
    private void releaseStaleSession(ScrcpySession session)
    {
        terminateProcess(session);
    }

    private void joinThread(Thread thread)
    {
        if (thread == null || thread == Thread.currentThread())
        {
            return;
        }
        try
        {
            thread.join(THREAD_JOIN_TIMEOUT_MILLIS);
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
        }
    }

    private void closeQuietly(Closeable closeable)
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
            // 资源释放阶段忽略关闭异常
        }
    }

    private String sanitize(String serial)
    {
        return serial.replaceAll("[^A-Za-z0-9]", "_");
    }
}