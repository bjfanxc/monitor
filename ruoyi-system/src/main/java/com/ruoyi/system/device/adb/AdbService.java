package com.ruoyi.system.device.adb;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.system.device.config.AdbProperties;
import com.ruoyi.system.device.model.AdbDeviceInfo;
import com.ruoyi.system.device.model.AdbExecResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * ADB 命令统一执行服务。
 * 所有命令均通过 ProcessBuilder 以参数数组方式执行，不经过系统 shell，
 * 并对 serial 做白名单校验，避免命令注入。
 *
 * @author ruoyi
 */
@Component
public class AdbService
{
    private static final Logger log = LoggerFactory.getLogger(AdbService.class);

    /** 设备序列号合法字符白名单 */
    private static final Pattern SERIAL_PATTERN = Pattern.compile("^[A-Za-z0-9._:\\-]+$");

    /** 设备在线状态 */
    public static final String STATE_DEVICE = "device";

    /** 进程销毁后的等待时间(秒) */
    private static final long DESTROY_WAIT_SECONDS = 5L;

    /** 流读取线程的等待时间(毫秒) */
    private static final long STREAM_JOIN_MILLIS = 5000L;

    @Autowired
    private AdbProperties adbProperties;

    /**
     * 执行不指定设备的全局 ADB 命令，例如 adb devices -l
     *
     * @param arguments      adb 参数列表
     * @param timeoutSeconds 超时时间(秒)
     */
    public AdbExecResult execute(List<String> arguments, long timeoutSeconds)
    {
        List<String> command = new ArrayList<>();
        command.add(adbProperties.getPath());
        command.addAll(arguments);
        return runProcess(command, timeoutSeconds);
    }

    /**
     * 使用默认超时执行全局 ADB 命令
     */
    public AdbExecResult execute(List<String> arguments)
    {
        return execute(arguments, adbProperties.getDefaultTimeoutSeconds());
    }

    /**
     * 指定设备执行 ADB 命令，自动补充 "adb -s serial"
     *
     * @param serial         设备序列号
     * @param arguments      adb 参数列表(不含 adb -s serial 前缀)
     * @param timeoutSeconds 超时时间(秒)
     */
    public AdbExecResult executeOnDevice(String serial, List<String> arguments, long timeoutSeconds)
    {
        validateSerial(serial);
        List<String> command = new ArrayList<>();
        command.add(adbProperties.getPath());
        command.add("-s");
        command.add(serial);
        command.addAll(arguments);
        return runProcess(command, timeoutSeconds);
    }

    /**
     * 使用默认超时指定设备执行 ADB 命令
     */
    public AdbExecResult executeOnDevice(String serial, List<String> arguments)
    {
        return executeOnDevice(serial, arguments, adbProperties.getDefaultTimeoutSeconds());
    }

    /**
     * 指定设备执行 shell 命令，自动补充 shell 关键字，
     * 例如 adb -s emulator-5554 shell getprop ro.product.model
     */
    public AdbExecResult executeShell(String serial, List<String> shellArguments, long timeoutSeconds)
    {
        List<String> arguments = new ArrayList<>();
        arguments.add("shell");
        arguments.addAll(shellArguments);
        return executeOnDevice(serial, arguments, timeoutSeconds);
    }

    /**
     * 使用默认超时指定设备执行 shell 命令
     */
    public AdbExecResult executeShell(String serial, List<String> shellArguments)
    {
        return executeShell(serial, shellArguments, adbProperties.getDefaultTimeoutSeconds());
    }

