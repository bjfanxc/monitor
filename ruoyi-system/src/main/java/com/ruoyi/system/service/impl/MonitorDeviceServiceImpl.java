package com.ruoyi.system.service.impl;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.system.device.adb.AdbOutputParser;
import com.ruoyi.system.device.adb.AdbService;
import com.ruoyi.system.device.config.AdbProperties;
import com.ruoyi.system.device.model.AdbDeviceInfo;
import com.ruoyi.system.device.model.AdbExecResult;
import com.ruoyi.system.device.mumu.MumuManagerService;
import com.ruoyi.system.device.mumu.model.MumuInstanceInfo;
import com.ruoyi.system.domain.vo.MonitorDeviceVo;
import com.ruoyi.system.service.IMonitorDeviceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 模拟器设备管理服务实现
 *
 * @author ruoyi
 */
@Service
public class MonitorDeviceServiceImpl implements IMonitorDeviceService
{
    private static final Logger log = LoggerFactory.getLogger(MonitorDeviceServiceImpl.class);

    /** PNG 文件头 */
    private static final byte[] PNG_MAGIC = {(byte) 0x89, 0x50, 0x4E, 0x47};

    /** 列表详情并行采集的整体超时缓冲(秒)，在单命令超时基础上额外预留 */
    private static final long LIST_TIMEOUT_BUFFER_SECONDS = 15L;

    /** MuMu 实例状态：已停止 */
    private static final String STATE_STOPPED = "stopped";

    /** MuMu 实例状态：启动中 */
    private static final String STATE_BOOTING = "booting";

    /** 文本输入白名单：ASCII 字母、数字、空格和常见标点，避免 shell 特殊字符 */
    private static final Pattern TEXT_PATTERN = Pattern.compile("^[A-Za-z0-9 .,_:/@+=!?*()#-]+$");

    @Autowired
    private AdbService adbService;

    @Autowired
    private AdbProperties adbProperties;

    @Autowired
    private MumuManagerService mumuManagerService;

    @Autowired
    @Qualifier("threadPoolTaskExecutor")
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;

    @Override
    public List<MonitorDeviceVo> listDevices()
    {
        List<AdbDeviceInfo> devices = adbService.listDevices();
        if (devices.isEmpty())
        {
            return new ArrayList<>();
        }
        Date checkedAt = new Date();
        // 多台设备并行采集详情，单台失败或超时只降级为基础信息，不影响整体列表
        List<CompletableFuture<MonitorDeviceVo>> futures = devices.stream()
                .map(raw -> CompletableFuture
                        .supplyAsync(() -> buildDeviceVo(raw, checkedAt), threadPoolTaskExecutor)
                        .completeOnTimeout(baseDeviceVo(raw, checkedAt),
                                adbProperties.getDefaultTimeoutSeconds() + LIST_TIMEOUT_BUFFER_SECONDS,
                                TimeUnit.SECONDS)
                        .exceptionally(ex ->
                        {
                            log.warn("设备[{}]详情采集失败，降级返回基础信息: {}", raw.getSerial(), ex.getMessage());
                            return baseDeviceVo(raw, checkedAt);
                        }))
                .collect(Collectors.toList());
        awaitAll(futures);
        return futures.stream().map(CompletableFuture::join).collect(Collectors.toList());
    }

