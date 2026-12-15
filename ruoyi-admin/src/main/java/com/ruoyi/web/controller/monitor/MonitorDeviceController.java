package com.ruoyi.web.controller.monitor;

import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.system.service.IMonitorDeviceService;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * MuMu 模拟器设备管理
 *
 * @author ruoyi
 */
@RestController
@RequestMapping("/monitor/device")
public class MonitorDeviceController extends BaseController
{
    @Autowired
    private IMonitorDeviceService monitorDeviceService;

    /**
     * 获取 ADB 识别到的全部设备(含离线设备)
     */
    @PreAuthorize("@ss.hasPermi('monitor:device:list')")
    @GetMapping("/list")
    public AjaxResult list()
    {
        return success(monitorDeviceService.listDevices());
    }

    /**
     * 获取全部 MuMu 实例(包含未启动实例)，合并 ADB 在线状态与详情
     */
    @PreAuthorize("@ss.hasPermi('monitor:device:list')")
    @GetMapping("/emulator/list")
    public AjaxResult emulatorList()
    {
        return success(monitorDeviceService.listEmulators());
    }

    /**
     * 获取单台设备详细信息
     */
    @PreAuthorize("@ss.hasPermi('monitor:device:query')")
    @GetMapping("/{serial}/info")
    public AjaxResult info(@PathVariable String serial)
    {
        return success(monitorDeviceService.getDeviceInfo(serial));
    }

    /**
     * 获取单台设备连接状态
     */
    @PreAuthorize("@ss.hasPermi('monitor:device:query')")
    @GetMapping("/{serial}/status")
    public AjaxResult status(@PathVariable String serial)
    {
        return success(monitorDeviceService.getDeviceStatus(serial));
    }

    /**
     * 获取设备截图，直接以 image/png 图片流响应，不返回 Base64
     */
    @PreAuthorize("@ss.hasPermi('monitor:device:query')")
    @GetMapping("/{serial}/screenshot")
    public void screenshot(@PathVariable String serial, HttpServletResponse response) throws IOException
    {
        byte[] png = monitorDeviceService.screenshot(serial);
        response.setContentType("image/png");
        response.setHeader("Content-Disposition", "inline; filename=screenshot.png");
        response.setContentLength(png.length);
        try (ServletOutputStream outputStream = response.getOutputStream())
        {
            outputStream.write(png);
            outputStream.flush();
        }
    }

    /**
     * 重启设备 Android 系统(adb reboot，非 MuMu 模拟器进程重启)，指令异步下发
     */
    @PreAuthorize("@ss.hasPermi('monitor:device:control')")
    @Log(title = "模拟器设备管理", businessType = BusinessType.UPDATE)
    @PostMapping("/{serial}/reboot")
    public AjaxResult reboot(@PathVariable String serial)
    {
        monitorDeviceService.rebootAndroid(serial);
        return AjaxResult.success("Android 系统重启指令已下发: " + serial);
    }

    /**
     * 上传并安装 APK，安装任务异步执行
     */
    @PreAuthorize("@ss.hasPermi('monitor:device:control')")
    @Log(title = "模拟器设备管理", businessType = BusinessType.IMPORT)
    @PostMapping("/{serial}/install")
    public AjaxResult install(@PathVariable String serial, @RequestParam("file") MultipartFile file)
    {
        if (file == null || file.isEmpty())
        {
            throw new ServiceException("安装包文件不能为空");
        }
        monitorDeviceService.installApk(serial, file);
        return AjaxResult.success("APK 安装任务已提交: " + file.getOriginalFilename());
    }

    /**
     * 启动指定下标的 MuMu 实例
     */
    @PreAuthorize("@ss.hasPermi('monitor:device:control')")
    @Log(title = "模拟器电源管理", businessType = BusinessType.OTHER)
    @PostMapping("/emulator/{index}/start")
    public AjaxResult startEmulator(@PathVariable Integer index)
    {
        monitorDeviceService.startEmulator(index);
        return AjaxResult.success("实例 " + index + " 启动指令已下发");
    }

