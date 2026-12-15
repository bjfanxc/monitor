package com.ruoyi.system.device.scrcpy.video;

import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoMetrics;
import com.ruoyi.system.device.scrcpy.video.model.ScrcpyVideoStreamInfo;
import com.ruoyi.system.device.scrcpy.video.ws.ScrcpyVideoStreamHub;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.lang.management.ThreadMXBean;
import java.util.Date;
import java.util.List;

/**
 * 汇总 scrcpy 投屏会话、WebSocket 推送与 JVM 运行指标。
 *
 * @author ruoyi
 */
@Service
public class ScrcpyVideoMetricsService
{
    @Autowired
    private ScrcpyVideoStreamManager videoStreamManager;

    @Autowired
    private ScrcpyVideoStreamHub streamHub;

    public ScrcpyVideoMetrics snapshot()
    {
        ScrcpyVideoMetrics metrics = new ScrcpyVideoMetrics();
        metrics.setTimestamp(new Date());

        List<ScrcpyVideoStreamInfo> sessions = videoStreamManager.getSessions();
        metrics.setSessions(sessions);
        int running = 0;
        int processAlive = 0;
        for (ScrcpyVideoStreamInfo info : sessions)
        {
            if (info.isRunning())
            {
                running++;
            }
            if (info.isProcessAlive())
            {
                processAlive++;
            }
        }
        metrics.setSessionCount(sessions.size());
        metrics.setRunningSessionCount(running);
        metrics.setScrcpyProcessAliveCount(processAlive);
        metrics.setWsClientCount(streamHub.getClientCount());
        metrics.setPublisherCount(streamHub.getPublisherCount());
        metrics.setClients(streamHub.getClientMetrics());

        Runtime runtime = Runtime.getRuntime();
        metrics.setHeapUsedBytes(runtime.totalMemory() - runtime.freeMemory());
        metrics.setHeapMaxBytes(runtime.maxMemory());

        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
        metrics.setJvmThreadCount(threadBean.getThreadCount());
        metrics.setJvmPeakThreadCount(threadBean.getPeakThreadCount());

        OperatingSystemMXBean osBean = ManagementFactory.getOperatingSystemMXBean();
        metrics.setAvailableProcessors(osBean.getAvailableProcessors());
        if (osBean instanceof com.sun.management.OperatingSystemMXBean sunOsBean)
        {
            metrics.setProcessCpuLoadPercent(toPercent(sunOsBean.getProcessCpuLoad()));
            metrics.setSystemCpuLoadPercent(toPercent(sunOsBean.getCpuLoad()));
        }
        else
        {
            metrics.setProcessCpuLoadPercent(-1D);
            metrics.setSystemCpuLoadPercent(-1D);
        }
        return metrics;
    }

    private double toPercent(double load)
    {
        if (load < 0D)
        {
            return -1D;
        }
        return Math.round(load * 1000D) / 10D;
    }
}
