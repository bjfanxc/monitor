package com.xinrun.system.device.mumu.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * MuMu 模拟器命令行管理工具配置，对应 application.yml 中 monitor.mumu 配置段
 *
 */
@Component
@ConfigurationProperties(prefix = "monitor.mumu")
public class MumuProperties {
    /**
     * MuMuManager.exe 绝对路径
     */
    private String managerPath = "D:\\Program Files\\Netease\\MuMu\\nx_main\\MuMuManager.exe";

    /**
     * MuMu 实例(vms)根目录
     */
    private String vmsPath = "D:\\Program Files\\Netease\\MuMu\\vms";

    /**
     * 普通管理命令默认超时时间(秒)
     */
    private long timeoutSeconds = 30L;

    /**
     * 实例启动等待上限(秒)，仅用于状态轮询参考，不阻塞管理命令
     */
    private long launchWaitSeconds = 90L;

    public String getManagerPath() {
        return managerPath;
    }

    public void setManagerPath(String managerPath) {
        this.managerPath = managerPath;
    }

    public String getVmsPath() {
        return vmsPath;
    }

    public void setVmsPath(String vmsPath) {
        this.vmsPath = vmsPath;
    }

    public long getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(long timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }

    public long getLaunchWaitSeconds() {
        return launchWaitSeconds;
    }

    public void setLaunchWaitSeconds(long launchWaitSeconds) {
        this.launchWaitSeconds = launchWaitSeconds;
    }
}