    /**
     * 执行返回二进制内容的设备命令(主要用于 exec-out screencap 截图)，
     * 直接返回原始字节，避免按字符解码破坏 PNG 数据。
     */
    public byte[] executeBinaryOnDevice(String serial, List<String> arguments, long timeoutSeconds)
    {
        validateSerial(serial);
        List<String> command = new ArrayList<>();
        command.add(adbProperties.getPath());
        command.add("-s");
        command.add(serial);
        command.addAll(arguments);

        Process process = null;
        try
        {
            process = new ProcessBuilder(command).start();
            Process current = process;
            ByteArrayOutputStream errorBuffer = new ByteArrayOutputStream();
            Thread errorThread = new Thread(() -> copyQuietly(current.getErrorStream(), errorBuffer), "adb-binary-stderr");
            errorThread.setDaemon(true);
            errorThread.start();

            byte[] data = process.getInputStream().readAllBytes();
            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished)
            {
                process.destroyForcibly();
                process.waitFor(DESTROY_WAIT_SECONDS, TimeUnit.SECONDS);
                throw new ServiceException("ADB 命令执行超时: " + String.join(" ", command));
            }
            errorThread.join(STREAM_JOIN_MILLIS);
            int exitCode = process.exitValue();
            if (exitCode != 0)
            {
                String stderr = decode(errorBuffer.toByteArray());
                log.error("ADB 二进制命令执行失败: {}, exit={}, stderr={}", String.join(" ", command), exitCode, stderr);
                throw new ServiceException("ADB 命令执行失败: " + stderr);
            }
            return data;
        }
        catch (IOException e)
        {
            log.error("ADB 二进制命令执行异常: {}", String.join(" ", command), e);
            throw new ServiceException("ADB 命令执行异常: " + e.getMessage());
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            throw new ServiceException("ADB 命令执行被中断: " + String.join(" ", command));
        }
        finally
        {
            if (process != null && process.isAlive())
            {
                process.destroyForcibly();
            }
        }
    }

    /**
     * 执行 adb devices -l 并解析设备列表
     */
    public List<AdbDeviceInfo> listDevices()
    {
        AdbExecResult result = execute(Arrays.asList("devices", "-l"));
        if (result.isTimedOut())
        {
            throw new ServiceException("获取 ADB 设备列表超时");
        }
        if (!result.isSuccess())
        {
            throw new ServiceException("获取 ADB 设备列表失败: " + result.getStderr());
        }
        return AdbOutputParser.parseDevices(result.getStdout());
    }

    /**
     * 校验设备序列号，只允许字母、数字、点、下划线、冒号和短横线
     */
    public void validateSerial(String serial)
    {
        if (serial == null || !SERIAL_PATTERN.matcher(serial).matches())
        {
            throw new ServiceException("非法的设备序列号: " + serial);
        }
    }

    /**
     * ProcessBuilder 统一执行逻辑：独立线程读取标准输出和错误输出，
     * waitFor 超时后强制销毁进程，保证不泄漏进程与流资源。
     */
    private AdbExecResult runProcess(List<String> command, long timeoutSeconds)
    {
        Process process = null;
        AdbExecResult result = new AdbExecResult();
        result.setCommand(String.join(" ", command));
        try
        {
            process = new ProcessBuilder(command).start();
            Process current = process;
            ByteArrayOutputStream outputBuffer = new ByteArrayOutputStream();
            ByteArrayOutputStream errorBuffer = new ByteArrayOutputStream();
            Thread outputThread = new Thread(() -> copyQuietly(current.getInputStream(), outputBuffer), "adb-stdout");
            Thread errorThread = new Thread(() -> copyQuietly(current.getErrorStream(), errorBuffer), "adb-stderr");
            outputThread.setDaemon(true);
            errorThread.setDaemon(true);
            outputThread.start();
            errorThread.start();

            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished)
            {
                process.destroyForcibly();
                process.waitFor(DESTROY_WAIT_SECONDS, TimeUnit.SECONDS);
                result.setTimedOut(true);
                result.setSuccess(false);
                result.setExitCode(-1);
                log.error("ADB 命令执行超时，已强制结束进程: {}", result.getCommand());
            }
            else
            {
                int exitCode = process.exitValue();
                result.setExitCode(exitCode);
                result.setSuccess(exitCode == 0);
            }
            outputThread.join(STREAM_JOIN_MILLIS);
            errorThread.join(STREAM_JOIN_MILLIS);
            result.setStdout(decode(outputBuffer.toByteArray()));
            result.setStderr(decode(errorBuffer.toByteArray()));
            if (!result.isSuccess() && !result.isTimedOut())
            {
                log.warn("ADB 命令执行失败: {}, exit={}, stderr={}", result.getCommand(), result.getExitCode(),
                        result.getStderr());
            }
            return result;
        }
        catch (IOException e)
        {
            log.error("ADB 命令执行异常: {}", result.getCommand(), e);
            throw new ServiceException("ADB 命令执行异常: " + e.getMessage());
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            throw new ServiceException("ADB 命令执行被中断: " + result.getCommand());
        }
        finally
        {
            if (process != null && process.isAlive())
            {
                process.destroyForcibly();
            }
        }
    }

    /**
     * 读取进程输出流到缓冲区，流结束后自动关闭
     */
    private void copyQuietly(InputStream inputStream, ByteArrayOutputStream buffer)
    {
        try (InputStream in = inputStream)
        {
            in.transferTo(buffer);
        }
        catch (IOException e)
        {
            log.warn("读取 ADB 进程输出失败: {}", e.getMessage());
        }
    }

    /**
     * 字节解码：优先使用配置字符集，未配置时先按 UTF-8 严格解码，
     * 失败再回退 GBK，兼容中文 Windows 环境。
     */
    private String decode(byte[] bytes)
    {
        if (bytes == null || bytes.length == 0)
        {
            return "";
        }
        String configured = adbProperties.getOutputCharset();
        if (configured != null && !configured.isBlank())
        {
            return new String(bytes, Charset.forName(configured));
        }
        try
        {
            return StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        }
        catch (Exception e)
        {
            return new String(bytes, Charset.forName("GBK"));
        }
    }
}