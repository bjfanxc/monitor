package com.ruoyi.system.device.mumu;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.device.adb.AdbService;
import com.ruoyi.system.device.model.AdbExecResult;
import com.ruoyi.system.device.mumu.config.MumuProperties;
import com.ruoyi.system.device.mumu.model.MumuInstanceInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.TimeUnit;

/**
 * MuMu 模拟器官方命令行工具 MuMuManager 封装。
 * 所有命令通过 ProcessBuilder 参数数组执行，具备超时、流读取、进程销毁与资源释放能力。
 *
 * @author ruoyi
 */
@Component
public class MumuManagerService
{
    private static final Logger log = LoggerFactory.getLogger(MumuManagerService.class);

    private static final long DESTROY_WAIT_SECONDS = 5L;

    private static final long STREAM_JOIN_MILLIS = 5000L;

    /** 实例下标白名单，避免非法参数拼入命令 */
    private static final Pattern INDEX_PATTERN = Pattern.compile("^\\d{1,3}$");

    /** .nemu 中标准控制台 ADB 转发，例如 hostport=5555 对应 emulator-5554 */
    private static final Pattern NEMU_ADB_EX_PATTERN =
            Pattern.compile("name=\"ADB_PORT_EX\"[^>]*hostport=\"(\\d+)\"");

    @Autowired
    private MumuProperties mumuProperties;

    @Autowired
    private AdbService adbService;

    /**
     * 查询全部 MuMu 实例（包含未启动实例），并补全 ADB 端点映射
     */
    public List<MumuInstanceInfo> listInstances()
    {
        AdbExecResult result = runManager(Arrays.asList("info", "-v", "all"));
        if (!result.isSuccess() || StringUtils.isEmpty(result.getStdout()))
        {
            throw new ServiceException("查询 MuMu 实例列表失败: " + result.getStderr());
        }
        JSONObject root;
        try
        {
            root = JSON.parseObject(result.getStdout());
        }
        catch (Exception e)
        {
            throw new ServiceException("解析 MuMu 实例列表输出失败: " + e.getMessage());
        }
        List<MumuInstanceInfo> instances = new ArrayList<>();
        for (String key : root.keySet())
        {
            if (!INDEX_PATTERN.matcher(key).matches())
            {
                continue;
            }
            JSONObject item = root.getJSONObject(key);
            MumuInstanceInfo info = parseInstance(Integer.parseInt(key), item);
            fillEndpoint(info);
            instances.add(info);
        }
        instances.sort(Comparator.comparing(MumuInstanceInfo::getIndex));
        return instances;
    }

    /**
     * 查询单个实例，不存在时抛出业务异常
     */
    public MumuInstanceInfo getInstance(int index)
    {
        validateIndex(index);
        AdbExecResult result = runManager(Arrays.asList("info", "-v", String.valueOf(index)));
        if (!result.isSuccess() || StringUtils.isEmpty(result.getStdout()))
        {
            throw new ServiceException("查询 MuMu 实例失败: " + result.getStderr());
        }
        try
        {
            JSONObject item = JSON.parseObject(result.getStdout());
            MumuInstanceInfo info = parseInstance(index, item);
            fillEndpoint(info);
            return info;
        }
        catch (ServiceException e)
        {
            throw e;
        }
        catch (Exception e)
        {
            throw new ServiceException("解析 MuMu 实例输出失败: " + e.getMessage());
        }
    }

    /**
     * 启动指定实例
     */
    public void launch(int index)
    {
        validateIndex(index);
        control(Arrays.asList("control", "-v", String.valueOf(index), "launch"), "启动");
    }

    /**
     * 关闭指定实例（MuMu 进程级关闭，区别于 adb reboot 的 Android 系统重启）
     */
    public void shutdown(int index)
    {
        validateIndex(index);
        control(Arrays.asList("control", "-v", String.valueOf(index), "shutdown"), "关闭");
    }

    /**
     * 重启指定实例（MuMu 进程级重启）
     */
    public void restart(int index)
    {
        validateIndex(index);
        control(Arrays.asList("control", "-v", String.valueOf(index), "restart"), "重启");
    }

