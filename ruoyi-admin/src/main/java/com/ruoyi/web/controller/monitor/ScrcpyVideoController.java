package com.ruoyi.web.controller.monitor;

import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.system.device.scrcpy.video.ScrcpyVideoMetricsService;
import com.ruoyi.system.device.scrcpy.video.ScrcpyVideoStreamManager;
import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoStreamInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * scrcpy 视频流会话管理接口
 *
 * <p>基于 scrcpy-server 原生协议获取实时 H.264 packet，不启动本机窗口，
 * 不使用 --record 生成的 MP4 文件。本阶段仅提供后端会话与统计数据。</p>
 *
 * @author ruoyi
 */
@RestController
@RequestMapping("/scrcpy/video")
public class ScrcpyVideoController extends BaseController
{
    @Autowired
    private ScrcpyVideoStreamManager videoStreamManager;

    @Autowired
    private ScrcpyVideoMetricsService videoMetricsService;

    /**
     * 启动指定设备的视频流会话
     */
    @PreAuthorize("@ss.hasPermi('monitor:scrcpy:control')")
    @Log(title = "scrcpy视频流", businessType = BusinessType.OTHER)
    @PostMapping("/start/{serial}")
    public AjaxResult start(@PathVariable String serial)
    {
        return success(videoStreamManager.start(serial));
    }

    /**
     * 停止指定设备的视频流会话
     */
    @PreAuthorize("@ss.hasPermi('monitor:scrcpy:control')")
    @Log(title = "scrcpy视频流", businessType = BusinessType.OTHER)
    @PostMapping("/stop/{serial}")
    public AjaxResult stop(@PathVariable String serial)
    {
        return success(videoStreamManager.stop(serial));
    }

    /**
     * 重启指定设备的视频流会话
     */
    @PreAuthorize("@ss.hasPermi('monitor:scrcpy:control')")
    @Log(title = "scrcpy视频流", businessType = BusinessType.OTHER)
    @PostMapping("/restart/{serial}")
    public AjaxResult restart(@PathVariable String serial)
    {
        return success(videoStreamManager.restart(serial));
    }

    /**
     * 查询指定设备的视频流状态与统计，无会话时返回 STOPPED
     */
    @PreAuthorize("@ss.hasPermi('monitor:scrcpy:list')")
    @GetMapping("/status/{serial}")
    public AjaxResult status(@PathVariable String serial)
    {
        ScrcpyVideoStreamInfo info = videoStreamManager.getSessionInfo(serial);
        return success(info == null ? ScrcpyVideoStreamInfo.notStarted(serial) : info);
    }

    /**
     * 查询全部视频流会话
     */
    @PreAuthorize("@ss.hasPermi('monitor:scrcpy:list')")
    @GetMapping("/sessions")
    public AjaxResult sessions()
    {
        return success(videoStreamManager.getSessions());
    }

    /**
     * 查询投屏性能指标：会话帧率/码率/队列、WebSocket 发送速率、JVM 与进程状态
     */
    @PreAuthorize("@ss.hasPermi('monitor:scrcpy:list')")
    @GetMapping("/metrics")
    public AjaxResult metrics()
    {
        return success(videoMetricsService.snapshot());
    }

    /**
     * 停止全部视频流会话，用于运维与联调
     */
    @PreAuthorize("@ss.hasPermi('monitor:scrcpy:control')")
    @Log(title = "scrcpy视频流", businessType = BusinessType.OTHER)
    @PostMapping("/stopAll")
    public AjaxResult stopAll()
    {
        videoStreamManager.stopAll();
        return success();
    }
}
