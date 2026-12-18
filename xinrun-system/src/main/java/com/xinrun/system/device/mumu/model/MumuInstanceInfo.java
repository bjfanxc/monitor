package com.xinrun.system.device.mumu.model;

/**
 * MuMu 模拟器实例信息（来自 MuMuManager info）
 *
 */
public class MumuInstanceInfo {
    /**
     * 实例下标，MuMuManager 使用 --vmindex 指定
     */
    private Integer index;

    /**
     * 实例名称，例如 MuMu安卓设备
     */
    private String name;

    /**
     * Android 引擎版本，例如 15.0
     */
    private String androidVersion;

    /**
     * MuMu 进程是否已启动
     */
    private boolean processStarted;

    /**
     * Android 系统是否启动完成
     */
    private boolean androidStarted;

    /**
     * MuMuManager 返回的错误码
     */
    private Integer errorCode;

    /**
     * ADB 主机地址
     */
    private String adbHost = "127.0.0.1";

    /**
     * NAT 转发的 ADB 主机端口，例如 16384
     */
    private Integer adbPort;

    /**
     * NAT 方式对应的 adb serial，例如 127.0.0.1:16384
     */
    private String natSerial;

    /**
     * 控制台方式对应的 adb serial，例如 emulator-5554，未解析到时为 null
     */
    private String emulatorSerial;

    public Integer getIndex() {
        return index;
    }

    public void setIndex(Integer index) {
        this.index = index;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAndroidVersion() {
        return androidVersion;
    }

    public void setAndroidVersion(String androidVersion) {
        this.androidVersion = androidVersion;
    }

    public boolean isProcessStarted() {
        return processStarted;
    }

    public void setProcessStarted(boolean processStarted) {
        this.processStarted = processStarted;
    }

    public boolean isAndroidStarted() {
        return androidStarted;
    }

    public void setAndroidStarted(boolean androidStarted) {
        this.androidStarted = androidStarted;
    }

    public Integer getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(Integer errorCode) {
        this.errorCode = errorCode;
    }

    public String getAdbHost() {
        return adbHost;
    }

    public void setAdbHost(String adbHost) {
        this.adbHost = adbHost;
    }

    public Integer getAdbPort() {
        return adbPort;
    }

    public void setAdbPort(Integer adbPort) {
        this.adbPort = adbPort;
    }

    public String getNatSerial() {
        return natSerial;
    }

    public void setNatSerial(String natSerial) {
        this.natSerial = natSerial;
    }

    public String getEmulatorSerial() {
        return emulatorSerial;
    }

    public void setEmulatorSerial(String emulatorSerial) {
        this.emulatorSerial = emulatorSerial;
    }
}