    /**
     * 启动全部实例
     */
    public void launchAll()
    {
        control(Arrays.asList("control", "-v", "all", "launch"), "启动全部");
    }

    /**
     * 确保实例的 ADB 端点已连接，返回实际可用的 adb serial；连接失败返回 null
     */
    public String connectAdb(MumuInstanceInfo info)
    {
        if (info == null || StringUtils.isEmpty(info.getNatSerial()))
        {
            return null;
        }
        AdbExecResult result = adbService.execute(
                Arrays.asList("connect", info.getAdbHost() + ":" + info.getAdbPort()),
                mumuProperties.getTimeoutSeconds());
        if (result.isSuccess())
        {
            log.info("MuMu 实例[{}] ADB 已连接: {}", info.getIndex(), info.getNatSerial());
            return info.getNatSerial();
        }
        log.warn("MuMu 实例[{}] ADB 连接失败: {}", info.getIndex(), result.getStderr());
        return null;
    }

    /**
     * 实例关闭后清理 adb 中残留的 offline 条目
     */
    public void disconnectAdb(MumuInstanceInfo info)
    {
        if (info == null || StringUtils.isEmpty(info.getNatSerial()))
        {
            return;
        }
        try
        {
            adbService.execute(Arrays.asList("disconnect", info.getNatSerial()),
                    mumuProperties.getTimeoutSeconds());
        }
        catch (Exception e)
        {
            log.warn("MuMu 实例[{}] ADB 断开清理失败: {}", info.getIndex(), e.getMessage());
        }
    }

    /**
     * 执行控制类命令并校验 errcode
     */
    private void control(List<String> command, String action)
    {
        AdbExecResult result = runManager(command);
        if (!result.isSuccess() || StringUtils.isEmpty(result.getStdout()))
        {
            throw new ServiceException("MuMu 实例" + action + "命令执行失败: " + result.getStderr());
        }
        try
        {
            JSONObject json = JSON.parseObject(result.getStdout());
            Integer errcode = json.getInteger("errcode");
            if (errcode == null || errcode != 0)
            {
                throw new ServiceException("MuMu 实例" + action + "失败: " + json.getString("errmsg"));
            }
        }
        catch (ServiceException e)
        {
            throw e;
        }
        catch (Exception e)
        {
            throw new ServiceException("MuMu 实例" + action + "响应解析失败: " + e.getMessage());
        }
    }

    private MumuInstanceInfo parseInstance(int index, JSONObject item)
    {
        MumuInstanceInfo info = new MumuInstanceInfo();
        info.setIndex(index);
        info.setName(item.getString("name"));
        info.setAndroidVersion(item.getString("android_version"));
        info.setProcessStarted(item.getBooleanValue("is_process_started"));
        info.setAndroidStarted(item.getBooleanValue("is_android_started"));
        info.setErrorCode(item.getInteger("error_code"));
        return info;
    }

    /**
     * 读取实例目录下的配置，解析 NAT ADB 端口与标准控制台 serial
     */
    private void fillEndpoint(MumuInstanceInfo info)
    {
        File instanceDir = resolveInstanceDir(info.getIndex());
        if (instanceDir == null)
        {
            log.warn("未找到 MuMu 实例[{}]目录，无法解析 ADB 端点", info.getIndex());
            return;
        }
        File vmConfig = new File(instanceDir, "configs" + File.separator + "vm_config.json");
        if (vmConfig.exists())
        {
            try
            {
                JSONObject cfg = JSON.parseObject(Files.readString(vmConfig.toPath(), StandardCharsets.UTF_8));
                Integer port = cfg.getJSONObject("vm").getJSONObject("nat").getJSONObject("port_forward")
                        .getJSONObject("adb").getInteger("host_port");
                if (port != null)
                {
                    info.setAdbPort(port);
                    info.setNatSerial(info.getAdbHost() + ":" + port);
                }
            }
            catch (Exception e)
            {
                log.warn("解析实例[{}] vm_config.json 失败: {}", info.getIndex(), e.getMessage());
            }
        }
        File[] nemuFiles = instanceDir.listFiles((dir, name) -> name.endsWith(".nemu"));
        if (nemuFiles != null && nemuFiles.length > 0)
        {
            try
            {
                String nemuText = Files.readString(nemuFiles[0].toPath(), StandardCharsets.UTF_8);
                Matcher matcher = NEMU_ADB_EX_PATTERN.matcher(nemuText);
                if (matcher.find())
                {
                    int hostPort = Integer.parseInt(matcher.group(1));
                    info.setEmulatorSerial("emulator-" + (hostPort - 1));
                }
            }
            catch (Exception e)
            {
                log.warn("解析实例[{}] .nemu 端口失败: {}", info.getIndex(), e.getMessage());
            }
        }
    }

