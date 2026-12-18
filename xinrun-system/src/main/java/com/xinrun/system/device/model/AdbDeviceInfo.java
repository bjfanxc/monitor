package com.xinrun.system.device.model;

/**
 * adb devices -l 解析出的设备原始信息
 *
 */
public class AdbDeviceInfo {
    /**
     * ADB 设备序列号，例如 emulator-5554
     */
    private String serial;

    /**
     * ADB 连接状态：device / offline / unauthorized 等
     */
    private String state;

    /**
     * 产品标识，例如 a53x
     */
    private String product;

    /**
     * 设备型号，例如 SM_A5360
     */
    private String model;

    /**
     * 设备标识，例如 a53x
     */
    private String device;

    /**
     * ADB 内部连接 ID
     */
    private String transportId;

    /**
     * 只有 state=device 才视为在线，offline、unauthorized 等状态一律视为离线
     */
    public boolean isOnline() {
        return "device".equals(state);
    }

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
}