package com.xinrun.system.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.util.Date;

/**
 * 模拟器设备信息 VO
 *
 */
public class MonitorDeviceVo {
    /**
     * 设备序列号（ADB 实际识别的 serial）
     */
    private String serial;

    /**
     * ADB 连接状态：device / offline / unauthorized / absent / stopped 等
     */
    private String state;

    /**
     * 是否在线(仅 state=device 为 true)
     */
    private boolean online;

    /**
     * 产品标识
     */
    private String product;

    /**
     * 设备型号
     */
    private String model;

    /**
     * 设备标识
     */
    private String device;

    /**
     * ADB 内部连接 ID
     */
    private String transportId;

    /**
     * Android 版本，例如 12
     */
    private String androidVersion;

    /**
     * Android API Level，例如 31
     */
    private String sdkLevel;

    /**
     * 屏幕分辨率，例如 1080x2400
     */
    private String screenResolution;

    /**
     * 屏幕密度，例如 420
     */
    private String screenDensity;

    /**
     * 系统启动是否完成(1 已完成，0 未完成)
     */
    private String bootCompleted;

    /**
     * 信息采集时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date checkedAt;

    /**
     * MuMu 实例下标，来自 MuMuManager --vmindex
     */
    private Integer vmIndex;

    /**
     * MuMu 实例名称
     */
    private String instanceName;

    /**
     * MuMu 模拟器进程是否已启动
     */
    private boolean processStarted;

    /**
     * MuMu 内 Android 系统是否启动完成
     */
    private boolean androidStarted;

    /**
     * MuMu NAT 转发的 ADB 端点，例如 127.0.0.1:16384
     */
    private String adbEndpoint;

    public String getSerial() {
        return serial;
    }

    public void setSerial(String serial) {
        this.serial = serial;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public boolean isOnline() {
        return online;
    }

    public void setOnline(boolean online) {
        this.online = online;
    }

    public String getProduct() {
        return product;
    }

    public void setProduct(String product) {
        this.product = product;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getDevice() {
        return device;
    }

    public void setDevice(String device) {
        this.device = device;
    }

    public String getTransportId() {
        return transportId;
    }

    public void setTransportId(String transportId) {
        this.transportId = transportId;
    }

    public String getAndroidVersion() {
        return androidVersion;
    }

    public void setAndroidVersion(String androidVersion) {
        this.androidVersion = androidVersion;
    }

    public String getSdkLevel() {
        return sdkLevel;
    }

    public void setSdkLevel(String sdkLevel) {
        this.sdkLevel = sdkLevel;
    }

    public String getScreenResolution() {
        return screenResolution;
    }

    public void setScreenResolution(String screenResolution) {
        this.screenResolution = screenResolution;
    }

    public String getScreenDensity() {
        return screenDensity;
    }

    public void setScreenDensity(String screenDensity) {
        this.screenDensity = screenDensity;
    }

    public String getBootCompleted() {
        return bootCompleted;
    }

    public void setBootCompleted(String bootCompleted) {
        this.bootCompleted = bootCompleted;
    }

    public Date getCheckedAt() {
        return checkedAt;
    }

    public void setCheckedAt(Date checkedAt) {
        this.checkedAt = checkedAt;
    }

    public Integer getVmIndex() {
        return vmIndex;
    }

    public void setVmIndex(Integer vmIndex) {
        this.vmIndex = vmIndex;
    }

    public String getInstanceName() {
        return instanceName;
    }

    public void setInstanceName(String instanceName) {
        this.instanceName = instanceName;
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

    public String getAdbEndpoint() {
        return adbEndpoint;
    }

    public void setAdbEndpoint(String adbEndpoint) {
        this.adbEndpoint = adbEndpoint;
    }
}