package com.xinrun.system.device.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * ADB 相关配置，对应 application.yml 中 monitor.adb 配置段
 *
 */
@Component
@ConfigurationProperties(prefix = "monitor.adb")
public class AdbProperties {
    /**
     * adb 可执行文件，配置为 adb 时从系统 PATH 查找，也可以配置绝对路径
     */
    private String path = "adb";

    /**
     * 普通 ADB 命令默认超时时间(秒)
     */
    private long defaultTimeoutSeconds = 30L;

    /**
     * APK 安装等长任务超时时间(秒)
     */
    private long installTimeoutSeconds = 180L;

    /**
     * 截图命令超时时间(秒)
     */
    private long screenshotTimeoutSeconds = 30L;

    /**
     * 命令输出字符集，留空时自动在 UTF-8 与 GBK 之间回退识别
     */
    private String outputCharset = "";

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public long getDefaultTimeoutSeconds() {
        return defaultTimeoutSeconds;
    }

    public void setDefaultTimeoutSeconds(long defaultTimeoutSeconds) {
        this.defaultTimeoutSeconds = defaultTimeoutSeconds;
    }

    public long getInstallTimeoutSeconds() {
        return installTimeoutSeconds;
    }

    public void setInstallTimeoutSeconds(long installTimeoutSeconds) {
        this.installTimeoutSeconds = installTimeoutSeconds;
    }

    public long getScreenshotTimeoutSeconds() {
        return screenshotTimeoutSeconds;
    }

    public void setScreenshotTimeoutSeconds(long screenshotTimeoutSeconds) {
        this.screenshotTimeoutSeconds = screenshotTimeoutSeconds;
    }

    public String getOutputCharset() {
        return outputCharset;
    }

    public void setOutputCharset(String outputCharset) {
        this.outputCharset = outputCharset;
    }
}