    /**
     * 一键启动全部未运行的 MuMu 实例，异步执行
     */
    @PreAuthorize("@ss.hasPermi('monitor:device:control')")
    @Log(title = "模拟器电源管理", businessType = BusinessType.OTHER)
    @PostMapping("/emulator/startAll")
    public AjaxResult startAllEmulators()
    {
        monitorDeviceService.startAllEmulators();
        return AjaxResult.success("批量启动任务已提交");
    }

    /**
     * 关闭指定下标的 MuMu 实例(MuMu 进程级关闭)
     */
    @PreAuthorize("@ss.hasPermi('monitor:device:control')")
    @Log(title = "模拟器电源管理", businessType = BusinessType.OTHER)
    @PostMapping("/emulator/{index}/shutdown")
    public AjaxResult shutdownEmulator(@PathVariable Integer index)
    {
        monitorDeviceService.shutdownEmulator(index);
        return AjaxResult.success("实例 " + index + " 关闭指令已下发");
    }

    /**
     * 重启指定下标的 MuMu 实例(MuMu 进程级重启)
     */
    @PreAuthorize("@ss.hasPermi('monitor:device:control')")
    @Log(title = "模拟器电源管理", businessType = BusinessType.OTHER)
    @PostMapping("/emulator/{index}/restart")
    public AjaxResult restartEmulator(@PathVariable Integer index)
    {
        monitorDeviceService.restartEmulator(index);
        return AjaxResult.success("实例 " + index + " 重启指令已下发");
    }

    /**
     * 向指定设备发送点击事件，坐标基于设备原始分辨率
     */
    @PreAuthorize("@ss.hasPermi('monitor:device:control')")
    @Log(title = "模拟器投屏控制", businessType = BusinessType.OTHER)
    @PostMapping("/{serial}/input/tap")
    public AjaxResult tap(@PathVariable String serial,
            @RequestParam("x") int x, @RequestParam("y") int y)
    {
        monitorDeviceService.tap(serial, x, y);
        return AjaxResult.success();
    }

    /**
     * 向指定设备发送滑动事件，duration 单位为毫秒
     */
    @PreAuthorize("@ss.hasPermi('monitor:device:control')")
    @Log(title = "模拟器投屏控制", businessType = BusinessType.OTHER)
    @PostMapping("/{serial}/input/swipe")
    public AjaxResult swipe(@PathVariable String serial,
            @RequestParam("x1") int x1, @RequestParam("y1") int y1,
            @RequestParam("x2") int x2, @RequestParam("y2") int y2,
            @RequestParam(value = "duration", defaultValue = "300") int duration)
    {
        monitorDeviceService.swipe(serial, x1, y1, x2, y2, duration);
        return AjaxResult.success();
    }

    /**
     * 向指定设备发送系统按键事件，key 支持 BACK/HOME/RECENTS
     */
    @PreAuthorize("@ss.hasPermi('monitor:device:control')")
    @Log(title = "模拟器投屏控制", businessType = BusinessType.OTHER)
    @PostMapping("/{serial}/input/key")
    public AjaxResult key(@PathVariable String serial, @RequestParam("key") String key)
    {
        monitorDeviceService.keyEvent(serial, key);
        return AjaxResult.success();
    }

    /**
     * 向指定设备注入文本输入，仅支持 ASCII 可打印字符
     */
    @PreAuthorize("@ss.hasPermi('monitor:device:control')")
    @Log(title = "模拟器投屏控制", businessType = BusinessType.OTHER)
    @PostMapping("/{serial}/input/text")
    public AjaxResult inputText(@PathVariable String serial, @RequestParam("text") String text)
    {
        monitorDeviceService.inputText(serial, text);
        return AjaxResult.success();
    }
}