    /**
     * 在 vms 目录下查找 MuMuPlayer-*-{index} 实例目录，兼容不同 Android 引擎版本
     */
    private File resolveInstanceDir(int index)
    {
        File vmsDir = new File(mumuProperties.getVmsPath());
        if (!vmsDir.exists() || !vmsDir.isDirectory())
        {
            return null;
        }
        File[] matched = vmsDir.listFiles((dir, name) ->
                name.endsWith("-" + index) && new File(dir, name).isDirectory());
        if (matched == null || matched.length == 0)
        {
            return null;
        }
        return matched[0];
    }

    private void validateIndex(int index)
    {
        if (index < 0 || index > 999)
        {
            throw new ServiceException("非法的 MuMu 实例下标: " + index);
        }
    }

    /**
     * ProcessBuilder 统一执行逻辑，独立线程读取标准/错误输出，超时强制销毁，保证资源释放
     */
    private AdbExecResult runManager(List<String> arguments)
    {
        List<String> command = new ArrayList<>();
        command.add(mumuProperties.getManagerPath());
        command.addAll(arguments);

        Process process = null;
        AdbExecResult result = new AdbExecResult();
        result.setCommand(String.join(" ", command));
        try
        {
            process = new ProcessBuilder(command).start();
            Process current = process;
            ByteArrayOutputStream outputBuffer = new ByteArrayOutputStream();
            ByteArrayOutputStream errorBuffer = new ByteArrayOutputStream();
            Thread outputThread = new Thread(() -> copyQuietly(current.getInputStream(), outputBuffer), "mumu-stdout");
            Thread errorThread = new Thread(() -> copyQuietly(current.getErrorStream(), errorBuffer), "mumu-stderr");
            outputThread.setDaemon(true);
            errorThread.setDaemon(true);
            outputThread.start();
            errorThread.start();

            boolean finished = process.waitFor(mumuProperties.getTimeoutSeconds(), TimeUnit.SECONDS);
            if (!finished)
            {
                process.destroyForcibly();
                process.waitFor(DESTROY_WAIT_SECONDS, TimeUnit.SECONDS);
                result.setTimedOut(true);
                result.setSuccess(false);
                result.setExitCode(-1);
                log.error("MuMuManager 命令执行超时，已强制结束: {}", result.getCommand());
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
                log.warn("MuMuManager 命令失败: {}, exit={}, stderr={}", result.getCommand(),
                        result.getExitCode(), result.getStderr());
            }
            return result;
        }
        catch (IOException e)
        {
            log.error("MuMuManager 命令执行异常: {}", result.getCommand(), e);
            throw new ServiceException("MuMuManager 命令执行异常: " + e.getMessage());
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            throw new ServiceException("MuMuManager 命令执行被中断: " + result.getCommand());
        }
        finally
        {
            if (process != null && process.isAlive())
            {
                process.destroyForcibly();
            }
        }
    }

    private void copyQuietly(InputStream inputStream, ByteArrayOutputStream buffer)
    {
        try (InputStream in = inputStream)
        {
            in.transferTo(buffer);
        }
        catch (IOException e)
        {
            log.warn("读取 MuMuManager 进程输出失败: {}", e.getMessage());
        }
    }

    private String decode(byte[] bytes)
    {
        if (bytes == null || bytes.length == 0)
        {
            return "";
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