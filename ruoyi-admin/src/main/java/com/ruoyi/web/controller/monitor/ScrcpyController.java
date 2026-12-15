package com.ruoyi.web.controller.monitor;

import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.system.device.scrcpy.ScrcpyProcessManager;
import com.ruoyi.system.device.scrcpy.model.ScrcpySessionInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * scrcpy 投屏进程管理接口
 *
 * @author ruoyi
 */
@RestController
@RequestMapping("/scrcpy")
public class ScrcpyController extends BaseController
{
    @Autowired
    private ScrcpyProcessManager scrcpyProcessManager;

    /**
     * 启动指定设备的 scrcpy 投屏进程
     */
    @PreAuthorize("@ss.hasPermi('monitor:scrcpy:control')")
    @Log(title = "scrcpy投屏管理", businessType = BusinessType.OTHER)
    @PostMapping("/start/{serial}")
    public AjaxResult start(@PathVariable String serial)
    {
        return success(scrcpyProcessManager.start(serial));
    }

    /**
     * 停止指定设备的 scrcpy 投屏进程
     */
    @PreAuthorize("@ss.hasPermi('monitor:scrcpy:control')")
    @Log(title = "scrcpy投屏管理", businessType = BusinessType.OTHER)
    @PostMapping("/stop/{serial}")
    public AjaxResult stop(@PathVariable String serial)
    {
        return success(scrcpyProcessManager.stop(serial));
    }

    /**
     * 重启指定设备的 scrcpy 投屏进程
     */
    @PreAuthorize("@ss.hasPermi('monitor:scrcpy:control')")
    @Log(title = "scrcpy投屏管理", businessType = BusinessType.OTHER)
    @PostMapping("/restart/{serial}")
    public AjaxResult restart(@PathVariable String serial)
    {
        return success(scrcpyProcessManager.restart(serial));
    }

    /**
     * 查询指定设备的投屏进程状态，无会话时返回 NOT_STARTED
     */
    @PreAuthorize("@ss.hasPermi('monitor:scrcpy:list')")
    @GetMapping("/status/{serial}")
    public AjaxResult status(@PathVariable String serial)
    {
        ScrcpySessionInfo info = scrcpyProcessManager.getSessionInfo(serial);
        return success(info == null ? ScrcpySessionInfo.notStarted(serial) : info);
    }

    /**
     * 查询全部投屏会话
     */
    @PreAuthorize("@ss.hasPermi('monitor:scrcpy:list')")
    @GetMapping("/sessions")
    public AjaxResult sessions()
    {
        return success(scrcpyProcessManager.getSessions());
    }
}