    @Override
    public List<MonitorDeviceVo> listEmulators()
    {
        List<MumuInstanceInfo> instances = mumuManagerService.listInstances();
        if (instances.isEmpty())
        {
            return new ArrayList<>();
        }
        List<AdbDeviceInfo> adbDevices = adbService.listDevices();
        Date checkedAt = new Date();
        List<CompletableFuture<MonitorDeviceVo>> futures = instances.stream()
                .map(instance -> CompletableFuture
                        .supplyAsync(() -> buildEmulatorVo(instance, adbDevices, checkedAt), threadPoolTaskExecutor)
                        .completeOnTimeout(baseEmulatorVo(instance, checkedAt),
                                adbProperties.getDefaultTimeoutSeconds() + LIST_TIMEOUT_BUFFER_SECONDS,
                                TimeUnit.SECONDS)
                        .exceptionally(ex ->
                        {
                            log.warn("实例[{}]信息采集失败，降级返回基础信息: {}", instance.getIndex(), ex.getMessage());
                            return baseEmulatorVo(instance, checkedAt);
                        }))
                .collect(Collectors.toList());
        awaitAll(futures);
        return futures.stream().map(CompletableFuture::join)
                .sorted(Comparator.comparing(MonitorDeviceVo::getVmIndex,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.toList());
    }

    @Override
    public MonitorDeviceVo getDeviceInfo(String serial)
    {
        AdbDeviceInfo raw = requireOnlineDevice(serial);
        MonitorDeviceVo vo = baseDeviceVo(raw, new Date());
        // 详情接口对采集失败保持严格，异常直接抛给全局异常处理器
        fillDeviceDetail(serial, vo);
        return vo;
    }

    @Override
    public MonitorDeviceVo getDeviceStatus(String serial)
    {
        adbService.validateSerial(serial);
        List<AdbDeviceInfo> devices = adbService.listDevices();
        AdbDeviceInfo raw = devices.stream().filter(item -> serial.equals(item.getSerial())).findFirst().orElse(null);

        MonitorDeviceVo vo = new MonitorDeviceVo();
        vo.setSerial(serial);
        vo.setCheckedAt(new Date());
        if (raw == null)
        {
            // adb 列表中不存在该设备，视为未连接/离线
            vo.setState("absent");
            vo.setOnline(false);
            return vo;
        }
        vo.setState(raw.getState());
        vo.setOnline(raw.isOnline());
        if (raw.isOnline())
        {
            AdbExecResult bootResult = adbService.executeShell(serial,
                    Arrays.asList("getprop", "sys.boot_completed"), adbProperties.getDefaultTimeoutSeconds());
            vo.setBootCompleted(AdbOutputParser.parseGetProp(bootResult.getStdout()));
        }
        return vo;
    }

    @Override
    public boolean isOnline(String serial)
    {
        adbService.validateSerial(serial);
        return adbService.listDevices().stream()
                .anyMatch(item -> serial.equals(item.getSerial()) && item.isOnline());
    }

    @Override
    public byte[] screenshot(String serial)
    {
        requireOnlineDevice(serial);
        byte[] png = adbService.executeBinaryOnDevice(serial,
                Arrays.asList("exec-out", "screencap", "-p"),
                adbProperties.getScreenshotTimeoutSeconds());
        if (png == null || png.length < PNG_MAGIC.length || !isPng(png))
        {
            throw new ServiceException("设备截图失败，未获取到有效的 PNG 图片: " + serial);
        }
        return png;
    }

    @Override
    public void rebootAndroid(String serial)
    {
        requireOnlineDevice(serial);
        // adb reboot 是 Android 系统重启，MuMu 模拟器进程本身不会退出；命令下发后设备会短暂离线
        threadPoolTaskExecutor.execute(() ->
        {
            try
            {
                AdbExecResult result = adbService.executeOnDevice(serial,
                        Arrays.asList("reboot"), adbProperties.getDefaultTimeoutSeconds());
                if (result.isSuccess())
                {
                    log.info("设备[{}] Android 系统重启指令下发成功", serial);
                }
                else
                {
                    log.error("设备[{}] Android 系统重启指令下发失败，exit={}, stderr={}", serial,
                            result.getExitCode(), result.getStderr());
                }
            }
            catch (Exception e)
            {
                log.error("设备[{}] Android 系统重启异常", serial, e);
            }
        });
    }

    @Override
    public void installApk(String serial, MultipartFile file)
    {
        requireOnlineDevice(serial);
        if (file == null || file.isEmpty())
        {
            throw new ServiceException("安装包文件不能为空");
        }
        String originalName = file.getOriginalFilename();
        if (originalName == null || !originalName.toLowerCase().endsWith(".apk"))
        {
            throw new ServiceException("仅支持安装 .apk 文件");
        }

        File tempFile;
        try
        {
            tempFile = File.createTempFile("adb-install-", ".apk");
            file.transferTo(tempFile);
        }
        catch (IOException e)
        {
            log.error("保存上传 APK 失败: {}", originalName, e);
            throw new ServiceException("保存上传 APK 失败: " + e.getMessage());
        }

        // 安装可能耗时较长，异步执行并在结束后清理临时文件
        threadPoolTaskExecutor.execute(() ->
        {
            try
            {
                AdbExecResult result = adbService.executeOnDevice(serial,
                        Arrays.asList("install", "-r", "-t", tempFile.getAbsolutePath()),
                        adbProperties.getInstallTimeoutSeconds());
                if (result.isSuccess() && result.getStdout() != null
                        && result.getStdout().contains("Success"))
                {
                    log.info("设备[{}] APK 安装成功: {}", serial, originalName);
                }
                else
                {
                    log.error("设备[{}] APK 安装失败: {}, stdout={}, stderr={}", serial, originalName,
                            result.getStdout(), result.getStderr());
                }
            }
            catch (Exception e)
            {
                log.error("设备[{}] APK 安装异常: {}", serial, originalName, e);
            }
            finally
            {
                if (tempFile.exists() && !tempFile.delete())
                {
                    log.warn("临时 APK 文件删除失败: {}", tempFile.getAbsolutePath());
                }
            }
        });
    }

    @Override
    public void startEmulator(int index)
    {
        MumuInstanceInfo instance = mumuManagerService.getInstance(index);
        if (instance.isAndroidStarted())
        {
            throw new ServiceException("实例 " + index + " 已在运行，无需重复启动");
        }
        mumuManagerService.launch(index);
        log.info("MuMu 实例[{}]启动指令下发成功", index);
    }

    @Override
    public void startAllEmulators()
    {
        List<MumuInstanceInfo> instances = mumuManagerService.listInstances();
        List<Integer> targets = instances.stream()
                .filter(item -> !item.isAndroidStarted())
                .map(MumuInstanceInfo::getIndex)
                .collect(Collectors.toList());
        if (targets.isEmpty())
        {
            return;
        }
        // 多实例启动可能耗时，异步逐个下发，单台失败不影响其他实例
        threadPoolTaskExecutor.execute(() -> targets.forEach(index ->
        {
            try
            {
                mumuManagerService.launch(index);
                log.info("MuMu 实例[{}]批量启动指令下发成功", index);
            }
            catch (Exception e)
            {
                log.error("MuMu 实例[{}]批量启动失败", index, e);
            }
        }));
    }

    @Override
    public void shutdownEmulator(int index)
    {
        MumuInstanceInfo instance = mumuManagerService.getInstance(index);
        if (!instance.isProcessStarted())
        {
            throw new ServiceException("实例 " + index + " 当前未运行，无需关闭");
        }
        mumuManagerService.shutdown(index);
        // 清理 adb 中残留的 offline 条目
        mumuManagerService.disconnectAdb(instance);
        log.info("MuMu 实例[{}]关闭指令下发成功", index);
    }

    @Override
    public void restartEmulator(int index)
    {
        MumuInstanceInfo instance = mumuManagerService.getInstance(index);
        if (!instance.isProcessStarted())
        {
            throw new ServiceException("实例 " + index + " 当前未运行，请改用启动操作");
        }
        mumuManagerService.restart(index);
        log.info("MuMu 实例[{}]重启指令下发成功", index);
    }

    @Override
    public void tap(String serial, int x, int y)
    {
        requireOnlineDevice(serial);
        validateCoordinate("x", x);
        validateCoordinate("y", y);
        AdbExecResult result = adbService.executeShell(serial,
                Arrays.asList("input", "tap", String.valueOf(x), String.valueOf(y)),
                adbProperties.getDefaultTimeoutSeconds());
        ensureInputSuccess(serial, "点击", result);
    }

    @Override
    public void swipe(String serial, int x1, int y1, int x2, int y2, int duration)
    {
        requireOnlineDevice(serial);
        validateCoordinate("x1", x1);
        validateCoordinate("y1", y1);
        validateCoordinate("x2", x2);
        validateCoordinate("y2", y2);
        if (duration < 1 || duration > 10000)
        {
            throw new ServiceException("滑动时长必须在 1~10000 毫秒之间");
        }
        AdbExecResult result = adbService.executeShell(serial,
                Arrays.asList("input", "swipe", String.valueOf(x1), String.valueOf(y1),
                        String.valueOf(x2), String.valueOf(y2), String.valueOf(duration)),
                adbProperties.getDefaultTimeoutSeconds());
        ensureInputSuccess(serial, "滑动", result);
    }

    @Override
    public void keyEvent(String serial, String key)
    {
        requireOnlineDevice(serial);
        int keyCode = resolveKeyCode(key);
        AdbExecResult result = adbService.executeShell(serial,
                Arrays.asList("input", "keyevent", String.valueOf(keyCode)),
                adbProperties.getDefaultTimeoutSeconds());
        ensureInputSuccess(serial, "按键", result);
    }

    @Override
    public void inputText(String serial, String text)
    {
        requireOnlineDevice(serial);
        if (text == null || text.isEmpty())
        {
            throw new ServiceException("输入文本不能为空");
        }
        if (text.length() > 200)
        {
            throw new ServiceException("输入文本长度不能超过 200 个字符");
        }
        if (!TEXT_PATTERN.matcher(text).matches())
        {
            throw new ServiceException("输入文本仅支持 ASCII 字母、数字和常见标点符号");
        }
        // adb shell input text 使用 %s 表示空格，命令通过参数数组传递不经过本机 shell
        String escaped = text.replace(" ", "%s");
        AdbExecResult result = adbService.executeShell(serial,
                Arrays.asList("input", "text", escaped),
                adbProperties.getDefaultTimeoutSeconds());
        ensureInputSuccess(serial, "文本输入", result);
    }

    private void validateCoordinate(String name, int value)
    {
        if (value < 0 || value > 10000)
        {
            throw new ServiceException("坐标 " + name + " 超出有效范围(0~10000)");
        }
    }

    private int resolveKeyCode(String key)
    {
        if (key == null)
        {
            throw new ServiceException("按键类型不能为空");
        }
        switch (key.trim().toUpperCase())
        {
            case "BACK":
                return 4;
            case "HOME":
                return 3;
            case "RECENTS":
                return 187;
            default:
                throw new ServiceException("不支持的按键类型: " + key + "，仅支持 BACK/HOME/RECENTS");
        }
    }

    private void ensureInputSuccess(String serial, String action, AdbExecResult result)
    {
        if (result == null || !result.isSuccess())
        {
            String detail = result == null ? "无返回结果" : result.getStderr();
            log.warn("设备[{}]{}指令执行失败: {}", serial, action, detail);
            throw new ServiceException("设备" + action + "指令执行失败: " + serial
                    + (detail == null || detail.isBlank() ? "" : "，原因: " + detail));
        }
    }

    /**
     * 合并 MuMu 实例与 ADB 实时信息，在线设备补全详情
     */
    private MonitorDeviceVo buildEmulatorVo(MumuInstanceInfo instance, List<AdbDeviceInfo> adbDevices, Date checkedAt)
    {
        MonitorDeviceVo vo = baseEmulatorVo(instance, checkedAt);
        AdbDeviceInfo live = findAdbDevice(instance, adbDevices);

        // 实例显示 Android 已启动但 adb 尚未注册时，主动发起一次 connect 后重新查找
        if (live == null && instance.isAndroidStarted() && instance.getNatSerial() != null)
        {
            mumuManagerService.connectAdb(instance);
            List<AdbDeviceInfo> refreshed = adbService.listDevices();
            live = findAdbDevice(instance, refreshed);
        }

        if (live == null)
        {
            // 未在 adb 注册：进程启动中或已停止
            vo.setOnline(false);
            vo.setState(instance.isProcessStarted() ? STATE_BOOTING : STATE_STOPPED);
            vo.setSerial(instance.getNatSerial());
            return vo;
        }

        vo.setSerial(live.getSerial());
        vo.setState(live.getState());
        vo.setOnline(live.isOnline());
        vo.setProduct(live.getProduct());
        vo.setTransportId(live.getTransportId());
        if (live.getModel() != null)
        {
            vo.setModel(live.getModel());
        }
        if (live.isOnline())
        {
            try
            {
                fillDeviceDetail(live.getSerial(), vo);
            }
            catch (Exception e)
            {
                log.warn("实例[{}] ADB 详情采集失败: {}", instance.getIndex(), e.getMessage());
            }
        }
        return vo;
    }

    /**
     * 通过 NAT serial 或 emulator serial 两种形态匹配 ADB 设备
     */
    private AdbDeviceInfo findAdbDevice(MumuInstanceInfo instance, List<AdbDeviceInfo> adbDevices)
    {
        for (AdbDeviceInfo device : adbDevices)
        {
            if (device.getSerial().equals(instance.getNatSerial())
                    || device.getSerial().equals(instance.getEmulatorSerial()))
            {
                return device;
            }
        }
        return null;
    }

    private MonitorDeviceVo baseEmulatorVo(MumuInstanceInfo instance, Date checkedAt)
    {
        MonitorDeviceVo vo = new MonitorDeviceVo();
        vo.setVmIndex(instance.getIndex());
        vo.setInstanceName(instance.getName());
        vo.setAndroidVersion(instance.getAndroidVersion());
        vo.setProcessStarted(instance.isProcessStarted());
        vo.setAndroidStarted(instance.isAndroidStarted());
        vo.setAdbEndpoint(instance.getNatSerial());
        vo.setSerial(instance.getNatSerial());
        vo.setOnline(false);
        vo.setState(instance.isProcessStarted() ? STATE_BOOTING : STATE_STOPPED);
        vo.setCheckedAt(checkedAt);
        return vo;
    }

    /**
     * 构建设备 VO，在线设备并行采集详细信息，采集失败时降级为基础信息
     */
    private MonitorDeviceVo buildDeviceVo(AdbDeviceInfo raw, Date checkedAt)
    {
        MonitorDeviceVo vo = baseDeviceVo(raw, checkedAt);
        if (!raw.isOnline())
        {
            return vo;
        }
        try
        {
            fillDeviceDetail(raw.getSerial(), vo);
        }
        catch (Exception e)
        {
            log.warn("设备[{}]详情采集失败，保留基础信息: {}", raw.getSerial(), e.getMessage());
        }
        return vo;
    }

    /**
     * 映射 adb devices -l 的基础信息(不产生额外 adb 调用)
     */
    private MonitorDeviceVo baseDeviceVo(AdbDeviceInfo raw, Date checkedAt)
    {
        MonitorDeviceVo vo = new MonitorDeviceVo();
        vo.setSerial(raw.getSerial());
        vo.setState(raw.getState());
        vo.setOnline(raw.isOnline());
        vo.setProduct(raw.getProduct());
        vo.setModel(raw.getModel());
        vo.setDevice(raw.getDevice());
        vo.setTransportId(raw.getTransportId());
        vo.setCheckedAt(checkedAt);
        return vo;
    }

    /**
     * 采集单台在线设备的详细信息，共 6 条 adb shell 命令
     */
    private void fillDeviceDetail(String serial, MonitorDeviceVo vo)
    {
        long timeout = adbProperties.getDefaultTimeoutSeconds();
        AdbExecResult modelResult = adbService.executeShell(serial,
                Arrays.asList("getprop", "ro.product.model"), timeout);
        vo.setModel(AdbOutputParser.parseGetProp(modelResult.getStdout()));

        AdbExecResult releaseResult = adbService.executeShell(serial,
                Arrays.asList("getprop", "ro.build.version.release"), timeout);
        vo.setAndroidVersion(AdbOutputParser.parseGetProp(releaseResult.getStdout()));

        AdbExecResult sdkResult = adbService.executeShell(serial,
                Arrays.asList("getprop", "ro.build.version.sdk"), timeout);
        vo.setSdkLevel(AdbOutputParser.parseGetProp(sdkResult.getStdout()));

        AdbExecResult sizeResult = adbService.executeShell(serial,
                Arrays.asList("wm", "size"), timeout);
        vo.setScreenResolution(AdbOutputParser.parseWmSize(sizeResult.getStdout()));

        AdbExecResult densityResult = adbService.executeShell(serial,
                Arrays.asList("wm", "density"), timeout);
        vo.setScreenDensity(AdbOutputParser.parseWmDensity(densityResult.getStdout()));

        AdbExecResult bootResult = adbService.executeShell(serial,
                Arrays.asList("getprop", "sys.boot_completed"), timeout);
        vo.setBootCompleted(AdbOutputParser.parseGetProp(bootResult.getStdout()));

        vo.setCheckedAt(new Date());
    }

    /**
     * 等待并行任务全部结束，异常或超时不影响已完成结果
     */
    private void awaitAll(List<CompletableFuture<MonitorDeviceVo>> futures)
    {
        try
        {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                    .get(adbProperties.getDefaultTimeoutSeconds() + LIST_TIMEOUT_BUFFER_SECONDS + 5L,
                            TimeUnit.SECONDS);
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            log.warn("设备并行采集被中断，返回已完成的基础信息");
        }
        catch (ExecutionException | TimeoutException e)
        {
            log.warn("设备并行采集异常或超时: {}", e.getMessage());
        }
    }

    /**
     * 确认设备存在且在线，不存在或离线时抛出业务异常
     */
    private AdbDeviceInfo requireOnlineDevice(String serial)
    {
        adbService.validateSerial(serial);
        List<AdbDeviceInfo> devices = adbService.listDevices();
        AdbDeviceInfo device = devices.stream().filter(item -> serial.equals(item.getSerial())).findFirst()
                .orElse(null);
        if (device == null)
        {
            throw new ServiceException("设备不存在或未连接: " + serial);
        }
        if (!device.isOnline())
        {
            throw new ServiceException("设备当前处于 " + device.getState() + " 状态，无法执行操作: " + serial);
        }
        return device;
    }

    private boolean isPng(byte[] data)
    {
        for (int i = 0; i < PNG_MAGIC.length; i++)
        {
            if (data[i] != PNG_MAGIC[i])
            {
                return false;
            }
        }
        return true;
    }
}